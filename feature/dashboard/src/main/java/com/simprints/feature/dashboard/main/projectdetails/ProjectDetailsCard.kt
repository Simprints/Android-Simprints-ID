package com.simprints.feature.dashboard.main.projectdetails

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simprints.feature.dashboard.compose.DashboardDimens
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimCard
import com.simprints.infra.composecommon.components.SimCardTitle
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

/** Test tags of the project details card (handoff section 6.4); exposed as resource IDs for Appium. */
internal object ProjectDetailsTags : TestTagScope("project_details") {
    val CARD = label("card")
    val TITLE = label("title")
    val CURRENT_USER = label("current_user")
    val SCANNER_USED = label("scanner_used")
}

/**
 * Project details card of the main screen (legacy `ProjectDetailsFragment`, nested in `fragment_main.xml`).
 *
 * Route: state is collected only while the host is STARTED, as the legacy `repeatOnLifecycle(STARTED)` collection, and `Load` is
 * sent each time the host resumes and each time the card enters composition while the host is resumed, as the legacy Fragment's
 * `onResume` (CP-P4, PC-17), in addition to the ViewModel's own `init` load. The ViewModel has no effects; they are observed so
 * that it keeps one collector (handoff section 5).
 */
@Composable
internal fun ProjectDetailsCard(
    modifier: Modifier = Modifier,
    viewModel: ProjectDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // ProjectDetailsUiEffect has no subtypes: nothing to map.
    ObserveEffects(viewModel.uiEffect) { }
    val load by rememberUpdatedState { viewModel.onAction(ProjectDetailsUiAction.Load) }
    LifecycleResumeEffect(Unit) {
        load()
        onPauseOrDispose { }
    }

    ProjectDetailsCardContent(state = state, modifier = modifier)
}

/**
 * The card for [state] (`fragment_dashboard_card_project_details.xml`): bold title, `Current user: <lastUser>` and, 6dp below,
 * `Scanner used: <lastScanner>` when there is a scanner (CP-P3); 14dp inner margin and 12dp below the title. The card fills the
 * width it is given, as the legacy `match_parent` card.
 *
 * - `isLoaded == null` (no load finished yet): the XML default, a card with three empty lines (CP-P1, D-3).
 * - `isLoaded == false`: no card. Legacy hides only the card's content and leaves a zero-height card (O-13, CP-P2).
 *
 * The lines are separate nodes for accessibility, as the legacy `TextView`s (section 11.4). Nothing in the card is clickable.
 */
@Composable
internal fun ProjectDetailsCardContent(
    state: ProjectDetailsUiState,
    modifier: Modifier = Modifier,
) {
    if (state.isLoaded == false) return
    val isLoaded = state.isLoaded == true

    SimCard(modifier = modifier.testTag(ProjectDetailsTags.CARD)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SimTheme.spacing.medium),
        ) {
            SimCardTitle(
                text = state.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(ProjectDetailsTags.TITLE),
            )
            // `activity_dashboard_card_space_below_title`
            Spacer(modifier = Modifier.height(SimTheme.spacing.cardGap))
            ProjectDetailsLine(
                text = if (isLoaded) stringResource(IDR.string.dashboard_project_card_current_user, state.lastUser) else "",
                modifier = Modifier.testTag(ProjectDetailsTags.CURRENT_USER),
            )
            // Not loaded yet: the scanner line keeps its XML default (visible, empty). Loaded: shown only with a scanner (GONE).
            if (!isLoaded || state.lastScanner.isNotEmpty()) {
                Spacer(modifier = Modifier.height(SimTheme.spacing.small))
                ProjectDetailsLine(
                    text = if (isLoaded) stringResource(IDR.string.dashboard_project_card_scanner_used, state.lastScanner) else "",
                    modifier = Modifier.testTag(ProjectDetailsTags.SCANNER_USED),
                )
            }
        }
    }
}

// `Text.Body2.Secondary`, `match_parent` width.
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

// Previews (section 6.3): not loaded, loaded and no scanner, at each window size, on the main screen's blue background.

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
                modifier = Modifier
                    .widthIn(max = DashboardDimens.contentMaxWidth)
                    .fillMaxWidth(),
            )
        }
    }
}

private class ProjectDetailsPreviewStates : PreviewParameterProvider<ProjectDetailsUiState> {
    private val loaded = ProjectDetailsUiState(
        isLoaded = true,
        title = "Maternal Health Kenya",
        lastUser = "field.worker.01",
        lastScanner = "SP424242",
    )

    override val values = sequenceOf(
        ProjectDetailsUiState(),
        loaded,
        loaded.copy(lastScanner = ""),
    )
}
