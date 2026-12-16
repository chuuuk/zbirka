package ua.zbirka.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.CookingChatAnswer
import ua.zbirka.app.data.ai.CookingChatTurn
import ua.zbirka.app.domain.policy.ContextualChatChipPolicy
import ua.zbirka.app.domain.policy.CookingChatRecipePolicy
import java.time.LocalDateTime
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
    val canSaveAsRecipe: Boolean = false,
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
 * Pure helper picking one thinking word per AI request without repeating the immediately preceding word.
 */
object ThinkingWordPicker {
    fun pickNextIndex(poolSize: Int, previousIndex: Int, random: Random = Random.Default): Int {
        if (poolSize <= 1) return 0
        val candidates = (0 until poolSize).filter { it != previousIndex }
        return candidates[random.nextInt(candidates.size)]
    }
}

/**
 * Renders a fixed thinking word with smoothly cycling dots (`Word` -> `Word.` -> `Word..` -> `Word...`)
 * while reserving the full 3-dot width using transparent trailing dots to prevent layout jitter.
 */
@Composable
fun ThinkingDotsText(
    word: String,
    active: Boolean,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    var dotCount by remember(word, active) { mutableIntStateOf(0) }
    LaunchedEffect(word, active) {
        if (!active) {
            dotCount = 0
            return@LaunchedEffect
        }
        while (active) {
            delay(420L)
            dotCount = (dotCount + 1) % 4
        }
    }
    val annotated = remember(word, dotCount, color) {
        buildAnnotatedString {
            append(word)
            append(".".repeat(dotCount))
            val hiddenDots = 3 - dotCount
            if (hiddenDots > 0) {
                withStyle(SpanStyle(color = color.copy(alpha = 0f))) {
                    append(".".repeat(hiddenDots))
                }
            }
        }
    }
    Text(
        text = annotated,
        style = style,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = modifier,
    )
}

