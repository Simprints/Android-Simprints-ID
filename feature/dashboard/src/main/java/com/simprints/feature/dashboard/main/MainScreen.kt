package com.simprints.feature.dashboard.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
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
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.feature.dashboard.compose.maxContentWidth
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityCard
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityCardContent
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsCard
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsCardContent
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.settings.syncinfo.RecordSyncVisibleState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoContent
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPlacement
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoSectionRecords
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiState
import com.simprints.infra.composecommon.ObserveEffects
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.composecommon.components.SimCard
import com.simprints.infra.composecommon.components.SimMenuAction
import com.simprints.infra.composecommon.components.SimTopAppBar
import com.simprints.infra.composecommon.insets.SimScaffold
import com.simprints.infra.composecommon.preview.SimWindowSizePreviews
import com.simprints.infra.composecommon.testtag.TestTagScope
import com.simprints.infra.composecommon.theme.SimTheme
import com.simprints.infra.resources.R as IDR

/** Test tags of the main screen; exposed as resource IDs for Appium. */
internal object MainTags : TestTagScope("main") {
    val TOOLBAR = label("toolbar")

    // Overflow button and its entries; the menu exposes the entries' tags as resource IDs itself (own window)
    val MENU_BUTTON = button("menu")
    val PRIVACY_BUTTON = button("privacy")
    val SETTINGS_BUTTON = button("settings")

    // The scrolling card column (in the two-column layout: the scrolling container of both columns)
    val CARDS = label("cards")
    val SYNC_CARD = label("sync_card")
    val ROOTED_OVERLAY = label("rooted_overlay")
    val ROOTED_TITLE = label("rooted_title")
    val ROOTED_IMAGE = label("rooted_image")
}

/**
 * Content of the [MainKey] entry. The ViewModel loads in its `init`; it has no effects, which are still observed so it keeps one
 * collector. The project details and daily activity cards get their own ViewModels from the same entry; the sync card content is
 * the [syncInfoPanel] slot.
 */
@Composable
internal fun MainScreen(
    onOpenSettings: () -> Unit,
    actions: MainShellActions,
    syncInfoPanel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // MainUiEffect has no subtypes: nothing to map.
    ObserveEffects(viewModel.uiEffect) { }

    MainScreenContent(
        state = state,
        layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
        onPrivacyNotice = actions.onPrivacyNotice,
        onOpenSettings = onOpenSettings,
        projectDetailsCard = { ProjectDetailsCard() },
        syncInfoPanel = syncInfoPanel,
        dailyActivityCard = { DailyActivityCard() },
        modifier = modifier,
    )
}

/**
 * The toolbar with the overflow menu, and the project details, sync and daily activity cards.
 *
 * - [layout]: one column of cards, or two columns when the content width is constrained (expanded windows).
 * - Privacy notice is in the menu unless consent is known not to be required (`isConsentRequired == false`), so it is shown
 *   before the first load.
 * - The 12dp gaps between cards belong to this layout, not to the cards, so they stay when a card renders nothing (kept from the
 *   previous implementation).
 * - The rooted device overlay covers the cards while [MainUiState.isRootedDeviceDetected]; the toolbar stays above it.
 */
@Composable
internal fun MainScreenContent(
    state: MainUiState,
    layout: ContentWidthLayout,
    onPrivacyNotice: () -> Unit,
    onOpenSettings: () -> Unit,
    projectDetailsCard: @Composable () -> Unit,
    syncInfoPanel: @Composable () -> Unit,
    dailyActivityCard: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val privacyNotice = stringResource(IDR.string.dashboard_menu_privacy_notice)
    val settings = stringResource(IDR.string.dashboard_menu_settings)
    val overflowActions = buildList {
        if (state.isConsentRequired != false) {
            add(SimMenuAction(label = privacyNotice, onClick = onPrivacyNotice, testTag = MainTags.PRIVACY_BUTTON))
        }
        add(SimMenuAction(label = settings, onClick = onOpenSettings, testTag = MainTags.SETTINGS_BUTTON))
    }

    SimScaffold(
        modifier = modifier,
        topBar = {
            SimTopAppBar(
                title = stringResource(IDR.string.dashboard_title),
                overflowActions = overflowActions,
                overflowIconTestTag = MainTags.MENU_BUTTON,
                modifier = Modifier.testTag(MainTags.TOOLBAR),
            )
        },
        containerColor = SimTheme.colors.primary,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            val cardsModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
            when (layout) {
                ContentWidthLayout.FullWidth -> SingleColumnCards(
                    projectDetailsCard = projectDetailsCard,
                    syncInfoPanel = syncInfoPanel,
                    dailyActivityCard = dailyActivityCard,
                    modifier = cardsModifier,
                )

                ContentWidthLayout.Constrained -> TwoColumnCards(
                    projectDetailsCard = projectDetailsCard,
                    syncInfoPanel = syncInfoPanel,
                    dailyActivityCard = dailyActivityCard,
                    modifier = cardsModifier,
                )
            }
            if (state.isRootedDeviceDetected) {
                // The part of the safe drawing area the toolbar covers
                val safeTop = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
                RootedDeviceOverlay(obscuredTop = innerPadding.calculateTopPadding() - safeTop)
            }
        }
    }
}

