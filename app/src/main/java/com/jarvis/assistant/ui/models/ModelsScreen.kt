package com.jarvis.assistant.ui.models

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.local.DeviceTelemetrySnapshot
import com.jarvis.assistant.local.LocalModelGuardrails
import com.jarvis.assistant.local.LocalModelSpec
import com.jarvis.assistant.local.ModelDownloadState
import com.jarvis.assistant.local.ModelManagerSnapshot
import com.jarvis.assistant.ui.icons.HudMenuIcon
import com.jarvis.assistant.ui.icons.HudModelsIcon
import com.jarvis.assistant.ui.theme.JarvisMaterialShapes
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.hudPanel

const val MODELS_SCREEN_TEST_TAG = "jarvis_models_screen"
private val MaxModelsWidth = 860.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelsScreen(
    snapshot: ModelManagerSnapshot,
    onOpenDrawer: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onUrlChange: (String, String) -> Unit,
    onDownloadModel: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onLoadModel: (String, Boolean) -> Unit,
    onUnloadModel: () -> Unit,
    onDeleteModel: (String) -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        onRefreshTelemetry()
    }

    LaunchedEffect(snapshot.lastNotice) {
        val notice = snapshot.lastNotice ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(notice)
        onDismissNotice()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(hudColors.voidBackground)
            .testTag(MODELS_SCREEN_TEST_TAG),
        containerColor = hudColors.voidBackground,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                        .hudPanel(
                            backgroundColor = hudColors.surfaceContainer,
                            borderColor = hudColors.cyanHairline,
                            shape = JarvisMaterialShapes.small,
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = data.visuals.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = hudColors.iceBlue,
                    )
                }
            }
        },
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(hudColors.surfaceElevated.copy(alpha = 0.88f))
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.semantics { contentDescription = "Open navigation menu" },
                    ) {
                        HudMenuIcon(tint = hudColors.textPrimary)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Models",
                            style = MaterialTheme.typography.titleMedium,
                            color = hudColors.textPrimary,
                        )
                        Text(
                            text = "APP-SPECIFIC STORAGE · 4-BIT QUANTIZED",
                            style = hudTypography.eyebrow,
                            color = hudColors.textMuted,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .hudPanel(
                                backgroundColor = hudColors.surfaceContainer,
                                borderColor = hudColors.cyanHairline,
                                shape = JarvisMaterialShapes.extraSmall,
                            )
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = if (snapshot.loadedModelId != null) "LOADED" else "STANDBY",
                            style = hudTypography.eyebrow,
                            color = if (snapshot.loadedModelId != null) hudColors.cyanAccent else hudColors.textSecondary,
                        )
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = hudColors.hairlineBorder)
            }
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val horizontalPadding = if (maxWidth >= 600.dp) 28.dp else 14.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "telemetry") {
                    TelemetrySummaryCard(
                        telemetry = snapshot.telemetry,
                        onRefresh = onRefreshTelemetry,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MaxModelsWidth),
                    )
                }

                item(key = "section-header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MaxModelsWidth)
                            .padding(top = 6.dp, start = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HudModelsIcon(tint = hudColors.cyanAccent, size = 16.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CURATED 1B–4B PROFILES",
                            style = hudTypography.eyebrow,
                            color = hudColors.textSecondary,
                        )
                    }
                }

                items(items = snapshot.models, key = { it.id }) { spec ->
                    ModelProfileCard(
                        spec = spec,
                        downloadState = snapshot.states[spec.id] ?: ModelDownloadState.Idle,
                        customUrl = snapshot.customUrls[spec.id].orEmpty(),
                        isLoaded = snapshot.loadedModelId == spec.id,
                        onUrlChange = { onUrlChange(spec.id, it) },
                        onDownload = { onDownloadModel(spec.id) },
                        onCancel = { onCancelDownload(spec.id) },
                        onLoad = { preview -> onLoadModel(spec.id, preview) },
                        onUnload = onUnloadModel,
                        onDelete = { onDeleteModel(spec.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MaxModelsWidth),
                    )
                }

                item(key = "notes") {
                    ThermalAndBatteryNotesCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MaxModelsWidth),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TelemetrySummaryCard(
    telemetry: DeviceTelemetrySnapshot,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography

    Column(
        modifier = modifier
            .hudPanel(
                backgroundColor = hudColors.surfaceElevated,
                borderColor = hudColors.hairlineBorder,
                shape = JarvisMaterialShapes.medium,
            )
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "DEVICE GUARDRAILS",
                style = hudTypography.eyebrow,
                color = hudColors.cyanAccent,
            )
            Text(
                text = "REFRESH",
                style = hudTypography.eyebrow,
                color = hudColors.iceBlue,
                modifier = Modifier
                    .clip(JarvisMaterialShapes.extraSmall)
                    .clickable(role = Role.Button, onClick = onRefresh)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TelemetryPill(
                label = "FREE STORAGE",
                value = LocalModelGuardrails.formatGb(telemetry.freeStorageBytes),
                isWarning = telemetry.freeStorageBytes < 2L * 1024L * 1024L * 1024L,
            )
            TelemetryPill(
                label = "NETWORK",
                value = if (telemetry.isWifiConnected) "WI-FI" else "NON-WIFI",
                isWarning = !telemetry.isWifiConnected,
            )
            TelemetryPill(
                label = "BATTERY",
                value = "${telemetry.batteryPercent}%${if (telemetry.isCharging) " · CHG" else ""}",
                isWarning = !telemetry.isCharging && telemetry.batteryPercent <= LocalModelGuardrails.LOW_BATTERY_WARNING_PERCENT,
            )
            TelemetryPill(
                label = "THERMAL",
                value = telemetry.thermalState.label,
                isWarning = telemetry.thermalState.isWarning,
            )
        }
    }
}

