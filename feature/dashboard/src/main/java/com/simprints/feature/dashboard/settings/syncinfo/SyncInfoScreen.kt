package com.simprints.feature.dashboard.settings.syncinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.simprints.feature.dashboard.compose.DashboardDimens
import com.simprints.feature.dashboard.compose.DashboardScaffold
import com.simprints.feature.dashboard.settings.syncinfo.modulecount.ModuleCount
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimCard
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.theme.SimTheme
import kotlinx.coroutines.flow.emptyFlow
import com.simprints.infra.resources.R as IDR

/**
 * Standalone sync info screen (destination `syncInfoFragment`, Settings > Sync information and the main card's "Details" link).
 *
 * Route: the entry owns [viewModel] (it sends `HostAttached` and forwards the module selection and login results). State and
 * effects are collected only while the entry is STARTED, as the legacy Fragment did, so the ViewModel's stop timeout and
 * initial-sync re-check run on the same returns (CP-S18, O-11). The info popup is saved across configuration changes (P2-D6).
 */
@Composable
internal fun SyncInfoScreen(
    viewModel: SyncInfoViewModel,
    config: SyncInfoFragmentConfig,
    onNavigateUp: () -> Unit,
    actions: SyncInfoShellActions,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            is SyncInfoUiEffect.NavigateToLogin -> actions.onNavigateToLogin(effect.params)
        }
    }
    var popup by rememberSaveable { mutableStateOf<SyncInfoPopup?>(null) }

    SyncInfoScreenContent(
        state = state,
        config = config,
        popup = popup,
        onAction = viewModel::onAction,
        onPopupChange = { popup = it },
        onNavigateUp = onNavigateUp,
        actions = actions,
        modifier = modifier,
    )
}

/**
 * Sync info embedded in a host card (main screen sync card, logout panel; [config] from [SyncInfoHostConfigs]): no scaffold, no
 * scroll and no insets, the host provides them. Same collection and popup handling as [SyncInfoScreen].
 */
@Composable
internal fun SyncInfoPanel(
    viewModel: SyncInfoViewModel,
    config: SyncInfoFragmentConfig,
    onOpenStandaloneSyncInfo: () -> Unit,
    actions: SyncInfoShellActions,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ObserveEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            is SyncInfoUiEffect.NavigateToLogin -> actions.onNavigateToLogin(effect.params)
        }
    }
    var popup by rememberSaveable { mutableStateOf<SyncInfoPopup?>(null) }

    SyncInfoContent(
        state = state,
        config = config,
        popup = popup,
        onAction = viewModel::onAction,
        onPopupChange = { popup = it },
        onOpenStandaloneSyncInfo = onOpenStandaloneSyncInfo,
        actions = actions,
        modifier = modifier,
    )
}

/**
 * The standalone screen layout for the shell's resolved [config] (the standalone destination has no container, so
 * `SyncInfoHostConfigs.Standalone`): blue toolbar with up, off-white background, and the sync info column (at most
 * [DashboardDimens.contentMaxWidth] wide, centred) scrolling inside the safe drawing area (section 11.2). The same layout serves
 * every window size; the column only scrolls when it does not fit (section 11.3).
 */
@Composable
internal fun SyncInfoScreenContent(
    state: SyncInfoUiState,
    config: SyncInfoFragmentConfig,
    popup: SyncInfoPopup?,
    onAction: (SyncInfoUiAction) -> Unit,
    onPopupChange: (SyncInfoPopup?) -> Unit,
    onNavigateUp: () -> Unit,
    actions: SyncInfoShellActions,
    modifier: Modifier = Modifier,
) {
    DashboardScaffold(
        title = stringResource(IDR.string.sync_info_title),
        toolbarTag = SyncInfoTags.TOOLBAR,
        upTag = SyncInfoTags.UP_BUTTON,
        onNavigateUp = onNavigateUp,
        containerColor = SimTheme.extendedColors.neutral,
        modifier = modifier,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SyncInfoContent(
                state = state,
                config = config,
                popup = popup,
                onAction = onAction,
                onPopupChange = onPopupChange,
                // The standalone layout has no details link (the Standalone configuration hides it)
                onOpenStandaloneSyncInfo = {},
                actions = actions,
                modifier = Modifier.widthIn(max = DashboardDimens.contentMaxWidth),
            )
        }
    }
}

