package com.jarvis.assistant.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.jarvis.assistant.onboarding.OnboardingData
import com.jarvis.assistant.ui.components.JarvisBrandLockup
import com.jarvis.assistant.ui.components.JarvisOrbitalIdentity
import com.jarvis.assistant.ui.components.JarvisPrimaryPill
import com.jarvis.assistant.ui.icons.HudArrowLeftIcon
import com.jarvis.assistant.ui.icons.HudArrowRightIcon
import com.jarvis.assistant.ui.icons.HudMicIcon
import com.jarvis.assistant.ui.icons.HudMoonIcon
import com.jarvis.assistant.ui.icons.HudShieldIcon
import com.jarvis.assistant.ui.theme.JarvisCardShape
import com.jarvis.assistant.ui.theme.JarvisChipShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.JarvisThemeMode
import com.jarvis.assistant.ui.theme.jarvisSurface

/**
 * Exact `02 · Onboarding` (`01 / 02`) and `03 · Setup` (`02 / 02`) screens from Figma.
 * Tablet: 2-column split with orbital identity card on the right.
 * Mobile: clean stacked vertical flow with full-width primary pill.
 */
@Composable
fun OnboardingScreen(
    onboardingData: OnboardingData,
    themeMode: JarvisThemeMode,
    reducedMotion: Boolean,
    initialStep: Int = 0,
    onCycleThemeMode: () -> Unit,
    onComplete: (enableWakeWord: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    var step by remember { mutableIntStateOf(initialStep.coerceIn(0, 1)) }

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 22.dp),
    ) {
        // Top header: `✦ JARVIS` left · `01 / 02` or `02 / 02` right
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            JarvisBrandLockup()
            Text(
                text = if (step == 0) "01 / 02" else "02 / 02",
                style = type.mono,
                color = colors.accent,
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val wide = maxWidth >= 760.dp

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val ms = if (reducedMotion) 80 else 220
                    fadeIn(tween(ms)) togetherWith fadeOut(tween(ms))
                },
                label = "figma_onboarding_step",
            ) { currentStep ->
                if (wide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 1_160.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(48.dp),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (currentStep == 0) {
                                IntroCopyBlock(wide = true, onNext = { step = 1 })
                            } else {
                                SetupCopyBlock(
                                    wide = true,
                                    micGranted = micGranted,
                                    themeMode = themeMode,
                                    onRequestMic = {
                                        val needed = buildList {
                                            if (!micGranted) add(Manifest.permission.RECORD_AUDIO)
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                add(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                        permLauncher.launch(needed.toTypedArray())
                                    },
                                    onCycleAppearance = onCycleThemeMode,
                                    onBack = { step = 0 },
                                    onFinish = { onComplete(micGranted) },
                                )
                            }
                        }

                        // Right-hand orbital showcase card (`FIG. 01` / `FIG. 02`)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(460.dp)
                                .jarvisSurface(colors.elevated, colors.line, JarvisCardShape)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("JARVIS / CORE SYSTEM", style = type.mono, color = colors.muted)
                                Box(modifier = Modifier.size(6.dp).background(colors.gold, CircleShape))
                            }
                            JarvisOrbitalIdentity(size = 248.dp, reducedMotion = reducedMotion)
                            Text(
                                text = if (currentStep == 0) "FIG. 01 / ORBITAL IDENTITY" else "FIG. 02 / PERSONAL CONFIGURATION",
                                style = type.mono,
                                color = colors.muted,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        if (currentStep == 0) {
                            JarvisOrbitalIdentity(size = 216.dp, reducedMotion = reducedMotion)
                            IntroCopyBlock(wide = false, onNext = { step = 1 })
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                            SetupCopyBlock(
                                wide = false,
                                micGranted = micGranted,
                                themeMode = themeMode,
                                onRequestMic = {
                                    val needed = buildList {
                                        if (!micGranted) add(Manifest.permission.RECORD_AUDIO)
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            add(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    }
                                    permLauncher.launch(needed.toTypedArray())
                                },
                                onCycleAppearance = onCycleThemeMode,
                                onBack = { step = 0 },
                                onFinish = { onComplete(micGranted) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroCopyBlock(
    wide: Boolean,
    onNext: () -> Unit,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = "01 / INTRODUCTION", style = type.mono, color = colors.accent)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Clarity on\ncommand.",
            style = if (wide) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
            color = colors.ink,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Meet JARVIS, a personal AI for clearer thinking, faster writing, and hands-free help.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.muted,
            modifier = Modifier.widthIn(max = 420.dp),
        )
        if (wide) {
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "01  THINK    02  WRITE    03  SPEAK",
                style = type.mono,
                color = colors.muted,
            )
        }
        Spacer(modifier = Modifier.height(28.dp))
        JarvisPrimaryPill(
            label = "Get started",
            onClick = onNext,
            trailing = { tint -> HudArrowRightIcon(tint = tint, size = 16.dp) },
            modifier = if (wide) Modifier else Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SetupCopyBlock(
    wide: Boolean,
    micGranted: Boolean,
    themeMode: JarvisThemeMode,
    onRequestMic: () -> Unit,
    onCycleAppearance: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = "02 / PREFERENCES", style = type.mono, color = colors.accent)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Make it yours.",
            style = if (wide) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
            color = colors.ink,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Choose how JARVIS works on this device. You can revisit these preferences in Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
            modifier = Modifier.widthIn(max = 430.dp),
        )
        Spacer(modifier = Modifier.height(24.dp))

        SetupOptionRow(
            title = "Microphone",
            subtitle = "Requested when you start voice",
            value = if (micGranted) "Granted" else "On demand",
            onClick = onRequestMic,
            icon = { tint -> HudMicIcon(tint = tint, size = 18.dp) },
        )
        Spacer(modifier = Modifier.height(12.dp))
        SetupOptionRow(
            title = "Appearance",
            subtitle = "Follows your device by default",
            value = themeMode.label,
            onClick = onCycleAppearance,
            icon = { tint -> HudMoonIcon(tint = tint, size = 18.dp) },
        )
        Spacer(modifier = Modifier.height(12.dp))
        SetupOptionRow(
            title = "Data controls",
            subtitle = "Optional settings can wait",
            value = "Private",
            onClick = {},
            icon = { tint -> HudShieldIcon(tint = tint, size = 18.dp) },
        )

        Spacer(modifier = Modifier.height(26.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(1.dp, colors.lineStrong, CircleShape)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                HudArrowLeftIcon(tint = colors.ink, size = 16.dp)
            }
            JarvisPrimaryPill(
                label = "Open JARVIS",
                onClick = onFinish,
                trailing = { tint -> HudArrowRightIcon(tint = tint, size = 16.dp) },
                modifier = if (wide) Modifier else Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SetupOptionRow(
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
) {
    val colors = JarvisTheme.hudColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .jarvisSurface(colors.elevated, colors.line, JarvisCardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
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
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.ink)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            color = colors.accent,
        )
    }
}
