package ua.zbirka.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Ensures a focused input field AND its quick unit chips row directly beneath it
 * (`+72.dp` extra bottom margin from [ZbirkaTheme.sizes.imeBringIntoViewExtraBottom])
 * are scrolled cleanly above the software keyboard, re-triggering after 150ms when
 * [WindowInsets.isImeVisible] transitions to true.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
fun Modifier.bringIntoViewWithChipsOnFocus(
    onFocused: (() -> Unit)? = null,
): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val extraBottomPx = with(LocalDensity.current) {
        ZbirkaTheme.sizes.imeBringIntoViewExtraBottom.toPx()
    }
    var isFocused by remember { mutableStateOf(false) }
    var widthPx by remember { mutableFloatStateOf(0f) }
    var heightPx by remember { mutableFloatStateOf(0f) }
    val imeVisible = WindowInsets.isImeVisible

    suspend fun scrollIntoView() {
        val rect = Rect(
            left = 0f,
            top = 0f,
            right = widthPx.coerceAtLeast(1f),
            bottom = (heightPx + extraBottomPx).coerceAtLeast(1f),
        )
        runCatching { requester.bringIntoView(rect) }
    }

    LaunchedEffect(imeVisible, isFocused) {
        if (imeVisible && isFocused) {
            delay(150L)
            scrollIntoView()
        }
    }

    this
        .bringIntoViewRequester(requester)
        .onGloballyPositioned { coords ->
            widthPx = coords.size.width.toFloat()
            heightPx = coords.size.height.toFloat()
        }
        .onFocusChanged { state ->
            isFocused = state.isFocused
            if (state.isFocused) {
                onFocused?.invoke()
                scope.launch {
                    delay(150L)
                    scrollIntoView()
                }
            }
        }
}