// Previews (section 6.3): every reference state of the standalone screen at each window size, and the two embedded panels.

@SimWindowSizePreviews
@Composable
private fun SyncInfoScreenPreview(
    @PreviewParameter(SyncInfoPreviewStates::class) syncInfo: SyncInfo,
) {
    SimComposeRoot {
        SyncInfoScreenContent(
            state = SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = syncInfo),
            config = SyncInfoHostConfigs.Standalone,
            popup = null,
            onAction = {},
            onPopupChange = {},
            onNavigateUp = {},
            actions = PreviewActions,
        )
    }
}

@SimWindowSizePreviews
@Composable
private fun SyncInfoScreenPopupPreview() {
    SimComposeRoot {
        SyncInfoScreenContent(
            state = SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = PreviewIdle),
            config = SyncInfoHostConfigs.Standalone,
            popup = SyncInfoPopup.RecordsInfo,
            onAction = {},
            onPopupChange = {},
            onNavigateUp = {},
            actions = PreviewActions,
        )
    }
}

@SimWindowSizePreviews
@Composable
private fun SyncInfoMainCardPreview(
    @PreviewParameter(SyncInfoPreviewStates::class) syncInfo: SyncInfo,
) {
    SyncInfoPanelPreview(config = SyncInfoHostConfigs.MainCard, syncInfo = syncInfo)
}

@SimWindowSizePreviews
@Composable
private fun SyncInfoLogoutPanelPreview(
    @PreviewParameter(SyncInfoPreviewStates::class) syncInfo: SyncInfo,
) {
    SyncInfoPanelPreview(config = SyncInfoHostConfigs.LogoutPanel, syncInfo = syncInfo)
}

// The panel in a card on the host's blue background, as fragment_main.xml and fragment_logout_sync.xml show it.
@Composable
private fun SyncInfoPanelPreview(
    config: SyncInfoFragmentConfig,
    syncInfo: SyncInfo,
) {
    SimComposeRoot {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SimTheme.colors.primary)
                .padding(SimTheme.spacing.cardGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SimCard(
                modifier = Modifier
                    .widthIn(max = DashboardDimens.contentMaxWidth)
                    .fillMaxWidth(),
            ) {
                SyncInfoContent(
                    state = SyncInfoUiState(isPreLogoutUpSync = config.isSyncInfoLogoutOnComplete, syncInfo = syncInfo),
                    config = config,
                    popup = null,
                    onAction = {},
                    onPopupChange = {},
                    onOpenStandaloneSyncInfo = {},
                    actions = PreviewActions,
                )
            }
        }
    }
}

private val PreviewActions = SyncInfoShellActions(
    onNavigateToLogin = {},
    onSelectModules = {},
    onOpenAppDetailsSettings = {},
    onOpenWirelessSettings = {},
    results = emptyFlow(),
)

private val PreviewRecordsIdle = SyncInfoSectionRecords(
    counterTotalRecords = "1250",
    counterRecordsToUpload = "3",
    counterRecordsToDownload = "12",
    counterImagesToUpload = "24",
    recordSyncVisibleState = RecordSyncVisibleState.ON_STANDBY,
    isSyncButtonVisible = true,
    isSyncButtonEnabled = true,
    isFooterSyncInProgressVisible = false,
    isFooterLastSyncTimeVisible = true,
    footerLastSyncMinutesAgo = "5 minutes ago",
)

private val PreviewImagesIdle = SyncInfoSectionImages(
    counterImagesToUpload = "0",
    isInstructionDefaultVisible = true,
    isSyncButtonEnabled = true,
    isFooterLastSyncTimeVisible = true,
    footerLastSyncMinutesAgo = "5 minutes ago",
)

