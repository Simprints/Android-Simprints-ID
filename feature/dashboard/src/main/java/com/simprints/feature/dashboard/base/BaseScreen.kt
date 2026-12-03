package com.simprints.feature.dashboard.base

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.simprints.feature.dashboard.compose.DashboardDimens
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

internal object BaseTags : TestTagScope("base") {
    val LOGO = label("logo")
}

/**
 * Splash shown while [BaseFragment] redirects to request login or main (fragment_base.xml). Stateless: the redirect stays in
 * the Fragment, shared with the legacy layout.
 *
 * The blue background fills the whole window, behind the system bars; the logo is centred inside the safe drawing area.
 * The same layout serves every window size and orientation.
 */
@Composable
internal fun BaseScreenContent(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SimTheme.colors.primary)
            .safeDrawingPadding()
            // fragment_base.xml: activity_horizontal_margin left/right, activity_vertical_margin bottom
            .padding(
                start = SimTheme.spacing.medium,
                end = SimTheme.spacing.medium,
                bottom = SimTheme.spacing.medium,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(IDR.drawable.simprints_logo),
            // Decorative (handoff section 11.4); the legacy ImageView has no description either.
            contentDescription = null,
            modifier = Modifier
                .size(DashboardDimens.baseLogoSize)
                .testTag(BaseTags.LOGO),
        )
    }
}

@SimWindowSizePreviews
@Composable
private fun BaseScreenPreview() {
    SimComposeRoot { BaseScreenContent() }
}
