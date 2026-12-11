package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.window.Dialog
import kotlin.random.Random
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.IngredientExplanation
import ua.zbirka.app.domain.policy.UncommonIngredientPolicy
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Renders an ingredient name with a subtle dashed underline in a muted accent tone
 * when it is marked as an uncommon/specialty ingredient.
 */
@Composable
fun DashedIngredientNameText(
    text: String,
    isChecked: Boolean,
    isHighlighted: Boolean,
    onTooltipClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val sizes = ZbirkaTheme.sizes
    val dashColor = colors.accent.copy(alpha = 0.55f)

    if (!isHighlighted || isChecked) {
        Text(
            text = text,
            style = typography.body.copy(
                textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
            ),
            color = if (isChecked) colors.inkMuted else colors.ink,
            modifier = modifier,
        )
    } else {
        var layoutResult by remember(text) { mutableStateOf<TextLayoutResult?>(null) }
        Box(modifier = modifier) {
            Text(
                text = text,
                style = typography.body,
                color = colors.ink,
                onTextLayout = { layoutResult = it },
                modifier = Modifier
                    .clickable(onClick = onTooltipClick)
                    .drawBehind {
                        val layout = layoutResult ?: return@drawBehind
                        val dashPx = sizes.tooltipDashLength.toPx()
                        val gapPx = sizes.tooltipDashGap.toPx()
                        val strokePx = sizes.tooltipStrokeWidth.toPx()
                        val pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, gapPx), 0f)
                        for (line in 0 until layout.lineCount) {
                            val left = layout.getLineLeft(line)
                            val right = layout.getLineRight(line)
                            val y = layout.getLineBottom(line) - strokePx
                            drawLine(
                                color = dashColor,
                                start = Offset(left, y),
                                end = Offset(right, y),
                                strokeWidth = strokePx,
                                pathEffect = pathEffect,
                            )
                        }
                    },
            )
        }
    }
}

/**
 * Renders a cooking step instruction with inline clickable dashed underlines
 * on uncommon ingredients matched from the recipe's highlighted list.
 */
@Composable
fun HighlightedStepInstructionText(
    instruction: String,
    highlightedIngredients: List<String>,
    style: TextStyle,
    color: Color,
    onIngredientClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes
    val dashColor = colors.accent.copy(alpha = 0.55f)
    val matches = remember(instruction, highlightedIngredients) {
        UncommonIngredientPolicy.findInlineMatches(instruction, highlightedIngredients)
    }

    if (matches.isEmpty()) {
        Text(
            text = instruction,
            style = style,
            color = color,
            softWrap = true,
            modifier = modifier,
        )
        return
    }

    var layoutResult by remember(instruction, matches) { mutableStateOf<TextLayoutResult?>(null) }
    val annotated = remember(instruction, matches, colors.accent) {
        buildAnnotatedString {
            var cursor = 0
            for (match in matches) {
                if (match.start > cursor) {
                    append(instruction.substring(cursor, match.start))
                }
                val slice = instruction.substring(match.start, match.end)
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "ingredient_${match.start}",
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = color,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.None,
                            ),
                        ),
                        linkInteractionListener = { onIngredientClick(match.ingredientName) },
                    ),
                ) {
                    append(slice)
                }
                cursor = match.end
            }
            if (cursor < instruction.length) {
                append(instruction.substring(cursor))
            }
        }
    }

    Text(
        text = annotated,
        style = style,
        color = color,
        softWrap = true,
        onTextLayout = { layoutResult = it },
        modifier = modifier.drawBehind {
            val layout = layoutResult ?: return@drawBehind
            val dashPx = sizes.tooltipDashLength.toPx()
            val gapPx = sizes.tooltipDashGap.toPx()
            val strokePx = sizes.tooltipStrokeWidth.toPx()
            val pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, gapPx), 0f)
            for (match in matches) {
                val safeStart = match.start.coerceIn(0, instruction.lastIndex)
                val safeEnd = (match.end - 1).coerceIn(safeStart, instruction.lastIndex)
                val startLine = layout.getLineForOffset(safeStart)
                val endLine = layout.getLineForOffset(safeEnd)
                for (line in startLine..endLine) {
                    val left = if (line == startLine) {
                        layout.getHorizontalPosition(safeStart, usePrimaryDirection = true)
                    } else {
                        layout.getLineLeft(line)
                    }
                    val right = if (line == endLine) {
                        layout.getBoundingBox(safeEnd).right
                    } else {
                        layout.getLineRight(line)
                    }
                    val y = layout.getLineBottom(line) - strokePx
                    if (right > left) {
                        drawLine(
                            color = dashColor,
                            start = Offset(left, y),
                            end = Offset(right, y),
                            strokeWidth = strokePx,
                            pathEffect = pathEffect,
                        )
                    }
                }
            }
        },
    )
}

