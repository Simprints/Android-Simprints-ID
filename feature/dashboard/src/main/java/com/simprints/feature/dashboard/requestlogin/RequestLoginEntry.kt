package com.simprints.feature.dashboard.requestlogin

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.onTop
import com.simprints.feature.dashboard.compose.replaceAllWith
import com.simprints.feature.dashboard.main.MainKey
import kotlinx.serialization.Serializable

/** Request login; start entry after a logout, with its [logoutReason]. */
@Serializable
internal data class RequestLoginKey(
    val logoutReason: LogoutReason? = null,
) : NavKey

/** What the request login entry needs from the `DashboardFragment` shell. */
@Immutable
internal data class RequestLoginShellActions(
    val deviceId: String,
    val packageVersionName: String,
    val onOpenTroubleshooting: () -> Unit,
)

/** The request login entry: on resume, a signed-in user ([isSignedIn]) replaces the whole stack with Main. */
internal fun EntryProviderScope<NavKey>.requestLoginEntry(
    backStack: NavBackStack<NavKey>,
    isSignedIn: () -> Boolean,
    actions: RequestLoginShellActions,
) {
    entry<RequestLoginKey> { key ->
        val entryActions = remember(backStack, key, actions) {
            actions.copy(onOpenTroubleshooting = backStack.onTop(key, actions.onOpenTroubleshooting))
        }
        RequestLoginScreen(
            logoutReason = key.logoutReason,
            onResume = { if (isSignedIn()) backStack.replaceAllWith(MainKey) },
            actions = entryActions,
        )
    }
}
