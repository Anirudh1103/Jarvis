package com.jarvis.assistant.ui.settings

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.agents.ToolDefinition
import com.jarvis.assistant.cloud.CloudQuotaSnapshot
import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.local.DeviceTelemetrySnapshot
import com.jarvis.assistant.local.LocalModelGuardrails
import com.jarvis.assistant.security.CloudProviderKind
import com.jarvis.assistant.security.SecureKeyStore
import com.jarvis.assistant.settings.JarvisSettings
import com.jarvis.assistant.ui.icons.HudAgentsIcon
import com.jarvis.assistant.ui.icons.HudMenuIcon
import com.jarvis.assistant.ui.icons.HudSettingsIcon
import com.jarvis.assistant.ui.theme.JarvisMaterialShapes
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.hudPanel
import kotlinx.coroutines.launch

const val SETTINGS_SCREEN_TEST_TAG = "jarvis_settings_screen"
private val MaxSettingsWidth = 860.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: JarvisSettings,
    hasApiKeyForActiveProvider: Boolean,
    quotaSnapshot: CloudQuotaSnapshot,
    telemetry: DeviceTelemetrySnapshot,
    toolStubs: List<ToolDefinition>,
    onOpenDrawer: () -> Unit,
    onSelectEngine: (EngineKind) -> Unit,
    onSelectProvider: (CloudProviderKind) -> Unit,
    onSaveEndpoint: (baseUrl: String, modelName: String) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var baseUrlDraft by remember(settings.cloudProvider, settings.cloudBaseUrl) {
        mutableStateOf(settings.cloudBaseUrl)
    }
    var modelDraft by remember(settings.cloudProvider, settings.cloudModelName) {
        mutableStateOf(settings.cloudModelName)
    }
    var apiKeyDraft by remember(settings.cloudProvider) { mutableStateOf("") }

    val notify: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(hudColors.voidBackground)
            .testTag(SETTINGS_SCREEN_TEST_TAG),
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
                            text = "Settings",
                            style = MaterialTheme.typography.titleMedium,
                            color = hudColors.textPrimary,
                        )
                        Text(
                            text = "ROUTING · KEYSTORE BYOK · GUARDRAILS",
                            style = hudTypography.eyebrow,
                            color = hudColors.textMuted,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .hudPanel(
                                backgroundColor = hudColors.cyanContainer,
                                borderColor = hudColors.cyanHairline,
                                shape = JarvisMaterialShapes.extraSmall,
                            )
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = settings.selectedEngine.badgeLabel,
                            style = hudTypography.eyebrow,
                            color = hudColors.iceBlue,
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
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val horizontalPadding = if (maxWidth >= 600.dp) 28.dp else 14.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "engine-selector") {
                    SectionCard(
                        title = "INFERENCE ENGINE",
                        icon = { HudSettingsIcon(tint = hudColors.cyanAccent, size = 15.dp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MaxSettingsWidth),
                    ) {
                        Text(
                            text = "Selection persists across app restarts. Auto prefers Local when loaded and falls back to Cloud on errors or thermal limits.",
                            style = MaterialTheme.typography.bodySmall,
                            color = hudColors.textSecondary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EngineKind.entries.forEach { kind ->
                                val isSelected = settings.selectedEngine == kind
                                SelectableHudChip(
                                    label = kind.displayName,
                                    selected = isSelected,
                                    onClick = {
                                        onSelectEngine(kind)
                                        notify("Active engine set to ${kind.displayName}")
                                    },
                                )
                            }
                        }
                    }
                }

                item(key = "cloud-byok") {
                    SectionCard(
                        title = "CLOUD BYOK (ANDROID KEYSTORE)",
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MaxSettingsWidth),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CloudProviderKind.entries.forEach { provider ->
                                SelectableHudChip(
                                    label = provider.displayName,
                                    selected = settings.cloudProvider == provider,
                                    onClick = { onSelectProvider(provider) },
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HudLabeledField(
                            label = "BASE URL",
                            value = baseUrlDraft,
                            placeholder = settings.cloudProvider.defaultBaseUrl,
                            onValueChange = { baseUrlDraft = it },
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        HudLabeledField(
                            label = "MODEL ID",
                            value = modelDraft,
                            placeholder = settings.cloudProvider.defaultModel,
                            onValueChange = { modelDraft = it },
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        color = if (hasApiKeyForActiveProvider) hudColors.cyanAccent else hudColors.amberStatus,
                                        shape = CircleShape,
                                    ),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "KEY STATUS: ${SecureKeyStore.redactKeyHint(hasApiKeyForActiveProvider)}",
                                style = hudTypography.eyebrow,
                                color = if (hasApiKeyForActiveProvider) hudColors.iceBlue else hudColors.amberStatus,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        HudLabeledField(
                            label = "API KEY (ENCRYPTED AT REST · NEVER LOGGED)",
                            value = apiKeyDraft,
                            placeholder = "Paste key for ${settings.cloudProvider.displayName}…",
                            secret = true,
                            onValueChange = { apiKeyDraft = it },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ActionPill(
                                label = "Save Endpoint",
                                accent = hudColors.iceBlue,
                                onClick = {
                                    onSaveEndpoint(baseUrlDraft, modelDraft)
                                    notify("Cloud endpoint configuration saved")
                                },
                            )
                            ActionPill(
                                label = "Save Encrypted Key",
                                accent = hudColors.cyanAccent,
                                onClick = {
                                    if (apiKeyDraft.isBlank()) {
                                        notify("Paste an API key first")
                                    } else {
                                        onSaveApiKey(apiKeyDraft)
                                        apiKeyDraft = ""
                                        notify("API key encrypted in Android Keystore")
                                    }
                                },
                            )
                            if (hasApiKeyForActiveProvider) {
                                ActionPill(
                                    label = "Clear Key",
                                    accent = hudColors.amberStatus,
                                    onClick = {
                                        onClearApiKey()
                                        notify("Encrypted key removed")
                                    },
                                )
                            }
                        }
                    }
                }

                item(key = "endpoint-quota") {
                    SectionCard(
                        title = "ENDPOINT, QUOTA & DEVICE STATUS",
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MaxSettingsWidth),
                    ) {
                        StatusRow(
                            label = "Cloud Quota",
                            value = quotaSnapshot.lastStatusMessage,
                            warning = quotaSnapshot.lastStatusCode == 429 || quotaSnapshot.lastStatusCode == 401,
                        )
                        StatusRow(
                            label = "Local Storage",
                            value = "${LocalModelGuardrails.formatGb(telemetry.freeStorageBytes)} free",
                            warning = telemetry.freeStorageBytes < 2L * 1024L * 1024L * 1024L,
                        )
                        StatusRow(
                            label = "Thermal / Battery",
                            value = "${telemetry.thermalState.label} · ${telemetry.batteryPercent}%${if (telemetry.isCharging) " (Charging)" else ""}",
                            warning = telemetry.thermalState.isWarning,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Wi-Fi-only model downloads",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = hudColors.textPrimary,
                                )
                                Text(
                                    text = "Protects metered data when fetching 1B–4B Q4 weights.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = hudColors.textMuted,
                                )
                            }
                            Switch(
                                checked = settings.wifiOnlyDownloads,
                                onCheckedChange = onToggleWifiOnly,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = hudColors.voidBackground,
                                    checkedTrackColor = hudColors.cyanAccent,
                                ),
                            )
                        }
                    }
                }

                item(key = "phase-3-stubs") {
                    SectionCard(
                        title = "PHASE 3 TOOL-CALL STUBS (NON-EXECUTING)",
                        icon = { HudAgentsIcon(tint = hudColors.textMuted, size = 15.dp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = MaxSettingsWidth),
                    ) {
                        Text(
                            text = "Interfaces are registered for future connected agents. No mutating external app actions execute in Phase 2.",
                            style = MaterialTheme.typography.bodySmall,
                            color = hudColors.textMuted,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            toolStubs.forEach { tool ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { disabled() }
                                        .alpha(0.66f)
                                        .hudPanel(
                                            backgroundColor = hudColors.surfaceContainer.copy(alpha = 0.5f),
                                            borderColor = hudColors.hairlineBorder,
                                            shape = JarvisMaterialShapes.small,
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tool.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = hudColors.textSecondary,
                                        )
                                        Text(
                                            text = tool.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = hudColors.textMuted,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .hudPanel(
                                                backgroundColor = if (tool.mutating) hudColors.amberContainer else hudColors.surfaceContainer,
                                                borderColor = if (tool.mutating) hudColors.amberHairline else hudColors.hairlineBorder,
                                                shape = JarvisMaterialShapes.extraSmall,
                                            )
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                    ) {
                                        Text(
                                            text = if (tool.mutating) "MUTATING · LOCKED" else "READ · LOCKED",
                                            style = hudTypography.eyebrow,
                                            color = if (tool.mutating) hudColors.amberStatus else hudColors.textMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                icon()
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(text = title, style = hudTypography.eyebrow, color = hudColors.cyanAccent)
        }
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SelectableHudChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val hudColors = JarvisTheme.hudColors
    Box(
        modifier = Modifier
            .clip(JarvisMaterialShapes.small)
            .background(
                if (selected) hudColors.cyanContainer else hudColors.surfaceContainer,
                JarvisMaterialShapes.small,
            )
            .border(
                width = 1.dp,
                color = if (selected) hudColors.cyanAccent else hudColors.hairlineBorder,
                shape = JarvisMaterialShapes.small,
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) hudColors.iceBlue else hudColors.textSecondary,
        )
    }
}

@Composable
private fun ActionPill(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(JarvisMaterialShapes.small)
            .background(accent.copy(alpha = 0.12f), JarvisMaterialShapes.small)
            .border(1.dp, accent.copy(alpha = 0.5f), JarvisMaterialShapes.small)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = accent)
    }
}

@Composable
private fun HudLabeledField(
    label: String,
    value: String,
    placeholder: String,
    secret: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    Column {
        Text(text = label, style = hudTypography.eyebrow, color = hudColors.textMuted)
        Spacer(modifier = Modifier.height(4.dp))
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
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = hudColors.textMuted,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = hudColors.textPrimary),
                cursorBrush = SolidColor(hudColors.cyanAccent),
                singleLine = true,
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    warning: Boolean,
) {
    val hudColors = JarvisTheme.hudColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = hudColors.textSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (warning) hudColors.amberStatus else hudColors.iceBlue,
        )
    }
}
