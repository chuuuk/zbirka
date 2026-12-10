package ua.zbirka.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Difficulty
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.io.File
import kotlin.math.abs

@Composable
fun recipeTintColor(recipeId: String): Color {
    val tints = ZbirkaTheme.colors.cardTints
    val palette = listOf(tints.lavender, tints.butter)
    return palette[abs(recipeId.hashCode()) % palette.size]
}

@Composable
fun RecipeCoverArtwork(
    recipe: Recipe,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap = remember(recipe.coverImagePath) {
        val rel = recipe.coverImagePath?.trim()?.removePrefix("/") ?: return@remember null
        val file = File(context.filesDir, rel)
        if (!file.exists()) null else runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
    }

    val tint = recipeTintColor(recipe.id.value)
    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes

    Box(
        modifier = modifier.background(tint),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = recipe.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(sizes.logoMark)
                    .clip(CircleShape)
                    .background(colors.surface),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restaurant,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(sizes.iconLg),
                )
            }
        }
    }
}

@Composable
fun formatIngredientQuantity(ingredient: Ingredient): String {
    val (effectiveUnit, effectiveCustom) = UnitTokenNormalizer.resolveEffectiveUnit(
        unit = ingredient.unit,
        customUnit = ingredient.customUnit,
    )
    if (effectiveUnit == MeasurementUnit.TO_TASTE ||
        (ingredient.amount == null && effectiveUnit == null && UnitTokenNormalizer.isToTasteToken(ingredient.note))
    ) {
        return stringResource(R.string.unit_to_taste)
    }
    val amountText = PortionScaler.formatAmount(
        amount = ingredient.amount,
        amountMax = ingredient.amountMax,
        unit = effectiveUnit,
    )
    val unitText = when (effectiveUnit) {
        MeasurementUnit.G -> stringResource(R.string.unit_g)
        MeasurementUnit.KG -> stringResource(R.string.unit_kg)
        MeasurementUnit.ML -> stringResource(R.string.unit_ml)
        MeasurementUnit.L -> stringResource(R.string.unit_l)
        MeasurementUnit.TSP -> stringResource(R.string.unit_tsp)
        MeasurementUnit.TBSP -> stringResource(R.string.unit_tbsp)
        MeasurementUnit.CUP -> stringResource(R.string.unit_cup)
        MeasurementUnit.PCS -> stringResource(R.string.unit_pcs)
        MeasurementUnit.PINCH -> stringResource(R.string.unit_pinch)
        MeasurementUnit.TO_TASTE -> stringResource(R.string.unit_to_taste)
        MeasurementUnit.CUSTOM -> effectiveCustom.orEmpty()
        null -> ""
    }
    return listOf(amountText, unitText).filter { it.isNotBlank() }.joinToString(" ")
}

@Composable
fun difficultyLabel(difficulty: Difficulty): String = when (difficulty) {
    Difficulty.EASY -> stringResource(R.string.difficulty_easy)
    Difficulty.MEDIUM -> stringResource(R.string.difficulty_medium)
    Difficulty.HARD -> stringResource(R.string.difficulty_hard)
}

fun formatCountdown(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val seconds = safe % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

@Composable
fun formatShortTimerLabel(timerSeconds: Int): String {
    val minutes = (timerSeconds / 60).coerceAtLeast(1)
    return stringResource(R.string.meta_minutes, minutes)
}
