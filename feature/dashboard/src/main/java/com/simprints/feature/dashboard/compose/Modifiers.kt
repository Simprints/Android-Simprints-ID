package com.simprints.feature.dashboard.compose

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The full available width, but at most [DashboardDimens.contentMaxWidth]. The parent centres it. */
internal fun Modifier.maxContentWidth(): Modifier = this
    .widthIn(max = DashboardDimens.contentMaxWidth)
    .fillMaxWidth()

/**
 * Compose equivalent of a negative bottom margin: the element is measured and drawn at full size but reports a height reduced
 * by [by], so the next element in a column starts [by] higher and overlaps it (used by the sync info status header). [by] must
 * not be negative.
 *
 * `View.INVISIBLE` is [InvisibleBox], a composable, because it has to change `LocalViewConfiguration` for its content.
 */
internal fun Modifier.overlapNext(by: Dp): Modifier {
    require(by >= 0.dp) { "overlapNext needs a non-negative overlap, was $by" }
    return this.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val reportedHeight = maxOf(placeable.height - by.roundToPx(), constraints.minHeight)
        layout(placeable.width, reportedHeight) { placeable.place(0, 0) }
    }
}
