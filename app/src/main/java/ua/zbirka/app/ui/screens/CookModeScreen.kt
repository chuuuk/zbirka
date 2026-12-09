package ua.zbirka.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import ua.zbirka.app.R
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
                        if (timerSeconds != null && timerSeconds > 0 && ActiveCookingTimerPolicy.shouldShowTimer(step)) {
                            Spacer(modifier = Modifier.height(spacing.lg))
                            val timerLabel = step.title?.takeIf { it.isNotBlank() }
                                ?: "${recipe.title} · #${page + 1}"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(sizes.primaryActionHeight)
                                    .clip(shapes.buttonLarge)
                                    .background(colors.bannerBackground)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.buttonLarge)
                                    .clickable { onStartTimer(timerLabel, timerSeconds) },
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
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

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