// One scrolling column, at most 500dp wide, centred, with 12dp padding.
@Composable
private fun SingleColumnCards(
    projectDetailsCard: @Composable () -> Unit,
    syncInfoPanel: @Composable () -> Unit,
    dailyActivityCard: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .maxContentWidth()
                .fillMaxHeight()
                .testTag(MainTags.CARDS)
                .verticalScroll(rememberScrollState())
                .padding(SimTheme.spacing.cardGap),
        ) {
            projectDetailsCard()
            CardGap()
            SyncCard(syncInfoPanel = syncInfoPanel)
            CardGap()
            dailyActivityCard()
        }
    }
}

// Expanded windows: two columns, each at most 500dp wide, centred together and scrolling together; reading order is the left
// column, then the right one.
@Composable
private fun TwoColumnCards(
    projectDetailsCard: @Composable () -> Unit,
    syncInfoPanel: @Composable () -> Unit,
    dailyActivityCard: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .testTag(MainTags.CARDS)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier.padding(SimTheme.spacing.cardGap),
            horizontalArrangement = Arrangement.spacedBy(SimTheme.spacing.cardGap),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .maxContentWidth(),
            ) {
                projectDetailsCard()
                CardGap()
                dailyActivityCard()
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .maxContentWidth(),
            ) {
                SyncCard(syncInfoPanel = syncInfoPanel)
            }
        }
    }
}

// The sync card belongs to the main screen; its content is the `syncInfoPanel` slot.
@Composable
private fun SyncCard(
    syncInfoPanel: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    SimCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(MainTags.SYNC_CARD),
    ) {
        syncInfoPanel()
    }
}

@Composable
private fun CardGap(modifier: Modifier = Modifier) {
    Spacer(modifier = modifier.height(SimTheme.spacing.cardGap))
}

// Previews: default (all cards), privacy hidden, rooted, and the two-column layout at expanded width.

@SimWindowSizePreviews
@Composable
private fun MainScreenPreview(
    @PreviewParameter(MainPreviewStates::class) state: MainUiState,
) {
    SimComposeRoot {
        MainScreenPreviewContent(state = state, layout = contentWidthLayoutFor(currentWindowAdaptiveInfo().windowSizeClass))
    }
}

@SimWindowSizePreviews
@Composable
private fun MainScreenTwoColumnPreview() {
    SimComposeRoot {
        MainScreenPreviewContent(state = MainUiState(isConsentRequired = true), layout = ContentWidthLayout.Constrained)
    }
}

@Composable
private fun MainScreenPreviewContent(
    state: MainUiState,
    layout: ContentWidthLayout,
) {
    MainScreenContent(
        state = state,
        layout = layout,
        onPrivacyNotice = {},
        onOpenSettings = {},
        projectDetailsCard = {
            ProjectDetailsCardContent(
                state = ProjectDetailsUiState.Loaded(
                    title = "Maternal Health Kenya",
                    lastUser = "field.worker.01",
                    lastScanner = "SP424242",
                ),
            )
        },
        syncInfoPanel = {
            SyncInfoContent(
                state = SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = PreviewSyncInfo),
                placement = SyncInfoPlacement.MainCard,
                popup = null,
                onAction = {},
                onPopupChange = {},
                onOpenStandaloneSyncInfo = {},
                actions = PreviewSyncInfoActions,
            )
        },
        dailyActivityCard = {
            DailyActivityCardContent(
                state = DailyActivityUiState(
                    DailyActivityUiState.DailyActivityUi(
                        enrolments = 12,
                        identifications = 34,
                        verifications = 5,
                        currentDate = "Nov 15, 2022",
                    ),
                ),
            )
        },
    )
}

private val PreviewSyncInfo = SyncInfo(
    syncInfoSectionRecords = SyncInfoSectionRecords(
        counterTotalRecords = "1250",
        counterRecordsToUpload = "3",
        counterRecordsToDownload = "12",
        recordSyncVisibleState = RecordSyncVisibleState.ON_STANDBY,
        isSyncButtonVisible = true,
        isSyncButtonEnabled = true,
        isFooterLastSyncTimeVisible = true,
        footerLastSyncMinutesAgo = "5 minutes ago",
    ),
)

private val PreviewSyncInfoActions = SyncInfoShellActions(
    onNavigateToLogin = {},
    onSelectModules = {},
    onOpenAppDetailsSettings = {},
    onOpenWirelessSettings = {},
)

private class MainPreviewStates : PreviewParameterProvider<MainUiState> {
    override val values = sequenceOf(
        MainUiState(isConsentRequired = true),
        MainUiState(isConsentRequired = false),
        MainUiState(isConsentRequired = true, isRootedDeviceDetected = true),
    )
}
