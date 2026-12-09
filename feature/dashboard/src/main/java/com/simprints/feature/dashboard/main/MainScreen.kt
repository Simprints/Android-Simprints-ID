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
import androidx.compose.foundation.layout.widthIn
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
import androidx.window.core.layout.WindowSizeClass
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.DashboardDimens
import com.simprints.feature.dashboard.compose.contentWidthLayoutFor
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityCard
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityCardContent
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsCard
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsCardContent
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.settings.syncinfo.RecordSyncVisibleState
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfo
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoContent
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHostConfigs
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
import kotlinx.coroutines.flow.emptyFlow
import com.simprints.infra.resources.R as IDR

/** Test tags of the main screen (handoff section 6.4); exposed as resource IDs for Appium. */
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

/** Card arrangement of the main screen for the window size (handoff section 11.3, P2-D11). */
internal enum class MainLayout {
    // Legacy layout: one column of cards, at most 500dp wide, centred (phones, portrait and landscape; medium widths)
    SingleColumn,

    // Expanded windows (tablets): project details and daily activity on the left, the sync card on the right
    TwoColumn,
}

/**
 * Two columns exactly where the other dashboard screens constrain their content ([contentWidthLayoutFor]): the window is expanded in
 * width **and** at least medium in height. A phone in landscape is wider than the expanded breakpoint but has a compact height, and
 * keeps the legacy single column (section 11.3).
 */
internal fun mainLayoutFor(windowSizeClass: WindowSizeClass): MainLayout = when (contentWidthLayoutFor(windowSizeClass)) {
    ContentWidthLayout.FullWidth -> MainLayout.SingleColumn
    ContentWidthLayout.Constrained -> MainLayout.TwoColumn
}

/**
 * Main screen route, the content of the `MainKey` Navigation 3 entry (destination `mainFragment`).
 *
 * The ViewModel comes from the entry (`hiltViewModel()`, section 7.4); its only action, `Load`, is sent by its `init`. State is
 * collected while the entry is STARTED. `MainUiEffect` has no subtypes; it is observed so the ViewModel keeps one collector
 * (section 5). The overflow menu entries call the shell lambdas (D-4): [onPrivacyNotice] and [onOpenSettings]. The card
 * routes get their own ViewModels from the same entry; the sync card is the shell's slot [syncInfoCard] (P2-D3).
 */
@Composable
internal fun MainScreen(
    onPrivacyNotice: () -> Unit,
    onOpenSettings: () -> Unit,
    syncInfoCard: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // MainUiEffect has no subtypes: nothing to map.
    ObserveEffects(viewModel.uiEffect) { }

    MainScreenContent(
        state = state,
        layout = mainLayoutFor(currentWindowAdaptiveInfo().windowSizeClass),
        onPrivacyNotice = onPrivacyNotice,
        onOpenSettings = onOpenSettings,
        projectDetailsCard = { ProjectDetailsCard() },
        syncInfoCard = syncInfoCard,
        dailyActivityCard = { DailyActivityCard() },
        modifier = modifier,
    )
}

/**
 * The main screen for [state] (`fragment_main.xml`, `menu/app_menu.xml`): blue toolbar "Dashboard" with the overflow menu
 * (CP-M1), and the cards on the blue background (CP-M2): project details, sync, daily activity, each card filling the column.
 *
 * - Privacy notice is in the menu unless the consent is known not to be required (`isConsentRequired == false`); before the
 *   first load (`null`) it keeps the XML default, shown (D-3, PC-10).
 * - 12dp padding around the cards and a 12dp gap before the sync card and before the daily card. The gaps are part of this
 *   layout, not of the cards, so they stay when a card renders nothing (O-9, CP-M3).
 * - The rooted device overlay ([RootedDeviceOverlay]) covers the cards while [MainUiState.isRootedDeviceDetected] (sticky in
 *   the ViewModel, CP-M4); the toolbar stays above it.
 * - Insets: the scaffold's safe drawing padding (toolbar and system bars) is applied to the scrolling cards, so the last card
 *   ends above the navigation bar; the blue background fills the window (section 11.2).
 */
