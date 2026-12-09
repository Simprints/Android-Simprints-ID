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

/** The standalone sync information screen (legacy `syncInfoFragment`), pushed by Settings and by the Main sync card. */
@Serializable
internal data object SyncInfoKey : NavKey

/**
 * What every sync info host (Main's card, the standalone screen, the logout panel) needs from the `DashboardFragment` shell (handoff
 * section 5.4): the login effect, the other modules' XML graphs, the settings intents, and the module selection and login [results]
 * that come back to the shell (CP-S16). Moves between entries (up, the standalone screen) are separate parameters of the screen and
 * the panel.
 */
@Immutable
internal class SyncInfoShellActions(
    val onNavigateToLogin: (LoginParams) -> Unit,
    val onSelectModules: () -> Unit,
    val onOpenAppDetailsSettings: () -> Unit,
    val onOpenWirelessSettings: () -> Unit,
    val results: Flow<SyncInfoUiAction>,
)

/** The standalone sync info entry: toolbar up and back pop it. */
internal fun EntryProviderScope<NavKey>.syncInfoEntry(
    backStack: NavBackStack<NavKey>,
    actions: SyncInfoShellActions,
) {
    entry<SyncInfoKey> {
        SyncInfoHost(
            backStack = backStack,
            key = SyncInfoKey,
            config = SyncInfoHostConfigs.Standalone,
            actions = actions,
        ) { viewModel, entryActions ->
            SyncInfoScreen(
                viewModel = viewModel,
                config = SyncInfoHostConfigs.Standalone,
                onNavigateUp = backStack.pop(SyncInfoKey),
                actions = entryActions,
            )
        }
    }
}

/**
 * Hosts the sync info panel in the entry [key] (Main's card, the standalone screen, the logout panel): gives [content] the entry's
 * sync info ViewModel and the shell [actions], with the login and module selection guarded to [key].
 *
 * - The ViewModel is attached to its host [config] during composition, so before the panel collects anything, as the legacy Fragment
 *   did from `onCreateView` (CP-S17; `HostAttached` only applies once).
 * - While the entry is on top it receives the shell's module selection and login results (CP-S16): only the entry on top is composed,
 *   and the requester is the entry on top, since its navigation to the XML graphs is guarded and the back stack does not change while
 *   they are open.
 * - The module selection and login graphs are reached only while [key] is on top (see `DashboardNavHost`); the intents are
 *   unchanged.
 */
@Composable
internal fun SyncInfoHost(
    backStack: NavBackStack<NavKey>,
    key: NavKey,
    config: SyncInfoFragmentConfig,
    actions: SyncInfoShellActions,
    viewModel: SyncInfoViewModel = hiltViewModel(),
    content: @Composable (viewModel: SyncInfoViewModel, actions: SyncInfoShellActions) -> Unit,
) {
    val attachedViewModel = remember(viewModel) {
        viewModel.apply { onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = config.isSyncInfoLogoutOnComplete)) }
    }
    val entryActions = remember(backStack, key, actions) {
        SyncInfoShellActions(
            onNavigateToLogin = backStack.onTop(key, actions.onNavigateToLogin),
            onSelectModules = backStack.onTop(key, actions.onSelectModules),
            onOpenAppDetailsSettings = actions.onOpenAppDetailsSettings,
            onOpenWirelessSettings = actions.onOpenWirelessSettings,
            results = actions.results,
        )
    }
    ObserveEffects(actions.results) { action -> attachedViewModel.onAction(action) }
    content(attachedViewModel, entryActions)
}
