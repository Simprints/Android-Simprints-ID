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

/** The "log out without sync" warning, pushed by the pre-logout sync screen. */
@Serializable
internal data object LogoutSyncDeclineKey : NavKey

/**
 * What the Decline entry needs from the `DashboardFragment` shell: the settings password dialog (logout title, no action key) and
 * its unlocks.
 */
@Immutable
internal data class LogoutSyncDeclineShellActions(
    val onShowPasswordDialog: (password: String) -> Unit,
    val passwordUnlocks: Flow<Unit>,
)

/** The Decline entry: cancel, toolbar up and back pop it. */
internal fun EntryProviderScope<NavKey>.logoutSyncDeclineEntry(
    backStack: NavBackStack<NavKey>,
    actions: LogoutSyncDeclineShellActions,
) {
    entry<LogoutSyncDeclineKey> {
        val entryActions = remember(backStack, actions) {
            actions.copy(onShowPasswordDialog = backStack.onTop(LogoutSyncDeclineKey, actions.onShowPasswordDialog))
        }
        LogoutSyncDeclineScreen(onNavigateBack = backStack.pop(LogoutSyncDeclineKey), actions = entryActions)
    }
}
