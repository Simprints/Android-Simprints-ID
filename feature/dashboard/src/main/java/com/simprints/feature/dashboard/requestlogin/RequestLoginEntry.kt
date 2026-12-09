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

/** Request login (legacy `requestLoginFragment`); start entry after a logout, with its [logoutReason]. */
@Serializable
internal data class RequestLoginKey(
    val logoutReason: LogoutReason? = null,
) : NavKey

/**
 * What the request login entry needs from the `DashboardFragment` shell: the injected [deviceId] and [packageVersionName], the
 * sign-in check ([isSignedIn]) and `graph_troubleshooting` ([onOpenTroubleshooting]).
 */
@Immutable
internal class RequestLoginShellActions(
    val deviceId: String,
    val packageVersionName: String,
    val isSignedIn: () -> Boolean,
    val onOpenTroubleshooting: () -> Unit,
)

/**
 * The request login entry: a signed-in user replaces the whole stack with Main, as the legacy action with `popUpTo` the graph.
 * Troubleshooting only opens while it is on top.
 */
internal fun EntryProviderScope<NavKey>.requestLoginEntry(
    backStack: NavBackStack<NavKey>,
    actions: RequestLoginShellActions,
) {
    entry<RequestLoginKey> { key ->
        val entryActions = remember(backStack, key, actions) {
            RequestLoginShellActions(
                deviceId = actions.deviceId,
                packageVersionName = actions.packageVersionName,
                isSignedIn = actions.isSignedIn,
                onOpenTroubleshooting = backStack.onTop(key, actions.onOpenTroubleshooting),
            )
        }
        RequestLoginRoute(
            logoutReason = key.logoutReason,
            onSignedIn = { backStack.replaceAllWith(MainKey) },
            actions = entryActions,
        )
    }
}
