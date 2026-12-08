package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Opaque full-bleed surface container ensuring underlying screens never bleed through transitions.
 */
@Composable
fun ZbirkaScreenSurface(
    modifier: Modifier = Modifier,
    backgroundColor: Color = ZbirkaTheme.colors.background,
    contentColor: Color = ZbirkaTheme.colors.ink,
    content: @Composable BoxScope.() -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(backgroundColor),
            content = content,
        )
    }
}
