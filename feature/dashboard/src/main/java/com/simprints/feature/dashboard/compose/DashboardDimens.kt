package com.simprints.feature.dashboard.compose

import androidx.compose.ui.unit.dp

/**
 * Screen-specific dimensions of the dashboard Compose screens that have no `SimTheme.spacing` token (component-token tier,
 * docs/migration/compose-theme.md). Only sizes that shape a layout and have no close token live here: other legacy paddings and
 * margins are rounded to the nearest `SimTheme.spacing` token, and icons use their drawable's intrinsic size.
 */
internal object DashboardDimens {
    // Shared content width: fragment_main.xml, fragment_sync_info.xml, fragment_logout_sync.xml `layout_constraintWidth_max`
    val contentMaxWidth = 500.dp

    // Simprints logo: fragment_base.xml (55dp wide) and fragment_request_login.xml (100dp)
    val baseLogoSize = 55.dp
    val requestLoginLogoSize = 100.dp

    // Sync info: fixed records instruction/progress block and footer line (fragment_sync_info.xml), so the button and footer
    // do not move when the sync state changes
    val syncInstructionBlockHeight = 110.dp
    val syncFooterHeight = 20.dp

    // Sync info spinners: counter rows and the "logging out" footer
    val syncSpinnerSize = 20.dp

    // Module list row: values/dimens.xml `module_item_height`
    val moduleItemHeight = 48.dp
}
