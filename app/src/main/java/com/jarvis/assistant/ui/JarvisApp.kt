package com.jarvis.assistant.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jarvis.assistant.agents.DefaultToolRegistry
import com.jarvis.assistant.cloud.CloudInferenceEngine
import com.jarvis.assistant.local.AndroidDeviceTelemetryProvider
import com.jarvis.assistant.local.LocalInferenceEngine
import com.jarvis.assistant.local.LocalModelManager
import com.jarvis.assistant.router.ModelRouter
import com.jarvis.assistant.router.RouteActionHint
import com.jarvis.assistant.security.SecureKeyStore
import com.jarvis.assistant.settings.JarvisSettingsStore
import com.jarvis.assistant.state.PlaceholderDestinationKind
import com.jarvis.assistant.ui.chat.JarvisChatScreen
import com.jarvis.assistant.ui.chat.JarvisChatViewModel
import com.jarvis.assistant.ui.drawer.JarvisNavigationDrawer
import com.jarvis.assistant.ui.models.ModelsScreen
import com.jarvis.assistant.ui.motion.SplashTimings
import com.jarvis.assistant.ui.motion.rememberReducedMotionEnabled
import com.jarvis.assistant.ui.settings.SettingsScreen
import com.jarvis.assistant.ui.splash.JarvisSplashScreen
import com.jarvis.assistant.ui.theme.JarvisTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

const val CHAT_HOST_TEST_TAG = "jarvis_chat_host"

@Composable
fun JarvisApp(
    reducedMotionOverride: Boolean? = null,
) {
    val reducedMotion = reducedMotionOverride ?: rememberReducedMotionEnabled()
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val transitionMs = SplashTimings.exitTransitionMs(reducedMotion)

    AnimatedContent(
        targetState = showSplash,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(transitionMs)) togetherWith fadeOut(tween(transitionMs))
            } else {
                (fadeIn(tween(transitionMs)) + scaleIn(initialScale = 0.985f, animationSpec = tween(transitionMs))) togetherWith
                    fadeOut(tween(transitionMs))
            }
        },
        label = "jarvis_root_transition",
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisTheme.hudColors.voidBackground),
    ) { isSplashVisible ->
        if (isSplashVisible) {
            JarvisSplashScreen(
                reducedMotion = reducedMotion,
                onFinished = { showSplash = false },
            )
        } else {
            JarvisMainShell(reducedMotion = reducedMotion)
        }
    }
}

