package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Full-screen animated error state displayed when AI import determines that the submitted
 * photo, video, link, voice, or text does not contain a recipe.
 * Features the accent-colored strawberry mascot gently shaking its head "no",
 * a randomized localized phrase per attempt, and clear Back / Retry actions.
 */
@Composable
fun NonRecipeErrorOverlay(
    phraseIndex: Int,
    canRetry: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val phrases = listOf(
        stringResource(R.string.non_recipe_error_1),
        stringResource(R.string.non_recipe_error_2),
        stringResource(R.string.non_recipe_error_3),
        stringResource(R.string.non_recipe_error_4),
        stringResource(R.string.non_recipe_error_5),
        stringResource(R.string.non_recipe_error_6),
        stringResource(R.string.non_recipe_error_7),
        stringResource(R.string.non_recipe_error_8),
        stringResource(R.string.non_recipe_error_9),
        stringResource(R.string.non_recipe_error_10),
        stringResource(R.string.non_recipe_error_11),
        stringResource(R.string.non_recipe_error_12),
    )
    val message = phrases.getOrElse(phraseIndex.coerceAtLeast(0) % phrases.size) { phrases.first() }

    ZbirkaScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            StrawberryMascot(
                mood = StrawberryMascotMood.ERROR_SHAKE,
                size = sizes.mascotLg,
                useThemeAccent = true,
            )

            Spacer(modifier = Modifier.height(spacing.lg))

            Text(
                text = message,
                style = typography.sectionHeading,
                color = colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md),
            )

            Spacer(modifier = Modifier.height(spacing.xl))

            if (canRetry) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.accent)
                        .clickable(onClick = onRetry),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.non_recipe_action_retry),
                        style = typography.button,
                        color = colors.onAccent,
                    )
                }

                Spacer(modifier = Modifier.height(spacing.sm))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sizes.primaryActionHeight)
                    .clip(shapes.buttonLarge)
                    .background(if (canRetry) colors.surface else colors.accent)
                    .then(
                        if (canRetry) {
                            Modifier.border(sizes.borderThin, colors.outline, shapes.buttonLarge)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.non_recipe_action_back),
                    style = typography.button,
                    color = if (canRetry) colors.ink else colors.onAccent,
                )
            }
        }
    }
}