@Composable
internal fun MainScreenContent(
    state: MainUiState,
    layout: MainLayout,
    onPrivacyNotice: () -> Unit,
    onOpenSettings: () -> Unit,
    projectDetailsCard: @Composable () -> Unit,
    syncInfoCard: @Composable () -> Unit,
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
                MainLayout.SingleColumn -> SingleColumnCards(
                    projectDetailsCard = projectDetailsCard,
                    syncInfoCard = syncInfoCard,
                    dailyActivityCard = dailyActivityCard,
                    modifier = cardsModifier,
                )

                MainLayout.TwoColumn -> TwoColumnCards(
                    projectDetailsCard = projectDetailsCard,
                    syncInfoCard = syncInfoCard,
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

// `ScrollView` (max 500dp wide, centred) around the `dashboard_cards` LinearLayout (12dp padding).
@Composable
private fun SingleColumnCards(
    projectDetailsCard: @Composable () -> Unit,
    syncInfoCard: @Composable () -> Unit,
    dailyActivityCard: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = DashboardDimens.contentMaxWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .testTag(MainTags.CARDS)
                .verticalScroll(rememberScrollState())
                .padding(SimTheme.spacing.cardGap),
        ) {
            projectDetailsCard()
            CardGap()
            SyncCard(syncInfoCard = syncInfoCard)
            CardGap()
            dailyActivityCard()
        }
    }
}

// Expanded windows: two columns, each at most 500dp wide, centred together and scrolling together; reading order is the left
// column, then the right one (section 11.4).
@Composable
private fun TwoColumnCards(
    projectDetailsCard: @Composable () -> Unit,
    syncInfoCard: @Composable () -> Unit,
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
                    .widthIn(max = DashboardDimens.contentMaxWidth)
                    .fillMaxWidth(),
            ) {
                projectDetailsCard()
                CardGap()
                dailyActivityCard()
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = DashboardDimens.contentMaxWidth)
                    .fillMaxWidth(),
            ) {
                SyncCard(syncInfoCard = syncInfoCard)
            }
        }
    }
}

// `dashboard_sync_card`: the MaterialCardView of the sync card belongs to fragment_main.xml; its content is the shell's slot.
@Composable
private fun SyncCard(
    syncInfoCard: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    SimCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag(MainTags.SYNC_CARD),
    ) {
        syncInfoCard()
    }
}

// `vertical_spacing_dashboard_cards` (`layout_marginTop` of the sync card and of the daily activity container)
@Composable
private fun CardGap(modifier: Modifier = Modifier) {
    Spacer(modifier = modifier.height(SimTheme.spacing.cardGap))
}

// Previews (section 6.3): default (all cards), privacy hidden, rooted, and the two-column layout at expanded width.

@SimWindowSizePreviews
@Composable
private fun MainScreenPreview(
    @PreviewParameter(MainPreviewStates::class) state: MainUiState,
) {
    SimComposeRoot {
        MainScreenPreviewContent(state = state, layout = mainLayoutFor(currentWindowAdaptiveInfo().windowSizeClass))
    }
}

@SimWindowSizePreviews
@Composable
private fun MainScreenTwoColumnPreview() {
    SimComposeRoot {
        MainScreenPreviewContent(state = MainUiState(isConsentRequired = true), layout = MainLayout.TwoColumn)
    }
}

@Composable
private fun MainScreenPreviewContent(
    state: MainUiState,
    layout: MainLayout,
) {
    MainScreenContent(
        state = state,
        layout = layout,
        onPrivacyNotice = {},
        onOpenSettings = {},
        projectDetailsCard = {
            ProjectDetailsCardContent(
                state = ProjectDetailsUiState(
                    isLoaded = true,
                    title = "Maternal Health Kenya",
                    lastUser = "field.worker.01",
                    lastScanner = "SP424242",
                ),
            )
        },
        syncInfoCard = {
            SyncInfoContent(
                state = SyncInfoUiState(isPreLogoutUpSync = false, syncInfo = PreviewSyncInfo),
                config = SyncInfoHostConfigs.MainCard,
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
    results = emptyFlow(),
)

private class MainPreviewStates : PreviewParameterProvider<MainUiState> {
    override val values = sequenceOf(
        MainUiState(isConsentRequired = true),
        MainUiState(isConsentRequired = false),
        MainUiState(isConsentRequired = true, isRootedDeviceDetected = true),
    )
}
