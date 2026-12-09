package com.simprints.feature.dashboard.logout.syncdecline

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.onTop
import com.simprints.feature.dashboard.compose.pop
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** The "log out without sync" warning (legacy `logOutSyncDeclineFragment`), pushed by the pre-logout sync screen. */
@Serializable
internal data object LogoutSyncDeclineKey : NavKey

/**
 * What the Decline entry needs from the `DashboardFragment` shell.
 *
 * - [onShowPasswordDialog]: the settings password dialog with the logout title and no action key, on the shell's child
 *   FragmentManager (CP-X3).
 * - [passwordUnlocks]: its unlocks, from the shell's password unlock bridge (P2-D4, BR-7).
 */
@Immutable
internal class LogoutSyncDeclineShellActions(
    val onShowPasswordDialog: (password: String) -> Unit,
    val passwordUnlocks: Flow<Unit>,
)

/** The Decline entry: cancel, toolbar up and back pop it; the password dialog only opens while it is on top. */
internal fun EntryProviderScope<NavKey>.logoutSyncDeclineEntry(
    backStack: NavBackStack<NavKey>,
    actions: LogoutSyncDeclineShellActions,
) {
    entry<LogoutSyncDeclineKey> {
        val entryActions = remember(backStack, actions) {
            LogoutSyncDeclineShellActions(
                onShowPasswordDialog = backStack.onTop(LogoutSyncDeclineKey, actions.onShowPasswordDialog),
                passwordUnlocks = actions.passwordUnlocks,
            )
        }
        LogoutSyncDeclineScreen(onNavigateBack = backStack.pop(LogoutSyncDeclineKey), actions = entryActions)
    }
}
