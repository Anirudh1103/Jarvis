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
import com.jarvis.assistant.agents.DefaultToolRegistry
import com.jarvis.assistant.cloud.CloudQuotaSnapshot
import com.jarvis.assistant.local.LocalModelManager
import com.jarvis.assistant.security.SecureKeyStore
import com.jarvis.assistant.settings.JarvisSettingsStore
import com.jarvis.assistant.state.JarvisChatEngine
import com.jarvis.assistant.state.JarvisConversationReducer
import com.jarvis.assistant.state.JarvisConversationState
import com.jarvis.assistant.state.PlaceholderDestinationKind
import com.jarvis.assistant.state.appendUserMessage
import com.jarvis.assistant.state.startAssistantMessage
import com.jarvis.assistant.state.updateMessage
import com.jarvis.assistant.ui.chat.JarvisChatScreen
import com.jarvis.assistant.ui.drawer.JarvisNavigationDrawer
import com.jarvis.assistant.ui.models.ModelsScreen
import com.jarvis.assistant.ui.motion.SplashTimings
import com.jarvis.assistant.ui.settings.SettingsScreen
import com.jarvis.assistant.ui.motion.rememberReducedMotionEnabled
import com.jarvis.assistant.ui.splash.JarvisSplashScreen
import com.jarvis.assistant.ui.theme.JarvisTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val context = LocalContext.current
    val modelManager = remember(context) { LocalModelManager.create(context) }
    val settingsStore = remember(context) { JarvisSettingsStore.create(context) }
    val keyStore = remember(context) { SecureKeyStore.create(context) }
    val modelSnapshot by modelManager.state.collectAsState()
    val settings by settingsStore.settings.collectAsState()
    var keyRevision by remember { mutableIntStateOf(0) }
    var activeModule by remember { mutableStateOf<PlaceholderDestinationKind?>(null) }
    var downloadJobs by remember { mutableStateOf<Map<String, Job>>(emptyMap()) }
    var conversationState by remember { mutableStateOf(JarvisConversationState()) }
    var nextMessageSeq by remember { mutableIntStateOf(100) }
    var streamingJob by remember { mutableStateOf<Job?>(null) }
    var streamingTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val stopStreaming: () -> Unit = {
        streamingJob?.cancel()
        streamingJob = null
        streamingTarget?.let { (threadId, messageId) ->
            val currentText = conversationState.threads
                .firstOrNull { it.id == threadId }
                ?.messages
                ?.firstOrNull { it.id == messageId }
                ?.text
                .orEmpty()
                .ifEmpty { "Mock response stopped." }
            conversationState = JarvisConversationReducer.updateMessage(
                state = conversationState,
                threadId = threadId,
                messageId = messageId,
                text = currentText,
                isStreaming = false,
            )
        }
        streamingTarget = null
    }

    val sendMessage: (String) -> Unit = { rawText ->
        val trimmed = rawText.trim()
        if (trimmed.isNotEmpty()) {
            stopStreaming()

            val targetThreadId = conversationState.activeThreadId
            val userMsgId = "msg-user-${nextMessageSeq++}"
            val assistantMsgId = "msg-assistant-${nextMessageSeq++}"
            val timestamp = JarvisChatEngine.currentTimestamp()
            val fullReply = JarvisChatEngine.generateMockReply(trimmed)

            conversationState = JarvisConversationReducer.appendUserMessage(
                state = conversationState,
                threadId = targetThreadId,
                messageId = userMsgId,
                text = trimmed,
                timestamp = timestamp,
            )

            if (reducedMotion) {
                conversationState = JarvisConversationReducer.startAssistantMessage(
                    state = conversationState,
                    threadId = targetThreadId,
                    messageId = assistantMsgId,
                    timestamp = timestamp,
                    initialText = fullReply,
                    isStreaming = false,
                )
            } else {
                conversationState = JarvisConversationReducer.startAssistantMessage(
                    state = conversationState,
                    threadId = targetThreadId,
                    messageId = assistantMsgId,
                    timestamp = timestamp,
                    initialText = "",
                    isStreaming = true,
                )
                streamingTarget = targetThreadId to assistantMsgId
                val chunks = JarvisChatEngine.splitIntoStreamChunks(fullReply)
                streamingJob = scope.launch {
                    val builder = StringBuilder()
                    delay(220L)
                    chunks.forEach { chunk ->
                        builder.append(chunk)
                        conversationState = JarvisConversationReducer.updateMessage(
                            state = conversationState,
                            threadId = targetThreadId,
                            messageId = assistantMsgId,
                            text = builder.toString().trimEnd(),
                            isStreaming = true,
                        )
                        delay(38L)
                    }
                    conversationState = JarvisConversationReducer.updateMessage(
                        state = conversationState,
                        threadId = targetThreadId,
                        messageId = assistantMsgId,
                        text = fullReply,
                        isStreaming = false,
                    )
                    streamingTarget = null
                    streamingJob = null
                }
            }
        }
    }

    val createNewChat: () -> Unit = {
        stopStreaming()
        activeModule = null
        conversationState = JarvisConversationReducer.createNewThread(conversationState)
        scope.launch { drawerState.close() }
    }

    JarvisNavigationDrawer(
        drawerState = drawerState,
        threads = conversationState.threads,
        activeThreadId = conversationState.activeThreadId,
        placeholders = conversationState.placeholders,
        activeDestination = activeModule,
        onNewChat = createNewChat,
        onSelectThread = { threadId ->
            activeModule = null
            if (threadId != conversationState.activeThreadId) {
                stopStreaming()
                conversationState = JarvisConversationReducer.selectThread(conversationState, threadId)
            }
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
                    quotaSnapshot = CloudQuotaSnapshot(
                        lastStatusMessage = if (hasKey) "Key configured · ready" else "No API key configured",
                    ),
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
                    thread = conversationState.activeThread,
                    isStreaming = streamingTarget != null,
                    reducedMotion = reducedMotion,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onNewChat = createNewChat,
                    onSendMessage = sendMessage,
                    onStopStreaming = stopStreaming,
                    modifier = Modifier.testTag(CHAT_HOST_TEST_TAG),
                )
            }
        }
    }
}
