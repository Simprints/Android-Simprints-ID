package com.simprints.feature.dashboard.base

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.LifecycleResumeEffect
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
 * Base route, the start entry (`BaseKey`) of the dashboard Navigation 3 host (legacy destination `baseFragment`, whose Fragment keeps
 * the same redirect for the legacy layout): when the entry resumes, a signed-in user goes to the main screen ([onSignedIn]) and
 * anyone else to request login ([onSignedOut]). Both replace this entry, so it is shown only until the first resume.
 */
@Composable
internal fun BaseRoute(
    onSignedIn: () -> Unit,
    onSignedOut: () -> Unit,
    actions: BaseShellActions,
    modifier: Modifier = Modifier,
) {
    val currentIsSignedIn by rememberUpdatedState(actions.isSignedIn)
    val currentOnSignedIn by rememberUpdatedState(onSignedIn)
    val currentOnSignedOut by rememberUpdatedState(onSignedOut)

    LifecycleResumeEffect(Unit) {
        if (currentIsSignedIn()) currentOnSignedIn() else currentOnSignedOut()
        onPauseOrDispose { }
    }
    BaseScreenContent(modifier = modifier)
}

/**
 * Splash shown while [BaseRoute] (or the legacy [BaseFragment]) redirects to request login or main (fragment_base.xml). Stateless.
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
            .padding(
                start = SimTheme.spacing.medium,
                end = SimTheme.spacing.medium,
                bottom = SimTheme.spacing.medium,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(IDR.drawable.simprints_logo),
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
