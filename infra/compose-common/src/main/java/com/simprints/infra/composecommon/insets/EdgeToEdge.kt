package com.simprints.infra.composecommon.insets

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.simprints.infra.composecommon.theme.SimPalette

/**
 * Enables edge-to-edge with the Simprints status bar style for an Activity that hosts Compose screens.
 * Call in `onCreate` before `setContentView`, passing the module's `BuildConfig.COMPOSE_UI_ENABLED`.
 *
 * Does nothing when [enabled] is false, so the legacy XML path keeps its current window setup on API < 35
 * (API 35+ is always edge-to-edge because of targetSdk).
 */
fun ComponentActivity.enableSimEdgeToEdge(enabled: Boolean) {
    if (!enabled) return
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(SimPalette.BlueDark.toArgb()),
    )
}