/**
 * Interactive Gemini Cooking Chat screen with centered animated strawberry mascot header,
 * collapsible welcome banner, per-request thinking word with cyclic dot animation (no perimeter glow),
 * keyboard-safe input bar, full multi-sentence answers without truncation, inline retry on transient errors,
 * and rotating culinary suggestion chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCookingChatScreen(
    hasApiKey: Boolean = true,
    recentRecipeTitles: List<String> = emptyList(),
    isUkrainian: Boolean = true,
    onOpenSettings: () -> Unit = {},
    onBack: () -> Unit,
    onSaveMessageAsRecipe: ((String) -> Unit)? = null,
    onAskQuestion: suspend (question: String, history: List<CookingChatTurn>) -> Result<CookingChatAnswer>,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val now = remember { LocalDateTime.now() }
    val allPrompts = remember(recentRecipeTitles, isUkrainian, now.hour, now.monthValue, now.dayOfMonth) {
        ContextualChatChipPolicy.buildPromptPool(
            recentRecipeTitles = recentRecipeTitles,
            hourOfDay = now.hour,
            month = now.monthValue,
            dayOfMonth = now.dayOfMonth,
            isUkrainian = isUkrainian,
        )
    }
    val thinkingWords = listOf(
        stringResource(R.string.ai_chat_thinking_1),
        stringResource(R.string.ai_chat_thinking_2),
        stringResource(R.string.ai_chat_thinking_3),
        stringResource(R.string.ai_chat_thinking_4),
        stringResource(R.string.ai_chat_thinking_5),
        stringResource(R.string.ai_chat_thinking_6),
        stringResource(R.string.ai_chat_thinking_7),
        stringResource(R.string.ai_chat_thinking_8),
        stringResource(R.string.ai_chat_thinking_9),
        stringResource(R.string.ai_chat_thinking_10),
    )

    var promptPage by remember { mutableIntStateOf(0) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var inputText by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }
    var currentThinkingWordIndex by remember { mutableIntStateOf(-1) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val visiblePrompts = remember(allPrompts, promptPage) {
        ContextualChatChipPolicy.sliceForPage(allPrompts, promptPage, batchSize = 6)
    }

    fun sendQuestion(rawQuestion: String, isRetry: Boolean = false) {
        val clean = rawQuestion.trim()
        if (clean.isEmpty() || isThinking) return
        // Intercept explicit user save intents ("збережи рецепт", "додай у збірку", "збережи це")
        if (!isRetry && onSaveMessageAsRecipe != null && CookingChatRecipePolicy.isSaveRecipeIntent(clean)) {
            val latestRecipeMsg = messages.lastOrNull { msg ->
                !msg.isUser && !msg.isError && (msg.canSaveAsRecipe || CookingChatRecipePolicy.hasRecipeStructure(msg.text))
            }
            if (latestRecipeMsg != null) {
                inputText = ""
                onSaveMessageAsRecipe(latestRecipeMsg.text)
                return
            }
        }
        val priorHistory = messages
            .filter { !it.isError }
            .map { CookingChatTurn(isUser = it.isUser, text = it.text) }
        inputText = ""
        currentThinkingWordIndex = ThinkingWordPicker.pickNextIndex(
            poolSize = thinkingWords.size,
            previousIndex = currentThinkingWordIndex,
        )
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
                val canSave = CookingChatRecipePolicy.shouldShowSaveAction(
                    text = answer.text,
                    modelIsRecipe = answer.isRecipe,
                )
                messages = messages + ChatMessage(
                    text = answer.text,
                    isUser = false,
                    canSaveAsRecipe = canSave,
                )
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

    val isEmpty = messages.isEmpty()
    val activeThinkingWord = thinkingWords.getOrElse(currentThinkingWordIndex.coerceAtLeast(0)) {
        thinkingWords.first()
    }

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            // Single unified bottom inset (IME union NavBars) with adjustNothing keeps input anchored cleanly
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            ) {
                // Compact single-line top bar with inline miniature strawberry + clear-chat action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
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
                    StrawberryMascot(
                        mood = if (isThinking) StrawberryMascotMood.CELEBRATE else StrawberryMascotMood.CURIOUS,
                        size = sizes.iconLg,
                        useThemeAccent = true,
                    )
                    Text(
                        text = stringResource(R.string.ai_chat_title),
                        style = typography.sectionHeading,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!isEmpty) {
                        Box(
                            modifier = Modifier
                                .size(sizes.iconControl)
                                .clip(shapes.iconControl)
                                .background(colors.surface)
                                .clickable(enabled = !isThinking) { showClearConfirm = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.action_clear),
                                tint = colors.inkMuted,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }
                    }
                }

                // Compact thinking status pill only while AI is actively generating
                AnimatedVisibility(
                    visible = isThinking,
                    enter = expandVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                        fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xxs),
                        contentAlignment = Alignment.Center,
                    ) {
                        ThinkingDotsText(
                            word = activeThinkingWord,
                            active = isThinking,
                            style = typography.chip,
                            color = colors.accent,
                        )
                    }
                }

                // Scrollable upper content with soft top gradient fade beneath the header/mascot
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = spacing.screenHorizontal,
                            end = spacing.screenHorizontal,
                            top = sizes.chatTopScrollFadeHeight,
                            bottom = spacing.sm,
                        ),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        if (isEmpty) {
                            item(key = "welcome_card") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.card)
                                        .background(colors.bannerBackground)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                        .padding(spacing.lg),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                                ) {
                                    StrawberryMascot(
                                        mood = StrawberryMascotMood.WELCOME,
                                        size = sizes.mascotLg,
                                        useThemeAccent = true,
                                    )
                                    Text(
                                        text = stringResource(R.string.ai_chat_welcome_v2),
                                        style = typography.body,
                                        color = colors.bannerText,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }

                        if (!hasApiKey) {
                            item(key = "missing_api_key") {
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
                                    } else if (!msg.isUser && !msg.isError && msg.canSaveAsRecipe && onSaveMessageAsRecipe != null) {
                                        Row(
                                            modifier = Modifier
                                                .padding(top = spacing.xxs)
                                                .clip(shapes.chip)
                                                .background(colors.bannerBackground)
                                                .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                                .clickable(enabled = !isThinking) {
                                                    onSaveMessageAsRecipe(msg.text)
                                                }
                                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.BookmarkAdd,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(sizes.iconSm),
                                            )
                                            Text(
                                                text = stringResource(R.string.chat_save_to_zbirka),
                                                style = typography.caption,
                                                color = colors.accent,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Smooth top scroll fade scrim so scrolled text dissolves gently beneath the header/mascot
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(sizes.chatTopScrollFadeHeight)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        colors.background,
                                        colors.background.copy(alpha = 0f),
                                    ),
                                ),
                            ),
                    )
                }

                // Auto-hide starter prompt chips once the conversation begins
                AnimatedVisibility(
                    visible = isEmpty,
                    enter = fadeIn(tween(220)) + expandVertically(tween(260), expandFrom = Alignment.Bottom),
                    exit = fadeOut(tween(220)) + shrinkVertically(tween(260), shrinkTowards = Alignment.Bottom),
                ) {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        maxLines = 3,
                    ) {
                        visiblePrompts.forEach { prompt ->
                            Box(
                                modifier = Modifier
                                    .heightIn(min = sizes.stepBadge)
                                    .clip(shapes.chip)
                                    .background(colors.surface)
                                    .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                                    .clickable(enabled = !isThinking) { sendQuestion(prompt) }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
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

                        Row(
                            modifier = Modifier
                                .heightIn(min = sizes.stepBadge)
                                .clip(shapes.chip)
                                .background(colors.mascotButtonBackground)
                                .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                .clickable { promptPage += 1 }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.ai_chat_refresh_prompts),
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Spacer(modifier = Modifier.width(spacing.xxs))
                            Text(
                                text = stringResource(R.string.ai_chat_refresh_prompts),
                                style = typography.chip,
                                color = colors.accent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                // Bottom question input bar (protected minimum height so IME never flattens it)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = sizes.primaryActionHeight)
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = sizes.searchBarHeight)
                            .heightIn(min = sizes.searchBarHeight, max = sizes.chatInputMaxHeight)
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.blockBorder, shapes.card)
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

            if (showClearConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.chat_clear_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.chat_clear_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showClearConfirm = false
                                messages = emptyList()
                                inputText = ""
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.action_clear),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearConfirm = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }
        }
    }
}
