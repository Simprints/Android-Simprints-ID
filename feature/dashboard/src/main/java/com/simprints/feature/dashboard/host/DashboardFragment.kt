package com.simprints.feature.dashboard.host

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.navArgs
import com.simprints.core.DeviceID
import com.simprints.core.PackageVersionName
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.base.BaseKey
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineShellActions
import com.simprints.feature.dashboard.main.MainShellActions
import com.simprints.feature.dashboard.requestlogin.RequestLoginKey
import com.simprints.feature.dashboard.requestlogin.RequestLoginShellActions
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.composecommon.simComposeView
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import com.simprints.infra.uibase.system.Clipboard
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import com.simprints.infra.resources.R as IDR

/**
 * The dashboard's single entry into Compose (start destination of graph_dashboard.xml); its view is [DashboardNavHost].
 *
 * The shell keeps everything that needs a Fragment, so no entry touches the NavController, the FragmentManager or the Activity.
 * Each entry gets only what it needs, as its `<Screen>ShellActions`: navigation to other modules' XML graphs and system settings
 * (`DashboardShellNavigation.kt`), the module selection and login results, the settings password dialog (unlocks routed by
 * [PasswordUnlockBridge]), toasts, the clipboard and the app relaunch.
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
        val startKey = if (args.isLoggedOut) RequestLoginKey(args.logoutReason) else BaseKey
        val requestLogin = RequestLoginShellActions(
            deviceId = deviceId,
            packageVersionName = packageVersionName,
            onOpenTroubleshooting = { navigateToTroubleshooting() },
        )
        val main = MainShellActions(onPrivacyNotice = { navigateToPrivacyNotice() })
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
            onNavigateToTroubleshooting = { navigateToTroubleshooting() },
            onCopyDeviceId = ::copyDeviceId,
            passwordUnlocks = passwordUnlockBridge.aboutUnlocks,
        )
        val syncInfo = SyncInfoShellActions(
            onNavigateToLogin = { params -> navigateToLogin(params) },
            onSelectModules = { navigateToModuleSelection() },
            onOpenAppDetailsSettings = { openAppDetailsSettings() },
            onOpenWirelessSettings = { openWirelessSettings() },
        )
        val logoutSyncDecline = LogoutSyncDeclineShellActions(
            onShowPasswordDialog = ::showDeclinePasswordDialog,
            passwordUnlocks = passwordUnlockBridge.declineUnlocks,
        )
        return simComposeView {
            DashboardNavHost(
                startKey = startKey,
                isSignedIn = ::isSignedIn,
                requestLogin = requestLogin,
                main = main,
                settings = settings,
                about = about,
                syncInfo = syncInfo,
                syncInfoResults = syncInfoResults.receiveAsFlow(),
                logoutSyncDecline = logoutSyncDecline,
            )
        }
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        // The module selection and login results come back to this destination
        registerSyncInfoResults(R.id.dashboardFragment) { action -> syncInfoResults.trySend(action) }
        // The password dialog of Settings, About and Decline is shown on this Fragment's child FragmentManager
        passwordUnlockBridge.register(this)
    }

    private fun isSignedIn(): Boolean = authStore.signedInProjectId.isNotEmpty()

    // Settings and About: default title, keyed by the gated action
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

    // Decline: logout title, no action key
    private fun showDeclinePasswordDialog(password: String) {
        SettingsPasswordDialogFragment
            .newInstance(
                title = IDR.string.dashboard_password_lock_title_logout,
                passwordToMatch = password,
            ).show(childFragmentManager, SettingsPasswordDialogFragment.TAG)
    }

    private fun showConfigUpdatedToast() {
        Toast
            .makeText(
                requireContext(),
                IDR.string.dashboard_preference_update_config_finished,
                Toast.LENGTH_SHORT,
            ).show()
    }

    // Restarts the app on the dashboard without a transition
    @Suppress("DEPRECATION") // overridePendingTransition
    private fun relaunchApp() {
        activity?.finishAffinity()
        activity?.startActivity(Intent(context, DashboardActivity::class.java))
        activity?.overridePendingTransition(0, 0)
    }

    // Toast first, then copy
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
