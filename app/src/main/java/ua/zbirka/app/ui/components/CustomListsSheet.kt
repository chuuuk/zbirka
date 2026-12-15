package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.CustomList
import ua.zbirka.app.domain.model.CustomListId
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Custom Lists sheet supporting both:
 * 1) Creating & deleting custom lists from Home (when [assignRecipeId] == null)
 * 2) Multi-list membership assignment for a specific recipe (when [assignRecipeId] != null)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomListsSheet(
    lists: List<CustomList>,
    assignRecipeId: RecipeId? = null,
    onDismiss: () -> Unit,
    onCreateList: (String) -> Unit,
    onDeleteList: (CustomListId) -> Unit,
    onToggleMembership: (CustomListId, RecipeId, Boolean) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var newListName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetTop,
        containerColor = colors.background,
        scrimColor = colors.scrim,
        contentWindowInsets = { WindowInsets.ime },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md)
                .verticalScroll(rememberScrollState()),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = sizes.sheetHandleWidth, height = sizes.sheetHandleHeight)
                    .clip(shapes.chip)
                    .background(colors.outlineStrong),
            )

            Spacer(modifier = Modifier.height(spacing.sm))

            Text(
                text = stringResource(
                    if (assignRecipeId != null) R.string.lists_assign_title else R.string.lists_title,
                ),
                style = typography.sectionHeading,
                color = colors.ink,
            )

            Spacer(modifier = Modifier.height(spacing.sm))

            // Create new list row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = sizes.searchBarHeight)
                        .clip(shapes.button)
                        .background(colors.surface)
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (newListName.isEmpty()) {
                        Text(
                            text = stringResource(R.string.lists_create_hint),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    }
                    BasicTextField(
                        value = newListName,
                        onValueChange = { newListName = it },
                        singleLine = true,
                        textStyle = typography.body.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Box(
                    modifier = Modifier
                        .height(sizes.searchBarHeight)
                        .clip(shapes.button)
                        .background(if (newListName.isNotBlank()) colors.accent else colors.surfaceMuted)
                        .clickable(enabled = newListName.isNotBlank()) {
                            val capitalized = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(newListName)
                            if (capitalized.isNotEmpty()) {
                                onCreateList(capitalized)
                            }
                            newListName = ""
                        }
                        .padding(horizontal = spacing.md),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.lists_create_action),
                        tint = if (newListName.isNotBlank()) colors.onAccent else colors.inkMuted,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.md))

            if (lists.isEmpty()) {
                Text(
                    text = stringResource(R.string.lists_empty),
                    style = typography.body,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(vertical = spacing.sm),
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    lists.forEach { list ->
                        val isMember = assignRecipeId != null && assignRecipeId in list.recipeIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.button)
                                .background(colors.surface)
                                .clickable(enabled = assignRecipeId != null) {
                                    if (assignRecipeId != null) {
                                        onToggleMembership(list.id, assignRecipeId, !isMember)
                                    }
                                }
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (assignRecipeId != null) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.checkboxSize)
                                        .clip(CircleShape)
                                        .background(if (isMember) colors.accent else colors.surface)
                                        .then(
                                            if (isMember) Modifier else Modifier.border(sizes.borderThin, colors.outlineStrong, CircleShape),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isMember) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(spacing.sm))
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = list.name,
                                    style = typography.cardTitle,
                                    color = colors.ink,
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.recipes_count_plural,
                                        list.recipeIds.size,
                                        list.recipeIds.size,
                                    ),
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                )
                            }

                            if (assignRecipeId == null) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(CircleShape)
                                        .clickable { onDeleteList(list.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconSm),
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
