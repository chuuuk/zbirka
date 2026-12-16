package ua.zbirka.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.CustomList
import ua.zbirka.app.domain.model.CustomListId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Full Collection (Custom Lists) sheet supporting:
 * 1) Creating, renaming, editing contents (searchable multi-select checklist), and deleting collections
 *    with confirmation (keeping all recipes intact in the library) when [assignRecipeId] == null.
 * 2) Multi-collection membership assignment for a specific recipe when [assignRecipeId] != null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomListsSheet(
    lists: List<CustomList>,
    assignRecipeId: RecipeId? = null,
    allRecipes: List<Recipe> = emptyList(),
    initialEditingListId: CustomListId? = null,
    onDismiss: () -> Unit,
    onCreateList: (String) -> Unit,
    onRenameList: (CustomListId, String) -> Unit = { _, _ -> },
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
    var editingListId by remember(initialEditingListId) { mutableStateOf(initialEditingListId) }
    var pendingDeleteList by remember { mutableStateOf<CustomList?>(null) }

    val activeEditingList = remember(lists, editingListId) {
        editingListId?.let { id -> lists.firstOrNull { it.id == id } }
    }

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
            val existingRecipeIds = remember(allRecipes) { allRecipes.map { it.id }.toSet() }

            AnimatedContent(
                targetState = activeEditingList?.id,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "collection_sheet_mode",
            ) { currentEditId ->
                val editingList = currentEditId?.let { id -> lists.firstOrNull { it.id == id } }
                if (editingList != null && assignRecipeId == null) {
                    var renameDraft by remember(editingList.id) { mutableStateOf(editingList.name) }
                    var recipeQuery by remember(editingList.id) { mutableStateOf("") }

                    val filteredRecipes = remember(allRecipes, recipeQuery) {
                        val normQuery = UkrainianSearchNormalizer.normalize(recipeQuery)
                        if (normQuery.isEmpty()) {
                            allRecipes
                        } else {
                            allRecipes.filter { r ->
                                UkrainianSearchNormalizer.normalize(r.title).contains(normQuery)
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.minTouchTarget)
                                    .clip(CircleShape)
                                    .background(colors.surface)
                                    .clickable { editingListId = null },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = colors.ink,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }
                            Text(
                                text = editingList.name,
                                style = typography.sectionHeading,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(sizes.minTouchTarget)
                                    .clip(CircleShape)
                                    .background(colors.surface)
                                    .clickable { pendingDeleteList = editingList },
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

                        // Rename collection row
                        Text(
                            text = stringResource(R.string.collection_rename_title),
                            style = typography.overline,
                            color = colors.inkMuted,
                        )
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
                                BasicTextField(
                                    value = renameDraft,
                                    onValueChange = { renameDraft = it },
                                    singleLine = true,
                                    textStyle = typography.body.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            val canRename = renameDraft.trim().isNotEmpty() && renameDraft.trim() != editingList.name
                            Box(
                                modifier = Modifier
                                    .size(sizes.searchBarHeight)
                                    .clip(shapes.button)
                                    .background(if (canRename) colors.accent else colors.surfaceMuted)
                                    .clickable(enabled = canRename) {
                                        val clean = SmartUnitSuggestionPolicy.capitalizeFirst(renameDraft)
                                        if (clean.isNotEmpty()) {
                                            onRenameList(editingList.id, clean)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.action_save),
                                    tint = if (canRename) colors.onAccent else colors.inkMuted,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }
                        }

                        // Edit collection contents (searchable multi-select checklist)
                        Text(
                            text = stringResource(R.string.collection_edit_recipes_title),
                            style = typography.overline,
                            color = colors.inkMuted,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.searchBarHeight)
                                .clip(shapes.button)
                                .background(colors.surface)
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (recipeQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.search_placeholder),
                                        style = typography.body,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                BasicTextField(
                                    value = recipeQuery,
                                    onValueChange = { recipeQuery = it },
                                    singleLine = true,
                                    textStyle = typography.body.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            filteredRecipes.forEach { recipe ->
                                val isMember = recipe.id in editingList.recipeIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.button)
                                        .background(colors.surface)
                                        .clickable {
                                            onToggleMembership(editingList.id, recipe.id, !isMember)
                                        }
                                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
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
                                    Text(
                                        text = recipe.title,
                                        style = typography.bodyMedium,
                                        color = colors.ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column {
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
                                        val capitalized = SmartUnitSuggestionPolicy.capitalizeFirst(newListName)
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
                                            .clickable {
                                                if (assignRecipeId != null) {
                                                    onToggleMembership(list.id, assignRecipeId, !isMember)
                                                } else {
                                                    editingListId = list.id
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
                                            val validCount = if (existingRecipeIds.isEmpty()) {
                                                list.recipeIds.size
                                            } else {
                                                list.recipeIds.count { it in existingRecipeIds }
                                            }
                                            Text(
                                                text = pluralStringResource(
                                                    R.plurals.recipes_count_plural,
                                                    validCount,
                                                    validCount,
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
                                                    .clickable { editingListId = list.id },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = stringResource(R.string.collection_rename_title),
                                                    tint = colors.inkMuted,
                                                    modifier = Modifier.size(sizes.iconSm),
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(sizes.minTouchTarget)
                                                    .clip(CircleShape)
                                                    .clickable { pendingDeleteList = list },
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
        }
    }

    pendingDeleteList?.let { listToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteList = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(R.string.collection_delete_confirm_title, listToDelete.name),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.collection_delete_confirm_body),
                    style = typography.body,
                    color = colors.inkMuted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteList = null
                        if (editingListId == listToDelete.id) editingListId = null
                        onDeleteList(listToDelete.id)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        style = typography.button,
                        color = colors.accent,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteList = null }) {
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
