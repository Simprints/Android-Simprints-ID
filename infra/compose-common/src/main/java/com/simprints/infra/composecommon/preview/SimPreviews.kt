package com.simprints.infra.composecommon.preview

import androidx.compose.ui.tooling.preview.Preview

/**
 * Window-size previews every migrated screen must provide (docs/migration/compose-ui.md §3, adaptive layout):
 * phone portrait, phone landscape and expanded (tablet) width.
 */
@Preview(name = "Phone portrait", showBackground = true, device = "spec:width=411dp,height=891dp")
@Preview(name = "Phone landscape", showBackground = true, device = "spec:width=891dp,height=411dp")
@Preview(name = "Expanded", showBackground = true, device = "spec:width=1280dp,height=800dp,dpi=240")
annotation class SimWindowSizePreviews
