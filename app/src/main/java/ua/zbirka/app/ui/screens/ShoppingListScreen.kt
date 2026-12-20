package ua.zbirka.app.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.policy.MenuSchedulePolicy
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Full-screen opaque Shopping List supporting both Menu and Recipe/General shopping scopes:
 * add items, toggle bought/checked, tap cross to delete, clear checked / clear all, and Copy/Share.
 */
@Composable
fun ShoppingListScreen(
    title: String,
    items: List<ShoppingItem>,
    onBack: () -> Unit,
    onToggleItemChecked: (itemId: String, isChecked: Boolean) -> Unit,
    onAddItem: (rawText: String) -> Unit = {},
    onDeleteItem: (itemId: String) -> Unit = {},
    onClearChecked: () -> Unit = {},
    onClearAll: () -> Unit = {},
) {
    val context = LocalContext.current
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val radii = ZbirkaTheme.radii

    var copiedFeedback by remember { mutableStateOf(false) }
    var newItemRaw by remember { mutableStateOf("") }
    var showClearCheckedConfirm by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    val unitLabels = mapOf(
        MeasurementUnit.G to stringResource(R.string.unit_g),
        MeasurementUnit.KG to stringResource(R.string.unit_kg),
        MeasurementUnit.ML to stringResource(R.string.unit_ml),
        MeasurementUnit.L to stringResource(R.string.unit_l),
        MeasurementUnit.TSP to stringResource(R.string.unit_tsp),
        MeasurementUnit.TBSP to stringResource(R.string.unit_tbsp),
        MeasurementUnit.CUP to stringResource(R.string.unit_cup),
        MeasurementUnit.PCS to stringResource(R.string.unit_pcs),
        MeasurementUnit.PINCH to stringResource(R.string.unit_pinch),
        MeasurementUnit.TO_TASTE to stringResource(R.string.unit_to_taste),
    )

    val displayTitle = title.ifBlank { stringResource(R.string.shopping_title) }
    val isUkrainianLocale = remember(context) {
        val lang = context.resources.configuration.locales.get(0)?.language.orEmpty()
        lang.isBlank() || lang.equals("uk", ignoreCase = true)
    }
    val plainText = remember(displayTitle, items, unitLabels, isUkrainianLocale) {
        MenuSchedulePolicy.formatShoppingListPlainText(
            title = displayTitle,
            items = items,
            unitLabels = unitLabels,
            isUkrainian = isUkrainianLocale,
        )
    }

    val checkedCount = items.count { it.isChecked }

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    top = spacing.xs,
                    bottom = spacing.bottomBarClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.none),
            ) {
                item(key = "shopping_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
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
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayTitle,
                                style = typography.sectionHeading,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(
                                    R.string.menu_shopping_card_subtitle,
                                    checkedCount,
                                    items.size,
                                ),
                                style = typography.caption,
                                color = colors.inkMuted,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.md))

                    // Compact single-line "Add product" input row aligned cleanly with the "+" button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(sizes.iconControl)
                                .clip(shapes.button)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.cardBorder, shapes.button)
                                .padding(horizontal = spacing.md),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (newItemRaw.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.shopping_add_hint),
                                    style = typography.body,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = newItemRaw,
                                onValueChange = { newItemRaw = it },
                                singleLine = true,
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(sizes.iconControl)
                                .clip(shapes.button)
                                .background(if (newItemRaw.isNotBlank()) colors.accent else colors.surfaceMuted)
                                .clickable(enabled = newItemRaw.isNotBlank()) {
                                    onAddItem(newItemRaw.trim())
                                    newItemRaw = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.editor_add_ingredient),
                                tint = if (newItemRaw.isNotBlank()) colors.onAccent else colors.inkMuted,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }
                    }

                    // Contextual quick Ukrainian quantity chips when typing a new product name
                    if (newItemRaw.isNotBlank()) {
                        Spacer(modifier = Modifier.height(spacing.xs))
                        val quickQuantities = remember(isUkrainianLocale) {
                            if (isUkrainianLocale) {
                                listOf("1 л", "500 мл", "1 кг", "500 г", "200 г", "1 шт", "1 уп")
                            } else {
                                listOf("1 l", "500 ml", "1 kg", "500 g", "200 g", "1 pcs", "1 pack")
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            quickQuantities.forEach { qtyChip ->
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                        .clickable {
                                            onAddItem("${newItemRaw.trim()} $qtyChip")
                                            newItemRaw = ""
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                ) {
                                    Text(
                                        text = qtyChip,
                                        style = typography.caption,
                                        color = colors.accent,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Animated Clear checked (N) / Clear all controls with confirmation dialogs
                    if (items.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(spacing.sm))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AnimatedVisibility(
                                visible = checkedCount > 0,
                                enter = fadeIn() + expandHorizontally(),
                                exit = fadeOut() + shrinkHorizontally(),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.mascotButtonBackground)
                                        .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                        .clickable { showClearCheckedConfirm = true }
                                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                                ) {
                                    Text(
                                        text = stringResource(R.string.shopping_delete_checked_count, checkedCount),
                                        style = typography.chip,
                                        color = colors.accent,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.surface)
                                    .border(sizes.borderThin, colors.outline, shapes.chip)
                                    .clickable { showClearAllConfirm = true }
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.shopping_clear_all),
                                    style = typography.chip,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.sm))
                }

                if (items.isEmpty()) {
                    item(key = "shopping_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(colors.surface)
                                .padding(spacing.lg),
                        ) {
                            Text(
                                text = stringResource(R.string.menu_shopping_empty),
                                style = typography.body,
                                color = colors.inkMuted,
                            )
                        }
                    }
                } else {
                    val sortedItems = items.sortedBy { it.isChecked }
                    val cardRadius = radii.card
                    itemsIndexed(sortedItems, key = { _, item -> item.id }) { idx, item ->
                        val isFirst = idx == 0
                        val isLast = idx == sortedItems.lastIndex
                        val rowShape = RoundedCornerShape(
                            topStart = if (isFirst) cardRadius else spacing.none,
                            topEnd = if (isFirst) cardRadius else spacing.none,
                            bottomStart = if (isLast) cardRadius else spacing.none,
                            bottomEnd = if (isLast) cardRadius else spacing.none,
                        )
                        val qtyText = formatShoppingItemQuantity(item, unitLabels)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .clip(rowShape)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.cardBorder, rowShape),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleItemChecked(item.id, !item.isChecked) }
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.checkboxSize)
                                        .clip(CircleShape)
                                        .background(if (item.isChecked) colors.accent else colors.surface)
                                        .then(
                                            if (item.isChecked) Modifier
                                            else Modifier.border(sizes.borderThin, colors.outlineStrong, CircleShape),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (item.isChecked) {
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
                                    text = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(item.name),
                                    style = if (item.isChecked) {
                                        typography.body.copy(textDecoration = TextDecoration.LineThrough)
                                    } else {
                                        typography.body
                                    },
                                    color = if (item.isChecked) colors.inkMuted else colors.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )

                                if (qtyText.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(spacing.sm))
                                    Text(
                                        text = qtyText,
                                        style = typography.cardTitle,
                                        color = if (item.isChecked) colors.inkMuted else colors.ink,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(CircleShape)
                                        .clickable { onDeleteItem(item.id) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_remove_item),
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                            }
                            if (!isLast) {
                                HorizontalDivider(
                                    thickness = sizes.borderThin,
                                    color = colors.blockBorder,
                                    modifier = Modifier.padding(horizontal = spacing.md),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Copy & Share actions (adapts vertically for large system font scales)
            val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
            if (isLargeFont) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(colors.background)
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.bannerBackground)
                            .border(sizes.borderThin, colors.cardBorder, shapes.buttonLarge)
                            .clickable(enabled = items.isNotEmpty()) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText(displayTitle, plainText))
                                copiedFeedback = true
                            }
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!copiedFeedback) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                        }
                        Text(
                            text = stringResource(
                                if (copiedFeedback) R.string.shopping_copied_short else R.string.action_copy,
                            ),
                            style = typography.button,
                            color = colors.bannerText,
                            maxLines = 2,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.accent)
                            .clickable(enabled = items.isNotEmpty()) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                                    putExtra(Intent.EXTRA_TEXT, plainText)
                                }
                                launchIntentSafely(context, Intent.createChooser(shareIntent, displayTitle))
                            }
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(
                            text = stringResource(R.string.action_share),
                            style = typography.button,
                            color = colors.onAccent,
                            maxLines = 2,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(colors.background)
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.bannerBackground)
                            .border(sizes.borderThin, colors.cardBorder, shapes.buttonLarge)
                            .clickable(enabled = items.isNotEmpty()) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText(displayTitle, plainText))
                                copiedFeedback = true
                            }
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!copiedFeedback) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                        }
                        Text(
                            text = stringResource(
                                if (copiedFeedback) R.string.shopping_copied_short else R.string.action_copy,
                            ),
                            style = typography.button,
                            color = colors.bannerText,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.accent)
                            .clickable(enabled = items.isNotEmpty()) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                                    putExtra(Intent.EXTRA_TEXT, plainText)
                                }
                                launchIntentSafely(context, Intent.createChooser(shareIntent, displayTitle))
                            }
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(
                            text = stringResource(R.string.action_share),
                            style = typography.button,
                            color = colors.onAccent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            if (showClearCheckedConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearCheckedConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.shopping_delete_checked_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.shopping_delete_checked_confirm_body, checkedCount),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showClearCheckedConfirm = false
                                onClearChecked()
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
                        TextButton(onClick = { showClearCheckedConfirm = false }) {
                            Text(
                                text = stringResource(R.string.shopping_keep_action),
                                style = typography.button,
                                color = colors.inkMuted,
                            )
                        }
                    },
                )
            }

            if (showClearAllConfirm) {
                AlertDialog(
                    onDismissRequest = { showClearAllConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.shopping_clear_all_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.shopping_clear_all_confirm_body, items.size),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showClearAllConfirm = false
                                onClearAll()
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
                        TextButton(onClick = { showClearAllConfirm = false }) {
                            Text(
                                text = stringResource(R.string.shopping_keep_action),
                                style = typography.button,
                                color = colors.inkMuted,
                            )
                        }
                    },
                )
            }
        }
    }
}

private fun formatShoppingItemQuantity(
    item: ShoppingItem,
    unitLabels: Map<MeasurementUnit, String>,
): String {
    val (effectiveUnit, effectiveCustom) = UnitTokenNormalizer.resolveEffectiveUnit(
        unit = item.unit,
        customUnit = item.customUnit,
    )
    if (effectiveUnit == MeasurementUnit.TO_TASTE) {
        return unitLabels[MeasurementUnit.TO_TASTE].orEmpty()
    }
    val unitText = when (effectiveUnit) {
        MeasurementUnit.CUSTOM -> ua.zbirka.app.domain.policy.ShoppingListMerger
            .pluralizeUkrainianJar(item.amount, effectiveCustom)
            .orEmpty()
        null -> ""
        else -> unitLabels[effectiveUnit].orEmpty()
    }
    return listOf(item.formattedAmount, unitText).filter { it.isNotBlank() }.joinToString(" ")
}

internal fun Context.findNearestActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

internal fun launchIntentSafely(context: Context, intent: Intent): Boolean {
    val activity = context.findNearestActivity()
    return runCatching {
        if (activity != null) {
            activity.startActivity(intent)
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
        true
    }.getOrDefault(false)
}
