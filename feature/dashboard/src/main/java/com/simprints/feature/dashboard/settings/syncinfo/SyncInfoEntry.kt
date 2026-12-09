package com.simprints.feature.dashboard.settings.syncinfo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.onTop
import com.simprints.feature.dashboard.compose.pop
import com.simprints.feature.login.LoginParams
import com.simprints.infra.composecommon.ObserveEffects
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** The standalone sync information screen, pushed by Settings and by the Main sync card. */
@Serializable
internal data object SyncInfoKey : NavKey

/**
 * What every sync info host (Main's card, the standalone screen, the logout panel) needs from the `DashboardFragment` shell: the
 * login effect, the other modules' XML graphs and the system settings intents. Moves between entries (up, the standalone screen) are
 * separate parameters of the screen and the panel; the results that come back from the XML graphs are passed to [SyncInfoHost].
 */
@Immutable
internal data class SyncInfoShellActions(
    val onNavigateToLogin: (LoginParams) -> Unit,
    val onSelectModules: () -> Unit,
    val onOpenAppDetailsSettings: () -> Unit,
    val onOpenWirelessSettings: () -> Unit,
)

/** The standalone sync info entry: toolbar up and back pop it. */
internal fun EntryProviderScope<NavKey>.syncInfoEntry(
    backStack: NavBackStack<NavKey>,
    actions: SyncInfoShellActions,
    results: Flow<SyncInfoUiAction>,
) {
    entry<SyncInfoKey> {
        SyncInfoHost(
            backStack = backStack,
            key = SyncInfoKey,
            placement = SyncInfoPlacement.Standalone,
            actions = actions,
            results = results,
        ) { viewModel, entryActions ->
            SyncInfoScreen(
                viewModel = viewModel,
                placement = SyncInfoPlacement.Standalone,
                onNavigateUp = backStack.pop(SyncInfoKey),
                actions = entryActions,
            )
        }
    }
}

/**
 * Hosts the sync info panel in the entry [key] (Main's card, the standalone screen, the logout panel): gives [content] the entry's
 * sync info ViewModel and the shell [actions], with login and module selection only reachable while [key] is on top.
 *
 * - The ViewModel is attached to its host [placement] during composition, before the panel collects anything (`HostAttached` only
 *   applies once).
 * - The module selection and login [results] go to the ViewModel of the entry on top: only that entry is composed, and it is the one
 *   that opened the XML graph, since that navigation is guarded and the back stack does not change while the graph is open.
 */
@Composable
internal fun SyncInfoHost(
    backStack: NavBackStack<NavKey>,
    key: NavKey,
    placement: SyncInfoPlacement,
    actions: SyncInfoShellActions,
    results: Flow<SyncInfoUiAction>,
    viewModel: SyncInfoViewModel = hiltViewModel(),
    content: @Composable (viewModel: SyncInfoViewModel, actions: SyncInfoShellActions) -> Unit,
) {
    // Attached during composition, before the panel collects; remember must return a value, so it returns the attached ViewModel
    val attachedViewModel = remember(viewModel) {
        viewModel.also { it.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = placement.isPreLogout)) }
    }
    val entryActions = remember(backStack, key, actions) {
        actions.copy(
            onNavigateToLogin = backStack.onTop(key, actions.onNavigateToLogin),
            onSelectModules = backStack.onTop(key, actions.onSelectModules),
        )
    }
    ObserveEffects(results) { action -> attachedViewModel.onAction(action) }
    content(attachedViewModel, entryActions)
}
