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
import androidx.compose.ui.unit.dp
import com.simprints.feature.dashboard.compose.OnResumeEffect
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

internal object BaseTags : TestTagScope("base") {
    val LOGO = label("logo")
}

/** Content of the [BaseKey] entry. The entry redirects on [onResume], which replaces this entry, so it shows only until then. */
@Composable
internal fun BaseScreen(
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnResumeEffect(onResume)
    BaseScreenContent(modifier = modifier)
}

/**
 * Splash shown while the base entry redirects. The blue background fills the whole window, behind the system bars; the logo is
 * centred inside the safe drawing area.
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
                .size(LOGO_SIZE)
                .testTag(BaseTags.LOGO),
        )
    }
}

@SimWindowSizePreviews
@Composable
private fun BaseScreenPreview() {
    SimComposeRoot { BaseScreenContent() }
}

// Simprints logo
private val LOGO_SIZE = 55.dp
