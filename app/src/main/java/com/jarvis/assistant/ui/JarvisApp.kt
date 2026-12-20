package com.jarvis.assistant.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.state.JarvisConversationReducer
import com.jarvis.assistant.state.JarvisConversationState
import com.jarvis.assistant.ui.drawer.JarvisNavigationDrawer
import com.jarvis.assistant.ui.icons.HudMenuIcon
import com.jarvis.assistant.ui.motion.SplashTimings
import com.jarvis.assistant.ui.motion.rememberReducedMotionEnabled
import com.jarvis.assistant.ui.splash.JarvisSplashScreen
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.hudPanel
import kotlinx.coroutines.launch

const val CHAT_HOST_TEST_TAG = "jarvis_chat_host"
const val TOP_BAR_MENU_BUTTON_TEST_TAG = "jarvis_top_bar_menu_button"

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
            JarvisMainShell()
        }
    }
}

@Composable
private fun JarvisMainShell() {
    var conversationState by remember { mutableStateOf(JarvisConversationState()) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    JarvisNavigationDrawer(
        drawerState = drawerState,
        threads = conversationState.threads,
        activeThreadId = conversationState.activeThreadId,
        placeholders = conversationState.placeholders,
        onNewChat = {
            conversationState = JarvisConversationReducer.createNewThread(conversationState)
            scope.launch { drawerState.close() }
        },
        onSelectThread = { threadId ->
            conversationState = JarvisConversationReducer.selectThread(conversationState, threadId)
            scope.launch { drawerState.close() }
        },
        onCloseDrawer = {
            scope.launch { drawerState.close() }
        },
    ) {
        val activeThread = conversationState.activeThread
        val hudColors = JarvisTheme.hudColors
        val hudTypography = JarvisTheme.hudTypography

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(hudColors.voidBackground)
                .statusBarsPadding()
                .testTag(CHAT_HOST_TEST_TAG),
        ) {
            // Top bar shell providing top-left drawer toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(hudColors.surfaceElevated.copy(alpha = 0.6f))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { scope.launch { drawerState.open() } },
                    modifier = Modifier.testTag(TOP_BAR_MENU_BUTTON_TEST_TAG),
                ) {
                    HudMenuIcon(tint = hudColors.textPrimary)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeThread.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = hudColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${activeThread.messages.size} messages · mock session",
                        style = hudTypography.eyebrow,
                        color = hudColors.textMuted,
                    )
                }
            }
            HorizontalDivider(thickness = 1.dp, color = hudColors.hairlineBorder)

            // Active thread preview body (full Chat UI added in JARVIS-22)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .hudPanel(
                            backgroundColor = hudColors.surfaceElevated,
                            borderColor = hudColors.hairlineBorder,
                        )
                        .padding(horizontal = 32.dp, vertical = 28.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(hudColors.cyanAccent, CircleShape),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ACTIVE THREAD",
                            style = hudTypography.eyebrow,
                            color = hudColors.cyanAccent,
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = activeThread.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = hudColors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = activeThread.preview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = hudColors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
