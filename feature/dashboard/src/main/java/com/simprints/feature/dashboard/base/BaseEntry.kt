package com.simprints.feature.dashboard.base

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.replaceAllWith
import com.simprints.feature.dashboard.main.MainKey
import com.simprints.feature.dashboard.requestlogin.RequestLoginKey
import kotlinx.serialization.Serializable

/** Start entry on launch: the splash that redirects to Main or request login (legacy `baseFragment`). */
@Serializable
internal data object BaseKey : NavKey

/** What the base entry needs from the `DashboardFragment` shell: the sign-in check. */
@Immutable
internal class BaseShellActions(
    val isSignedIn: () -> Boolean,
)

/** The base entry: replaces the whole stack with Main or request login, as the legacy actions with `popUpTo` the graph. */
internal fun EntryProviderScope<NavKey>.baseEntry(
    backStack: NavBackStack<NavKey>,
    actions: BaseShellActions,
) {
    entry<BaseKey> {
        BaseRoute(
            onSignedIn = { backStack.replaceAllWith(MainKey) },
            onSignedOut = { backStack.replaceAllWith(RequestLoginKey()) },
            actions = actions,
        )
    }
}