private val PreviewIdle = SyncInfo(
    isImageSyncSectionVisible = true,
    syncInfoSectionRecords = PreviewRecordsIdle,
    syncInfoSectionImages = PreviewImagesIdle,
    syncInfoSectionModules = SyncInfoSectionModules(
        isSectionAvailable = true,
        moduleCounts = listOf(
            ModuleCount(name = "", count = 1250),
            ModuleCount(name = "Nairobi North", count = 640),
            ModuleCount(name = "Nairobi South", count = 410),
            ModuleCount(name = "Kisumu", count = 200),
        ),
    ),
)

private val PreviewProgress = SyncProgressInfo(
    progressParts = listOf(SyncProgressInfoPart(isPending = false, areNumbersVisible = true, currentNumber = 45, totalNumber = 120)),
    progressBarPercentage = 38,
)

// The states of the legacy reference screenshots (sync_info_*.png): loading, idle, records in progress, re-login, error, offline,
// CommCare permission, no modules, images pending, images in progress (the module list shows in the idle state).
private class SyncInfoPreviewStates : PreviewParameterProvider<SyncInfo> {
    override val values = sequenceOf(
        SyncInfo(isConfigurationLoadingProgressBarVisible = true),
        PreviewIdle,
        PreviewIdle.copy(
            syncInfoSectionRecords = SyncInfoSectionRecords(
                recordSyncVisibleState = RecordSyncVisibleState.IN_PROGRESS,
                isProgressVisible = true,
                progress = PreviewProgress,
                isSyncButtonVisible = true,
                isFooterSyncInProgressVisible = true,
            ),
        ),
        PreviewIdle.copy(
            isLoginPromptSectionVisible = true,
            syncInfoSectionRecords = PreviewRecordsIdle.copy(
                recordSyncVisibleState = RecordSyncVisibleState.ERROR,
                isSyncButtonForRetry = true,
            ),
        ),
        PreviewIdle.copy(
            syncInfoSectionRecords = PreviewRecordsIdle.copy(
                recordSyncVisibleState = RecordSyncVisibleState.ERROR,
                isSyncButtonForRetry = true,
                isFooterSyncIncompleteVisible = true,
                isFooterLastSyncTimeVisible = false,
            ),
        ),
        PreviewIdle.copy(
            syncInfoSectionRecords = PreviewRecordsIdle.copy(
                recordSyncVisibleState = RecordSyncVisibleState.OFFLINE_ERROR,
                isSyncButtonEnabled = false,
            ),
            syncInfoSectionImages = PreviewImagesIdle.copy(
                isInstructionDefaultVisible = false,
                isInstructionOfflineVisible = true,
                isSyncButtonEnabled = false,
            ),
        ),
        PreviewIdle.copy(
            syncInfoSectionRecords = PreviewRecordsIdle.copy(recordSyncVisibleState = RecordSyncVisibleState.COMM_CARE_ERROR),
        ),
        PreviewIdle.copy(
            syncInfoSectionRecords = PreviewRecordsIdle.copy(recordSyncVisibleState = RecordSyncVisibleState.NO_MODULES_ERROR),
            syncInfoSectionModules = SyncInfoSectionModules(isSectionAvailable = true),
        ),
        PreviewIdle.copy(syncInfoSectionImages = PreviewImagesIdle.copy(counterImagesToUpload = "24")),
        PreviewIdle.copy(
            syncInfoSectionImages = SyncInfoSectionImages(
                isProgressVisible = true,
                progress = PreviewProgress,
                isSyncButtonEnabled = true,
            ),
        ),
        SyncInfo(
            syncInfoSectionRecords = SyncInfoSectionRecords(
                counterTotalRecords = "1250",
                counterRecordsToUpload = "0",
                isCounterRecordsToDownloadVisible = false,
                counterImagesToUpload = "0",
                isFooterSyncInProgressVisible = false,
                isFooterReadyToLogOutVisible = true,
            ),
        ),
    )
}
