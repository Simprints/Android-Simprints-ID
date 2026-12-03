package com.simprints.infra.composecommon.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.simprints.infra.composecommon.theme.SimTheme

/** Linear progress styles (`Widget.Simprints.LinearProgressIndicator`, `.Blue`, `.Blue.Large`, `.White`). */
@Immutable
data class SimLinearProgressStyle(
    val color: Color,
    val trackColor: Color,
    val thickness: Dp = 4.dp,
    val cornerRadius: Dp = 0.dp,
)

object SimLinearProgressStyles {
    val Default: SimLinearProgressStyle
        @Composable @ReadOnlyComposable
        get() = SimLinearProgressStyle(SimTheme.extendedColors.interactive, SimTheme.extendedColors.interactive.copy(alpha = TRACK_ALPHA))

    val Blue: SimLinearProgressStyle
        @Composable @ReadOnlyComposable
        get() = SimLinearProgressStyle(SimTheme.colors.primary, SimTheme.colors.primary.copy(alpha = TRACK_ALPHA))

    val BlueLarge: SimLinearProgressStyle
        @Composable @ReadOnlyComposable
        get() = Blue.copy(thickness = 16.dp, cornerRadius = 8.dp)

    val White: SimLinearProgressStyle
        @Composable @ReadOnlyComposable
        get() = SimLinearProgressStyle(SimTheme.extendedColors.textOnDark, SimTheme.extendedColors.textOnDark.copy(alpha = TRACK_ALPHA))

    // Material 2 linear indicators draw the track as the indicator colour at disabled alpha.
    private const val TRACK_ALPHA = 0.24f
}

/**
 * Linear progress. Pass [progress] for a determinate indicator, `null` for indeterminate.
 * [pulse] reproduces `View.setPulseAnimation` (alpha 1 → 0.6 → 0.3, reversing).
 *
 * The determinate bar is drawn as the MDC `LinearProgressIndicator` of the legacy styles: the track over the full width and the
 * indicator from the start to exactly `progress × width`, its corners rounded with the style's corner radius, without a gap or a
 * stop dot. (Material 3's indicator with a round cap draws the cap past `progress × width`, half the thickness too long.)
 */
@Composable
fun SimLinearProgress(
    progress: (() -> Float)?,
    modifier: Modifier = Modifier,
    style: SimLinearProgressStyle = SimLinearProgressStyles.Default,
    pulse: Boolean = false,
) {
    val shape = RoundedCornerShape(style.cornerRadius)
    val indicatorModifier = modifier
        .fillMaxWidth()
        .height(style.thickness)
        .clip(shape)
        .then(if (pulse) Modifier.alpha(pulseAlpha()) else Modifier)
    val cap = if (style.cornerRadius > 0.dp) StrokeCap.Round else StrokeCap.Butt

    if (progress != null) {
        val coercedProgress = { progress().coerceIn(0f, 1f) }
        Canvas(
            modifier = indicatorModifier.semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(coercedProgress(), 0f..1f)
            },
        ) {
            drawLegacyDeterminateIndicator(
                progress = coercedProgress(),
                color = style.color,
                trackColor = style.trackColor,
                cornerRadius = style.cornerRadius.toPx(),
            )
        }
    } else {
        LinearProgressIndicator(
            modifier = indicatorModifier,
            color = style.color,
            trackColor = style.trackColor,
            strokeCap = cap,
            gapSize = 0.dp,
        )
    }
}

// MDC `LinearDrawingDelegate` for a determinate indicator without a track gap or a stop indicator: the track over the whole bar,
// then the indicator from the start to `progress × width` (the bar itself is clipped to the style's rounded shape).
private fun DrawScope.drawLegacyDeterminateIndicator(
    progress: Float,
    color: Color,
    trackColor: Color,
    cornerRadius: Float,
) {
    drawRect(color = trackColor)
    val indicatorWidth = size.width * progress
    if (indicatorWidth > 0f) {
        // `indicatorDirectionLinear = startToEnd`: from the right edge in RTL
        val left = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - indicatorWidth
        drawRoundRect(
            color = color,
            topLeft = Offset(left, 0f),
            size = Size(indicatorWidth, size.height),
            cornerRadius = CornerRadius(cornerRadius.coerceAtMost(indicatorWidth / 2)),
        )
    }
}

@Composable
private fun pulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = PULSE_DURATION_MILLIS
                0.6f at PULSE_DURATION_MILLIS / 2 using LinearEasing
            },
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )
    return alpha
}

private const val PULSE_DURATION_MILLIS = 1000

/** Indeterminate circular progress, orange like `Widget.Simprints.CircularProgressIndicator`. */
@Composable
fun SimCircularProgress(
    modifier: Modifier = Modifier,
    color: Color = SimTheme.extendedColors.interactive,
) {
    CircularProgressIndicator(modifier = modifier, color = color)
}
