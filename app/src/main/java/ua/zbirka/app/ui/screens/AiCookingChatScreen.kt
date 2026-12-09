package ua.zbirka.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.CookingChatTurn
import ua.zbirka.app.ui.components.MissingApiKeyCard
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.util.UUID

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val isError: Boolean = false,
    val retryQuestion: String? = null,
)

/**
 * Pure helper rotating dynamic culinary suggestion chips in batches of 3 (JVM unit-testable).
 */
object CookingPromptRotator {
    fun slicePrompts(allPrompts: List<String>, page: Int, batchSize: Int = 3): List<String> {
        if (allPrompts.isEmpty()) return emptyList()
        val safeBatch = batchSize.coerceAtLeast(1).coerceAtMost(allPrompts.size)
        val start = (page * safeBatch) % allPrompts.size
        return List(safeBatch) { idx -> allPrompts[(start + idx) % allPrompts.size] }
    }
}

/**
 * Interactive Gemini Cooking Chat screen with centered animated strawberry mascot header,
 * collapsible welcome banner, dynamic cycling thinking phrases (no perimeter edge glow),
 * full multi-sentence answers without truncation, inline retry on transient errors,
 * and rotating culinary suggestion chips.
 */
@Composable
fun AiCookingChatScreen(
    hasApiKey: Boolean = true,
    onOpenSettings: () -> Unit = {},
    onBack: () -> Unit,
    onAskQuestion: suspend (question: String, history: List<CookingChatTurn>) -> Result<String>,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val allPrompts = listOf(
        stringResource(R.string.ai_chat_prompt_1),
        stringResource(R.string.ai_chat_prompt_2),
        stringResource(R.string.ai_chat_prompt_3),
        stringResource(R.string.ai_chat_prompt_4),
        stringResource(R.string.ai_chat_prompt_5),
        stringResource(R.string.ai_chat_prompt_6),
    )
    val thinkingPhrases = listOf(
        stringResource(R.string.ai_chat_thinking_1),
        stringResource(R.string.ai_chat_thinking_2),
        stringResource(R.string.ai_chat_thinking_3),
        stringResource(R.string.ai_chat_thinking_4),
    )

    var promptPage by remember { mutableIntStateOf(0) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }
    var thinkingPhraseIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(isThinking) {
        if (!isThinking) {
            thinkingPhraseIndex = 0
            return@LaunchedEffect
        }
        while (isThinking) {
            delay(1_400L)
            thinkingPhraseIndex = (thinkingPhraseIndex + 1) % thinkingPhrases.size
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val visiblePrompts = remember(allPrompts, promptPage) {
        CookingPromptRotator.slicePrompts(allPrompts, promptPage, batchSize = 3)
    }

    fun sendQuestion(rawQuestion: String, isRetry: Boolean = false) {
        val clean = rawQuestion.trim()
        if (clean.isEmpty() || isThinking) return
        val priorHistory = messages
            .filter { !it.isError }
            .map { CookingChatTurn(isUser = it.isUser, text = it.text) }
        inputText = ""
        messages = if (isRetry) {
            messages.filterNot { it.isError && it.retryQuestion == clean }
        } else {
            messages + ChatMessage(text = clean, isUser = true)
        }
        scope.launch {
            isThinking = true
            val result = onAskQuestion(clean, priorHistory)
            isThinking = false
            result.onSuccess { answer ->
                messages = messages + ChatMessage(text = answer, isUser = false)
                promptPage += 1
            }.onFailure { err ->
                messages = messages + ChatMessage(
                    text = err.message ?: "Unable to answer right now.",
                    isUser = false,
                    isError = true,
                    retryQuestion = clean,
                )
            }
        }
    }

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            // Single unified bottom inset (IME union NavBars) with adjustNothing prevents input jumping/bouncing
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .clickable(onClick = onBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                    Spacer(modifier = Modifier.width(spacing.sm))
                    Text(
                        text = stringResource(R.string.ai_chat_title),
                        style = typography.screenTitle,
                        color = colors.ink,
                    )
                }

                // Centered animated strawberry mascot hero + collapsible welcome card + dynamic thinking status
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal)
                        .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val isEmpty = messages.isEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { base ->
                                if (isEmpty) {
                                    base
                                        .clip(shapes.card)
                                        .background(colors.bannerBackground)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                        .padding(spacing.lg)
                                } else {
                                    base.padding(vertical = spacing.xs)
                                }
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        StrawberryMascot(
                            mood = when {
                                isThinking -> StrawberryMascotMood.CELEBRATE
                                isEmpty -> StrawberryMascotMood.WELCOME
                                else -> StrawberryMascotMood.CURIOUS
                            },
                            size = if (isEmpty) sizes.mascotLg else sizes.mascotMd,
                            useThemeAccent = true,
                        )

                        AnimatedVisibility(
                            visible = isEmpty,
                            enter = expandVertically(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                                fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
                            exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                                fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                        ) {
                            Text(
                                text = stringResource(R.string.ai_chat_welcome_v2),
                                style = typography.body,
                                color = colors.bannerText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        AnimatedVisibility(
                            visible = isThinking,
                            enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                            exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                        ) {
                            AnimatedContent(
                                targetState = thinkingPhrases[thinkingPhraseIndex],
                                transitionSpec = {
                                    fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing))
                                },
                                label = "chat_thinking_phrase",
                            ) { phrase ->
                                Text(
                                    text = phrase,
                                    style = typography.chip,
                                    color = colors.accent,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                // Messages list (no artificial maxLines or height caps — full answers always render cleanly)
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(
                        horizontal = spacing.screenHorizontal,
                        vertical = spacing.sm,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    if (!hasApiKey) {
                        item {
                            MissingApiKeyCard(onOpenSettings = onOpenSettings)
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .clip(shapes.card)
                                    .background(
                                        when {
                                            msg.isUser -> colors.accent
                                            msg.isError -> colors.warningContainer
                                            else -> colors.surface
                                        },
                                    )
                                    .padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Text(
                                    text = msg.text,
                                    style = typography.body,
                                    color = when {
                                        msg.isUser -> colors.onAccent
                                        msg.isError -> colors.onWarning
                                        else -> colors.ink
                                    },
                                    softWrap = true,
                                )
                                if (msg.isError && !msg.retryQuestion.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(shapes.chip)
                                            .background(colors.accent)
                                            .clickable(enabled = !isThinking) {
                                                sendQuestion(msg.retryQuestion, isRetry = true)
                                            }
                                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ai_chat_retry),
                                            style = typography.chip,
                                            color = colors.onAccent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Dynamic rotating culinary suggestion chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = sizes.minTouchTarget)
                            .clip(shapes.chip)
                            .background(colors.surfaceMuted)
                            .clickable { promptPage += 1 }
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.ai_chat_refresh_prompts),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.xxs))
                        Text(
                            text = stringResource(R.string.ai_chat_refresh_prompts),
                            style = typography.chip,
                            color = colors.ink,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    visiblePrompts.forEach { prompt ->
                        Box(
                            modifier = Modifier
                                .heightIn(min = sizes.minTouchTarget)
                                .clip(shapes.chip)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.outline, shapes.chip)
                                .clickable(enabled = !isThinking) { sendQuestion(prompt) }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = prompt,
                                style = typography.chip,
                                color = colors.ink,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                // Bottom question input bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = sizes.searchBarHeight)
                            .clip(shapes.card)
                            .background(colors.surface)
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.ai_chat_placeholder),
                                style = typography.body,
                                color = colors.inkMuted,
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = typography.body.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(sizes.primaryActionHeight)
                            .clip(CircleShape)
                            .background(if (inputText.isNotBlank() && !isThinking) colors.accent else colors.surfaceMuted)
                            .clickable(enabled = inputText.isNotBlank() && !isThinking) {
                                sendQuestion(inputText)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.ai_chat_send),
                            tint = if (inputText.isNotBlank() && !isThinking) colors.onAccent else colors.inkMuted,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                }
            }
        }
    }
}
