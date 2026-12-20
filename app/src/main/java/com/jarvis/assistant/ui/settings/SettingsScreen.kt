package com.jarvis.assistant.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.tts.JarvisVoiceVariant
import com.jarvis.assistant.tts.TtsPlaybackState
import com.jarvis.assistant.tts.TtsVoiceSettings
import com.jarvis.assistant.ui.icons.HudChevronDownIcon
import com.jarvis.assistant.ui.icons.HudMoonIcon
import com.jarvis.assistant.ui.icons.HudVoiceBarsIcon
import com.jarvis.assistant.ui.theme.JarvisCardShape
import com.jarvis.assistant.ui.theme.JarvisChipShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.JarvisThemeMode
import com.jarvis.assistant.ui.theme.jarvisSurface

/**
 * Clean minimalist `Settings` screen:
 *  - Appearance: Light / Dark toggle switch
 *  - Reduce motion: toggle switch
 *  - Jarvis Voice & Speech: collapsed dropdown holding all voice model & audio tuning controls
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isTablet: Boolean,
    themeMode: JarvisThemeMode,
    reducedMotion: Boolean,
    onSetDarkMode: (Boolean) -> Unit,
    onToggleReducedMotion: () -> Unit,
    ttsState: TtsPlaybackState = TtsPlaybackState(),
    onSelectTtsVariant: (JarvisVoiceVariant) -> Unit = {},
    onUpdateTtsSettings: (TtsVoiceSettings) -> Unit = {},
    onResetTtsSettings: () -> Unit = {},
    onImportReferenceAudio: (Uri) -> Unit = {},
    onPreviewTtsVoice: () -> Unit = {},
    onStopTtsPreview: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    val hPad = if (isTablet) 48.dp else 20.dp
    val isDark = colors.canvas.red < 0.2f

    var expandSpeech by remember { mutableStateOf(false) }

    val refImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportReferenceAudio(uri)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(horizontal = hPad, vertical = if (isTablet) 42.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column {
                    Text(text = "PREFERENCES", style = type.mono, color = colors.accent)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Settings",
                        style = if (isTablet) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Make JARVIS work the way you do.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.muted,
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                }
            }

            // 1. Appearance — clean Light / Dark toggle switch
            item(key = "appearance") {
                SettingsToggleCard(
                    title = "Appearance",
                    subtitle = if (isDark) "Dark Obsidian mode" else "Light Alabaster mode",
                    stateLabel = if (isDark) "Dark" else "Light",
                    checked = isDark,
                    onCheckedChange = onSetDarkMode,
                    icon = { tint -> HudMoonIcon(tint = tint, size = 18.dp) },
                )
            }

            // 2. Reduce motion — clean toggle switch
            item(key = "motion") {
                SettingsToggleCard(
                    title = "Reduce motion",
                    subtitle = "Keep interface animations calm and minimal",
                    stateLabel = if (reducedMotion) "On" else "Off",
                    checked = reducedMotion,
                    onCheckedChange = { onToggleReducedMotion() },
                    icon = { tint -> HudVoiceBarsIcon(tint = tint, size = 18.dp) },
                )
            }

            // 3. Jarvis Voice & Speech dropdown (collapsed by default)
            item(key = "speech_tuning") {
                val vs = ttsState.voiceSettings
                val previewActive = ttsState.activeMessageId == "settings-voice-preview" &&
                    (ttsState.isSpeaking || ttsState.isLoading)
                val chevronAngle by animateFloatAsState(
                    targetValue = if (expandSpeech) 180f else 0f,
                    animationSpec = tween(durationMillis = if (reducedMotion) 0 else 200),
                    label = "speech_dropdown_chevron",
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .jarvisSurface(
                                backgroundColor = colors.elevated,
                                borderColor = if (expandSpeech) colors.accent.copy(alpha = 0.45f) else colors.line,
                                shape = JarvisCardShape,
                            )
                            .clickable(role = Role.Button) { expandSpeech = !expandSpeech }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(JarvisChipShape)
                                .background(colors.card),
                            contentAlignment = Alignment.Center,
                        ) {
                            HudVoiceBarsIcon(tint = colors.accent, size = 18.dp)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Jarvis Voice & Speech", style = MaterialTheme.typography.titleMedium, color = colors.ink)
                            Text(
                                text = "${ttsState.activeBackend.display} · Speed %.2f×".format(vs.speed),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (expandSpeech) "Hide" else "Voice",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accent,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        HudChevronDownIcon(
                            tint = colors.accent,
                            size = 14.dp,
                            modifier = Modifier.rotate(chevronAngle),
                        )
                    }
                    AnimatedVisibility(visible = expandSpeech) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .jarvisSurface(colors.elevated, colors.line, JarvisCardShape)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text("VOICE MODEL", style = type.mono, color = colors.accent)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                JarvisVoiceVariant.entries.forEach { variant ->
                                    val installed = when (variant) {
                                        JarvisVoiceVariant.LUX_ZIPVOICE -> ttsState.luxModelInstalled && ttsState.referenceAudioReady
                                        JarvisVoiceVariant.SYSTEM_ANDROID -> true
                                    }
                                    val selected = vs.variant == variant
                                    MiniChip(
                                        label = "${variant.label}${if (installed) " ✓" else ""}",
                                        accent = if (selected) colors.accent else colors.muted,
                                        onClick = { onSelectTtsVariant(variant) },
                                    )
                                }
                            }
                            Text(
                                text = vs.variant.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.muted,
                            )

                            TtsSliderControl(
                                label = "Speaking Speed",
                                valueLabel = "%.2f×  (%s)".format(
                                    vs.speed,
                                    when {
                                        vs.speed <= 0.80f -> "Slow"
                                        vs.speed <= 1.02f -> "Natural"
                                        else -> "Brisk"
                                    },
                                ),
                                value = vs.speed,
                                range = 0.60f..1.40f,
                                onValueChange = { onUpdateTtsSettings(vs.copy(speed = it)) },
                            )

                            TtsSliderControl(
                                label = "Quality Steps (num_steps)",
                                valueLabel = "${vs.numSteps} steps  (6 = smoother)",
                                value = vs.numSteps.toFloat(),
                                range = 2f..10f,
                                onValueChange = { onUpdateTtsSettings(vs.copy(numSteps = it.toInt().coerceIn(2, 10))) },
                            )

                            TtsSliderControl(
                                label = "Guidance Scale",
                                valueLabel = "%.2f  (2.8 = balanced)".format(vs.guidanceScale),
                                value = vs.guidanceScale,
                                range = 1.0f..4.0f,
                                onValueChange = { onUpdateTtsSettings(vs.copy(guidanceScale = it)) },
                            )

                            TtsSliderControl(
                                label = "Tone Stability (t_shift)",
                                valueLabel = "%.2f".format(vs.tShift),
                                value = vs.tShift,
                                range = 0.20f..1.00f,
                                onValueChange = { onUpdateTtsSettings(vs.copy(tShift = it)) },
                            )

                            TtsSliderControl(
                                label = "Sentence Pause",
                                valueLabel = "%.2f×".format(vs.silenceScale),
                                value = vs.silenceScale,
                                range = 0.10f..0.80f,
                                onValueChange = { onUpdateTtsSettings(vs.copy(silenceScale = it)) },
                            )

                            TtsSliderControl(
                                label = "Output Gain (Headroom)",
                                valueLabel = "${(vs.outputGain * 100).toInt()}%",
                                value = vs.outputGain,
                                range = 0.35f..1.00f,
                                onValueChange = { onUpdateTtsSettings(vs.copy(outputGain = it)) },
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Warmth / De-Buzz Filter", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                                    Text("Softly rolls off metallic int8 vocoder hiss", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                }
                                Switch(
                                    checked = vs.warmthFilterEnabled,
                                    onCheckedChange = { onUpdateTtsSettings(vs.copy(warmthFilterEnabled = it)) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = colors.ctaInk, checkedTrackColor = colors.accent),
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Soft-Knee Limiter", style = MaterialTheme.typography.titleSmall, color = colors.ink)
                                    Text("Auto-levels peaks without coloring clean speech", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                }
                                Switch(
                                    checked = vs.softLimiterEnabled,
                                    onCheckedChange = { onUpdateTtsSettings(vs.copy(softLimiterEnabled = it)) },
                                    colors = SwitchDefaults.colors(checkedThumbColor = colors.ctaInk, checkedTrackColor = colors.accent),
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MiniChip(
                                    label = if (previewActive) "Stop Preview" else "Preview Voice",
                                    accent = colors.accent,
                                    onClick = if (previewActive) onStopTtsPreview else onPreviewTtsVoice,
                                )
                                MiniChip("Reset Defaults", colors.gold, onResetTtsSettings)
                                MiniChip("Import Voice Clip", colors.ink) {
                                    refImportLauncher.launch(arrayOf("audio/*"))
                                }
                            }

                            val statsLine = ttsState.lastStats?.let { st ->
                                "Last clip: ${st.sampleRate} Hz · peak %.2f · rms %.2f · raw clipped ${st.clippedBeforeLimit}".format(
                                    st.rawPeak,
                                    st.rms,
                                )
                            }
                            val ttsDetail = ttsState.errorMessage ?: ttsState.statusNote ?: statsLine
                            if (ttsDetail != null) {
                                Text(
                                    text = ttsDetail,
                                    style = type.mono,
                                    color = if (ttsState.errorMessage != null) colors.gold else colors.muted,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "footer") {
                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "JARVIS  /  VERSION 1.0.0", style = type.mono, color = colors.muted)
            }
        }
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    stateLabel: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val colors = JarvisTheme.hudColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .jarvisSurface(colors.elevated, colors.line, JarvisCardShape)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(JarvisChipShape)
                .background(colors.card),
            contentAlignment = Alignment.Center,
        ) {
            icon(colors.accent)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stateLabel,
            style = MaterialTheme.typography.labelLarge,
            color = colors.accent,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.ctaInk,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.ink,
                uncheckedTrackColor = colors.card,
                uncheckedBorderColor = colors.lineStrong,
            ),
        )
    }
}

@Composable
private fun MiniChip(label: String, accent: Color, onClick: () -> Unit) {
    val colors = JarvisTheme.hudColors
    Box(
        modifier = Modifier
            .clip(JarvisChipShape)
            .background(colors.card)
            .border(1.dp, accent.copy(alpha = 0.45f), JarvisChipShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = accent)
    }
}

@Composable
private fun TtsSliderControl(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            Text(text = valueLabel, style = type.mono, color = colors.accent)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.lineStrong,
            ),
        )
    }
}
