package io.github.chhsiching.glmquotanotify.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The dimens of the skin (`design-tokens.md` section 5 and the `GqnDimens`
 * table at its end): the rhythm 16, 24 and 8, the control heights, and the
 * 44 dp touch targets. Heights marked "x spacing factor" in the document grow
 * with the text scale (the factor is 1 at 100 % and 1.5 at 200 %); the base
 * values here are the 100 % numbers, and the composables multiply by the
 * factor where the prototype's rule does.
 *
 * The field height stays a fixed 40 dp: the prototype's header comment says
 * inputs grow with the text scale, but its rule is `height:40px` fixed, and
 * the rules are what renders (design-tokens.md section 3, the remark).
 */
object GqnDimens {
    /** the reference device the prototype harness stands for */
    val screenWidth: Dp = 400.dp
    val screenHeight: Dp = 869.dp

    /** the prototype's drawn status bar; the app clears the real inset */
    val statusBar: Dp = 48.dp

    // the page rhythm
    val pagePaddingH: Dp = 16.dp
    val pagePaddingBottom: Dp = 24.dp

    // the head of a page: a quiet row on the page colour
    val topbarMinHeight: Dp = 44.dp
    val topbarPaddingH: Dp = 8.dp

    // buttons and ghost controls
    val iconButton: Dp = 24.dp
    val selectHeight: Dp = 32.dp
    val selectPadding: Dp = 10.dp
    val segTrackPadding: Dp = 2.dp
    val segButtonHeight: Dp = 28.dp
    val segButtonPaddingH: Dp = 12.dp

    // switch (fixed size)
    val switchWidth: Dp = 32.dp
    val switchHeight: Dp = 18.dp
    val switchThumb: Dp = 16.dp
    val switchTravel: Dp = 14.dp

    // buttons
    val buttonHeight: Dp = 44.dp
    val buttonPaddingH: Dp = 16.dp
    val buttonSmallHeight: Dp = 28.dp
    val buttonSmallPaddingH: Dp = 10.dp
    val buttonGhostHeight: Dp = 32.dp

    // text field (fixed 40, see the kdoc above)
    val fieldHeight: Dp = 40.dp
    val fieldPaddingH: Dp = 12.dp
    val fieldRadius: Dp = 8.dp
    val pasteButtonHeight: Dp = 28.dp

    // rows and lists
    val settingsRowMinHeight: Dp = 48.dp
    val settingsRowPaddingH: Dp = 16.dp
    val settingsRowPaddingV: Dp = 8.dp
    val kvRowMinHeight: Dp = 44.dp
    val listItemMinHeight: Dp = 44.dp
    val listItemPaddingH: Dp = 12.dp

    // pills
    val pillMinHeight: Dp = 20.dp
    val giftPillMinHeight: Dp = 24.dp
    val pillPaddingH: Dp = 8.dp

    // notices, banner, menu, toast
    val noticePadding: Dp = 10.dp
    val bannerPadding: Dp = 6.dp
    val menuPadding: Dp = 4.dp
    val menuItemMinHeight: Dp = 28.dp
    val toastPadding: Dp = 12.dp

    // corner radii
    val cardRadius: Dp = 12.dp
    val tileRadius: Dp = 12.dp
    val noticeRadius: Dp = 10.dp
    val overlayRadius: Dp = 16.dp
    val buttonRadius: Dp = 8.dp
    val smallRadius: Dp = 6.dp
    val segmentRadius: Dp = 999.dp

    // the grabber of a bottom sheet is a 36 x 4 pill
    val grabberSize: Dp = 36.dp

    // meters and charts
    val meterHeight: Dp = 8.dp
    val meterRadius: Dp = 999.dp
    val barMaxWidth: Dp = 24.dp
    val trendHeight: Dp = 172.dp
    val curvePlotHeight: Dp = 100.dp
    val hoursPlotHeight: Dp = 88.dp

    /** every control's reached touch target */
    val targetMin: Dp = 44.dp

    /** the press scale of a button (a list row presses at 0.98) */
    const val pressScale: Float = 0.96f
}