@Composable
private fun TelemetryPill(
    label: String,
    value: String,
    isWarning: Boolean,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    Row(
        modifier = Modifier
            .hudPanel(
                backgroundColor = if (isWarning) hudColors.amberContainer else hudColors.surfaceContainer,
                borderColor = if (isWarning) hudColors.amberHairline else hudColors.hairlineBorder,
                shape = JarvisMaterialShapes.small,
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(if (isWarning) hudColors.amberStatus else hudColors.cyanAccent, CircleShape),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = "$label: ", style = hudTypography.eyebrow, color = hudColors.textMuted)
        Text(
            text = value,
            style = hudTypography.eyebrow,
            color = if (isWarning) hudColors.amberStatus else hudColors.textPrimary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelProfileCard(
    spec: LocalModelSpec,
    downloadState: ModelDownloadState,
    customUrl: String,
    isLoaded: Boolean,
    onUrlChange: (String) -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onLoad: (Boolean) -> Unit,
    onUnload: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    var showUrlField by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .hudPanel(
                backgroundColor = hudColors.surfaceElevated,
                borderColor = if (isLoaded) hudColors.cyanAccent else hudColors.hairlineBorder,
                shape = JarvisMaterialShapes.medium,
            )
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isLoaded) hudColors.iceBlue else hudColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${spec.parameterLabel} · ${spec.quantizationLabel} · ${spec.runtimeFormat.label}",
                    style = hudTypography.eyebrow,
                    color = hudColors.textMuted,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .hudPanel(
                        backgroundColor = hudColors.surfaceContainer,
                        borderColor = hudColors.hairlineBorderStrong,
                        shape = JarvisMaterialShapes.extraSmall,
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "${LocalModelGuardrails.formatGb(spec.estimatedSizeBytes)} · ${spec.recommendedRamGb}GB RAM",
                    style = hudTypography.eyebrow,
                    color = hudColors.textSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = spec.summary,
            style = MaterialTheme.typography.bodySmall,
            color = hudColors.textSecondary,
        )

        if (downloadState is ModelDownloadState.Downloading) {
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { downloadState.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = hudColors.cyanAccent,
                trackColor = hudColors.surfaceContainer,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "DOWNLOADING ${(downloadState.progress * 100).toInt()}% · " +
                    "${LocalModelGuardrails.formatGb(downloadState.bytesDownloaded)} / ${LocalModelGuardrails.formatGb(downloadState.totalBytes)}",
                style = hudTypography.eyebrow,
                color = hudColors.cyanAccent,
            )
        } else if (downloadState is ModelDownloadState.Error) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = downloadState.message,
                style = MaterialTheme.typography.bodySmall,
                color = hudColors.amberStatus,
            )
        }

        if (showUrlField) {
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .hudPanel(
                        backgroundColor = hudColors.surfaceContainer,
                        borderColor = hudColors.hairlineBorderStrong,
                        shape = JarvisMaterialShapes.small,
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (customUrl.isEmpty()) {
                    Text(
                        text = "Paste direct HTTPS .${spec.runtimeFormat.fileExtension} weight URL…",
                        style = MaterialTheme.typography.bodySmall,
                        color = hudColors.textMuted,
                    )
                }
                BasicTextField(
                    value = customUrl,
                    onValueChange = onUrlChange,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = hudColors.textPrimary),
                    cursorBrush = SolidColor(hudColors.cyanAccent),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (downloadState) {
                is ModelDownloadState.Downloading -> {
                    HudActionChip(label = "Cancel", accent = hudColors.amberStatus, onClick = onCancel)
                }

                is ModelDownloadState.Loaded -> {
                    HudActionChip(label = "Unload", accent = hudColors.amberStatus, onClick = onUnload)
                    HudActionChip(label = "Delete", accent = hudColors.textSecondary, onClick = onDelete)
                }

                is ModelDownloadState.Ready -> {
                    HudActionChip(label = "Load", accent = hudColors.cyanAccent, onClick = { onLoad(false) })
                    HudActionChip(label = "Delete", accent = hudColors.textSecondary, onClick = onDelete)
                }

                else -> {
                    HudActionChip(label = "Download (Wi-Fi)", accent = hudColors.cyanAccent, onClick = onDownload)
                    HudActionChip(
                        label = if (showUrlField) "Hide URL" else "Set URL",
                        accent = hudColors.textSecondary,
                        onClick = { showUrlField = !showUrlField },
                    )
                    HudActionChip(
                        label = "Mount Dry-Run",
                        accent = hudColors.iceBlue,
                        onClick = { onLoad(true) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HudActionChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(JarvisMaterialShapes.small)
            .background(accent.copy(alpha = 0.12f), JarvisMaterialShapes.small)
            .border(1.dp, accent.copy(alpha = 0.48f), JarvisMaterialShapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
        )
    }
}

@Composable
private fun ThermalAndBatteryNotesCard(modifier: Modifier = Modifier) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    Column(
        modifier = modifier
            .hudPanel(
                backgroundColor = hudColors.surfaceElevated.copy(alpha = 0.72f),
                borderColor = hudColors.hairlineBorder,
                shape = JarvisMaterialShapes.medium,
            )
            .padding(16.dp),
    ) {
        Text(
            text = "THERMAL & BATTERY NOTES (TAB S9 ULTRA)",
            style = hudTypography.eyebrow,
            color = hudColors.amberStatus,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "• Downloads write to app-specific storage (files/models) with a 0.5 GB safety buffer and Wi-Fi gating.\n" +
                "• 1.5B INT4 minimizes battery draw; 3B–4B sustained inference warms the chassis—prefer charging for long sessions.\n" +
                "• SEVERE/CRITICAL thermal states pause local inference automatically so Auto mode can fall back to Cloud.\n" +
                "• No weights are bundled in the APK. Plug in MediaPipe or llama.cpp via LocalInferenceBackend.",
            style = MaterialTheme.typography.bodySmall,
            color = hudColors.textSecondary,
        )
    }
}
