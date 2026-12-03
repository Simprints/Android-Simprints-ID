package com.simprints.infra.composecommon.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * The only theme entry point. Applied once at the Fragment/ComposeView boundary by `simComposeView { }`,
 * and in previews and tests. Never nested inside screens.
 */
@Composable
fun SimTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalSimSpacing provides SimSpacing(),
        LocalSimExtendedColors provides SimExtendedColors(),
    ) {
        MaterialTheme(
            colorScheme = SimLightColorScheme,
            typography = SimTypography,
            shapes = SimShapes,
            content = content,
        )
    }
}

/** Accessors for the Material 3 and custom tokens provided by [SimTheme]. */
object SimTheme {
    val colors: ColorScheme
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme

    val typography: Typography
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography

    val shapes: Shapes
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.shapes

    val spacing: SimSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalSimSpacing.current

    val extendedColors: SimExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSimExtendedColors.current
}
