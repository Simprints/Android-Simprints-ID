package com.simprints.feature.dashboard.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.simprints.feature.dashboard.compose.DashboardNavDisplay
import com.simprints.feature.dashboard.compose.ifOnTop
import com.simprints.feature.dashboard.compose.onTop
import com.simprints.feature.dashboard.compose.pop
import com.simprints.feature.dashboard.compose.push
import com.simprints.feature.dashboard.settings.SettingsScreen
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.about.AboutScreen
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import com.simprints.feature.dashboard.settings.fingerselection.FingerSelectionScreen
import kotlinx.serialization.Serializable

/** Start entry of the Main host: the dashboard main screen (destination `mainFragment`). */
@Serializable
internal data object MainKey : NavKey

/**
 * Settings (legacy destination `settingsFragment`, internal: reached only from the Main menu, outbound only to in-module
 * destinations, no result; handoff sections 7.1, 7.2). Pushed by the Main menu's "Settings".
 */
@Serializable
internal data object SettingsKey : NavKey

/**
 * Finger selection (legacy destination `fingerSelectionFragment`, internal: reached only from Settings, no outbound, no result;
 * handoff sections 7.1, 7.2). Pushed by Settings' "View default fingers" (PR-8).
 */
@Serializable
internal data object FingerSelectionKey : NavKey

/**
 * About (legacy destination `aboutFragment`, internal: reached only from Settings, outbound only to `logout_navigation` and
 * `graph_troubleshooting` through the shell, no result; handoff sections 7.1, 7.2). Pushed by Settings' "About" (PR-9).
 */
@Serializable
internal data object AboutKey : NavKey

/**
 * Navigation 3 host of the `MainFragment` shell (handoff sections 6.1, 7.2). The shell passes its navigation lambdas and its password
 * unlock bridge flow ([actions]) and the main card's sync info ([syncInfoCard], rendered from the shell's own `SyncInfoViewModel`,
 * P2-D3), so no entry receives another screen's ViewModel. Entry ViewModels come from `hiltViewModel()` inside each entry (section
 * 7.4): `MainViewModel` and the two card ViewModels in `MainKey`, `SettingsViewModel` in `SettingsKey`, `FingerSelectionViewModel`
 * in `FingerSelectionKey` and `AboutViewModel` in `AboutKey` (each cleared when its entry is popped).
 *
 * - The menu's "Settings" pushes [SettingsKey] (CP-M6); Settings' toolbar up pops it, and so does back (section 7.5). Both only act
 *   while their own entry is on top, as the legacy `navigateSafely` only navigates from the current destination: a second tap on the
 *   leaving screen during the transition does nothing (no second Settings, no pop of the start entry). Settings' navigation to the XML
 *   destination (sync information) is guarded the same way.
 * - Settings' "View default fingers" pushes [FingerSelectionKey] (PR-8, CP-T8) only while Settings is on top; Finger selection's
 *   toolbar up pops it only while it is on top, and back pops it (CP-F5), back to Settings.
 * - Settings' "About" pushes [AboutKey] (PR-9, CP-T8) only while Settings is on top; About's toolbar up pops it only while it is on
 *   top, and back pops it (CP-A6), back to Settings. About's navigation to the XML destinations (logout sync, troubleshooting) acts
 *   only while About is on top, as the legacy `navigateSafely` from the About destination; its password dialog and device ID copy
 *   are not guarded.
 * - Main is the start entry and is never popped: back at Main is not handled here and falls through to the Navigation default (the
 *   Activity finishes, CP-M7).
 */
@Composable
internal fun MainNavHost(
    actions: MainShellActions,
    syncInfoCard: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(MainKey)
    val settingsActions = remember(actions, backStack) { actions.settings.whileOnTop(backStack, SettingsKey) }
    val aboutActions = remember(actions, backStack) { actions.about.whileOnTop(backStack, AboutKey) }
    DashboardNavDisplay(backStack = backStack, modifier = modifier) {
        entry<MainKey> {
            MainScreen(
                onPrivacyNotice = actions.onPrivacyNotice,
                onOpenSettings = backStack.push(from = MainKey, to = SettingsKey),
                syncInfoCard = syncInfoCard,
            )
        }
        entry<SettingsKey> {
            SettingsScreen(
                onNavigateUp = backStack.pop(SettingsKey),
                onOpenFingerSelection = backStack.push(from = SettingsKey, to = FingerSelectionKey),
                onOpenAbout = backStack.push(from = SettingsKey, to = AboutKey),
                actions = settingsActions,
                passwordUnlocks = actions.settingsUnlocks,
            )
        }
        entry<FingerSelectionKey> {
            FingerSelectionScreen(
                onNavigateUp = backStack.pop(FingerSelectionKey),
            )
        }
        entry<AboutKey> {
            AboutScreen(
                onNavigateUp = backStack.pop(AboutKey),
                actions = aboutActions,
                passwordUnlocks = actions.aboutUnlocks,
            )
        }
    }
}

// The entry's clicks that leave the host for an XML destination act only while [key] is on top (see MainNavHost); its effects (the
// password dialog, the toast, the relaunch) are unchanged.
private fun SettingsShellActions.whileOnTop(
    backStack: NavBackStack<NavKey>,
    key: NavKey,
) = SettingsShellActions(
    onOpenSyncInfo = backStack.onTop(key, onOpenSyncInfo),
    onShowPasswordDialog = onShowPasswordDialog,
    onConfigUpdated = onConfigUpdated,
    onRelaunchApp = onRelaunchApp,
)

// The entry's navigation to the XML destinations and its password dialog act only while [key] is on top (see MainNavHost): a dialog
// opened from a leaving About would buffer its unlock in the shell's bridge and the next About visit would act on it (the legacy
// dialog died with AboutFragment). Its values and the device ID copy are unchanged.
private fun AboutShellActions.whileOnTop(
    backStack: NavBackStack<NavKey>,
    key: NavKey,
) = AboutShellActions(
    packageVersionName = packageVersionName,
    deviceId = deviceId,
    onShowPasswordDialog = { password, action -> backStack.ifOnTop(key) { onShowPasswordDialog(password, action) } },
    onNavigateToLogoutSync = backStack.onTop(key, onNavigateToLogoutSync),
    onNavigateToTroubleshooting = backStack.onTop(key, onNavigateToTroubleshooting),
    onCopyDeviceId = onCopyDeviceId,
)
