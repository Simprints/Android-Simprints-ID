package com.simprints.feature.dashboard.compose

import android.app.Activity
import android.os.Looper
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.robolectric.Shadows.shadowOf
import kotlin.math.roundToInt

/** Pixel 5 status bar and three-button navigation bar heights, for tests that simulate system bars. */
internal val TEST_STATUS_BAR_HEIGHT = 24.dp
internal val TEST_NAVIGATION_BAR_HEIGHT = 48.dp

/**
 * Robolectric reports no system bars (all insets are zero), so inset handling is invisible in tests. This lays the window out
 * edge-to-edge (as API 35+ and `enableSimEdgeToEdge` do) and dispatches a status bar and a navigation bar of the given heights
 * to it, as the platform would. Call it after the content view is attached; the insets stay until the next dispatch.
 */
internal fun Activity.simulateSystemBars(
    statusBar: Dp = TEST_STATUS_BAR_HEIGHT,
    navigationBar: Dp = TEST_NAVIGATION_BAR_HEIGHT,
) {
    val density = resources.displayMetrics.density
    WindowCompat.setDecorFitsSystemWindows(window, false)
    // Let the layout pass that applies the window's own (empty) insets run first, so it cannot overwrite the bars below.
    shadowOf(Looper.getMainLooper()).idle()
    val insets = WindowInsetsCompat
        .Builder()
        .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (statusBar.value * density).roundToInt(), 0, 0))
        .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (navigationBar.value * density).roundToInt()))
        .build()
    ViewCompat.dispatchApplyWindowInsets(window.decorView, insets)
}
