package ua.zbirka.app.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.policy.MenuSchedulePolicy
import ua.zbirka.app.ui.components.SwipeToDeleteRow
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Full-screen opaque Shopping List supporting both Menu and Recipe/General shopping scopes:
 * add items, toggle bought/checked, swipe or tap to delete, clear checked / clear all, and Copy/Share.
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

    var copiedFeedback by remember { mutableStateOf(false) }
    var newItemRaw by remember { mutableStateOf("") }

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
    val plainText = remember(displayTitle, items, unitLabels) {
        MenuSchedulePolicy.formatShoppingListPlainText(displayTitle, items, unitLabels)
    }

    val checkedCount = items.count { it.isChecked }

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    top = spacing.xs,
                    bottom = spacing.bottomBarClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                item {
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
                                style = typography.screenTitle,
                                color = colors.ink,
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

                    // Add new item input row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(sizes.searchBarHeight)
                                .clip(shapes.button)
                                .background(colors.surface)
                                .padding(horizontal = spacing.md),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (newItemRaw.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.shopping_add_hint),
                                    style = typography.body,
                                    color = colors.inkMuted,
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
                                .size(sizes.searchBarHeight)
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

                    // Clear checked / Clear all controls
                    if (items.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(spacing.sm))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (checkedCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.outline, shapes.chip)
                                        .clickable(onClick = onClearChecked)
                                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                                ) {
                                    Text(
                                        text = stringResource(R.string.shopping_clear_checked),
                                        style = typography.chip,
                                        color = colors.ink,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.surface)
                                    .border(sizes.borderThin, colors.outline, shapes.chip)
                                    .clickable(onClick = onClearAll)
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.shopping_clear_all),
                                    style = typography.chip,
                                    color = colors.inkMuted,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.xs))
                }

                if (items.isEmpty()) {
                    item {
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
                    val toBuyItems = items.filter { !it.isChecked }
                    val atHomeItems = items.filter { it.isChecked }

                    if (toBuyItems.isNotEmpty() && atHomeItems.isNotEmpty()) {
                        item(key = "section_to_buy") {
                            Text(
                                text = stringResource(R.string.shopping_section_to_buy),
                                style = typography.overline,
                                color = colors.inkMuted,
                                modifier = Modifier.padding(top = spacing.xs, bottom = spacing.xxs),
                            )
                        }
                    }

                    items(toBuyItems, key = { it.id }) { item ->
                        val qtyText = formatShoppingItemQuantity(item, unitLabels)
                        SwipeToDeleteRow(onDelete = { onDeleteItem(item.id) }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.card)
                                    .background(colors.surface)
                                    .clickable { onToggleItemChecked(item.id, !item.isChecked) }
                                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.checkboxSize)
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.outlineStrong, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {}

                                Spacer(modifier = Modifier.width(spacing.sm))

                                Text(
                                    text = item.name,
                                    style = typography.body,
                                    color = colors.ink,
                                    modifier = Modifier.weight(1f),
                                )

                                if (qtyText.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(spacing.sm))
                                    Text(
                                        text = qtyText,
                                        style = typography.cardTitle,
                                        color = colors.ink,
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
                        }
                    }

                    if (atHomeItems.isNotEmpty()) {
                        item(key = "section_at_home") {
                            Text(
                                text = stringResource(R.string.shopping_section_at_home),
                                style = typography.overline,
                                color = colors.inkMuted,
                                modifier = Modifier.padding(top = spacing.sm, bottom = spacing.xxs),
                            )
                        }

                        items(atHomeItems, key = { it.id }) { item ->
                            val qtyText = formatShoppingItemQuantity(item, unitLabels)
                            SwipeToDeleteRow(onDelete = { onDeleteItem(item.id) }) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.card)
                                        .background(colors.surfaceMuted)
                                        .clickable { onToggleItemChecked(item.id, !item.isChecked) }
                                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.checkboxSize)
                                            .clip(CircleShape)
                                            .background(colors.accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(spacing.sm))

                                    Text(
                                        text = item.name,
                                        style = typography.body.copy(textDecoration = TextDecoration.LineThrough),
                                        color = colors.inkMuted,
                                        modifier = Modifier.weight(1f),
                                    )

                                    if (qtyText.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(spacing.sm))
                                        Text(
                                            text = qtyText,
                                            style = typography.cardTitle,
                                            color = colors.inkMuted,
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
                            }
                        }
                    }
                }
            }

            // Bottom Copy & Share actions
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
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.bannerBackground)
                        .border(sizes.borderThin, colors.cardBorder, shapes.buttonLarge)
                        .clickable(enabled = items.isNotEmpty()) {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText(displayTitle, plainText))
                            copiedFeedback = true
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(
                            if (copiedFeedback) R.string.shopping_copied else R.string.action_copy,
                        ),
                        style = typography.button,
                        color = colors.bannerText,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.accent)
                        .clickable(enabled = items.isNotEmpty()) {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                                putExtra(Intent.EXTRA_TEXT, plainText)
                            }
                            launchIntentSafely(context, Intent.createChooser(shareIntent, displayTitle))
                        },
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
        MeasurementUnit.CUSTOM -> effectiveCustom.orEmpty()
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
