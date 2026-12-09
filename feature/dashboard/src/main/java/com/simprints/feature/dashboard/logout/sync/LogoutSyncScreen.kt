package com.simprints.feature.dashboard.logout.sync

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.simprints.feature.dashboard.compose.DashboardDimens
import com.simprints.feature.dashboard.compose.DashboardScaffold
import com.simprints.feature.dashboard.compose.InvisibleBox
import com.simprints.feature.dashboard.compose.maxContentWidth
import com.simprints.feature.dashboard.settings.syncinfo.RecordSyncVisibleState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoContent
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPlacement
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionRecords
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.feature.dashboard.settings.syncinfo.SyncProgressInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncProgressInfoPart
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimCard
import com.simprints.infra.composecommon.components.SimTextButton
import com.simprints.infra.composecommon.components.SimTextButtonStyles
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

/** Test tags of the logout sync screen; exposed as resource IDs for Appium. */
internal object LogoutSyncTags : TestTagScope("logout_sync") {
    val TOOLBAR = label("toolbar")
    val UP_BUTTON = button("up")

    // The scrolling column (info text and sync card) above the decline button
    val CONTENT = label("content")
    val INFO = label("info")
    val SYNC_CARD = label("sync_card")

    // "Log out without sync"
    val DECLINE_BUTTON = button("decline")
}

/**
 * Content of the [LogoutSyncKey] entry. The ViewModel has no actions or effects; the effects are still observed so it keeps one
 * collector. The sync card content is the [syncInfoPanel] slot.
 */
@Composable
internal fun LogoutSyncScreen(
    onNavigateUp: () -> Unit,
    onDecline: () -> Unit,
    syncInfoPanel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LogoutSyncViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // LogoutSyncUiEffect has no subtypes: nothing to map.
    ObserveEffects(viewModel.uiEffect) { }

    LogoutSyncScreenContent(
        state = state,
        onNavigateUp = onNavigateUp,
        onDecline = onDecline,
        syncInfoPanel = syncInfoPanel,
        modifier = modifier,
    )
}

/**
 * A scrolling column (at most [DashboardDimens.contentMaxWidth] wide, centred) with the info text and the sync card, above the
 * "log out without sync" button pinned to the bottom; in landscape the column shrinks and the button stays visible.
 *
 * [LogoutSyncUiState.isLogoutWithoutSyncVisible]: `null` (no value yet) shows the button and hides the info text; `true` shows
 * both; `false` hides both. Hidden keeps the space ([InvisibleBox]).
 */
@Composable
internal fun LogoutSyncScreenContent(
    state: LogoutSyncUiState,
    onNavigateUp: () -> Unit,
    onDecline: () -> Unit,
    syncInfoPanel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLogoutWithoutSyncVisible = state.isLogoutWithoutSyncVisible
    DashboardScaffold(
        title = stringResource(IDR.string.dashboard_logout_title),
        toolbarTag = LogoutSyncTags.TOOLBAR,
        upTag = LogoutSyncTags.UP_BUTTON,
        onNavigateUp = onNavigateUp,
        containerColor = SimTheme.colors.primary,
        modifier = modifier,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .maxContentWidth()
                    .testTag(LogoutSyncTags.CONTENT)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Hidden until the state says so
                InvisibleBox(hidden = isLogoutWithoutSyncVisible != true) {
                    Text(
                        text = stringResource(IDR.string.dashboard_logout_confirmation_sync_info),
                        style = SimTheme.typography.bodyMedium,
                        color = SimTheme.extendedColors.textOnDark,
                        modifier = Modifier
                            .testTag(LogoutSyncTags.INFO)
                            .padding(horizontal = SimTheme.spacing.medium, vertical = SimTheme.spacing.small),
                    )
                }
                SimCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SimTheme.spacing.cardGap, vertical = SimTheme.spacing.small)
                        .testTag(LogoutSyncTags.SYNC_CARD),
                ) {
                    syncInfoPanel()
                }
            }
            // Shown until the state says otherwise
            InvisibleBox(
                hidden = isLogoutWithoutSyncVisible == false,
                modifier = Modifier.padding(
                    start = SimTheme.spacing.medium,
                    end = SimTheme.spacing.medium,
                    bottom = SimTheme.spacing.medium,
                ),
            ) {
                SimTextButton(
                    text = stringResource(IDR.string.dashboard_logout_confirmation_sync_decline_button),
                    onClick = onDecline,
                    style = SimTextButtonStyles.Grey,
                    modifier = Modifier.testTag(LogoutSyncTags.DECLINE_BUTTON),
                )
            }
        }
    }
}

// Previews: no value yet, sync in progress (button shown), ready to log out (button hidden), each at every window size.

@SimWindowSizePreviews
@Composable
private fun LogoutSyncScreenPreview(
    @PreviewParameter(LogoutSyncPreviewStates::class) preview: LogoutSyncPreview,
) {
    SimComposeRoot {
        LogoutSyncScreenContent(
            state = preview.state,
            onNavigateUp = {},
            onDecline = {},
            syncInfoPanel = {
                SyncInfoContent(
                    state = SyncInfoUiState(isPreLogoutUpSync = true, syncInfo = preview.syncInfo),
                    placement = SyncInfoPlacement.LogoutPanel,
                    popup = null,
                    onAction = {},
                    onPopupChange = {},
                    onOpenStandaloneSyncInfo = {},
                    actions = PreviewSyncInfoActions,
                )
            },
        )
    }
}

private class LogoutSyncPreview(
    val state: LogoutSyncUiState,
    val syncInfo: SyncInfo,
)

private class LogoutSyncPreviewStates : PreviewParameterProvider<LogoutSyncPreview> {
    override val values = sequenceOf(
        LogoutSyncPreview(LogoutSyncUiState(isLogoutWithoutSyncVisible = null), SyncInfo()),
        LogoutSyncPreview(LogoutSyncUiState(isLogoutWithoutSyncVisible = true), PreviewInProgress),
        LogoutSyncPreview(LogoutSyncUiState(isLogoutWithoutSyncVisible = false), PreviewReady),
    )
}

private val PreviewInProgress = SyncInfo(
    syncInfoSectionRecords = SyncInfoSectionRecords(
        isCounterRecordsToDownloadVisible = false,
        counterImagesToUpload = "24",
        recordSyncVisibleState = RecordSyncVisibleState.IN_PROGRESS,
        isProgressVisible = true,
        progress = SyncProgressInfo(
            progressParts = listOf(
                SyncProgressInfoPart(isPending = false, areNumbersVisible = true, currentNumber = 2, totalNumber = 3),
                SyncProgressInfoPart(isPending = true),
            ),
            progressBarPercentage = 33,
        ),
        isSyncButtonVisible = false,
        isFooterSyncInProgressVisible = true,
    ),
)

private val PreviewReady = SyncInfo(
    syncInfoSectionRecords = SyncInfoSectionRecords(
        counterTotalRecords = "1250",
        counterRecordsToUpload = "0",
        isCounterRecordsToDownloadVisible = false,
        counterImagesToUpload = "0",
        recordSyncVisibleState = RecordSyncVisibleState.NOTHING,
        isSyncButtonVisible = false,
        isFooterReadyToLogOutVisible = true,
    ),
)

private val PreviewSyncInfoActions = SyncInfoShellActions(
    onNavigateToLogin = {},
    onSelectModules = {},
    onOpenAppDetailsSettings = {},
    onOpenWirelessSettings = {},
)
