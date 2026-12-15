package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaTheme
import kotlin.random.Random

/**
 * Lightweight, non-intrusive AI Strawberry bottom sheet shown when the user exits
 * a Recipe or Menu creation screen that contains ONLY a title (preventing empty entries).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TitleOnlyAiHelperSheet(
    enteredTitle: String,
    hasApiKey: Boolean,
    onGenerateFromTitle: (optionalNote: String) -> Unit,
    onExitWithoutSaving: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val prompts = listOf(
        stringResource(R.string.title_only_prompt_1),
        stringResource(R.string.title_only_prompt_2),
        stringResource(R.string.title_only_prompt_3),
        stringResource(R.string.title_only_prompt_4),
        stringResource(R.string.title_only_prompt_5),
    )
    val selectedPrompt = remember(enteredTitle) {
        prompts[Random.nextInt(prompts.size)]
    }
    var optionalNote by remember(enteredTitle) { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetMediumTop,
        containerColor = colors.surface,
        contentColor = colors.ink,
        contentWindowInsets = { WindowInsets.ime },
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm, bottom = spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = sizes.sheetHandleWidth, height = sizes.sheetHandleHeight)
                        .clip(CircleShape)
                        .background(colors.outlineStrong.copy(alpha = 0.45f)),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime)
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal)
                .padding(bottom = spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            StrawberryMascot(
                mood = StrawberryMascotMood.CURIOUS,
                size = sizes.mascotMd,
                useThemeAccent = true,
            )

            Text(
                text = enteredTitle.trim(),
                style = typography.sectionHeading,
                color = colors.ink,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = selectedPrompt,
                style = typography.body,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
            )

            if (hasApiKey) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.iconControl)
                        .clip(shapes.button)
                        .background(colors.background)
                        .border(sizes.borderThin, colors.cardBorder, shapes.button)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (optionalNote.isEmpty()) {
                        Text(
                            text = stringResource(R.string.title_only_note_hint),
                            style = typography.caption,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = optionalNote,
                        onValueChange = { optionalNote = it },
                        singleLine = true,
                        textStyle = typography.body.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { onGenerateFromTitle(optionalNote.trim()) },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.xxs))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.accent)
                        .clickable { onGenerateFromTitle(optionalNote.trim()) }
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SparkleStrawberryIcon(
                        tint = colors.onAccent,
                        size = sizes.iconMd,
                    )
                    Text(
                        text = stringResource(R.string.title_only_generate_cta),
                        style = typography.button,
                        color = colors.onAccent,
                        maxLines = 1,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.minTouchTarget)
                    .clip(shapes.buttonLarge)
                    .background(colors.surfaceMuted)
                    .border(sizes.borderThin, colors.blockBorder, shapes.buttonLarge)
                    .clickable(onClick = onExitWithoutSaving)
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.title_only_exit_without_saving),
                    style = typography.button,
                    color = colors.ink,
                    maxLines = 1,
                )
            }
        }
    }
}
