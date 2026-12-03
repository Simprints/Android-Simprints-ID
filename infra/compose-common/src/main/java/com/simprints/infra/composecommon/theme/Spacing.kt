package com.simprints.infra.composecommon.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Layout dimensions, from infra/resources/src/main/res/values/dimens.xml. */
@Immutable
data class SimSpacing(
    val extraSmall: Dp = 4.dp,
    // margin_default, chip_spacing_default
    val small: Dp = 8.dp,
    // vertical_spacing_dashboard_cards, activity_dashboard_card_space_below_title
    val cardGap: Dp = 12.dp,
    // margin_large, padding_default, activity_*_margin
    val medium: Dp = 16.dp,
    // padding_large
    val large: Dp = 24.dp,
    // margin_huge
    val extraLarge: Dp = 32.dp,
    // android:minHeight of every Widget.Simprints.Button* style
    val buttonMinHeight: Dp = 56.dp,
)

val LocalSimSpacing = staticCompositionLocalOf { SimSpacing() }
