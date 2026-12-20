package com.jarvis.assistant.wakeword

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.jarvis.assistant.MainActivity
import com.jarvis.assistant.R
import com.jarvis.assistant.onboarding.EncryptedOnboardingStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Low-priority microphone foreground service keeping on-device wake-word detection active
 * when Jarvis is backgrounded or its UI is closed.
 *
 * Raw microphone audio stays strictly in-memory on-device and is never uploaded to cloud APIs.
 */
class WakeWordForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var preferencesStore: WakeWordPreferencesStore
    private lateinit var onboardingStore: EncryptedOnboardingStore
    private lateinit var audioCoordinator: WakeWordAudioCoordinator
    private var wakeWordEngine: PluggableWakeWordEngine? = null
    private var isUserPaused: Boolean = false
    private var isExternallyPaused: Boolean = false
    private var activeBackend: WakeWordBackendKind = WakeWordBackendKind.OPEN_WAKE_WORD_ONNX

    override fun onCreate() {
        super.onCreate()
        preferencesStore = WakeWordPreferencesStore.create(this)
        onboardingStore = EncryptedOnboardingStore.create(this)
        ActiveSpeakerVerifierHolder.syncFromEnrollment(onboardingStore.load().voiceprint)
        createNotificationChannel()

        audioCoordinator = WakeWordAudioCoordinator(
            context = this,
            scope = serviceScope,
            muteWindowMs = preferencesStore.settings.value.chimeMuteWindowMs,
            onAudioFocusLost = {
                isExternallyPaused = true
                wakeWordEngine?.pauseForAudio()
                WakeWordEventBus.updateStatus { it.copy(state = WakeWordState.PAUSED, isMutedForAudio = true) }
                refreshNotification()
            },
            onAudioFocusRegained = {
                isExternallyPaused = false
                if (!isUserPaused) {
                    wakeWordEngine?.resumeAfterAudio()
                    WakeWordEventBus.updateStatus { it.copy(state = WakeWordState.LISTENING, isMutedForAudio = false) }
                    refreshNotification()
                }
            },
            onMuteChanged = { muted ->
                if (muted) {
                    wakeWordEngine?.pauseForAudio()
                } else if (!isUserPaused && !isExternallyPaused) {
                    wakeWordEngine?.resumeAfterAudio()
                }
                WakeWordEventBus.updateStatus { it.copy(isMutedForAudio = muted) }
            },
        )
        audioCoordinator.preload()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopWakeWordAndSelf()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PAUSE -> {
                isUserPaused = !isUserPaused
                if (isUserPaused) {
                    audioCoordinator.cancelMuteTimer()
                    wakeWordEngine?.pauseForAudio()
                    WakeWordEventBus.updateStatus { it.copy(state = WakeWordState.PAUSED) }
                } else if (!isExternallyPaused) {
                    wakeWordEngine?.resumeAfterAudio()
                    WakeWordEventBus.updateStatus { it.copy(state = WakeWordState.LISTENING) }
                }
                refreshNotification()
                return START_STICKY
            }

            ACTION_PAUSE_FOR_TTS -> {
                isExternallyPaused = true
                audioCoordinator.cancelMuteTimer()
                wakeWordEngine?.pauseForAudio()
                WakeWordEventBus.updateStatus { it.copy(state = WakeWordState.PAUSED, isMutedForAudio = true) }
                refreshNotification()
                return START_STICKY
            }

            ACTION_RESUME_AFTER_TTS -> {
                isExternallyPaused = false
                if (!isUserPaused) {
                    audioCoordinator.scheduleResumeAfterTts()
                    WakeWordEventBus.updateStatus { it.copy(state = WakeWordState.LISTENING) }
                    refreshNotification()
                }
                return START_STICKY
            }

            ACTION_UPDATE_CONFIG -> {
                val cfg = preferencesStore.load()
                val enrollment = onboardingStore.load().voiceprint
                ActiveSpeakerVerifierHolder.syncFromEnrollment(enrollment)
                wakeWordEngine?.setSensitivity(cfg.sensitivity)
                wakeWordEngine?.setAllowShortJarvisKeyword(cfg.allowShortJarvisKeyword)
                wakeWordEngine?.setSpeakerVerifier(ActiveSpeakerVerifierHolder.verifier)
                wakeWordEngine?.setSingleSpeakerLockEnabled(enrollment.singleSpeakerLockEnabled)
                WakeWordEventBus.updateStatus {
                    it.copy(singleSpeakerLockEnabled = enrollment.singleSpeakerLockEnabled)
                }
                if (cfg.backendKind != activeBackend && wakeWordEngine != null) {
                    rebuildAndStartEngine(cfg)
                }
                return START_STICKY
            }

            ACTION_TEST_TRIGGER -> {
                if (wakeWordEngine == null && hasRecordAudioPermission()) {
                    if (ensureForegroundStarted()) {
                        rebuildAndStartEngine(preferencesStore.load())
                    }
                }
                val kw = intent.getStringExtra(EXTRA_KEYWORD) ?: WakeWordKeywords.HEY_JARVIS
                handleWakeWordDetected(keyword = kw, confidence = 0.99f, isSimulated = true)
                return if (wakeWordEngine != null) START_STICKY else START_NOT_STICKY
            }

            ACTION_START, null -> {
                if (!hasRecordAudioPermission()) {
                    WakeWordEventBus.updateStatus {
                        it.copy(
                            state = WakeWordState.ERROR,
                            lastError = "RECORD_AUDIO permission required for wake-word listening.",
                        )
                    }
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!ensureForegroundStarted()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                isUserPaused = false
                isExternallyPaused = false
                val cfg = preferencesStore.load()
                rebuildAndStartEngine(cfg)
                preferencesStore.setEnabled(true)
                return START_STICKY
            }
        }
        return START_STICKY
    }

    private fun ensureForegroundStarted(): Boolean {
        val notification = buildNotification(isPaused = isUserPaused)
        return try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            true
        } catch (se: SecurityException) {
            WakeWordEventBus.updateStatus {
                it.copy(
                    state = WakeWordState.ERROR,
                    lastError = "Unable to start microphone service from background (${se.message ?: "Android restriction"}).",
                )
            }
            false
        } catch (e: IllegalStateException) {
            WakeWordEventBus.updateStatus {
                it.copy(
                    state = WakeWordState.ERROR,
                    lastError = "Foreground service start blocked: ${e.message ?: "open Jarvis to start"}.",
                )
            }
            false
        }
    }

    private fun rebuildAndStartEngine(cfg: WakeWordSettings) {
        wakeWordEngine?.stop()
        activeBackend = cfg.backendKind
        val adapter: WakeWordDetectorAdapter = when (cfg.backendKind) {
            WakeWordBackendKind.PORCUPINE -> PorcupineAdapterPlaceholder()
            WakeWordBackendKind.OPEN_WAKE_WORD_ONNX -> OpenWakeWordOnnxAdapterPlaceholder()
        }
        val enrollment = onboardingStore.load().voiceprint
        ActiveSpeakerVerifierHolder.syncFromEnrollment(enrollment)
        val engine = PluggableWakeWordEngine(
            adapter = adapter,
            pipeline = AndroidAudioFramePipeline(serviceScope),
            initialSensitivity = cfg.sensitivity,
            initialAllowShortJarvis = cfg.allowShortJarvisKeyword,
            initialSpeakerVerifier = ActiveSpeakerVerifierHolder.verifier,
            initialSingleSpeakerLockEnabled = enrollment.singleSpeakerLockEnabled,
        )
        wakeWordEngine = engine
        WakeWordEventBus.updateStatus {
            it.copy(singleSpeakerLockEnabled = enrollment.singleSpeakerLockEnabled)
        }

        serviceScope.launch {
            engine.events.collect { event ->
                when (event) {
                    is WakeWordEvent.Detected -> {
                        val gateNote = event.speakerScore?.let {
                            "Accepted · ${(it * 100).toInt()}% match"
                        } ?: "Accepted · ${event.keyword}"
                        WakeWordEventBus.updateStatus {
                            it.copy(
                                acceptedCount = it.acceptedCount + 1,
                                lastGateOutcome = gateNote,
                            )
                        }
                        handleWakeWordDetected(event.keyword, event.confidence, isSimulated = false)
                    }

                    is WakeWordEvent.Rejected -> {
                        WakeWordEventBus.updateStatus {
                            it.copy(
                                rejectedCount = it.rejectedCount + 1,
                                lastGateOutcome = event.reason,
                            )
                        }
                        refreshNotification()
                    }

                    is WakeWordEvent.Error -> {
                        WakeWordEventBus.updateStatus {
                            it.copy(state = WakeWordState.ERROR, lastError = event.message)
                        }
                        refreshNotification()
                    }

                    is WakeWordEvent.StateChanged -> {
                        WakeWordEventBus.updateStatus {
                            it.copy(
                                state = event.state,
                                backendKind = activeBackend,
                                lastError = if (event.state == WakeWordState.LISTENING) null else it.lastError,
                            )
                        }
                        refreshNotification()
                    }
                }
            }
        }
        engine.start()
    }

    private fun handleWakeWordDetected(
        keyword: String,
        confidence: Float,
        isSimulated: Boolean,
    ) {
        // Play preloaded zero-latency chime and mute detector for ~380 ms to avoid self-triggering.
        audioCoordinator.playListenChimeAndMute(
            onChimeWindowFinished = {
                val trigger = WakeWordTrigger(
                    keyword = keyword,
                    confidence = confidence,
                    isSimulated = isSimulated,
                )
                WakeWordEventBus.emitTrigger(trigger)
                launchUiInListeningMode(trigger)
            },
        )
    }

    private fun launchUiInListeningMode(trigger: WakeWordTrigger) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WAKE_TRIGGERED, true)
            putExtra(EXTRA_KEYWORD, trigger.keyword)
            putExtra(EXTRA_CONFIDENCE, trigger.confidence)
            putExtra(EXTRA_IS_SIMULATED, trigger.isSimulated)
        }
        try {
            startActivity(launchIntent)
        } catch (_: Exception) {
            // Background activity start may be restricted on some OS states;
            // the event is already emitted on WakeWordEventBus and shown via notification tap.
        }
    }

    private fun stopWakeWordAndSelf() {
        preferencesStore.setEnabled(false)
        audioCoordinator.cancelMuteTimer()
        audioCoordinator.abandonFocus()
        wakeWordEngine?.stop()
        wakeWordEngine = null
        WakeWordEventBus.updateStatus {
            it.copy(state = WakeWordState.STOPPED, isMutedForAudio = false, lastError = null)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_word_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.wake_word_channel_description)
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun refreshNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, buildNotification(isPaused = isUserPaused || isExternallyPaused))
    }

    private fun buildNotification(isPaused: Boolean): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val togglePauseIntent = PendingIntent.getService(
            this,
            REQ_TOGGLE_PAUSE,
            Intent(this, WakeWordForegroundService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            this,
            REQ_STOP,
            Intent(this, WakeWordForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = getString(
            if (isPaused) R.string.wake_word_notification_paused else R.string.wake_word_notification_listening,
        )
        val subtitle = "${activeBackend.displayName} · on-device only"
        val pauseLabel = getString(if (isPaused) R.string.wake_word_action_resume else R.string.wake_word_action_pause)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_jarvis_splash_mark)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .addAction(0, pauseLabel, togglePauseIntent)
            .addAction(0, getString(R.string.wake_word_action_stop), stopIntent)
            .build()
    }

    override fun onDestroy() {
        audioCoordinator.release()
        wakeWordEngine?.stop()
        wakeWordEngine = null
        WakeWordEventBus.updateStatus {
            it.copy(state = WakeWordState.STOPPED, isMutedForAudio = false)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "jarvis_wake_word_channel"
        private const val NOTIFICATION_ID = 2041
        private const val REQ_OPEN_APP = 101
        private const val REQ_TOGGLE_PAUSE = 102
        private const val REQ_STOP = 103

        const val ACTION_START = "com.jarvis.assistant.wakeword.START"
        const val ACTION_STOP = "com.jarvis.assistant.wakeword.STOP"
        const val ACTION_TOGGLE_PAUSE = "com.jarvis.assistant.wakeword.TOGGLE_PAUSE"
        const val ACTION_PAUSE_FOR_TTS = "com.jarvis.assistant.wakeword.PAUSE_FOR_TTS"
        const val ACTION_RESUME_AFTER_TTS = "com.jarvis.assistant.wakeword.RESUME_AFTER_TTS"
        const val ACTION_UPDATE_CONFIG = "com.jarvis.assistant.wakeword.UPDATE_CONFIG"
        const val ACTION_TEST_TRIGGER = "com.jarvis.assistant.wakeword.TEST_TRIGGER"

        const val EXTRA_WAKE_TRIGGERED = "extra_wake_triggered"
        const val EXTRA_KEYWORD = "extra_wake_keyword"
        const val EXTRA_CONFIDENCE = "extra_wake_confidence"
        const val EXTRA_IS_SIMULATED = "extra_wake_simulated"

        fun start(context: Context) {
            val intent = Intent(context, WakeWordForegroundService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordForegroundService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }

        fun notifyConfigChanged(context: Context) {
            if (WakeWordEventBus.status.value.state == WakeWordState.STOPPED) return
            val intent = Intent(context, WakeWordForegroundService::class.java).setAction(ACTION_UPDATE_CONFIG)
            context.startService(intent)
        }

        fun triggerTest(context: Context, keyword: String) {
            val intent = Intent(context, WakeWordForegroundService::class.java)
                .setAction(ACTION_TEST_TRIGGER)
                .putExtra(EXTRA_KEYWORD, keyword)
            // Started from the foreground UI (Settings), so startService works even
            // when RECORD_AUDIO has not been granted yet (avoids FGS microphone SecurityException).
            context.startService(intent)
        }
    }
}
