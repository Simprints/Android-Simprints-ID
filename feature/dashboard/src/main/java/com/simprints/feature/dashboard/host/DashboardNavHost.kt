package com.simprints.feature.dashboard.host

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import com.simprints.feature.dashboard.base.BaseShellActions
import com.simprints.feature.dashboard.base.baseEntry
import com.simprints.feature.dashboard.compose.DashboardNavDisplay
import com.simprints.feature.dashboard.logout.sync.logoutSyncEntry
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineShellActions
import com.simprints.feature.dashboard.logout.syncdecline.logoutSyncDeclineEntry
import com.simprints.feature.dashboard.main.MainShellActions
import com.simprints.feature.dashboard.main.mainEntry
import com.simprints.feature.dashboard.requestlogin.RequestLoginShellActions
import com.simprints.feature.dashboard.requestlogin.requestLoginEntry
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import com.simprints.feature.dashboard.settings.about.aboutEntry
import com.simprints.feature.dashboard.settings.fingerselection.fingerSelectionEntry
import com.simprints.feature.dashboard.settings.settingsEntry
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.syncInfoEntry

/**
 * The dashboard's single Navigation 3 host, the whole content of the `DashboardFragment` shell (handoff sections 6.1, 7.2). Every
 * dashboard screen is an entry, registered by its own package (`<Screen>Entry.kt`: its key, its `<Screen>ShellActions` and its entry
 * function); its ViewModels come from `hiltViewModel()` inside the entry and are cleared when it is popped (section 7.4). Each entry
 * gets only the shell actions it needs: the shell's injected values, navigation to the other modules' XML graphs, platform calls and
 * the bridges that bring Fragment results back to the entries.
 *
 * Navigation, mirroring graph_dashboard.xml:
 * - Base and request login replace the whole stack with Main (signed in) or request login, as the legacy actions with `popUpTo` the
 *   graph. A logout re-creates the shell with [startKey] = request login (`DashboardActivity.onLogout`).
 * - Main → Settings → Finger selection / About / Sync information; Main's sync card → Sync information; About → Logout sync →
 *   Decline. Toolbar up pops the entry, and so does back (section 7.5).
 * - Pushes and pops only act while their own entry is on top, as the legacy `navigateSafely` only navigates from the current
 *   destination: a second tap on a leaving screen during the transition does nothing (no duplicate entry, no extra pop). The same
 *   guard covers the leaving entries' navigation to the XML graphs and their password dialogs (an unlock from a leaving screen would
 *   stay buffered and the next visit would act on it).
 * - Back with only one entry (Main, request login) is not handled here: the Activity finishes (CP-M7).
 *
 * Sync info: each host of the sync info panel (Main's card, the standalone screen, the logout panel) owns a `SyncInfoViewModel` in
 * its entry (`SyncInfoHost`), and all of them share the shell's [syncInfo] actions.
 */
@Composable
internal fun DashboardNavHost(
    startKey: NavKey,
    base: BaseShellActions,
    requestLogin: RequestLoginShellActions,
    main: MainShellActions,
    settings: SettingsShellActions,
    about: AboutShellActions,
    syncInfo: SyncInfoShellActions,
    logoutSyncDecline: LogoutSyncDeclineShellActions,
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(startKey)
    DashboardNavDisplay(backStack = backStack, modifier = modifier) {
        baseEntry(backStack, base)
        requestLoginEntry(backStack, requestLogin)
        mainEntry(backStack, main, syncInfo)
        settingsEntry(backStack, settings)
        fingerSelectionEntry(backStack)
        aboutEntry(backStack, about)
        syncInfoEntry(backStack, syncInfo)
        logoutSyncEntry(backStack, syncInfo)
        logoutSyncDeclineEntry(backStack, logoutSyncDecline)
    }
}
