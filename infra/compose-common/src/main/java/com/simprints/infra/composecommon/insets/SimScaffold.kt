package com.simprints.infra.composecommon.insets

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.simprints.infra.composecommon.theme.SimTheme

/**
 * Screen-level container for Compose screens. Content receives padding for the top bar plus the safe drawing
 * insets (system bars, display cutout and IME), so nothing is drawn under system UI.
 *
 * Compose screens handle insets themselves: the Fragment shell must not call `applySystemBarInsets`.
 * A `SimTopAppBar` in [topBar] pads itself for the status bar.
 */
@Composable
fun SimScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    containerColor: Color = SimTheme.colors.background,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        containerColor = containerColor,
        contentWindowInsets = WindowInsets.safeDrawing,
        content = content,
    )
}
