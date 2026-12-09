package com.simprints.feature.dashboard.main

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.onTop
import com.simprints.feature.dashboard.compose.push
import com.simprints.feature.dashboard.settings.SettingsKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHost
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPanel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPlacement
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** The dashboard main screen, the root of the signed-in stack. */
@Serializable
internal data object MainKey : NavKey

/** What the Main entry needs from the `DashboardFragment` shell. Its sync card uses [SyncInfoShellActions]. */
@Immutable
internal data class MainShellActions(
    val onPrivacyNotice: () -> Unit,
)

/** The Main entry, with the sync info card: the menu pushes Settings, the card's details link pushes the standalone sync info. */
internal fun EntryProviderScope<NavKey>.mainEntry(
    backStack: NavBackStack<NavKey>,
    actions: MainShellActions,
    syncInfoActions: SyncInfoShellActions,
    syncInfoResults: Flow<SyncInfoUiAction>,
) {
    entry<MainKey> {
        val entryActions = remember(backStack, actions) {
            actions.copy(onPrivacyNotice = backStack.onTop(MainKey, actions.onPrivacyNotice))
        }
        SyncInfoHost(
            backStack = backStack,
            key = MainKey,
            placement = SyncInfoPlacement.MainCard,
            actions = syncInfoActions,
            results = syncInfoResults,
        ) { viewModel, cardActions ->
            MainScreen(
                onOpenSettings = backStack.push(from = MainKey, to = SettingsKey),
                actions = entryActions,
                syncInfoPanel = {
                    SyncInfoPanel(
                        viewModel = viewModel,
                        placement = SyncInfoPlacement.MainCard,
                        onOpenStandaloneSyncInfo = backStack.push(from = MainKey, to = SyncInfoKey),
                        actions = cardActions,
                    )
                },
            )
        }
    }
}
