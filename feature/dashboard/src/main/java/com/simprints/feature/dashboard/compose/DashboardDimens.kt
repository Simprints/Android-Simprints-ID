package com.simprints.feature.dashboard.compose

import androidx.compose.ui.unit.dp

/**
 * Dimensions shared by several dashboard screens that have no close `SimTheme.spacing` token (component-token tier,
 * docs/migration/compose-theme.md). Sizes used by one screen only live next to their use.
 */
internal object DashboardDimens {
    // Maximum content width of the main, request login, sync info and logout sync screens
    val contentMaxWidth = 500.dp
}
