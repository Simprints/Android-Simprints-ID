package com.simprints.feature.dashboard.main

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.onTop
import com.simprints.feature.dashboard.compose.push
import com.simprints.feature.dashboard.settings.SettingsKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHost
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHostConfigs
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPanel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import kotlinx.serialization.Serializable

/** The dashboard main screen (legacy `mainFragment`), the root of the signed-in stack. */
@Serializable
internal data object MainKey : NavKey

/** What the Main entry needs from the `DashboardFragment` shell: the privacy notice graph. Its sync card uses [SyncInfoShellActions]. */
@Immutable
internal class MainShellActions(
    val onPrivacyNotice: () -> Unit,
)

/** The Main entry, with the sync info card: the menu pushes Settings, the card's details link the standalone sync info. */
internal fun EntryProviderScope<NavKey>.mainEntry(
    backStack: NavBackStack<NavKey>,
    actions: MainShellActions,
    syncInfoActions: SyncInfoShellActions,
) {
    entry<MainKey> {
        SyncInfoHost(backStack = backStack, key = MainKey, config = SyncInfoHostConfigs.MainCard, actions = syncInfoActions) {
            viewModel,
            cardActions,
            ->
            MainScreen(
                onPrivacyNotice = backStack.onTop(MainKey, actions.onPrivacyNotice),
                onOpenSettings = backStack.push(from = MainKey, to = SettingsKey),
                syncInfoCard = {
                    SyncInfoPanel(
                        viewModel = viewModel,
                        config = SyncInfoHostConfigs.MainCard,
                        onOpenStandaloneSyncInfo = backStack.push(from = MainKey, to = SyncInfoKey),
                        actions = cardActions,
                    )
                },
            )
        }
    }
}
