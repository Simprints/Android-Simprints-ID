package com.simprints.infra.composecommon

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.fragment.app.Fragment
import com.simprints.infra.composecommon.theme.SimTheme

/**
 * Creates the Compose content view for an interop Fragment shell.
 *
 * - Disposes the composition with the Fragment's view, not the Fragment.
 * - Wraps the content in [SimTheme] (the only place screens get their theme).
 * - Exposes test tags as resource IDs so UiAutomator and Appium can find nodes by ID.
 */
fun Fragment.simComposeView(content: @Composable () -> Unit): ComposeView = ComposeView(requireContext()).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    setContent { SimComposeRoot(content = content) }
}

/** The root used by [simComposeView]; also used by previews-as-tests and screenshot tests for identical setup. */
@Composable
fun SimComposeRoot(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    SimTheme {
        Box(modifier = modifier.semantics { testTagsAsResourceId = true }) {
            content()
        }
    }
}
