package com.simprints.feature.dashboard.compose

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection

/**
 * Compose equivalent of `View.INVISIBLE`: while [hidden], [content] keeps its measured size and position but draws nothing,
 * exposes no semantics (accessibility, tests) and receives no input. Touches and drags in its area reach whatever is beneath
 * or around it (siblings drawn below, a clickable or scrollable parent), as with an invisible View; the legacy sync info screen
 * stacks invisible blocks over clickable instruction links.
 *
 * Hidden content also cannot take keyboard or D-pad focus (focus traversal and `FocusRequester.requestFocus()` skip it), and
 * content that has focus loses it when [hidden] turns true, as an invisible View does.
 *
 * Use it where the legacy layout uses `INVISIBLE`; for `GONE`, leave the element out of the composition instead.
 *
 * [modifier] may carry only layout modifiers (size, padding, alignment, weight) and the test tag, which stays on the node while
 * hidden ("present without semantics"). Backgrounds, borders, click handlers and other drawing or input modifiers belong in
 * [content]; in [modifier] they would not be hidden.
 *
 * The composition structure is the same in both states, so [content] keeps its remembered state when [hidden] toggles.
 */
@Composable
internal fun InvisibleBox(
    hidden: Boolean,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val viewConfiguration = LocalViewConfiguration.current
    val hiddenViewConfiguration = remember(viewConfiguration) { NoTouchTargetViewConfiguration(viewConfiguration) }
    var hasFocus by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    // Content that is focused when it gets hidden must not keep focus (a later Enter would still activate it).
    LaunchedEffect(hidden, hasFocus) {
        if (hidden && hasFocus) focusManager.clearFocus(force = true)
    }
    CompositionLocalProvider(LocalViewConfiguration provides if (hidden) hiddenViewConfiguration else viewConfiguration) {
        Box(
            modifier = (if (hidden) modifier.then(HiddenModifier) else modifier)
                .onFocusChanged { hasFocus = it.hasFocus }
                // While hidden, focus cannot enter the group: traversal skips it and requestFocus() on content fails.
                .then(if (hidden) HiddenFocusModifier else Modifier)
                .focusGroup(),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

private val HiddenModifier = Modifier
    .clearAndSetSemantics { }
    // A clipping layer with an empty outline draws nothing, and hit testing skips content outside a clipping layer.
    .graphicsLayer {
        clip = true
        shape = EmptyShape
    }

private val HiddenFocusModifier = Modifier.focusProperties { onEnter = { cancelFocusChange() } }

/**
 * Without a minimum touch target, hit testing cannot reach hidden content through the 48dp touch target expansion that
 * otherwise applies to small pointer-input nodes, even outside the clipping layer.
 */
private class NoTouchTargetViewConfiguration(
    base: ViewConfiguration,
) : ViewConfiguration by base {
    override val minimumTouchTargetSize: DpSize = DpSize.Zero
}

private object EmptyShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Rectangle(Rect.Zero)
}
