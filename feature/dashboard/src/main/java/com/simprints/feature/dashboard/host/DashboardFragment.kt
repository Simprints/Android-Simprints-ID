package com.simprints.feature.dashboard.host

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.simprints.core.DeviceID
import com.simprints.core.PackageVersionName
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.base.BaseKey
import com.simprints.feature.dashboard.base.BaseShellActions
import com.simprints.feature.dashboard.compose.PasswordUnlockBridge
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineShellActions
import com.simprints.feature.dashboard.main.MainShellActions
import com.simprints.feature.dashboard.requestlogin.RequestLoginKey
import com.simprints.feature.dashboard.requestlogin.RequestLoginShellActions
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.navigateToLogin
import com.simprints.feature.dashboard.settings.syncinfo.openAppDetailsSettings
import com.simprints.feature.dashboard.settings.syncinfo.openWirelessSettings
import com.simprints.feature.dashboard.settings.syncinfo.registerSyncInfoResults
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.composecommon.simComposeView
import com.simprints.infra.uibase.navigation.navigateSafely
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import com.simprints.infra.uibase.system.Clipboard
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import com.simprints.infra.resources.R as IDR

/**
 * The single entry into Compose of the dashboard (Compose UI flag on, start destination of graph_dashboard_compose.xml). Its whole
 * view is [DashboardNavHost], the Navigation 3 host of every dashboard screen.
 *
 * The shell keeps what needs a Fragment, so no entry touches the NavController, the FragmentManager or the Activity. It gives each
 * entry only what that entry needs, as its `<Screen>ShellActions`:
 * - navigation to the other modules' XML graphs (privacy notice, login, troubleshooting, module selection), the module boundary
 *   that stays on XML navigation (docs/migration/compose-ui.md §2);
 * - the module selection and login results, which come back to this destination and are routed to the sync info entry on top;
 * - the settings password dialog, a DialogFragment on the child FragmentManager, whose unlocks are routed by [PasswordUnlockBridge];
 * - toasts, the clipboard, intents and the app relaunch.
 *
 * A logout re-creates this Fragment with `isLoggedOut` (`DashboardActivity.onLogout`), so the host starts at request login.
 */
@AndroidEntryPoint
internal class DashboardFragment : Fragment() {
    private val args: DashboardFragmentArgs by navArgs()

    @Inject
    @PackageVersionName
    lateinit var packageVersionName: String

    @Inject
    @DeviceID
    lateinit var deviceId: String

    @Inject
    lateinit var authStore: AuthStore

    // Buffered for the entries, with the Fragment's lifetime: a result or an unlock that arrives while the view is re-created waits
    // for its entry.
    private val passwordUnlockBridge = PasswordUnlockBridge()
    private val syncInfoResults = Channel<SyncInfoUiAction>(Channel.BUFFERED)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        // Only graph_dashboard_compose.xml (flag on) reaches this Fragment. Failing early also lets R8 drop the Compose code below
        // from release builds, where the flag is a `false` constant.
        if (!BuildConfig.COMPOSE_UI_ENABLED) error("DashboardFragment requires the Compose UI flag")

