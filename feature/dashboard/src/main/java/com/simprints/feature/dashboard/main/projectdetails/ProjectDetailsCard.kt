package com.simprints.feature.dashboard.main.projectdetails

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simprints.feature.dashboard.compose.OnResumeEffect
import com.simprints.feature.dashboard.compose.maxContentWidth
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimCard
import com.simprints.infra.composecommon.components.SimCardTitle
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

/** Test tags of the project details card; exposed as resource IDs for Appium. */
internal object ProjectDetailsTags : TestTagScope("project_details") {
    val CARD = label("card")
    val TITLE = label("title")
    val CURRENT_USER = label("current_user")
    val SCANNER_USED = label("scanner_used")
}

/**
 * Project details card of the main screen. `Load` is sent each time the host resumes and each time the card enters composition
 * while the host is resumed; this is the only load trigger, so the first display loads once.
 */
@Composable
internal fun ProjectDetailsCard(
    modifier: Modifier = Modifier,
    viewModel: ProjectDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // ProjectDetailsUiEffect has no subtypes: nothing to map.
    ObserveEffects(viewModel.uiEffect) { }
    OnResumeEffect { viewModel.onAction(ProjectDetailsUiAction.Load) }

    ProjectDetailsCardContent(state = state, modifier = modifier)
}

/**
 * Title, current user and, when there is one, the scanner used.
 *
 * - [ProjectDetailsUiState.NotLoaded]: a card with three empty lines.
 * - [ProjectDetailsUiState.Hidden]: no card.
 */
@Composable
internal fun ProjectDetailsCardContent(
    state: ProjectDetailsUiState,
    modifier: Modifier = Modifier,
) {
    val loaded = when (state) {
        ProjectDetailsUiState.Hidden -> return
        ProjectDetailsUiState.NotLoaded -> null
        is ProjectDetailsUiState.Loaded -> state
    }

    SimCard(modifier = modifier.testTag(ProjectDetailsTags.CARD)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SimTheme.spacing.medium),
        ) {
            SimCardTitle(
                text = loaded?.title.orEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ProjectDetailsTags.TITLE),
            )
            Spacer(modifier = Modifier.height(SimTheme.spacing.cardGap))
            ProjectDetailsLine(
                text = loaded?.let { stringResource(IDR.string.dashboard_project_card_current_user, it.lastUser) }.orEmpty(),
                modifier = Modifier.testTag(ProjectDetailsTags.CURRENT_USER),
            )
            // Not loaded yet: the scanner line is shown empty. Loaded: shown only with a scanner.
            if (loaded == null || loaded.lastScanner.isNotEmpty()) {
                Spacer(modifier = Modifier.height(SimTheme.spacing.small))
                ProjectDetailsLine(
                    text = loaded?.let { stringResource(IDR.string.dashboard_project_card_scanner_used, it.lastScanner) }.orEmpty(),
                    modifier = Modifier.testTag(ProjectDetailsTags.SCANNER_USED),
                )
            }
        }
    }
}

@Composable
private fun ProjectDetailsLine(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth(),
        style = SimTheme.typography.bodyMedium,
        color = SimTheme.extendedColors.textSecondary,
    )
}

// Previews: not loaded, loaded and no scanner, at each window size, on the main screen's blue background.

@SimWindowSizePreviews
@Composable
private fun ProjectDetailsCardPreview(
    @PreviewParameter(ProjectDetailsPreviewStates::class) state: ProjectDetailsUiState,
) {
    SimComposeRoot {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SimTheme.colors.primary)
                .padding(SimTheme.spacing.cardGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProjectDetailsCardContent(
                state = state,
                modifier = Modifier.maxContentWidth(),
            )
        }
    }
}

private class ProjectDetailsPreviewStates : PreviewParameterProvider<ProjectDetailsUiState> {
    private val loaded = ProjectDetailsUiState.Loaded(
        title = "Maternal Health Kenya",
        lastUser = "field.worker.01",
        lastScanner = "SP424242",
    )

    override val values = sequenceOf(
        ProjectDetailsUiState.NotLoaded,
        loaded,
        loaded.copy(lastScanner = ""),
    )
}
