package com.simprints.feature.dashboard.main

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.composecommon.theme.bold
import kotlin.math.roundToInt
import com.simprints.infra.resources.R as IDR

// fragment_main.xml `rootedDeviceError`: title `layout_constraintWidth_percent`; alert image width/height percent and vertical bias
private const val TITLE_WIDTH_FRACTION = 0.8f
private const val IMAGE_WIDTH_FRACTION = 0.5f
private const val IMAGE_HEIGHT_FRACTION = 0.33f
private const val IMAGE_VERTICAL_BIAS = 0.3f

/**
 * Rooted device overlay of the main screen (`fragment_main.xml` `rootedDeviceError`, CP-M4): red background over the whole
 * window, a bold white title (at most two lines, 80% of the width) 24dp above the alert image (50% × 33% of the overlay, 16dp
 * margin and padding, vertical bias 0.3). Positions are taken over the whole safe drawing area, toolbar included, as the legacy
 * overlay is laid out over the whole (inset) root.
 *
 * Draw it in the scaffold's content so the top app bar stays above it: the legacy `AppBarLayout` has an elevation and is drawn
 * (and touched) above the overlay, which has none (`main_rooted_device.png`). The overlay has no pointer input or click
 * semantics, so taps and drags reach the content below it (O-1, CP-M5).
 *
 * [obscuredTop] is the height of the top app bar inside the safe drawing area. The legacy layout never ran in a short window
 * (portrait lock); where the title would start under the bar (phone landscape), title and image move down together until the
 * title clears it. Portrait positions are unchanged.
 */
@Composable
internal fun RootedDeviceOverlay(
    obscuredTop: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SimTheme.extendedColors.danger)
            .testTag(MainTags.ROOTED_OVERLAY),
    ) {
        val imageMargin = SimTheme.spacing.medium
        // Title `layout_marginBottom="24dp"`
        val titleGap = SimTheme.spacing.large
        Layout(
            content = {
                Text(
                    text = stringResource(IDR.string.orchestrator_rooted_device_error_title),
                    modifier = Modifier.testTag(MainTags.ROOTED_TITLE),
                    color = SimTheme.extendedColors.textOnDark,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    style = SimTheme.typography.headlineMedium.bold(),
                )
                Image(
                    painter = painterResource(IDR.drawable.ic_alert_default),
                    // Decorative (section 11.4): the title says it
                    contentDescription = null,
                    modifier = Modifier
                        .testTag(MainTags.ROOTED_IMAGE)
                        .padding(SimTheme.spacing.medium),
                    contentScale = ContentScale.Fit,
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val imageWidth = (width * IMAGE_WIDTH_FRACTION).roundToInt()
            val imageHeight = (height * IMAGE_HEIGHT_FRACTION).roundToInt()
            val titleWidth = (width * TITLE_WIDTH_FRACTION).roundToInt()
            val title = measurables[0].measure(Constraints(minWidth = titleWidth, maxWidth = titleWidth))
            val image = measurables[1].measure(Constraints.fixed(imageWidth, imageHeight))

            // ConstraintLayout: top = margin + bias × (parent − both margins − height); the title's bottom is constrained to it
            val margin = imageMargin.roundToPx()
            val imageTop = margin + (IMAGE_VERTICAL_BIAS * (height - 2 * margin - imageHeight)).roundToInt()
            val titleTop = imageTop - titleGap.roundToPx() - title.height
            val shift = (obscuredTop.coerceAtLeast(0.dp).roundToPx() - titleTop).coerceAtLeast(0)
            layout(width, height) {
                title.place((width - titleWidth) / 2, titleTop + shift)
                image.place((width - imageWidth) / 2, imageTop + shift)
            }
        }
    }
}