        val startKey = if (args.isLoggedOut) RequestLoginKey(args.logoutReason) else BaseKey
        val base = BaseShellActions(isSignedIn = ::isSignedIn)
        val requestLogin = RequestLoginShellActions(
            deviceId = deviceId,
            packageVersionName = packageVersionName,
            isSignedIn = ::isSignedIn,
            onOpenTroubleshooting = ::navigateToTroubleshooting,
        )
        val main = MainShellActions(onPrivacyNotice = ::navigateToPrivacyNotice)
        val settings = SettingsShellActions(
            onShowPasswordDialog = ::showSettingsPasswordDialog,
            onConfigUpdated = ::showConfigUpdatedToast,
            onRelaunchApp = ::relaunchApp,
            passwordUnlocks = passwordUnlockBridge.settingsUnlocks,
        )
        val about = AboutShellActions(
            packageVersionName = packageVersionName,
            deviceId = deviceId,
            onShowPasswordDialog = ::showSettingsPasswordDialog,
            onNavigateToTroubleshooting = ::navigateToTroubleshooting,
            onCopyDeviceId = ::copyDeviceId,
            passwordUnlocks = passwordUnlockBridge.aboutUnlocks,
        )
        val syncInfo = SyncInfoShellActions(
            onNavigateToLogin = { params -> navigateToLogin(params) },
            onSelectModules = ::navigateToModuleSelection,
            onOpenAppDetailsSettings = { openAppDetailsSettings() },
            onOpenWirelessSettings = { openWirelessSettings() },
            results = syncInfoResults.receiveAsFlow(),
        )
        val logoutSyncDecline = LogoutSyncDeclineShellActions(
            onShowPasswordDialog = ::showDeclinePasswordDialog,
            passwordUnlocks = passwordUnlockBridge.declineUnlocks,
        )
        return simComposeView {
            DashboardNavHost(
                startKey = startKey,
                base = base,
                requestLogin = requestLogin,
                main = main,
                settings = settings,
                about = about,
                syncInfo = syncInfo,
                logoutSyncDecline = logoutSyncDecline,
            )
        }
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        // The module selection and login results come back to this destination (CP-S16)
        registerSyncInfoResults(R.id.dashboardFragment) { action -> syncInfoResults.trySend(action) }
        // The password dialog of Settings, About and Decline is shown on this Fragment's child FragmentManager (CP-T5, CP-A5, CP-X3)
        passwordUnlockBridge.register(this)
    }

    private fun isSignedIn(): Boolean = authStore.signedInProjectId.isNotEmpty()

    // The other modules' graphs, with the legacy call of each: `navigateSafely` for the privacy notice and troubleshooting (menu,
    // logo, About), `navigate` for the sync info's module selection and login (CP-S19)

    private fun navigateToPrivacyNotice() {
        findNavController().navigateSafely(this, DashboardFragmentDirections.actionDashboardFragmentToPrivacy())
    }

    private fun navigateToTroubleshooting() {
        findNavController().navigateSafely(this, DashboardFragmentDirections.actionDashboardFragmentToTroubleshooting())
    }

    private fun navigateToModuleSelection() {
        findNavController().navigate(R.id.action_dashboardFragment_to_moduleSelection)
    }

    // ShowPasswordDialog of Settings and About: the legacy SettingsFragment's and AboutFragment's dialog (default title, the gated
    // action's key)
    private fun showSettingsPasswordDialog(
        password: String,
        actionKey: String,
    ) {
        SettingsPasswordDialogFragment
            .newInstance(
                passwordToMatch = password,
                action = actionKey,
            ).show(childFragmentManager, SettingsPasswordDialogFragment.TAG)
    }

    // ShowPasswordDialog of Decline: the legacy LogoutSyncDeclineFragment's dialog (the logout title, no action key)
    private fun showDeclinePasswordDialog(password: String) {
        SettingsPasswordDialogFragment
            .newInstance(
                title = IDR.string.dashboard_password_lock_title_logout,
                passwordToMatch = password,
            ).show(childFragmentManager, SettingsPasswordDialogFragment.TAG)
    }

    // Settings' ConfigUpdated (P2-D7: a platform toast)
    private fun showConfigUpdatedToast() {
        Toast
            .makeText(
                requireContext(),
                IDR.string.dashboard_preference_update_config_finished,
                Toast.LENGTH_SHORT,
            ).show()
    }

    // Settings' RelaunchApp: as the legacy SettingsFragment.clearActivityStackAndRelaunchApp (PC-51/52)
    @Suppress("DEPRECATION") // overridePendingTransition, as the legacy call
    private fun relaunchApp() {
        activity?.finishAffinity()
        activity?.startActivity(Intent(context, DashboardActivity::class.java))
        activity?.overridePendingTransition(0, 0)
    }

    // About's Device ID click (CP-A2): the legacy toast, then the copy, in the legacy order
    private fun copyDeviceId() {
        Toast
            .makeText(
                requireContext(),
                IDR.string.dashboard_preference_copied_to_clipboard,
                Toast.LENGTH_SHORT,
            ).show()
        Clipboard.copyToClipboard(requireContext(), deviceId)
    }
}
