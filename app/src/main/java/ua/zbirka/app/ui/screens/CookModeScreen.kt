package ua.zbirka.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.CookingChatTurn
import ua.zbirka.app.data.media.CookTimer
import ua.zbirka.app.data.media.CookTimerStatus
import ua.zbirka.app.domain.model.IngredientExplanation
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.policy.ActiveCookingTimerPolicy
import ua.zbirka.app.domain.policy.CookStepChipPolicy
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.domain.policy.StepIngredientMatcher
import ua.zbirka.app.domain.policy.UncommonIngredientPolicy
import ua.zbirka.app.ui.components.HighlightedStepInstructionText
import ua.zbirka.app.ui.components.IngredientTooltipDialog
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.ZbirkaNotificationBanner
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
@OptIn(ExperimentalLayoutApi::class)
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
    onResolveIngredientTooltip: (suspend (ingredientName: String, recipeTitle: String) -> Result<IngredientExplanation>)? = null,
    isUkrainian: Boolean = true,
) {
    val context = LocalContext.current
    var keepScreenAwake by remember { mutableStateOf(false) }
    var showKeepAwakeToast by remember { mutableStateOf(false) }

    DisposableEffect(context, keepScreenAwake) {
        val window = (context as? Activity)?.window
        if (keepScreenAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(showKeepAwakeToast) {
        if (showKeepAwakeToast) {
            delay(2_600L)
            showKeepAwakeToast = false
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
    var targetServings by remember(recipe.id) { mutableIntStateOf(recipe.servings.coerceAtLeast(1)) }
    val scaledRecipe = remember(recipe, targetServings) {
        PortionScaler.scaleRecipe(recipe, targetServings)
    }
    var showCustomTimerDialog by remember { mutableStateOf(false) }
    var customTimerLabel by remember { mutableStateOf("") }
    var customTimerMinutes by remember { mutableStateOf("10") }
    var showCompletionCard by remember { mutableStateOf(false) }
    var showAiAssistantPanel by remember { mutableStateOf(false) }
    var aiMessages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var aiInputText by remember { mutableStateOf("") }
    var isAiThinking by remember { mutableStateOf(false) }
    var aiPromptPage by remember { mutableIntStateOf(0) }
    var aiThinkingWordIndex by remember { mutableIntStateOf(-1) }
    val highlightedIngredients = remember(recipe) {
        UncommonIngredientPolicy.selectHighlightableIngredients(recipe.allIngredients, maxCount = 3)
    }
    var activeTooltipIngredient by remember(recipe.id) { mutableStateOf<String?>(null) }
    var tooltipExplanation by remember(recipe.id) { mutableStateOf<IngredientExplanation?>(null) }
    var tooltipLoading by remember(recipe.id) { mutableStateOf(false) }
    var tooltipError by remember(recipe.id) { mutableStateOf<String?>(null) }

    fun openIngredientTooltip(ingredientName: String) {
        val resolver = onResolveIngredientTooltip ?: return
        activeTooltipIngredient = ingredientName
        tooltipExplanation = null
        tooltipError = null
        tooltipLoading = true
        scope.launch {
            val result = resolver(ingredientName, recipe.title)
            if (activeTooltipIngredient == ingredientName) {
                tooltipLoading = false
                result.onSuccess { explanation ->
                    tooltipExplanation = explanation
                }.onFailure { err ->
                    tooltipError = err.message
                }
            }
        }
    }

    // Reset contextual chip page and auto-fold AI Assistant chat whenever the user changes steps
    LaunchedEffect(pagerState.currentPage) {
        aiPromptPage = 0
        showAiAssistantPanel = false
    }

    val cookThinkingWords = listOf(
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
    val activeCookThinkingWord = cookThinkingWords.getOrElse(aiThinkingWordIndex.coerceAtLeast(0)) {
        cookThinkingWords.first()
    }

    fun buildCurrentStepContext(): String {
        val currentIdx = pagerState.currentPage.coerceIn(0, steps.lastIndex)
        val activeStep = steps[currentIdx]
        val ingredientsSummary = scaledRecipe.allIngredients.joinToString(", ") { ing ->
            listOfNotNull(
                ing.name.takeIf { it.isNotBlank() },
                ing.amount?.let { amt -> if (amt % 1.0 == 0.0) amt.toInt().toString() else amt.toString() },
            ).joinToString(" ")
        }
        return buildString {
            appendLine("Recipe: ${scaledRecipe.title} ($targetServings servings)")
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
        aiThinkingWordIndex = ThinkingWordPicker.pickNextIndex(
            poolSize = cookThinkingWords.size,
            previousIndex = aiThinkingWordIndex,
        )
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
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
            ) {
                // Top bar: Exit + step progress + accent strawberry mascot Ask AI trigger
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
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

                    Box(
                        modifier = Modifier.height(sizes.iconControl),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = onAskCookingAi != null && !showAiAssistantPanel,
                            enter = fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                                scaleIn(
                                    initialScale = 0.9f,
                                    animationSpec = tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                                ),
                            exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                                scaleOut(
                                    targetScale = 0.9f,
                                    animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(sizes.iconControl)
                                    .clip(shapes.iconControl)
                                    .background(colors.mascotButtonBackground)
                                    .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.iconControl)
                                    .clickable { showAiAssistantPanel = true }
                                    .padding(horizontal = spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                StrawberryMascot(
                                    mood = StrawberryMascotMood.CURIOUS,
                                    size = sizes.mascotXs,
                                    useThemeAccent = true,
                                    showHalo = false,
                                )
                                Text(
                                    text = stringResource(R.string.cook_ask_ai_button),
                                    style = typography.chip,
                                    color = colors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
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

                Spacer(modifier = Modifier.height(spacing.xs))

                // Compact live portion scaler, + Timer, and Keep Awake toggle (wraps cleanly at large fontScale)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = sizes.stepBadge)
                            .clip(shapes.chip)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.checkboxSize)
                                .clip(CircleShape)
                                .background(colors.surfaceMuted)
                                .clickable(enabled = targetServings > 1) { targetServings -= 1 },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = null,
                                tint = if (targetServings > 1) colors.ink else colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                        Text(
                            text = "${stringResource(R.string.stat_servings)}: $targetServings",
                            style = typography.caption,
                            color = colors.ink,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Box(
                            modifier = Modifier
                                .size(sizes.checkboxSize)
                                .clip(CircleShape)
                                .background(colors.surfaceMuted)
                                .clickable { targetServings += 1 },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.ink,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .heightIn(min = sizes.stepBadge)
                            .clip(shapes.chip)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                            .clickable {
                                customTimerLabel = ""
                                customTimerMinutes = "10"
                                showCustomTimerDialog = true
                            }
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Text(
                            text = stringResource(R.string.cook_mode_add_timer_chip),
                            style = typography.caption,
                            color = colors.ink,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .heightIn(min = sizes.stepBadge)
                            .clip(shapes.chip)
                            .background(if (keepScreenAwake) colors.accent else colors.surface)
                            .border(
                                sizes.borderThin,
                                if (keepScreenAwake) colors.accent else colors.blockBorder,
                                shapes.chip,
                            )
                            .clickable {
                                val next = !keepScreenAwake
                                keepScreenAwake = next
                                if (next) {
                                    showKeepAwakeToast = true
                                } else {
                                    showKeepAwakeToast = false
                                }
                            }
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = if (keepScreenAwake) colors.onAccent else colors.accent,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Text(
                            text = stringResource(R.string.cook_mode_keep_awake_chip),
                            style = typography.caption,
                            color = if (keepScreenAwake) colors.onAccent else colors.ink,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                // Active parallel timers: sorted by nearest completion, collapsed into an expandable stack when > 1
                if (activeTimers.isNotEmpty()) {
                    val sortedTimers = remember(activeTimers) {
                        activeTimers.sortedWith(
                            compareBy<CookTimer> { it.status != CookTimerStatus.FINISHED }
                                .thenBy { it.remainingSeconds },
                        )
                    }
                    var timersExpanded by remember { mutableStateOf(false) }
                    val visibleTimers = if (timersExpanded || sortedTimers.size == 1) {
                        sortedTimers
                    } else {
                        listOf(sortedTimers.first())
                    }
                    val hiddenTimerCount = (sortedTimers.size - 1).coerceAtLeast(0)

                    Spacer(modifier = Modifier.height(spacing.sm))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        visibleTimers.forEachIndexed { idx, timer ->
                            ActiveTimerPill(
                                timer = timer,
                                extraCountBadge = if (!timersExpanded && idx == 0 && hiddenTimerCount > 0) hiddenTimerCount else 0,
                                onToggleExpand = if (sortedTimers.size > 1) {
                                    { timersExpanded = !timersExpanded }
                                } else {
                                    null
                                },
                                onPause = { onPauseTimer(timer.id) },
                                onResume = { onResumeTimer(timer.id) },
                                onDismiss = { onDismissTimer(timer.id) },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                // Swipeable step pager with strict per-frame rounded corner clipping & embedded step ingredients
                HorizontalPager(
                    state = pagerState,
                    pageSpacing = spacing.sm,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(shapes.card),
                ) { page ->
                    val step = steps[page]
                    val stepIngredients = remember(steps, page, scaledRecipe) {
                        StepIngredientMatcher.matchForStepInSequence(
                            steps = steps,
                            stepIndex = page,
                            scaledIngredients = scaledRecipe.allIngredients,
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                shape = shapes.card
                                clip = true
                            },
                        shape = shapes.card,
                        color = colors.surface,
                        border = BorderStroke(sizes.borderThin, colors.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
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

                                HighlightedStepInstructionText(
                                    instruction = step.instruction,
                                    highlightedIngredients = if (onResolveIngredientTooltip != null) {
                                        highlightedIngredients
                                    } else {
                                        emptyList()
                                    },
                                    style = typography.bodyMedium,
                                    color = colors.ink,
                                    onIngredientClick = { openIngredientTooltip(it) },
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                if (stepIngredients.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(spacing.lg))
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(sizes.borderThin),
                                    ) {
                                        drawLine(
                                            color = colors.outlineStrong.copy(alpha = 0.45f),
                                            start = Offset(0f, size.height / 2f),
                                            end = Offset(size.width, size.height / 2f),
                                            strokeWidth = sizes.borderThin.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(
                                                floatArrayOf(
                                                    sizes.dashedBorderDashLength.toPx(),
                                                    sizes.dashedBorderGapLength.toPx(),
                                                ),
                                                0f,
                                            ),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(spacing.md))
                                    Text(
                                        text = stringResource(R.string.section_ingredients),
                                        style = typography.overline,
                                        color = colors.inkMuted,
                                    )
                                    Spacer(modifier = Modifier.height(spacing.xs))
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                    ) {
                                        stepIngredients.forEach { ing ->
                                            val qtyText = formatIngredientQuantity(ing)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(shapes.iconControl)
                                                    .background(colors.background)
                                                    .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                                                    .then(
                                                        if (onResolveIngredientTooltip != null) {
                                                            Modifier.clickable { openIngredientTooltip(ing.name) }
                                                        } else {
                                                            Modifier
                                                        },
                                                    )
                                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                            ) {
                                                Text(
                                                    text = SmartUnitSuggestionPolicy.capitalizeFirst(ing.name),
                                                    style = typography.bodyMedium.copy(
                                                        lineBreak = LineBreak.Paragraph,
                                                        hyphens = Hyphens.None,
                                                    ),
                                                    color = colors.ink,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                if (qtyText.isNotBlank() || onResolveIngredientTooltip != null) {
                                                    Column(
                                                        horizontalAlignment = Alignment.End,
                                                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                                                    ) {
                                                        if (qtyText.isNotBlank()) {
                                                            Text(
                                                                text = qtyText,
                                                                style = typography.chip,
                                                                color = colors.inkMuted,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                            )
                                                        }
                                                        if (onResolveIngredientTooltip != null) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(shapes.chip)
                                                                    .background(colors.mascotButtonBackground)
                                                                    .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                                                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                                                            ) {
                                                                Text(
                                                                    text = stringResource(R.string.cook_mode_substitute_action),
                                                                    style = typography.overline,
                                                                    color = colors.accent,
                                                                    maxLines = 1,
                                                                    softWrap = false,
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

                            val timerSeconds = step.timerSeconds
                            val showTimerButton = timerSeconds != null && timerSeconds > 0 && ActiveCookingTimerPolicy.shouldShowTimer(step)
                            if (showTimerButton && timerSeconds != null) {
                                Spacer(modifier = Modifier.height(spacing.lg))
                                val timerLabel = step.title?.takeIf { it.isNotBlank() }
                                    ?: "${recipe.title} · #${page + 1}"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing))
                                        .heightIn(min = sizes.primaryActionHeight)
                                        .clip(shapes.buttonLarge)
                                        .background(colors.bannerBackground)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.buttonLarge)
                                        .clickable { onStartTimer(timerLabel, timerSeconds) }
                                        .padding(horizontal = spacing.md, vertical = spacing.xs),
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
                                        maxLines = 2,
                                        softWrap = true,
                                    )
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
                    val activeStepIdx = pagerState.currentPage.coerceIn(0, steps.lastIndex)
                    val activeStep = steps[activeStepIdx]
                    val activeStepPool = remember(activeStepIdx, activeStep, steps.size, scaledRecipe.allIngredients, isUkrainian) {
                        CookStepChipPolicy.buildStepPrompts(
                            step = activeStep,
                            stepIndex = activeStepIdx,
                            totalSteps = steps.size,
                            ingredients = scaledRecipe.allIngredients,
                            isUkrainian = isUkrainian,
                        )
                    }
                    val visibleCookPrompts = remember(activeStepPool, aiPromptPage) {
                        CookStepChipPolicy.sliceForPage(activeStepPool, aiPromptPage, batchSize = 3)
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
                                    .size(sizes.minTouchTarget)
                                    .clip(CircleShape)
                                    .background(colors.surfaceMuted)
                                    .border(sizes.borderThin, colors.blockBorder, CircleShape)
                                    .clickable { showAiAssistantPanel = false },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_close),
                                    tint = colors.ink,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }
                        }

                        // Per-request thinking word with smooth cyclic dot animation
                        AnimatedVisibility(
                            visible = isAiThinking,
                            enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                            exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                        ) {
                            ThinkingDotsText(
                                word = activeCookThinkingWord,
                                active = isAiThinking,
                                style = typography.caption,
                                color = colors.accent,
                            )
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

                        // Contextual step-aware quick-question chips wrapped cleanly without edge clipping
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            maxLines = 3,
                        ) {
                            visibleCookPrompts.forEach { prompt ->
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = sizes.stepBadge)
                                        .clip(shapes.chip)
                                        .background(colors.background)
                                        .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                                        .clickable(enabled = !isAiThinking) { sendCookAiQuestion(prompt) }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = prompt,
                                        style = typography.caption,
                                        color = colors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .heightIn(min = sizes.stepBadge)
                                    .clip(shapes.chip)
                                    .background(colors.mascotButtonBackground)
                                    .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                    .clickable { aiPromptPage += 1 }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                                Spacer(modifier = Modifier.width(spacing.xxs))
                                Text(
                                    text = stringResource(R.string.cook_ai_more_questions),
                                    style = typography.caption,
                                    color = colors.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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

                // Clear top divider separating scrolling/step content from bottom Previous / Next / Finish bar
                HorizontalDivider(
                    thickness = sizes.borderThin,
                    color = colors.blockBorder,
                    modifier = Modifier.padding(bottom = spacing.sm),
                )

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

            // Custom Zbirka bottom toast when "Не гасити" wake-lock is enabled
            AnimatedVisibility(
                visible = showKeepAwakeToast,
                enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.bottomBarClearance),
            ) {
                ZbirkaNotificationBanner(
                    message = stringResource(R.string.cook_mode_keep_awake_toast),
                )
            }

            AnimatedVisibility(
                visible = showCompletionCard,
                enter = fadeIn(tween(ZbirkaMotion.DIALOG_TRANSITION_MS, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.scrim)
                        .padding(horizontal = spacing.screenHorizontal),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateEnterExit(
                                enter = scaleIn(
                                    initialScale = 0.94f,
                                    animationSpec = tween(ZbirkaMotion.DIALOG_TRANSITION_MS, easing = FastOutSlowInEasing),
                                ),
                                exit = scaleOut(
                                    targetScale = 0.96f,
                                    animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                ),
                            ),
                        shape = shapes.card,
                        color = colors.surface,
                        shadowElevation = sizes.dropdownElevation,
                        border = BorderStroke(sizes.borderThin, colors.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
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
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.cook_mode_complete_body, recipe.title),
                                style = typography.body,
                                color = colors.inkMuted,
                                textAlign = TextAlign.Center,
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

            val tooltipName = activeTooltipIngredient
            if (tooltipName != null) {
                IngredientTooltipDialog(
                    ingredientName = tooltipName,
                    isLoading = tooltipLoading,
                    explanation = tooltipExplanation,
                    errorMessage = tooltipError,
                    onDismiss = { activeTooltipIngredient = null },
                )
            }

            if (showCustomTimerDialog) {
                AlertDialog(
                    onDismissRequest = { showCustomTimerDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.cook_mode_custom_timer_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.outline, shapes.button)
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (customTimerLabel.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.cook_mode_custom_timer_name_hint),
                                        style = typography.body,
                                        color = colors.inkMuted,
                                    )
                                }
                                BasicTextField(
                                    value = customTimerLabel,
                                    onValueChange = { customTimerLabel = it },
                                    singleLine = true,
                                    textStyle = typography.body.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.outline, shapes.button)
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (customTimerMinutes.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.cook_mode_custom_timer_minutes_hint),
                                        style = typography.body,
                                        color = colors.inkMuted,
                                    )
                                }
                                BasicTextField(
                                    value = customTimerMinutes,
                                    onValueChange = { raw -> customTimerMinutes = raw.filter { it.isDigit() }.take(3) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    textStyle = typography.body.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val mins = customTimerMinutes.toIntOrNull()?.coerceIn(1, 360) ?: 0
                                if (mins > 0) {
                                    val label = customTimerLabel.trim().ifBlank {
                                        "${recipe.title} · ${mins}m"
                                    }
                                    onStartTimer(label, mins * 60)
                                    showCustomTimerDialog = false
                                }
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.cook_mode_custom_timer_start),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCustomTimerDialog = false }) {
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

@Composable
private fun ActiveTimerPill(
    timer: CookTimer,
    extraCountBadge: Int = 0,
    onToggleExpand: (() -> Unit)? = null,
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
            .fillMaxWidth()
            .clip(shapes.button)
            .clipToBounds()
            .background(bg)
            .border(sizes.borderThin, colors.cardBorder, shapes.button)
            .then(if (onToggleExpand != null) Modifier.clickable(onClick = onToggleExpand) else Modifier)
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
        Column(modifier = Modifier.weight(1f)) {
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
                maxLines = 1,
                softWrap = false,
            )
        }

        if (extraCountBadge > 0) {
            Box(
                modifier = Modifier
                    .clip(shapes.chip)
                    .background(colors.accent)
                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+$extraCountBadge",
                    style = typography.caption,
                    color = colors.onAccent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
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
