package com.simprints.infra.composecommon.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// From infra/resources/src/main/res/values/styles-shape.xml.
internal val SimShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    // Shape.Simprints.SmallComponent: buttons, chips, text fields
    small = RoundedCornerShape(4.dp),
    // Shape.Simprints.MediumComponent: cards, dialogs
    medium = RoundedCornerShape(8.dp),
    // Shape.Simprints.LargeComponent: bottom sheets, navigation drawers
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(12.dp),
)
