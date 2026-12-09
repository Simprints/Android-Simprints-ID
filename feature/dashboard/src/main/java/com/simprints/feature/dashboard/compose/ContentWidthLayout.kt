package com.simprints.feature.dashboard.compose

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.window.core.layout.WindowSizeClass

/**
 * Width of a dashboard screen's content: full width or a centred column. On the Main screen, [Constrained] is the two-column
 * layout.
 */
internal enum class ContentWidthLayout {
    // Phones in portrait and landscape, medium widths
    FullWidth,

    // Expanded windows (tablets): the content at most [DashboardDimens.contentMaxWidth] wide, centred
    Constrained,
}

/**
 * Constrained only when the window is at least expanded wide **and** medium tall, so a phone in landscape (wider than 840dp but
 * under 480dp tall) keeps the full width.
 */
internal fun contentWidthLayoutFor(windowSizeClass: WindowSizeClass): ContentWidthLayout = if (
    windowSizeClass.isAtLeastBreakpoint(
        widthDpBreakpoint = WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
        heightDpBreakpoint = WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND,
    )
) {
    ContentWidthLayout.Constrained
} else {
    ContentWidthLayout.FullWidth
}

/** The width of a content element for [layout]: the full width, or at most [DashboardDimens.contentMaxWidth] (centred by the parent). */
internal fun Modifier.contentWidth(layout: ContentWidthLayout): Modifier = when (layout) {
    ContentWidthLayout.FullWidth -> fillMaxWidth()
    ContentWidthLayout.Constrained -> maxContentWidth()
}
