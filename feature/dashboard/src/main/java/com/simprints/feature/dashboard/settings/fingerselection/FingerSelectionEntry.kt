package com.simprints.feature.dashboard.settings.fingerselection

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.pop
import kotlinx.serialization.Serializable

/** Finger selection (legacy `fingerSelectionFragment`), pushed by Settings. */
@Serializable
internal data object FingerSelectionKey : NavKey

/** The Finger selection entry; it needs nothing from the `DashboardFragment` shell. Toolbar up and back pop it. */
internal fun EntryProviderScope<NavKey>.fingerSelectionEntry(backStack: NavBackStack<NavKey>) {
    entry<FingerSelectionKey> {
        FingerSelectionScreen(onNavigateUp = backStack.pop(FingerSelectionKey))
    }
}
