package com.simprints.feature.dashboard.base

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.replaceAllWith
import com.simprints.feature.dashboard.main.MainKey
import com.simprints.feature.dashboard.requestlogin.RequestLoginKey
import kotlinx.serialization.Serializable

/** Start entry on launch: the splash that redirects to Main or request login. */
@Serializable
internal data object BaseKey : NavKey

/** The base entry: on resume, replaces the whole stack with Main when [isSignedIn], otherwise with request login. */
internal fun EntryProviderScope<NavKey>.baseEntry(
    backStack: NavBackStack<NavKey>,
    isSignedIn: () -> Boolean,
) {
    entry<BaseKey> {
        BaseScreen(
            onResume = { backStack.replaceAllWith(if (isSignedIn()) MainKey else RequestLoginKey()) },
        )
    }
}
