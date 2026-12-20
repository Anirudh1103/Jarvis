package com.jarvis.assistant.wakeword

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import com.jarvis.assistant.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Coordinates zero-latency Meta-glasses-style listening chime playback via [SoundPool],
 * manages [AudioManager] focus transitions, and enforces a 300–400 ms detector mute window
 * during chime playback and TTS output so Jarvis never self-triggers or clips commands.
 */
class WakeWordAudioCoordinator(
    private val context: Context,
    private val scope: CoroutineScope,
    private val muteWindowMs: Long = WakeWordSettings.DEFAULT_CHIME_MUTE_WINDOW_MS,
    private val onAudioFocusLost: () -> Unit,
    private val onAudioFocusRegained: () -> Unit,
    private val onMuteChanged: (Boolean) -> Unit,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var soundPool: SoundPool? = null
    private var chimeSoundId: Int = 0
    private var chimeLoaded: Boolean = false
    private var chimeLoadFailed: Boolean = false
    private var pendingPlayAfterLoad: Boolean = false
    private var fallbackPlayer: MediaPlayer? = null
    private var unmuteJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> onAudioFocusLost()

            AudioManager.AUDIOFOCUS_GAIN -> onAudioFocusRegained()
        }
    }

    fun preload() {
        if (soundPool != null) return
        // Use USAGE_MEDIA + CONTENT_TYPE_SONIFICATION so the chime plays reliably on
        // Galaxy Tab S9 Ultra and emulators even when a separate assistant stream is muted.
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(attrs)
            .build()
            .apply {
                setOnLoadCompleteListener { pool, sampleId, status ->
                    if (sampleId == chimeSoundId) {
                        if (status == 0) {
                            chimeLoaded = true
                            chimeLoadFailed = false
                            if (pendingPlayAfterLoad) {
                                pendingPlayAfterLoad = false
                                val streamId = pool.play(chimeSoundId, 1.0f, 1.0f, 1, 0, 1.0f)
                                if (streamId == 0) playWithMediaPlayerFallback()
                            }
                        } else {
                            chimeLoaded = false
                            chimeLoadFailed = true
                            if (pendingPlayAfterLoad) {
                                pendingPlayAfterLoad = false
                                playWithMediaPlayerFallback()
                            }
                        }
                    }
                }
                chimeSoundId = load(context, R.raw.jarvis_listen_chime, 1)
            }
    }

    /**
     * Plays the preloaded chime immediately (or the instant async SoundPool decoding completes),
     * mutes the detector for [muteWindowMs] (clamped to 300–400 ms), and invokes
     * [onChimeWindowFinished] right as voice capture starts.
     */
    fun playListenChimeAndMute(
        onChimeWindowFinished: () -> Unit = {},
    ) {
        val safeMuteMs = muteWindowMs.coerceIn(
            WakeWordSettings.MIN_MUTE_WINDOW_MS,
            WakeWordSettings.MAX_MUTE_WINDOW_MS,
        )
        unmuteJob?.cancel()
        onMuteChanged(true)
        requestTransientFocus()
        triggerChimePlayback()

        unmuteJob = scope.launch {
            delay(safeMuteMs)
            onChimeWindowFinished()
        }
    }

    private fun triggerChimePlayback() {
        val pool = soundPool
        if (pool == null) {
            preload()
            pendingPlayAfterLoad = true
            return
        }
        when {
            chimeLoaded && chimeSoundId != 0 -> {
                val streamId = pool.play(chimeSoundId, 1.0f, 1.0f, 1, 0, 1.0f)
                if (streamId == 0) {
                    playWithMediaPlayerFallback()
                }
            }

            chimeLoadFailed -> playWithMediaPlayerFallback()

            else -> {
                // SoundPool decode is still in flight (e.g., cold-start Test Chime & HUD tap).
                // Defer playback until onLoadComplete fires instead of silently dropping it.
                pendingPlayAfterLoad = true
            }
        }
    }

    private fun playWithMediaPlayerFallback() {
        try {
            fallbackPlayer?.release()
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            fallbackPlayer = MediaPlayer.create(context, R.raw.jarvis_listen_chime, attrs, 0)?.apply {
                setVolume(1.0f, 1.0f)
                setOnCompletionListener { mp ->
                    mp.release()
                    if (fallbackPlayer === mp) fallbackPlayer = null
                }
                start()
            }
        } catch (_: Exception) {
            // Best-effort earcon; never crash wake-word service if audio output is unavailable.
        }
    }

    fun scheduleResumeAfterTts(extraTailMs: Long = 350L) {
        unmuteJob?.cancel()
        unmuteJob = scope.launch {
            delay(extraTailMs.coerceIn(WakeWordSettings.MIN_MUTE_WINDOW_MS, WakeWordSettings.MAX_MUTE_WINDOW_MS))
            abandonFocus()
            onMuteChanged(false)
        }
    }

    fun cancelMuteTimer() {
        unmuteJob?.cancel()
        unmuteJob = null
    }

    private fun requestTransientFocus() {
        val am = audioManager ?: return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = req
        am.requestAudioFocus(req)
    }

    fun abandonFocus() {
        val req = focusRequest ?: return
        audioManager?.abandonAudioFocusRequest(req)
        focusRequest = null
    }

    fun release() {
        cancelMuteTimer()
        pendingPlayAfterLoad = false
        abandonFocus()
        fallbackPlayer?.release()
        fallbackPlayer = null
        soundPool?.release()
        soundPool = null
        chimeLoaded = false
        chimeLoadFailed = false
        chimeSoundId = 0
    }
}
