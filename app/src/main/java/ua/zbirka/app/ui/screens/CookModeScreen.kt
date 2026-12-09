package ua.zbirka.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.CookingChatTurn
import ua.zbirka.app.data.media.CookTimer
import ua.zbirka.app.data.media.CookTimerStatus
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.policy.ActiveCookingTimerPolicy
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.components.formatCountdown
import ua.zbirka.app.ui.components.formatIngredientQuantity
import ua.zbirka.app.ui.components.formatShortTimerLabel
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Full-screen distraction-free Cook Mode with keep-screen-on, swipe/button navigation,
 * quick ingredient checklist sheet, and parallel foreground-backed cooking timers.
 */
@Composable
fun CookModeScreen(
    recipe: Recipe,
    activeTimers: List<CookTimer>,
    onExit: () -> Unit,
    onStartTimer: (label: String, seconds: Int) -> Unit,
    onPauseTimer: (timerId: String) -> Unit,
    onResumeTimer: (timerId: String) -> Unit,
    onDismissTimer: (timerId: String) -> Unit,
    onAskCookingAi: (suspend (question: String, recipeContext: String, history: List<CookingChatTurn>) -> Result<String>)? = null,
) {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val steps = remember(recipe) {
        recipe.steps.sortedBy { it.order }.ifEmpty {
            listOf(Step(order = 1, title = recipe.title, instruction = recipe.description.ifBlank { recipe.title }))
        }
    }
    val pagerState = rememberPagerState(pageCount = { steps.size })
    val scope = rememberCoroutineScope()
    var showIngredientsSheet by remember { mutableStateOf(false) }
    var showCompletionCard by remember { mutableStateOf(false) }
    var showAiAssistantPanel by remember { mutableStateOf(false) }
    var aiMessages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var aiInputText by remember { mutableStateOf("") }
    var isAiThinking by remember { mutableStateOf(false) }
    var aiPromptPage by remember { mutableIntStateOf(0) }
    var aiThinkingIndex by remember { mutableIntStateOf(0) }

    val cookAiPrompts = listOf(
        stringResource(R.string.cook_ai_prompt_1),
        stringResource(R.string.cook_ai_prompt_2),
        stringResource(R.string.cook_ai_prompt_3),
        stringResource(R.string.cook_ai_prompt_4),
        stringResource(R.string.cook_ai_prompt_5),
        stringResource(R.string.cook_ai_prompt_6),
    )
    val cookThinkingPhrases = listOf(
        stringResource(R.string.ai_chat_thinking_1),
        stringResource(R.string.ai_chat_thinking_2),
        stringResource(R.string.ai_chat_thinking_3),
        stringResource(R.string.ai_chat_thinking_4),
    )

    LaunchedEffect(isAiThinking) {
        if (!isAiThinking) {
            aiThinkingIndex = 0
            return@LaunchedEffect
        }
        while (isAiThinking) {
            delay(1_400L)
            aiThinkingIndex = (aiThinkingIndex + 1) % cookThinkingPhrases.size
        }
    }

    fun buildCurrentStepContext(): String {
        val currentIdx = pagerState.currentPage.coerceIn(0, steps.lastIndex)
        val activeStep = steps[currentIdx]
        val ingredientsSummary = recipe.allIngredients.joinToString(", ") { ing ->
            listOfNotNull(
                ing.name.takeIf { it.isNotBlank() },
                ing.amount?.let { amt -> if (amt % 1.0 == 0.0) amt.toInt().toString() else amt.toString() },
            ).joinToString(" ")
        }
        return buildString {
            appendLine("Recipe: ${recipe.title}")
            if (ingredientsSummary.isNotBlank()) appendLine("Ingredients: $ingredientsSummary")
            appendLine("Current Step ${currentIdx + 1}/${steps.size}: ${activeStep.title.orEmpty()} ${activeStep.instruction}".trim())
        }.trim()
    }

    fun sendCookAiQuestion(rawQuestion: String, isRetry: Boolean = false) {
        val ask = onAskCookingAi ?: return
        val clean = rawQuestion.trim()
        if (clean.isEmpty() || isAiThinking) return
        val priorHistory = aiMessages
            .filter { !it.isError }
            .map { CookingChatTurn(isUser = it.isUser, text = it.text) }
        aiInputText = ""
        aiMessages = if (isRetry) {
            aiMessages.filterNot { it.isError && it.retryQuestion == clean }
        } else {
            aiMessages + ChatMessage(text = clean, isUser = true)
        }
        val contextText = buildCurrentStepContext()
        scope.launch {
            isAiThinking = true
            val result = ask(clean, contextText, priorHistory)
            isAiThinking = false
            result.onSuccess { answer ->
                aiMessages = aiMessages + ChatMessage(text = answer, isUser = false)
                aiPromptPage += 1
            }.onFailure { err ->
                aiMessages = aiMessages + ChatMessage(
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
            ) {
                // Top bar: Exit + progress + Ingredients sheet button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .clickable(onClick = onExit),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }

                    Text(
                        text = stringResource(
                            R.string.cook_mode_step_progress,
                            pagerState.currentPage + 1,
                            steps.size,
                        ),
                        style = typography.sectionHeading,
                        color = colors.ink,
                    )

                    Row(
                        modifier = Modifier
                            .height(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .clickable { showIngredientsSheet = true }
                            .padding(horizontal = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = stringResource(R.string.cook_mode_ingredients),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.xxs))
                        Text(
                            text = stringResource(R.string.cook_mode_ingredients),
                            style = typography.chip,
                            color = colors.ink,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.sm))

                // Progress bar
                val fraction = ((pagerState.currentPage + 1).toFloat() / steps.size.coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.progressBarHeight)
                        .clip(shapes.chip)
                        .background(colors.surfaceMuted),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .height(sizes.progressBarHeight)
                            .clip(shapes.chip)
                            .background(colors.accent),
                    )
                }

                // Active parallel timers strip — horizontally centered below the progress bar
                if (activeTimers.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            activeTimers.forEach { timer ->
                                ActiveTimerPill(
                                    timer = timer,
                                    onPause = { onPauseTimer(timer.id) },
                                    onResume = { onResumeTimer(timer.id) },
                                    onDismiss = { onDismissTimer(timer.id) },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                // Swipeable step pager
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { page ->
                    val step = steps[page]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .padding(spacing.lg)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.iconControl)
                                    .clip(shapes.badge)
                                    .background(colors.accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = (page + 1).toString(),
                                    style = typography.statValue,
                                    color = colors.onAccent,
                                )
                            }

                            Spacer(modifier = Modifier.height(spacing.md))

                            if (!step.title.isNullOrBlank()) {
                                Text(
                                    text = step.title,
                                    style = typography.sectionHeading,
                                    color = colors.ink,
                                    softWrap = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(spacing.sm))
                            }

                            Text(
                                text = step.instruction,
                                style = typography.bodyMedium,
                                color = colors.ink,
                                softWrap = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        val timerSeconds = step.timerSeconds
                        val showTimerButton = timerSeconds != null && timerSeconds > 0 && ActiveCookingTimerPolicy.shouldShowTimer(step)
                        if (showTimerButton || onAskCookingAi != null) {
                            Spacer(modifier = Modifier.height(spacing.lg))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (showTimerButton && timerSeconds != null) {
                                    val timerLabel = step.title?.takeIf { it.isNotBlank() }
                                        ?: "${recipe.title} · #${page + 1}"
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(sizes.primaryActionHeight)
                                            .clip(shapes.buttonLarge)
                                            .background(colors.bannerBackground)
                                            .border(sizes.borderThin, colors.cardBorder, shapes.buttonLarge)
                                            .clickable { onStartTimer(timerLabel, timerSeconds) }
                                            .padding(horizontal = spacing.sm),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Timer,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(sizes.iconMd),
                                        )
                                        Spacer(modifier = Modifier.width(spacing.xs))
                                        Text(
                                            text = stringResource(
                                                R.string.cook_mode_start_timer,
                                                formatShortTimerLabel(timerSeconds),
                                            ),
                                            style = typography.button,
                                            color = colors.bannerText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                if (onAskCookingAi != null) {
                                    Row(
                                        modifier = Modifier
                                            .then(if (showTimerButton) Modifier else Modifier.fillMaxWidth())
                                            .height(sizes.primaryActionHeight)
                                            .clip(shapes.buttonLarge)
                                            .background(colors.surfaceMuted)
                                            .border(sizes.borderThin, colors.cardBorder, shapes.buttonLarge)
                                            .clickable { showAiAssistantPanel = !showAiAssistantPanel }
                                            .padding(horizontal = spacing.md),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        StrawberryMascot(
                                            mood = StrawberryMascotMood.CURIOUS,
                                            size = sizes.mascotXs,
                                            useThemeAccent = true,
                                            showHalo = false,
                                        )
                                        Spacer(modifier = Modifier.width(spacing.xs))
                                        Text(
                                            text = stringResource(R.string.cook_ask_ai_button),
                                            style = typography.button,
                                            color = colors.ink,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.sm))

                // Embedded contextual AI Assistant panel (preserves active timers & current step)
                AnimatedVisibility(
                    visible = showAiAssistantPanel && onAskCookingAi != null,
                    enter = expandVertically(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                        fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                ) {
                    val visibleCookPrompts = remember(cookAiPrompts, aiPromptPage) {
                        CookingPromptRotator.slicePrompts(cookAiPrompts, aiPromptPage, batchSize = 3)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = spacing.sm)
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card)
                            .padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        // Panel header: mascot + title + Step N badge + close X
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            StrawberryMascot(
                                mood = if (isAiThinking) StrawberryMascotMood.CELEBRATE else StrawberryMascotMood.CURIOUS,
                                size = sizes.mascotSm,
                                useThemeAccent = true,
                            )
                            Text(
                                text = stringResource(R.string.cook_ai_panel_title),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.bannerBackground)
                                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                            ) {
                                Text(
                                    text = stringResource(R.string.cook_ai_step_badge, pagerState.currentPage + 1),
                                    style = typography.caption,
                                    color = colors.accent,
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .size(sizes.stepBadge)
                                    .clip(CircleShape)
                                    .clickable { showAiAssistantPanel = false },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }

                        // Dynamic thinking status phrase
                        AnimatedVisibility(
                            visible = isAiThinking,
                            enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                            exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                        ) {
                            AnimatedContent(
                                targetState = cookThinkingPhrases[aiThinkingIndex],
                                transitionSpec = {
                                    fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) togetherWith
                                        fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS))
                                },
                                label = "cook_ai_thinking_phrase",
                            ) { phrase ->
                                Text(
                                    text = phrase,
                                    style = typography.caption,
                                    color = colors.accent,
                                )
                            }
                        }

                        // Compact scrollable conversation replies
                        if (aiMessages.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = sizes.dialogNotesMaxHeight)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                aiMessages.forEach { msg ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(shapes.iconControl)
                                            .background(
                                                when {
                                                    msg.isUser -> colors.accent.copy(alpha = 0.14f)
                                                    msg.isError -> colors.warningContainer
                                                    else -> colors.background
                                                },
                                            )
                                            .padding(spacing.sm),
                                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                                    ) {
                                        Text(
                                            text = msg.text,
                                            style = typography.caption,
                                            color = if (msg.isError) colors.onWarning else colors.ink,
                                            softWrap = true,
                                        )
                                        if (msg.isError && !msg.retryQuestion.isNullOrBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(shapes.chip)
                                                    .background(colors.accent)
                                                    .clickable(enabled = !isAiThinking) {
                                                        sendCookAiQuestion(msg.retryQuestion, isRetry = true)
                                                    }
                                                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.ai_chat_retry),
                                                    style = typography.caption,
                                                    color = colors.onAccent,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Contextual quick-question chips + "More questions" refresh
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = sizes.stepBadge)
                                    .clip(shapes.chip)
                                    .background(colors.surfaceMuted)
                                    .clickable { aiPromptPage += 1 }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = colors.ink,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                                Spacer(modifier = Modifier.width(spacing.xxs))
                                Text(
                                    text = stringResource(R.string.cook_ai_more_questions),
                                    style = typography.caption,
                                    color = colors.ink,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            visibleCookPrompts.forEach { prompt ->
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = sizes.stepBadge)
                                        .clip(shapes.chip)
                                        .background(colors.background)
                                        .border(sizes.borderThin, colors.outline, shapes.chip)
                                        .clickable(enabled = !isAiThinking) { sendCookAiQuestion(prompt) }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = prompt,
                                        style = typography.caption,
                                        color = colors.ink,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }

                        // Inline question input + send
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (aiInputText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.cook_ai_input_placeholder),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = aiInputText,
                                    onValueChange = { aiInputText = it },
                                    singleLine = true,
                                    textStyle = typography.caption.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(sizes.minTouchTarget)
                                    .clip(CircleShape)
                                    .background(if (aiInputText.isNotBlank() && !isAiThinking) colors.accent else colors.surfaceMuted)
                                    .clickable(enabled = aiInputText.isNotBlank() && !isAiThinking) {
                                        sendCookAiQuestion(aiInputText)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.ai_chat_send),
                                    tint = if (aiInputText.isNotBlank() && !isAiThinking) colors.onAccent else colors.inkMuted,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }
                    }
                }

                // Bottom Previous / Next / Finish buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    val isFirst = pagerState.currentPage == 0
                    val isLast = pagerState.currentPage == steps.lastIndex

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.outline, shapes.buttonLarge)
                            .clickable(enabled = !isFirst) {
                                scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = if (isFirst) colors.inkMuted else colors.ink,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(
                            text = stringResource(R.string.cook_mode_previous),
                            style = typography.button,
                            color = if (isFirst) colors.inkMuted else colors.ink,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.accent)
                            .clickable {
                                if (isLast) {
                                    showCompletionCard = true
                                } else {
                                    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(
                                if (isLast) R.string.cook_mode_finish else R.string.cook_mode_next,
                            ),
                            style = typography.button,
                            color = colors.onAccent,
                        )
                        if (!isLast) {
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                    }
                }
            }

            if (showIngredientsSheet) {
                CookModeIngredientsOverlay(
                    recipe = recipe,
                    onDismiss = { showIngredientsSheet = false },
                )
            }

            AnimatedVisibility(
                visible = showCompletionCard,
                enter = fadeIn(tween(ZbirkaMotion.DIALOG_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                    scaleIn(
                        initialScale = 0.92f,
                        animationSpec = tween(ZbirkaMotion.DIALOG_TRANSITION_MS, easing = FastOutSlowInEasing),
                    ),
                exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                    scaleOut(
                        targetScale = 0.94f,
                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.scrim)
                        .padding(spacing.screenHorizontal),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card)
                            .padding(spacing.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        StrawberryMascot(
                            mood = StrawberryMascotMood.CELEBRATE,
                            size = sizes.mascotLg,
                        )
                        Text(
                            text = stringResource(R.string.cook_mode_complete_title),
                            style = typography.screenTitle,
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.cook_mode_complete_body, recipe.title),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.accent)
                                .clickable {
                                    showCompletionCard = false
                                    onExit()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.cook_mode_complete_done),
                                style = typography.button,
                                color = colors.onAccent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTimerPill(
    timer: CookTimer,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val bg = if (timer.status == CookTimerStatus.FINISHED) colors.warning else colors.bannerBackground
    val fg = if (timer.status == CookTimerStatus.FINISHED) colors.onWarning else colors.bannerText
    val timeColor = if (timer.status == CookTimerStatus.FINISHED) colors.onWarning else colors.accent

    Row(
        modifier = Modifier
            .clip(shapes.button)
            .clipToBounds()
            .background(bg)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        StrawberryMascot(
            mood = if (timer.status == CookTimerStatus.FINISHED) {
                StrawberryMascotMood.CELEBRATE
            } else {
                StrawberryMascotMood.THINKING
            },
            size = sizes.mascotTimer,
            useThemeAccent = true,
            showHalo = true,
        )
        Column {
            Text(
                text = timer.label,
                style = typography.caption,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (timer.status == CookTimerStatus.FINISHED) {
                    stringResource(R.string.cook_mode_timer_done)
                } else {
                    formatCountdown(timer.remainingSeconds)
                },
                style = typography.cardTitle,
                color = timeColor,
            )
        }

        if (timer.status != CookTimerStatus.FINISHED) {
            Box(
                modifier = Modifier
                    .size(sizes.minTouchTarget)
                    .clip(shapes.chip)
                    .clickable {
                        if (timer.status == CookTimerStatus.RUNNING) onPause() else onResume()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (timer.status == CookTimerStatus.RUNNING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (timer.status == CookTimerStatus.RUNNING) R.string.cook_mode_timer_pause else R.string.cook_mode_timer_resume,
                    ),
                    tint = fg,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(sizes.minTouchTarget)
                .clip(shapes.chip)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cook_mode_timer_dismiss),
                tint = fg,
                modifier = Modifier.size(sizes.iconSm),
            )
        }
    }
}

@Composable
private fun CookModeIngredientsOverlay(
    recipe: Recipe,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.sheetTop)
                .background(colors.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.lg)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.section_ingredients),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
                Box(
                    modifier = Modifier
                        .size(sizes.minTouchTarget)
                        .clip(shapes.iconControl)
                        .background(colors.surface)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colors.ink,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.sm))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shapes.card)
                    .background(colors.surface)
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
            ) {
                val items = recipe.allIngredients
                items.forEachIndexed { idx, ingredient ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = ingredient.name,
                            style = typography.body,
                            color = colors.ink,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(
                            text = formatIngredientQuantity(ingredient),
                            style = typography.cardTitle,
                            color = colors.ink,
                        )
                    }
                    if (idx < items.lastIndex) {
                        HorizontalDivider(thickness = sizes.borderThin, color = colors.outline)
                    }
                }
            }
        }
    }
}
