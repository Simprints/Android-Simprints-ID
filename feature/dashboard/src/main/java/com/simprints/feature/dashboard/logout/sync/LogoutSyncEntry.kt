package com.simprints.feature.dashboard.logout.sync

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.pop
import com.simprints.feature.dashboard.compose.push
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHost
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHostConfigs
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPanel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import kotlinx.serialization.Serializable

/** The pre-logout sync screen (legacy `logOutSyncFragment`, start of `logout_navigation`), pushed by About's logout. */
@Serializable
internal data object LogoutSyncKey : NavKey

/**
 * The pre-logout sync entry, with the sync info logout panel; it needs nothing from the `DashboardFragment` shell but the panel's
 * [SyncInfoShellActions]. "Log out without sync" pushes Decline; the pre-logout sync keeps running while Decline is on top, as this
 * entry stays on the back stack (CP-L4).
 */
internal fun EntryProviderScope<NavKey>.logoutSyncEntry(
    backStack: NavBackStack<NavKey>,
    syncInfoActions: SyncInfoShellActions,
) {
    entry<LogoutSyncKey> {
        SyncInfoHost(backStack = backStack, key = LogoutSyncKey, config = SyncInfoHostConfigs.LogoutPanel, actions = syncInfoActions) {
            viewModel,
            panelActions,
            ->
            LogoutSyncScreen(
                onNavigateUp = backStack.pop(LogoutSyncKey),
                onDecline = backStack.push(from = LogoutSyncKey, to = LogoutSyncDeclineKey),
                syncInfoPanel = {
                    SyncInfoPanel(
                        viewModel = viewModel,
                        config = SyncInfoHostConfigs.LogoutPanel,
                        onOpenStandaloneSyncInfo = backStack.push(from = LogoutSyncKey, to = SyncInfoKey),
                        actions = panelActions,
                    )
                },
            )
        }
    }
}
