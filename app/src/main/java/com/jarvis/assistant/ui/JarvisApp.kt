package com.jarvis.assistant.ui

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvis.assistant.cloud.CloudInferenceEngine
import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.local.AndroidDeviceTelemetryProvider
import com.jarvis.assistant.local.LiteRtLmLocalBackend
import com.jarvis.assistant.local.LocalInferenceEngine
import com.jarvis.assistant.local.LocalModelCatalog
import com.jarvis.assistant.local.LocalModelManager
import com.jarvis.assistant.local.ModelDownloadState
import com.jarvis.assistant.onboarding.EncryptedOnboardingStore
import com.jarvis.assistant.router.ModelRouter
import com.jarvis.assistant.router.RouteActionHint
import com.jarvis.assistant.security.SecureKeyStore
import com.jarvis.assistant.settings.JarvisSettingsStore
import com.jarvis.assistant.tts.JarvisTtsEngine
import com.jarvis.assistant.ui.chat.JarvisChatScreen
import com.jarvis.assistant.ui.chat.JarvisChatViewModel
import com.jarvis.assistant.ui.components.JarvisStatusPill
import com.jarvis.assistant.ui.dashboard.JarvisDashboardScreen
import com.jarvis.assistant.ui.icons.HudCalendarIcon
import com.jarvis.assistant.ui.icons.HudChevronDownIcon
import com.jarvis.assistant.ui.icons.HudCloseIcon
import com.jarvis.assistant.ui.icons.HudFinanceIcon
import com.jarvis.assistant.ui.icons.HudHealthIcon
import com.jarvis.assistant.ui.icons.HudTodoIcon
import com.jarvis.assistant.ui.models.ModelsScreen
import com.jarvis.assistant.ui.motion.SplashTimings
import com.jarvis.assistant.ui.motion.rememberReducedMotionEnabled
import com.jarvis.assistant.ui.onboarding.OnboardingScreen
import com.jarvis.assistant.ui.settings.SettingsScreen
import com.jarvis.assistant.ui.shell.JarvisWorkspaceShell
import com.jarvis.assistant.ui.shell.WorkspaceTab
import com.jarvis.assistant.ui.splash.JarvisSplashScreen
import com.jarvis.assistant.ui.theme.JarvisPillShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.JarvisThemeMode
import com.jarvis.assistant.ui.theme.jarvisSurface
import com.jarvis.assistant.ui.voice.JarvisVoiceScreen
import com.jarvis.assistant.ui.workspace.JarvisModulePlaceholderScreen
import com.jarvis.assistant.wakeword.ActiveSpeakerVerifierHolder
import com.jarvis.assistant.wakeword.WakeWordEventBus
import com.jarvis.assistant.wakeword.WakeWordForegroundService
import com.jarvis.assistant.wakeword.WakeWordKeywords
import com.jarvis.assistant.wakeword.WakeWordPreferencesStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun JarvisApp(
    reducedMotionOverride: Boolean? = null,
    settingsStore: JarvisSettingsStore? = null,
    themeMode: JarvisThemeMode = JarvisThemeMode.SYSTEM,
    onThemeModeChange: (JarvisThemeMode) -> Unit = {},
) {
    val context = LocalContext.current.applicationContext
    val resolvedSettingsStore = remember(context, settingsStore) {
        settingsStore ?: JarvisSettingsStore.create(context)
    }
    val onboardingStore = remember(context) { EncryptedOnboardingStore.create(context) }
    val onboardingData by onboardingStore.data.collectAsState()

    LaunchedEffect(onboardingData.voiceprint) {
        ActiveSpeakerVerifierHolder.syncFromEnrollment(onboardingData.voiceprint)
    }

    val systemReduced = reducedMotionOverride ?: rememberReducedMotionEnabled()
    val reducedMotion = systemReduced || onboardingData.profile.forceReducedMotion
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var forceOnboarding by rememberSaveable { mutableStateOf(false) }
    val transitionMs = SplashTimings.exitTransitionMs(reducedMotion)

    val rootRoute = when {
        showSplash -> "splash"
        !onboardingData.completed || forceOnboarding -> "onboarding"
        else -> "workspace"
    }

    AnimatedContent(
        targetState = rootRoute,
        transitionSpec = {
            fadeIn(tween(transitionMs)) togetherWith fadeOut(tween(transitionMs))
        },
        label = "jarvis_root_route",
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisTheme.hudColors.canvas),
    ) { route ->
        when (route) {
            "splash" -> {
                JarvisSplashScreen(
                    reducedMotion = reducedMotion,
                    onFinished = { showSplash = false },
                )
            }

            "onboarding" -> {
                OnboardingScreen(
                    onboardingData = onboardingData,
                    themeMode = themeMode,
                    reducedMotion = reducedMotion,
                    onCycleThemeMode = { onThemeModeChange(themeMode.next()) },
                    onComplete = { enableWake ->
                        onboardingStore.setCompleted(true)
                        forceOnboarding = false
                        if (enableWake) {
                            WakeWordPreferencesStore.create(context).setEnabled(true)
                            WakeWordForegroundService.start(context)
                        }
                    },
                )
            }

            else -> {
                JarvisWorkspaceRoot(
                    settingsStore = resolvedSettingsStore,
                    onboardingStore = onboardingStore,
                    themeMode = themeMode,
                    reducedMotion = reducedMotion,
                    onThemeModeChange = onThemeModeChange,
                    onToggleReducedMotion = {
                        onboardingStore.saveProfile(
                            onboardingData.profile.copy(forceReducedMotion = !onboardingData.profile.forceReducedMotion),
                        )
                    },
                    onRerunOnboarding = { forceOnboarding = true },
                )
            }
        }
    }
}

