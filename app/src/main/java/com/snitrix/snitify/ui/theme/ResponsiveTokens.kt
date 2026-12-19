package com.snitrix.snitify.ui.theme

import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared responsive dimensions and minimum sizes for Snitify.
 * Prefer `heightIn(min = ...)` / `widthIn(min = ...)` with these tokens over fixed
 * `.height(...)` / `.width(...)` on text-bearing controls so UI adapts cleanly across
 * screen sizes, display scaling, OEM font metrics, and accessibility font scaling.
 */
object AppDimens {
    val TopBarMinHeight: Dp = 56.dp
    val PlayerTopBarMinHeight: Dp = 52.dp
    val SearchPillMinHeight: Dp = 48.dp
    val CompactSearchPillMinHeight: Dp = 38.dp
    val LibrarySearchFieldMinHeight: Dp = 40.dp
    val FilterChipMinHeight: Dp = 34.dp
    val HomeFilterChipMinHeight: Dp = 36.dp
    val ButtonMinHeight: Dp = 48.dp
    val PrimaryCtaMinHeight: Dp = 52.dp
    val CompactButtonMinHeight: Dp = 38.dp
    val DockMinHeight: Dp = 62.dp
    val MiniPlayerMinHeight: Dp = 62.dp
    val TouchTargetMin: Dp = 48.dp
    val SheetHorizontalPadding: Dp = 20.dp
    val SheetBottomPadding: Dp = 16.dp
    val DialogMaxWidth: Dp = 420.dp
    val QuickActionCardMinHeight: Dp = 96.dp
    val LanguageCardMinHeight: Dp = 84.dp

    // Adaptive grid minimum cell widths — preserve 2-col/3-col on standard phones
    // while adapting gracefully on narrow (~320dp), large-display-scale, and tablet/foldable screens.
    val LibraryGridMinCellWidth: Dp = 148.dp
    val ArtistGridMinCellWidth: Dp = 100.dp
    val LanguageGridMinCellWidth: Dp = 148.dp
}

/**
 * Standard modifier for scrollable ModalBottomSheet content that properly respects
 * system navigation bars (both gesture and 3-button modes), compact/landscape heights,
 * and accessibility font scaling.
 */
@Composable
fun Modifier.responsiveSheetContent(
    horizontalPadding: Dp = AppDimens.SheetHorizontalPadding,
    bottomPadding: Dp = AppDimens.SheetBottomPadding,
    includeImePadding: Boolean = false
): Modifier {
    val base = this
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
    return (if (includeImePadding) base.imePadding() else base)
        .padding(horizontal = horizontalPadding)
        .padding(bottom = bottomPadding)
}
