package com.simprints.feature.dashboard.compose

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Compose equivalent of a negative bottom margin: the element is measured and drawn at full size but reports a height reduced
 * by [by], so the next element in a column starts [by] higher and overlaps it (the sync info status header,
 * `layout_marginBottom="-8dp"`). [by] must not be negative.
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