@Composable
private fun JarvisMainShell(reducedMotion: Boolean) {
    val context = LocalContext.current.applicationContext
    val telemetryProvider = remember(context) { AndroidDeviceTelemetryProvider(context) }
    val modelManager = remember(context) { LocalModelManager.create(context) }
    val settingsStore = remember(context) { JarvisSettingsStore.create(context) }
    val keyStore = remember(context) { SecureKeyStore.create(context) }

    val modelSnapshot by modelManager.state.collectAsState()
    val settings by settingsStore.settings.collectAsState()
    var retryNoticeHandler by remember { mutableStateOf<((Int, Long, Int) -> Unit)?>(null) }

    val localEngine = remember(modelManager, telemetryProvider) {
        LocalInferenceEngine(modelManager = modelManager, telemetryProvider = telemetryProvider)
    }
    val cloudEngine = remember(keyStore, settingsStore) {
        CloudInferenceEngine(
            keyStore = keyStore,
            configProvider = {
                val current = settingsStore.settings.value
                current.toCloudConfig(hasApiKey = keyStore.hasApiKey(current.cloudProvider))
            },
            onRetryNotice = { attempt, delayMs, code ->
                retryNoticeHandler?.invoke(attempt, delayMs, code)
            },
        )
    }
    val modelRouter = remember(localEngine, cloudEngine) {
        ModelRouter(localEngine = localEngine, cloudEngine = cloudEngine)
    }
    val chatViewModel: JarvisChatViewModel = viewModel(
        factory = JarvisChatViewModel.Factory(
            modelRouter = modelRouter,
            selectedEngineProvider = { settingsStore.settings.value.selectedEngine },
        ),
    )
    retryNoticeHandler = { attempt, delayMs, code ->
        chatViewModel.showRetryBackoffNotice(attempt, delayMs, code)
    }

    val chatUiState by chatViewModel.uiState.collectAsState()
    val cloudQuotaSnapshot by cloudEngine.quotaState.collectAsState()

    var keyRevision by remember { mutableIntStateOf(0) }
    var activeModule by remember { mutableStateOf<PlaceholderDestinationKind?>(null) }
    var downloadJobs by remember { mutableStateOf<Map<String, Job>>(emptyMap()) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val createNewChat: () -> Unit = {
        activeModule = null
        chatViewModel.createNewThread()
        scope.launch { drawerState.close() }
    }

    JarvisNavigationDrawer(
        drawerState = drawerState,
        threads = chatUiState.conversations.threads,
        activeThreadId = chatUiState.conversations.activeThreadId,
        placeholders = chatUiState.conversations.placeholders,
        activeDestination = activeModule,
        onNewChat = createNewChat,
        onSelectThread = { threadId ->
            activeModule = null
            chatViewModel.selectThread(threadId)
            scope.launch { drawerState.close() }
        },
        onSelectModule = { module ->
            activeModule = module
            scope.launch { drawerState.close() }
        },
        onCloseDrawer = {
            scope.launch { drawerState.close() }
        },
    ) {
        when (activeModule) {
            PlaceholderDestinationKind.MODELS -> {
                ModelsScreen(
                    snapshot = modelSnapshot,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onRefreshTelemetry = { modelManager.refreshTelemetry() },
                    onUrlChange = { id, url -> modelManager.setCustomDownloadUrl(id, url) },
                    onDownloadModel = { id ->
                        downloadJobs[id]?.cancel()
                        val job = scope.launch {
                            modelManager.downloadModel(id, requireWifi = settings.wifiOnlyDownloads)
                        }
                        downloadJobs = downloadJobs + (id to job)
                    },
                    onCancelDownload = { id ->
                        downloadJobs[id]?.cancel()
                        downloadJobs = downloadJobs - id
                    },
                    onLoadModel = { id, preview -> modelManager.loadModel(id, preview) },
                    onUnloadModel = { modelManager.unloadModel() },
                    onDeleteModel = { id -> modelManager.deleteModel(id) },
                    onDismissNotice = { modelManager.clearNotice() },
                )
            }

            PlaceholderDestinationKind.SETTINGS -> {
                val hasKey = remember(settings.cloudProvider, keyRevision) {
                    keyStore.hasApiKey(settings.cloudProvider)
                }
                SettingsScreen(
                    settings = settings,
                    hasApiKeyForActiveProvider = hasKey,
                    quotaSnapshot = cloudQuotaSnapshot,
                    telemetry = modelSnapshot.telemetry,
                    toolStubs = DefaultToolRegistry.phase3Stubs,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onSelectEngine = { settingsStore.setEngineKind(it) },
                    onSelectProvider = { settingsStore.setCloudProvider(it) },
                    onSaveEndpoint = { url, model -> settingsStore.setCloudEndpoint(url, model) },
                    onSaveApiKey = { rawKey ->
                        keyStore.saveApiKey(settings.cloudProvider, rawKey)
                        keyRevision += 1
                    },
                    onClearApiKey = {
                        keyStore.clearApiKey(settings.cloudProvider)
                        keyRevision += 1
                    },
                    onToggleWifiOnly = { settingsStore.setWifiOnlyDownloads(it) },
                )
            }

            else -> {
                JarvisChatScreen(
                    thread = chatUiState.conversations.activeThread,
                    isStreaming = chatUiState.isStreaming,
                    reducedMotion = reducedMotion,
                    activeRouteLabel = chatUiState.activeRouteLabel,
                    statusBanner = chatUiState.statusBanner,
                    onBannerAction = { hint ->
                        when (hint) {
                            RouteActionHint.OPEN_MODELS -> activeModule = PlaceholderDestinationKind.MODELS
                            RouteActionHint.OPEN_SETTINGS -> activeModule = PlaceholderDestinationKind.SETTINGS
                            RouteActionHint.NONE -> Unit
                        }
                    },
                    onDismissBanner = { chatViewModel.dismissBanner() },
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onNewChat = createNewChat,
                    onSendMessage = { chatViewModel.sendMessage(it) },
                    onStopStreaming = { chatViewModel.stopStreaming() },
                    modifier = Modifier.testTag(CHAT_HOST_TEST_TAG),
                )
            }
        }
    }
}
