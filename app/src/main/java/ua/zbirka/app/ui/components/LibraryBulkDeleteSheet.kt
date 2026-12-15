package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.ui.theme.ZbirkaTheme

private data class BulkDeletableItem(
    val key: String,
    val title: String,
    val isMenu: Boolean,
    val recipeId: RecipeId? = null,
    val menuId: MenuId? = null,
)

/**
 * Multi-select library cleanup bottom sheet listing all saved recipes and menus
 * with search filter, select-all toggle, selected counter, and confirmed bulk deletion.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryBulkDeleteSheet(
    recipes: List<Recipe>,
    menus: List<Menu>,
    onConfirmDelete: (recipeIds: Set<RecipeId>, menuIds: Set<MenuId>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val allItems = remember(recipes, menus) {
        val recipeRows = recipes.filterNot { it.isEmptyStub }.map { r ->
            BulkDeletableItem(
                key = "r_${r.id.value}",
                title = r.title.ifBlank { "Recipe" },
                isMenu = false,
                recipeId = r.id,
            )
        }
        val menuRows = menus.filterNot { it.isDraft }.map { m ->
            BulkDeletableItem(
                key = "m_${m.id.value}",
                title = m.title.ifBlank { "Menu" },
                isMenu = true,
                menuId = m.id,
            )
        }
        recipeRows + menuRows
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val filteredItems = remember(allItems, searchQuery) {
        val norm = UkrainianSearchNormalizer.normalize(searchQuery)
        if (norm.isEmpty()) {
            allItems
        } else {
            allItems.filter { UkrainianSearchNormalizer.normalize(it.title).contains(norm) }
        }
    }
    val allVisibleSelected = filteredItems.isNotEmpty() && filteredItems.all { it.key in selectedKeys }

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
                .fillMaxHeight(0.82f)
                .windowInsetsPadding(WindowInsets.ime)
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_library_select_delete),
                    style = typography.sectionHeading,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(colors.surfaceMuted)
                        .clickable(enabled = filteredItems.isNotEmpty()) {
                            selectedKeys = if (allVisibleSelected) {
                                selectedKeys - filteredItems.map { it.key }.toSet()
                            } else {
                                selectedKeys + filteredItems.map { it.key }.toSet()
                            }
                        }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                ) {
                    Text(
                        text = stringResource(
                            if (allVisibleSelected) R.string.settings_library_deselect_all else R.string.settings_library_select_all,
                        ),
                        style = typography.caption,
                        color = colors.accent,
                        maxLines = 1,
                    )
                }
            }

            // Search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.searchBarHeight)
                    .clip(shapes.card)
                    .background(colors.background)
                    .border(sizes.borderThin, colors.cardBorder, shapes.card)
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(sizes.iconMd),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_library_search_hint),
                            style = typography.body,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = typography.body.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(sizes.stepBadge)
                            .clip(CircleShape)
                            .clickable { searchQuery = "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = colors.inkMuted,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                    }
                }
            }

            if (selectedKeys.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.settings_library_selected_count, selectedKeys.size),
                    style = typography.caption,
                    color = colors.accent,
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                items(filteredItems, key = { it.key }) { item ->
                    val checked = item.key in selectedKeys
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.button)
                            .background(if (checked) colors.bannerBackground else colors.background)
                            .border(
                                sizes.borderThin,
                                if (checked) colors.accent else colors.cardBorder,
                                shapes.button,
                            )
                            .clickable {
                                selectedKeys = if (checked) selectedKeys - item.key else selectedKeys + item.key
                            }
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.checkboxSize)
                                .clip(CircleShape)
                                .background(if (checked) colors.accent else colors.surface)
                                .then(
                                    if (checked) Modifier
                                    else Modifier.border(sizes.borderThin, colors.outlineStrong, CircleShape),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = typography.bodyMedium,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(
                                    if (item.isMenu) R.string.tab_menus else R.string.tab_recipes,
                                ),
                                style = typography.caption,
                                color = colors.inkMuted,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = spacing.sm)
                    .heightIn(min = sizes.primaryActionHeight)
                    .clip(shapes.buttonLarge)
                    .background(if (selectedKeys.isNotEmpty()) colors.accent else colors.surfaceMuted)
                    .clickable(enabled = selectedKeys.isNotEmpty()) { showConfirmDialog = true }
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = if (selectedKeys.isNotEmpty()) colors.onAccent else colors.inkMuted,
                    modifier = Modifier.size(sizes.iconSm),
                )
                Text(
                    text = if (selectedKeys.isNotEmpty()) {
                        "${stringResource(R.string.settings_library_delete_selected)} (${selectedKeys.size})"
                    } else {
                        stringResource(R.string.settings_library_delete_selected)
                    },
                    style = typography.button,
                    color = if (selectedKeys.isNotEmpty()) colors.onAccent else colors.inkMuted,
                )
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(R.string.settings_library_delete_selected),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_library_selected_count, selectedKeys.size),
                    style = typography.body,
                    color = colors.inkMuted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmDialog = false
                        val rIds = allItems.filter { it.key in selectedKeys }.mapNotNull { it.recipeId }.toSet()
                        val mIds = allItems.filter { it.key in selectedKeys }.mapNotNull { it.menuId }.toSet()
                        onConfirmDelete(rIds, mIds)
                        onDismiss()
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
                TextButton(onClick = { showConfirmDialog = false }) {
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
