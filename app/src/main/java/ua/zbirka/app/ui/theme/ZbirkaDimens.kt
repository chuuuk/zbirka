package ua.zbirka.app.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class ZbirkaSpacing(
    val none: Dp = 0.dp,
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val screenHorizontal: Dp = 20.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 40.dp,
    val bottomBarClearance: Dp = 104.dp,
    val sheetOverlapOffset: Dp = 28.dp,
)

@Immutable
data class ZbirkaRadii(
    val badge: Dp = 10.dp,
    val iconControl: Dp = 16.dp,
    val button: Dp = 20.dp,
    val buttonLarge: Dp = 22.dp,
    val card: Dp = 24.dp,
    val sheetMedium: Dp = 28.dp,
    val sheet: Dp = 32.dp,
)

@Immutable
data class ZbirkaSizes(
    val minTouchTarget: Dp = 44.dp,
    val iconControl: Dp = 48.dp,
    val primaryActionHeight: Dp = 56.dp,
    val segmentedHeight: Dp = 52.dp,
    val searchBarHeight: Dp = 54.dp,
    val logoMark: Dp = 56.dp,
    val listThumbnail: Dp = 76.dp,
    val listThumbnailCompact: Dp = 60.dp,
    val reviewQtyFieldWidth: Dp = 124.dp,
    val reviewQtyFieldExpandedMax: Dp = 172.dp,
    val qtyPillMinWidth: Dp = 72.dp,
    val qtyPillMaxWidth: Dp = 160.dp,
    val qtyPillActiveMaxWidth: Dp = 136.dp,
    val newIngredientAmountWidth: Dp = 104.dp,
    val chatAvatarSize: Dp = 36.dp,
    val quickPreviewActionSize: Dp = 40.dp,
    val typingDotSize: Dp = 7.dp,
    val overlapThumbSize: Dp = 44.dp,
    val overlapThumbSpacing: Dp = 10.dp,
    val menuNotesMinHeight: Dp = 96.dp,
    val quickPreviewCoverHeight: Dp = 196.dp,
    val detailHeroHeight: Dp = 280.dp,
    val stepBadge: Dp = 32.dp,
    val checkboxSize: Dp = 24.dp,
    val iconXs: Dp = 14.dp,
    val iconSm: Dp = 18.dp,
    val iconMd: Dp = 22.dp,
    val iconLg: Dp = 26.dp,
    val borderThin: Dp = 1.dp,
    val borderAccent: Dp = 2.dp,
    val aiGlowStrokeWidth: Dp = 20.dp,
    val aiGlowBlurRadius: Dp = 24.dp,
    val splashIconSize: Dp = 288.dp,
    val splashMascotLiftOffset: Dp = 28.dp,
    val splashTitleTopOffset: Dp = 94.dp,
    val splashTitleSlideOffset: Dp = 18.dp,
    val accentSwatchSize: Dp = 44.dp,
    val quickPreviewFadeHeight: Dp = 56.dp,
    val swipeDeleteWidth: Dp = 68.dp,
    val aiDropdownWidth: Dp = 248.dp,
    val aiDropdownTopOffset: Dp = 68.dp,
    val aiDropdownBottomOffset: Dp = 84.dp,
    val chooserTileMinHeight: Dp = 152.dp,
    val sheetHandleWidth: Dp = 40.dp,
    val sheetHandleHeight: Dp = 4.dp,
    val progressBarHeight: Dp = 6.dp,
    val scrollEdgeFadeHeight: Dp = 20.dp,
    val chatTopScrollFadeHeight: Dp = 28.dp,
    val dashedBorderDashLength: Dp = 8.dp,
    val dashedBorderGapLength: Dp = 6.dp,
    val aboutMascotSize: Dp = 56.dp,
    val updateSpinnerSize: Dp = 18.dp,
    val dialogNotesMaxHeight: Dp = 180.dp,
    val dropdownElevation: Dp = 12.dp,
    val mascotXs: Dp = 28.dp,
    val mascotTimer: Dp = 38.dp,
    val mascotSm: Dp = 34.dp,
    val mascotMd: Dp = 64.dp,
    val mascotLg: Dp = 88.dp,
    val aiBannerHeight: Dp = 52.dp,
    val aiBannerElevation: Dp = 8.dp,
    val framePickerThumbSize: Dp = 84.dp,
    val chatInputMaxHeight: Dp = 132.dp,
    val tooltipDashLength: Dp = 4.dp,
    val tooltipDashGap: Dp = 3.dp,
    val tooltipStrokeWidth: Dp = 1.5.dp,
    val strawberryFloatAmplitude: Dp = 1.5.dp,
    val imeBringIntoViewExtraBottom: Dp = 72.dp,
    val freeTextIngredientsMinHeight: Dp = 112.dp,
    val loadingPhraseMinHeight: Dp = 56.dp,
    val fullscreenSparkleOrbitBonus: Dp = 10.dp,
)

@Immutable
data class ZbirkaShapes(
    val chip: Shape = CircleShape,
    val badge: Shape = RoundedCornerShape(10.dp),
    val iconControl: Shape = RoundedCornerShape(16.dp),
    val button: Shape = RoundedCornerShape(20.dp),
    val buttonLarge: Shape = RoundedCornerShape(22.dp),
    val card: Shape = RoundedCornerShape(24.dp),
    val sheetMediumTop: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    val sheetTop: Shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
)

object ZbirkaMotion {
    const val ROUTE_TRANSITION_MS = 380
    const val ROUTE_EXIT_MS = 280
    const val TAB_TRANSITION_MS = 320
    const val CONTENT_TRANSITION_MS = 340
    const val DIALOG_TRANSITION_MS = 320
    const val MICRO_TRANSITION_MS = 300
    const val THEME_TRANSITION_MS = 380
    const val SPLASH_EXIT_MS = 360
    const val SPLASH_MIN_HOLD_MS = 1050L
    const val SPLASH_LIFT_MS = 420
    const val SPLASH_TITLE_DELAY_MS = 200L
    const val SPLASH_TITLE_REVEAL_MS = 380
    const val SPLASH_SHIMMER_DELAY_MS = 480L
    const val SPLASH_SHIMMER_MS = 520
}