/**
 * Pure helper picking one warm loading phrase per ingredient tooltip request (JVM unit-testable).
 */
object IngredientTooltipPhrasePicker {
    fun pickPhrase(phrases: List<String>, random: Random = Random.Default): String {
        if (phrases.isEmpty()) return ""
        return phrases[random.nextInt(phrases.size)]
    }
}

/**
 * Compact popup card displaying "What it is" and "Substitutes" for a tapped uncommon ingredient.
 */
@Composable
fun IngredientTooltipDialog(
    ingredientName: String,
    isLoading: Boolean,
    explanation: IngredientExplanation?,
    errorMessage: String?,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val loadingPhrases = listOf(
        stringResource(R.string.ingredient_tooltip_loading_1),
        stringResource(R.string.ingredient_tooltip_loading_2),
        stringResource(R.string.ingredient_tooltip_loading_3),
    )
    val selectedLoadingPhraseIndex = remember(ingredientName, isLoading) {
        if (isLoading) Random.Default.nextInt(loadingPhrases.size) else 0
    }
    val activeLoadingPhrase = loadingPhrases.getOrElse(selectedLoadingPhraseIndex) {
        loadingPhrases.first()
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .background(colors.surface)
                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                .padding(spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    StrawberryMascot(
                        mood = StrawberryMascotMood.SOUS_CHEF,
                        size = sizes.mascotXs,
                        useThemeAccent = true,
                        showHalo = false,
                    )
                    Text(
                        text = ingredientName,
                        style = typography.sectionHeading,
                        color = colors.ink,
                        softWrap = true,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(sizes.stepBadge)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss),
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

            HorizontalDivider(thickness = sizes.borderThin, color = colors.outline)

            when {
                isLoading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(sizes.updateSpinnerSize),
                            color = colors.accent,
                            strokeWidth = sizes.borderAccent,
                        )
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(
                            text = activeLoadingPhrase,
                            style = typography.caption,
                            color = colors.inkMuted,
                        )
                    }
                }

                explanation != null -> {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(
                            text = stringResource(R.string.ingredient_tooltip_what_title),
                            style = typography.overline,
                            color = colors.accent,
                        )
                        Text(
                            text = explanation.whatItIs,
                            style = typography.body,
                            color = colors.ink,
                            softWrap = true,
                        )
                    }
                    HorizontalDivider(thickness = sizes.borderThin, color = colors.outline)
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                        Text(
                            text = stringResource(R.string.ingredient_tooltip_substitutes_title),
                            style = typography.overline,
                            color = colors.accent,
                        )
                        Text(
                            text = explanation.substitutes,
                            style = typography.body,
                            color = colors.ink,
                            softWrap = true,
                        )
                    }
                }

                else -> {
                    Text(
                        text = errorMessage ?: stringResource(R.string.ingredient_tooltip_offline_fallback),
                        style = typography.body,
                        color = colors.inkMuted,
                        softWrap = true,
                    )
                }
            }
        }
    }
}
