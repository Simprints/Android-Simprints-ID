package com.simprints.feature.dashboard.settings

import androidx.compose.runtime.Immutable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.simprints.feature.dashboard.compose.pop
import com.simprints.feature.dashboard.compose.push
import com.simprints.feature.dashboard.settings.about.AboutKey
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionKey
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoKey
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** Settings (legacy `settingsFragment`), pushed by the Main menu. */
@Serializable
internal data object SettingsKey : NavKey

/**
 * What the Settings entry needs from the `DashboardFragment` shell (handoff sections 5.5, 7.3).
 *
 * - [onShowPasswordDialog]: the settings password dialog (default title) with the gated action's key, on the shell's child
 *   FragmentManager (CP-T5); [passwordUnlocks]: its `language` unlocks, from the shell's password unlock bridge (P2-D4, BR-7).
 * - [onConfigUpdated]: the "Configuration updated" toast (P2-D7); [onRelaunchApp]: `finishAffinity` and a new `DashboardActivity`
 *   without a transition (PC-51/52).
 */
@Immutable
internal class SettingsShellActions(
    val onShowPasswordDialog: (password: String, actionKey: String) -> Unit,
    val onConfigUpdated: () -> Unit,
    val onRelaunchApp: () -> Unit,
    val passwordUnlocks: Flow<SettingsGatedAction>,
)

/** The Settings entry: pushes Finger selection, Sync information and About; toolbar up and back pop it. */
internal fun EntryProviderScope<NavKey>.settingsEntry(
    backStack: NavBackStack<NavKey>,
    actions: SettingsShellActions,
) {
    entry<SettingsKey> {
        SettingsScreen(
            onNavigateUp = backStack.pop(SettingsKey),
            onOpenFingerSelection = backStack.push(from = SettingsKey, to = FingerSelectionKey),
            onOpenSyncInfo = backStack.push(from = SettingsKey, to = SyncInfoKey),
            onOpenAbout = backStack.push(from = SettingsKey, to = AboutKey),
            actions = actions,
        )
    }
}
