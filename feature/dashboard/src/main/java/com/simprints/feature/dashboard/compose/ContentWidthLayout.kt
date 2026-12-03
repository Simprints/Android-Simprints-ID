package com.simprints.feature.dashboard.compose

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.window.core.layout.WindowSizeClass

/**
 * Width of a dashboard screen's content (handoff section 11.3, P2-D11), shared by Settings, About, Finger selection and Decline,
 * which only switch between the legacy full width and a centred column. The Main screen's `MainLayout` derives its two columns from
 * it (`mainLayoutFor`).
 */
internal enum class ContentWidthLayout {
    // Phones in portrait and landscape, medium widths: the legacy full-width content
    FullWidth,

    // Expanded windows (tablets): the content at most [DashboardDimens.contentMaxWidth] wide, centred
    Constrained,
}

/**
 * The content width for a window: constrained only when the window is at least expanded wide **and** medium tall, so a phone in
 * landscape (wider than 840dp but under 480dp tall) keeps the legacy full width. The same breakpoints switch the Main screen to two
 * columns (`mainLayoutFor`).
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
    ContentWidthLayout.Constrained -> widthIn(max = DashboardDimens.contentMaxWidth).fillMaxWidth()
}
