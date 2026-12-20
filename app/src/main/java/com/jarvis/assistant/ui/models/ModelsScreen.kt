package com.jarvis.assistant.ui.models

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.local.LocalModelGuardrails
import com.jarvis.assistant.local.ModelDownloadState
import com.jarvis.assistant.local.ModelManagerSnapshot
import com.jarvis.assistant.ui.components.JarvisStarGlyph
import com.jarvis.assistant.ui.icons.HudArrowLeftIcon
import com.jarvis.assistant.ui.icons.HudArrowRightIcon
import com.jarvis.assistant.ui.icons.HudDocIcon
import com.jarvis.assistant.ui.theme.JarvisCardShape
import com.jarvis.assistant.ui.theme.JarvisChipShape
import com.jarvis.assistant.ui.theme.JarvisPillShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.jarvisSurface

/**
 * Exact `08 · Model picker` screen from Figma (`JARVIS Core` / `JARVIS Deep` + `← Back to chat`),
 * with a clean expandable manager for importing/loading `gemma-4-E2B-it.litertlm` from disk.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelsScreen(
    isTablet: Boolean,
    selectedEngine: EngineKind,
    snapshot: ModelManagerSnapshot,
    onSelectEngine: (EngineKind) -> Unit,
    onRefreshModels: () -> Unit,
    onImportModel: (String, Uri) -> Unit,
    onLoadModel: (String) -> Unit,
    onUnloadModel: () -> Unit,
    onDeleteModel: (String) -> Unit,
    onBackToChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    val hPad = if (isTablet) 48.dp else 20.dp
    var showStorage by remember { mutableStateOf(false) }
    var pendingImportId by remember { mutableStateOf<String?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val id = pendingImportId
        pendingImportId = null
        if (uri != null && id != null) onImportModel(id, uri)
    }

    val coreSelected = selectedEngine != EngineKind.CLOUD
    val gemmaSpec = snapshot.models.firstOrNull { it.id == "gemma-4-E2B-it" } ?: snapshot.models.first()
    val gemmaState = snapshot.states[gemmaSpec.id] ?: ModelDownloadState.Idle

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
                    Text(text = "MODEL SELECTOR", style = type.mono, color = colors.accent)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Choose a model",
                        style = if (isTablet) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Match the model to the work you're doing.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.muted,
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                }
            }

            item(key = "core") {
                ModelChoiceCard(
                    title = "JARVIS Core",
                    subtitle = if (snapshot.loadedModelId == gemmaSpec.id) {
                        "${gemmaSpec.displayName} loaded on-device"
                    } else {
                        "Balanced for everyday questions · Local LiteRT-LM"
                    },
                    badge = if (coreSelected) "Default" else "Select",
                    selected = coreSelected,
                    onClick = {
                        onSelectEngine(EngineKind.AUTO)
                        if (gemmaState is ModelDownloadState.Ready && snapshot.loadedModelId != gemmaSpec.id) {
                            onLoadModel(gemmaSpec.id)
                        }
                    },
                    icon = { tint -> JarvisStarGlyph(tint = tint, size = 18.dp) },
                )
            }

            item(key = "deep") {
                ModelChoiceCard(
                    title = "JARVIS Deep",
                    subtitle = "More time for complex reasoning · Cloud BYOK",
                    badge = if (!coreSelected) "Active" else "Select",
                    selected = !coreSelected,
                    onClick = { onSelectEngine(EngineKind.CLOUD) },
                    icon = { tint -> HudDocIcon(tint = tint, size = 18.dp) },
                )
            }

            item(key = "storage-toggle") {
                Text(
                    text = if (showStorage) "HIDE LOCAL STORAGE & IMPORT" else "MANAGE LOCAL MODEL FILES",
                    style = type.mono,
                    color = colors.accent,
                    modifier = Modifier
                        .clip(JarvisChipShape)
                        .clickable(role = Role.Button) { showStorage = !showStorage }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }

            item(key = "storage-panel") {
                AnimatedVisibility(visible = showStorage) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .jarvisSurface(colors.elevated, colors.line, JarvisCardShape)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(gemmaSpec.displayName, style = MaterialTheme.typography.titleMedium, color = colors.ink)
                            Text(
                                text = "${LocalModelGuardrails.formatGb(snapshot.telemetry.freeStorageBytes)} FREE",
                                style = type.mono,
                                color = colors.muted,
                            )
                        }
                        Text(
                            text = "files/models/${gemmaSpec.fileName}",
                            style = type.mono,
                            color = colors.muted,
                        )
                        if (gemmaState is ModelDownloadState.Downloading) {
                            LinearProgressIndicator(
                                progress = { gemmaState.progress },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = colors.accent,
                                trackColor = colors.card,
                            )
                        }
                        snapshot.lastNotice?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.accent)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChipButton("Refresh", colors.ink, onRefreshModels)
                            ChipButton("Import .litertlm", colors.accent) {
                                pendingImportId = gemmaSpec.id
                                importLauncher.launch(arrayOf("*/*"))
                            }
                            when (gemmaState) {
                                is ModelDownloadState.Loaded -> {
                                    ChipButton("Unload", colors.gold, onUnloadModel)
                                    ChipButton("Delete", colors.muted) { onDeleteModel(gemmaSpec.id) }
                                }
                                is ModelDownloadState.Ready -> {
                                    ChipButton("Load", colors.accent) { onLoadModel(gemmaSpec.id) }
                                    ChipButton("Delete", colors.muted) { onDeleteModel(gemmaSpec.id) }
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }

            item(key = "back-button") {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .height(46.dp)
                        .jarvisSurface(colors.elevated, colors.lineStrong, JarvisPillShape)
                        .clickable(role = Role.Button, onClick = onBackToChat)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HudArrowLeftIcon(tint = colors.ink, size = 15.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Back to chat", style = MaterialTheme.typography.labelLarge, color = colors.ink)
                }
            }
        }
    }
}

@Composable
private fun ModelChoiceCard(
    title: String,
    subtitle: String,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
) {
    val colors = JarvisTheme.hudColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .jarvisSurface(
                backgroundColor = colors.elevated,
                borderColor = if (selected) colors.accent.copy(alpha = 0.55f) else colors.line,
                shape = JarvisCardShape,
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(JarvisChipShape)
                .background(if (selected) colors.accentTint else colors.card),
            contentAlignment = Alignment.Center,
        ) {
            icon(colors.accent)
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.ink)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(badge, style = MaterialTheme.typography.labelLarge, color = colors.accent)
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            HudArrowRightIcon(tint = colors.accent, size = 15.dp)
        }
    }
}

@Composable
private fun ChipButton(label: String, accent: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    val colors = JarvisTheme.hudColors
    Box(
        modifier = Modifier
            .clip(JarvisChipShape)
            .background(colors.card)
            .border(1.dp, accent.copy(alpha = 0.45f), JarvisChipShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = accent)
    }
}
