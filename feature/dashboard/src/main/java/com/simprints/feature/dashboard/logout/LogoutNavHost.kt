package com.simprints.feature.dashboard.logout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.simprints.feature.dashboard.compose.DashboardNavDisplay
import com.simprints.feature.dashboard.compose.pop
import com.simprints.feature.dashboard.compose.push
import com.simprints.feature.dashboard.logout.sync.LogoutSyncScreen
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/**
 * Start entry of the Logout host: the pre-logout sync screen (destination `logOutSyncFragment`, start of the nested graph
 * `logout_navigation`).
 */
@Serializable
internal data object LogoutSyncKey : NavKey

/**
 * The "log out without sync" warning (legacy destination `logOutSyncDeclineFragment`, internal: reached only from the logout
 * sync screen, no outbound navigation, no result; handoff sections 7.1, 7.2). Pushed by the logout sync screen's button.
 */
@Serializable
internal data object LogoutSyncDeclineKey : NavKey

/**
 * Shell lambdas of the Logout Navigation 3 host (handoff sections 5.8, 5.9, 7.3). `LogoutSyncFragment` builds them from its
 * navigation and dialog functions, so every navigation out of the host exists once.
 *
 * - [onNavigateUp]: toolbar up at the start entry, `popBackStack()` (pops `logout_navigation`, PC-101).
 * - [onShowDeclinePasswordDialog]: the Decline entry's password effect; the shell shows the settings password dialog with the
 *   logout title on its `childFragmentManager` (CP-X3). Its unlocks come back through the host's `declineUnlocks`.
 */
@Immutable
internal class LogoutShellActions(
    val onNavigateUp: () -> Unit,
    val onShowDeclinePasswordDialog: (password: String) -> Unit,
)

/**
 * Navigation 3 host of the `LogoutSyncFragment` shell (handoff sections 6.1, 7.2). The shell passes its navigation lambdas
 * ([actions]), the pre-logout sync panel ([syncInfoPanel], rendered from the shell's own `SyncInfoViewModel` in pre-logout
 * mode, P2-D3) and its password unlock bridge flow for the Decline entry ([declineUnlocks], P2-D4), so no entry receives another
 * screen's ViewModel and the auto-logout keeps the shell's lifetime, also while Decline is on top (CP-L4). Each entry's ViewModel
 * comes from `hiltViewModel()` inside the entry (section 7.4).
 *
 * - "Log out without sync" pushes [LogoutSyncDeclineKey] (CP-L3); Decline's cancel and toolbar up pop it, and so does back
 *   (section 7.5). Both only act while their own entry is on top, as the legacy `navigateSafely` only navigates from the current
 *   destination: a second tap on the leaving screen during the transition does nothing (no second Decline, no pop of the start
 *   entry).
 * - Logout sync is the start entry: back there is not handled here and falls through to the Navigation default, which pops
 *   `logout_navigation` (section 7.5).
 */
@Composable
internal fun LogoutNavHost(
    actions: LogoutShellActions,
    syncInfoPanel: @Composable () -> Unit,
    declineUnlocks: Flow<Unit>,
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(LogoutSyncKey)
    DashboardNavDisplay(backStack = backStack, modifier = modifier) {
        entry<LogoutSyncKey> {
            LogoutSyncScreen(
                onNavigateUp = actions.onNavigateUp,
                onDecline = backStack.push(from = LogoutSyncKey, to = LogoutSyncDeclineKey),
                syncInfoPanel = syncInfoPanel,
            )
        }
        entry<LogoutSyncDeclineKey> {
            LogoutSyncDeclineScreen(
                onNavigateBack = backStack.pop(LogoutSyncDeclineKey),
                onShowPasswordDialog = actions.onShowDeclinePasswordDialog,
                passwordUnlocks = declineUnlocks,
            )
        }
    }
}
