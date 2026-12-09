package com.simprints.feature.dashboard.logout.sync

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.pop
import com.simprints.feature.dashboard.compose.push
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHost
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPanel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPlacement
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** The pre-logout sync screen, pushed by About's logout. */
@Serializable
internal data object LogoutSyncKey : NavKey

/**
 * The pre-logout sync entry, with the sync info logout panel. "Log out without sync" pushes Decline; the pre-logout sync keeps
 * running while Decline is on top, as this entry stays on the back stack.
 */
internal fun EntryProviderScope<NavKey>.logoutSyncEntry(
    backStack: NavBackStack<NavKey>,
    syncInfoActions: SyncInfoShellActions,
    syncInfoResults: Flow<SyncInfoUiAction>,
) {
    entry<LogoutSyncKey> {
        SyncInfoHost(
            backStack = backStack,
            key = LogoutSyncKey,
            placement = SyncInfoPlacement.LogoutPanel,
            actions = syncInfoActions,
            results = syncInfoResults,
        ) { viewModel, panelActions ->
            LogoutSyncScreen(
                onNavigateUp = backStack.pop(LogoutSyncKey),
                onDecline = backStack.push(from = LogoutSyncKey, to = LogoutSyncDeclineKey),
                syncInfoPanel = {
                    SyncInfoPanel(
                        viewModel = viewModel,
                        placement = SyncInfoPlacement.LogoutPanel,
                        onOpenStandaloneSyncInfo = backStack.push(from = LogoutSyncKey, to = SyncInfoKey),
                        actions = panelActions,
                    )
                },
            )
        }
    }
}