@Composable
private fun JarvisWorkspaceRoot(
    settingsStore: JarvisSettingsStore,
    onboardingStore: EncryptedOnboardingStore,
    themeMode: JarvisThemeMode,
    reducedMotion: Boolean,
    onThemeModeChange: (JarvisThemeMode) -> Unit,
    onToggleReducedMotion: () -> Unit,
    onRerunOnboarding: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val colors = JarvisTheme.hudColors

    val telemetryProvider = remember(context) { AndroidDeviceTelemetryProvider(context) }
    val modelManager = remember(context) { LocalModelManager.create(context) }
    val wakePrefsStore = remember(context) { WakeWordPreferencesStore.create(context) }
    val keyStore = remember(context) { SecureKeyStore.create(context) }

    val modelSnapshot by modelManager.state.collectAsState()
    val settings by settingsStore.settings.collectAsState()
    val onboardingData by onboardingStore.data.collectAsState()
    val wakeSettings by wakePrefsStore.settings.collectAsState()
    val wakeServiceStatus by WakeWordEventBus.status.collectAsState()

    var activeTab by rememberSaveable { mutableStateOf(WorkspaceTab.CHAT) }
    var showModelPicker by rememberSaveable { mutableStateOf(false) }
    var detectedKeyword by remember { mutableStateOf<String?>(null) }
    var keyRevision by remember { mutableIntStateOf(0) }
    var modelJobs by remember { mutableStateOf<Map<String, Job>>(emptyMap()) }
    var retryNoticeHandler by remember { mutableStateOf<((Int, Long, Int) -> Unit)?>(null) }
    var localStatusHandler by remember { mutableStateOf<((String) -> Unit)?>(null) }

    val liteRtBackend = remember(context) {
        LiteRtLmLocalBackend.create(context) { msg -> localStatusHandler?.invoke(msg) }
    }
    val ttsEngine = remember(context) { JarvisTtsEngine(context) }
    val ttsState by ttsEngine.state.collectAsState()
    DisposableEffect(liteRtBackend, ttsEngine) {
        onDispose {
            ttsEngine.release()
            liteRtBackend.close()
        }
    }

    // Auto-mount `gemma-4-E2B-it.litertlm` if already present on internal storage.
    LaunchedEffect(Unit) {
        modelManager.rescanLocalModels()
        val gemmaId = LocalModelCatalog.curatedModels.first().id
        if (modelManager.state.value.loadedModelId == null &&
            modelManager.state.value.states[gemmaId] == ModelDownloadState.Ready
        ) {
            modelManager.loadModel(gemmaId)
        }
    }

    val localEngine = remember(modelManager, telemetryProvider, liteRtBackend) {
        LocalInferenceEngine(modelManager, telemetryProvider, liteRtBackend)
    }
    val cloudEngine = remember(keyStore, settingsStore) {
        CloudInferenceEngine(
            keyStore = keyStore,
            configProvider = {
                val cur = settingsStore.settings.value
                cur.toCloudConfig(hasApiKey = keyStore.hasApiKey(cur.cloudProvider))
            },
            onRetryNotice = { attempt, delayMs, code ->
                retryNoticeHandler?.invoke(attempt, delayMs, code)
            },
        )
    }
    val router = remember(localEngine, cloudEngine) {
        ModelRouter(localEngine = localEngine, cloudEngine = cloudEngine)
    }
    val chatViewModel: JarvisChatViewModel = viewModel(
        factory = JarvisChatViewModel.Factory(
            modelRouter = router,
            selectedEngineProvider = { settingsStore.settings.value.selectedEngine },
        ),
    )
    retryNoticeHandler = { attempt, delayMs, code -> chatViewModel.showRetryBackoffNotice(attempt, delayMs, code) }
    localStatusHandler = { msg -> chatViewModel.showStatusNotice(msg) }

    val chatUiState by chatViewModel.uiState.collectAsState()
    val quotaState by cloudEngine.quotaState.collectAsState()

    // Route wake-word triggers cleanly straight into the Voice tab
    LaunchedEffect(Unit) {
        WakeWordEventBus.consumePendingTrigger()?.let { trigger ->
            detectedKeyword = trigger.keyword
            showModelPicker = false
            activeTab = WorkspaceTab.VOICE
        }
        WakeWordEventBus.triggers.collect { trigger ->
            WakeWordEventBus.consumePendingTrigger()
            detectedKeyword = trigger.keyword
            showModelPicker = false
            activeTab = WorkspaceTab.VOICE
        }
    }

    val modelBadge = if (settings.selectedEngine == EngineKind.CLOUD) "Deep" else "Core"

    JarvisWorkspaceShell(
        activeTab = activeTab,
        threads = chatUiState.conversations.threads,
        activeThreadId = chatUiState.conversations.activeThreadId,
        reducedMotion = reducedMotion,
        onSelectTab = { tab ->
            showModelPicker = false
            activeTab = tab
        },
        onSelectThread = { threadId ->
            ttsEngine.stop()
            chatViewModel.selectThread(threadId)
            showModelPicker = false
            activeTab = WorkspaceTab.CHAT
        },
        onNewChat = {
            ttsEngine.stop()
            chatViewModel.createNewThread()
            showModelPicker = false
            activeTab = WorkspaceTab.CHAT
        },
        onRenameThread = { threadId, newTitle ->
            chatViewModel.renameThread(threadId, newTitle)
        },
        onDeleteThread = { threadId ->
            ttsEngine.stop()
            chatViewModel.deleteThread(threadId)
        },
        topRightAction = {
            when {
                showModelPicker -> {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .jarvisSurface(colors.elevated, colors.lineStrong, JarvisPillShape)
                            .clickable(role = Role.Button) { showModelPicker = false }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Model options", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                        Spacer(modifier = Modifier.width(8.dp))
                        HudCloseIcon(tint = colors.muted, size = 12.dp)
                    }
                }

                activeTab == WorkspaceTab.CHAT -> {
                    Row(
                        modifier = Modifier
                            .height(34.dp)
                            .jarvisSurface(colors.elevated, colors.lineStrong, JarvisPillShape)
                            .clickable(role = Role.Button) { showModelPicker = true }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("JARVIS  ·  $modelBadge", style = MaterialTheme.typography.bodySmall, color = colors.ink)
                        Spacer(modifier = Modifier.width(6.dp))
                        HudChevronDownIcon(tint = colors.muted, size = 12.dp)
                    }
                }

                else -> {
                    JarvisStatusPill(text = "SYSTEM ONLINE", dotColor = colors.accent)
                }
            }
        },
    ) { isTablet ->
        when {
            showModelPicker -> {
                ModelsScreen(
                    isTablet = isTablet,
                    selectedEngine = settings.selectedEngine,
                    snapshot = modelSnapshot,
                    onSelectEngine = { settingsStore.setEngineKind(it) },
                    onRefreshModels = { modelManager.rescanLocalModels() },
                    onImportModel = { id, uri ->
                        modelJobs[id]?.cancel()
                        modelJobs = modelJobs + (id to scope.launch { modelManager.importLocalModel(context, id, uri) })
                    },
                    onLoadModel = { id -> modelManager.loadModel(id) },
                    onUnloadModel = {
                        liteRtBackend.close()
                        modelManager.unloadModel()
                    },
                    onDeleteModel = { id ->
                        if (modelSnapshot.loadedModelId == id) liteRtBackend.close()
                        modelManager.deleteModel(id)
                    },
                    onBackToChat = { showModelPicker = false },
                )
            }

            activeTab == WorkspaceTab.DASHBOARD -> {
                JarvisDashboardScreen(
                    operatorName = onboardingData.profile.preferredAddress.ifBlank { onboardingData.profile.displayName },
                    isTablet = isTablet,
                    reducedMotion = reducedMotion,
                    onOpenChat = { activeTab = WorkspaceTab.CHAT },
                )
            }

            activeTab == WorkspaceTab.CHAT -> {
                JarvisChatScreen(
                    thread = chatUiState.conversations.activeThread,
                    isStreaming = chatUiState.isStreaming,
                    isTablet = isTablet,
                    reducedMotion = reducedMotion,
                    activeRouteLabel = chatUiState.activeRouteLabel,
                    statusBanner = chatUiState.statusBanner,
                    ttsState = ttsState,
                    onToggleSpeakMessage = { id, text -> ttsEngine.toggleSpeak(id, text) },
                    onBannerAction = { hint ->
                        when (hint) {
                            RouteActionHint.OPEN_MODELS -> showModelPicker = true
                            RouteActionHint.OPEN_SETTINGS -> activeTab = WorkspaceTab.SETTINGS
                            RouteActionHint.NONE -> Unit
                        }
                    },
                    onDismissBanner = { chatViewModel.dismissBanner() },
                    onOpenVoice = {
                        ttsEngine.stop()
                        activeTab = WorkspaceTab.VOICE
                        val kw = if (wakeSettings.allowShortJarvisKeyword) WakeWordKeywords.JARVIS else WakeWordKeywords.HEY_JARVIS
                        WakeWordForegroundService.triggerTest(context, kw)
                    },
                    onNewChat = {
                        ttsEngine.stop()
                        chatViewModel.createNewThread()
                    },
                    onSendMessage = {
                        ttsEngine.stop()
                        chatViewModel.sendMessage(it)
                    },
                    onStopStreaming = { chatViewModel.stopStreaming() },
                )
            }

            activeTab == WorkspaceTab.TODO -> {
                JarvisModulePlaceholderScreen(
                    eyebrow = "TASKS & FOCUS",
                    title = "Todo",
                    description = "Capture action items, priorities, and daily check-offs in one clean list.",
                    isTablet = isTablet,
                    icon = { tint -> HudTodoIcon(tint = tint, size = 26.dp) },
                )
            }

            activeTab == WorkspaceTab.CALENDAR -> {
                JarvisModulePlaceholderScreen(
                    eyebrow = "SCHEDULE & TIME",
                    title = "Calendar",
                    description = "Your agenda, meetings, and deep-work blocks will live here.",
                    isTablet = isTablet,
                    icon = { tint -> HudCalendarIcon(tint = tint, size = 26.dp) },
                )
            }

            activeTab == WorkspaceTab.HEALTH -> {
                JarvisModulePlaceholderScreen(
                    eyebrow = "WELLNESS & VITALS",
                    title = "Health",
                    description = "Track energy, workouts, sleep, and private on-device health notes.",
                    isTablet = isTablet,
                    icon = { tint -> HudHealthIcon(tint = tint, size = 26.dp) },
                )
            }

            activeTab == WorkspaceTab.FINANCE -> {
                JarvisModulePlaceholderScreen(
                    eyebrow = "ACCOUNTS & BUDGET",
                    title = "Finance",
                    description = "Review budgets, recurring expenses, and monthly savings goals.",
                    isTablet = isTablet,
                    icon = { tint -> HudFinanceIcon(tint = tint, size = 26.dp) },
                )
            }

            activeTab == WorkspaceTab.VOICE -> {
                JarvisVoiceScreen(
                    isTablet = isTablet,
                    reducedMotion = reducedMotion,
                    detectedKeyword = detectedKeyword,
                    onToggleReducedMotion = onToggleReducedMotion,
                    onEndSession = {
                        detectedKeyword = null
                        activeTab = WorkspaceTab.CHAT
                        context.startService(
                            Intent(context, WakeWordForegroundService::class.java)
                                .setAction(WakeWordForegroundService.ACTION_RESUME_AFTER_TTS),
                        )
                    },
                )
            }

            activeTab == WorkspaceTab.SETTINGS -> {
                SettingsScreen(
                    isTablet = isTablet,
                    themeMode = themeMode,
                    reducedMotion = reducedMotion,
                    onSetDarkMode = { dark ->
                        onThemeModeChange(if (dark) JarvisThemeMode.DARK else JarvisThemeMode.LIGHT)
                    },
                    onToggleReducedMotion = onToggleReducedMotion,
                    ttsState = ttsState,
                    onSelectTtsVariant = { ttsEngine.selectPreferredVariant(it) },
                    onUpdateTtsSettings = { ttsEngine.updateVoiceSettings(it) },
                    onResetTtsSettings = { ttsEngine.resetVoiceSettings() },
                    onImportReferenceAudio = { uri ->
                        scope.launch {
                            ttsEngine.importReferenceAudio(uri)
                        }
                    },
                    onPreviewTtsVoice = {
                        ttsEngine.speak(
                            messageId = "settings-voice-preview",
                            rawText = "Good evening, sir. All systems are online and calibrated. How may I assist you?",
                        )
                    },
                    onStopTtsPreview = { ttsEngine.stop() },
                )
            }
        }
    }
}
