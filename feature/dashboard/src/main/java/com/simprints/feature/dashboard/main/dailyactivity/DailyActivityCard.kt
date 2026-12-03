package com.simprints.feature.dashboard.main.dailyactivity

import androidx.annotation.PluralsRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simprints.feature.dashboard.compose.DashboardDimens
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState.DailyActivityUi
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimCard
import com.simprints.infra.composecommon.components.SimCardTitle
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

/** Test tags of the daily activity card (handoff section 6.4); exposed as resource IDs for Appium. */
internal object DailyActivityTags : TestTagScope("daily_activity") {
    val CARD = label("card")
    val TITLE = label("title")

    // Counter columns (count and plural label merged into one node)
    val ENROLMENTS = label("enrolments")
    val IDENTIFICATIONS = label("identifications")
    val VERIFICATIONS = label("verifications")
}

/**
 * Daily activity card of the main screen (legacy `DailyActivityFragment`, nested in `fragment_main.xml`).
 *
 * Route: state is collected only while the host is STARTED, as the legacy `repeatOnLifecycle(STARTED)` collection, and `Load` is
 * sent each time the host resumes and each time the card enters composition while the host is resumed, as the legacy Fragment's
 * `onResume` (CP-D5, PC-17), in addition to the ViewModel's own `init` load. The ViewModel has no effects; they are observed so
 * that it keeps one collector (handoff section 5).
 */
@Composable
internal fun DailyActivityCard(
    modifier: Modifier = Modifier,
    viewModel: DailyActivityViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // DailyActivityUiEffect has no subtypes: nothing to map.
    ObserveEffects(viewModel.uiEffect) { }
    val load by rememberUpdatedState { viewModel.onAction(DailyActivityUiAction.Load) }
    LifecycleResumeEffect(Unit) {
        load()
        onPauseOrDispose { }
    }

    DailyActivityCardContent(state = state, modifier = modifier)
}

/**
 * The card for [state] (`fragment_dashboard_card_daily_activity.xml`). No card before the first load (XML default `gone`) or
 * without any activity today (CP-D1, PC-19). Otherwise: bold title `Activity: <currentDate>` and, 16dp below it, one column per
 * positive count (count above its plural label, CP-D2, CP-D4), with a 1dp grey divider after the enrolments and after the
 * identifications column when the state asks for it (CP-D3). The card fills the width it is given, as the legacy `match_parent`
 * card.
 *
 * Layout parity with the legacy `ConstraintLayout`: the labels and the visible dividers form a horizontal "spread" chain, so
 * the free width is shared equally before, between and after them (`Arrangement.SpaceEvenly`); each count is centred over its
 * label (see [ActivityCount]); a divider runs from the top of the counts to the bottom of the card content. The title's 12dp
 * `layout_marginBottom` has no effect in the legacy layout (the counts are constrained to the title with their own 16dp
 * `layout_marginTop`), so it is not reproduced.
 *
 * Each column is one node for accessibility (section 11.4). Nothing in the card is clickable.
 */
@Composable
internal fun DailyActivityCardContent(
    state: DailyActivityUiState,
    modifier: Modifier = Modifier,
) {
    val activity = state.activity ?: return
    if (activity.hasNoActivity) return

    SimCard(modifier = modifier.testTag(DailyActivityTags.CARD)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SimTheme.spacing.medium),
        ) {
            SimCardTitle(
                text = stringResource(IDR.string.dashboard_activity_card_activity, activity.currentDate),
                modifier = Modifier.testTag(DailyActivityTags.TITLE),
            )
            // The counts' `layout_marginTop="@dimen/margin_large"`. Dividers: `divider_dashboard_daily_activity.xml`, 1dp
            // `simprints_grey`, from the top of the counts to the bottom of the card content (the row's intrinsic height).
            Spacer(modifier = Modifier.height(SimTheme.spacing.medium))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                if (activity.hasEnrolments) {
                    ActivityCount(
                        count = activity.enrolments,
                        labelRes = IDR.plurals.dashboard_activity_card_enrolments,
                        modifier = Modifier.testTag(DailyActivityTags.ENROLMENTS),
                    )
                }
                if (activity.isEnrolmentsDividerVisible) {
                    VerticalDivider(
                        color = SimTheme.extendedColors.dividerStrong,
                        thickness = 1.dp,
                    )
                }
                if (activity.hasIdentifications) {
                    ActivityCount(
                        count = activity.identifications,
                        labelRes = IDR.plurals.dashboard_activity_card_identifications,
                        modifier = Modifier.testTag(DailyActivityTags.IDENTIFICATIONS),
                    )
                }
                if (activity.isIdentificationsDividerVisible) {
                    VerticalDivider(
                        color = SimTheme.extendedColors.dividerStrong,
                        thickness = 1.dp,
                    )
                }
                if (activity.hasVerifications) {
                    ActivityCount(
                        count = activity.verifications,
                        labelRes = IDR.plurals.dashboard_activity_card_verifications,
                        modifier = Modifier.testTag(DailyActivityTags.VERIFICATIONS),
                    )
                }
            }
        }
    }
}

/**
 * One counter column: the count (`Text.Subtitle1.Secondary`) above its plural label (`Text.Body2.Secondary`), merged into one
 * node. As in the legacy chain, only the label takes part in the spacing: the column is as wide as the label and the count is
 * centred over it, even when the count is the wider of the two.
 */
@Composable
private fun ActivityCount(
    count: Int,
    @PluralsRes labelRes: Int,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier.semantics(mergeDescendants = true) { },
        content = {
            Text(
                text = count.toString(),
                style = SimTheme.typography.titleLarge,
                color = SimTheme.extendedColors.textSecondary,
            )
            Text(
                text = pluralStringResource(labelRes, count),
                style = SimTheme.typography.bodyMedium,
                color = SimTheme.extendedColors.textSecondary,
            )
        },
    ) { measurables, constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val countPlaceable = measurables[0].measure(looseConstraints)
        val labelPlaceable = measurables[1].measure(looseConstraints)
        val width = labelPlaceable.width
        layout(width, countPlaceable.height + labelPlaceable.height) {
            countPlaceable.place((width - countPlaceable.width) / 2, 0)
            labelPlaceable.place(0, countPlaceable.height)
        }
    }
}

// Previews (section 6.3): all counts, enrolments only, identifications and verifications, at each window size, on the main
// screen's blue background.

@SimWindowSizePreviews
@Composable
private fun DailyActivityCardPreview(
    @PreviewParameter(DailyActivityPreviewStates::class) state: DailyActivityUiState,
) {
    SimComposeRoot {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SimTheme.colors.primary)
                .padding(SimTheme.spacing.cardGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DailyActivityCardContent(
                state = state,
                modifier = Modifier
                    .widthIn(max = DashboardDimens.contentMaxWidth)
                    .fillMaxWidth(),
            )
        }
    }
}

private class DailyActivityPreviewStates : PreviewParameterProvider<DailyActivityUiState> {
    private val allCounts = DailyActivityUi(enrolments = 12, identifications = 34, verifications = 5, currentDate = "Nov 15, 2022")

    override val values = sequenceOf(
        DailyActivityUiState(allCounts),
        DailyActivityUiState(allCounts.copy(identifications = 0, verifications = 0)),
        DailyActivityUiState(allCounts.copy(enrolments = 0)),
    )
}
