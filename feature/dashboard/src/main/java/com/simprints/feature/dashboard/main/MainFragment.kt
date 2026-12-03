package com.simprints.feature.dashboard.main

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.simprints.core.DeviceID
import com.simprints.core.PackageVersionName
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.PasswordUnlockBridge
import com.simprints.feature.dashboard.databinding.FragmentMainBinding
import com.simprints.feature.dashboard.settings.SettingsShellActions
import com.simprints.feature.dashboard.settings.about.AboutShellActions
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoHostConfigs
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoPanel
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoRenderRules
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoViewModel
import com.simprints.feature.dashboard.settings.syncinfo.registerSyncInfoResults
import com.simprints.feature.dashboard.settings.syncinfo.syncInfoActions
import com.simprints.infra.composecommon.simComposeView
import com.simprints.infra.uibase.navigation.navigateSafely
import com.simprints.infra.uibase.password.SettingsPasswordDialogFragment
import com.simprints.infra.uibase.system.Clipboard
import com.simprints.infra.uibase.view.applySystemBarInsets
import com.simprints.infra.uibase.viewbinding.viewBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.simprints.feature.troubleshooting.R as TroubleshootingR
import com.simprints.infra.resources.R as IDR

@AndroidEntryPoint
internal class MainFragment : Fragment(R.layout.fragment_main) {
    private val viewModel by viewModels<MainViewModel>()
    private val binding by viewBinding(FragmentMainBinding::bind)

    // Compose path only (handoff sections 7.4, P2-D3, P2-D4): the shell owns the main card's sync info ViewModel, with the
    // lifetime of the nested legacy SyncInfoFragment, and the password unlock bridge of its Navigation 3 entries (Settings since
    // PR-7: the `language` key; About since PR-9: `logout` and `troubleshooting`). Both are lazy and touched only with the flag
    // on; the legacy path never creates them.
    private val syncInfoViewModel by viewModels<SyncInfoViewModel>()
    private val passwordUnlockBridge by lazy { PasswordUnlockBridge() }

    // Compose path only: the About entry's shell values (PR-9), as the legacy AboutFragment's injected fields
    @Inject
    @PackageVersionName
    lateinit var packageVersionName: String

    @Inject
    @DeviceID
    lateinit var deviceId: String

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? = if (BuildConfig.COMPOSE_UI_ENABLED) {
        // Sent before any collection, as the nested SyncInfoFragment does from its own onCreateView (CP-S17)
        syncInfoViewModel.onAction(
            SyncInfoUiAction.HostAttached(isPreLogoutUpSync = SyncInfoHostConfigs.MainCard.isSyncInfoLogoutOnComplete),
        )
        val actions = MainShellActions(
            onPrivacyNotice = ::navigateToPrivacyNotice,
            settings = SettingsShellActions(
                onOpenSyncInfo = ::navigateToSyncInfo,
                onShowPasswordDialog = ::showSettingsPasswordDialog,
                onConfigUpdated = ::showConfigUpdatedToast,
                onRelaunchApp = ::relaunchApp,
            ),
            settingsUnlocks = passwordUnlockBridge.settingsUnlocks,
            about = AboutShellActions(
                packageVersionName = packageVersionName,
                deviceId = deviceId,
                onShowPasswordDialog = ::showSettingsPasswordDialog,
                onNavigateToLogoutSync = ::navigateToLogoutSync,
                onNavigateToTroubleshooting = ::navigateToTroubleshooting,
                onCopyDeviceId = ::copyDeviceId,
            ),
            aboutUnlocks = passwordUnlockBridge.aboutUnlocks,
        )
        val syncInfoActions = syncInfoActions()
        simComposeView {
            MainNavHost(
                actions = actions,
                syncInfoCard = {
                    SyncInfoPanel(
                        viewModel = syncInfoViewModel,
                        config = SyncInfoHostConfigs.MainCard,
                        actions = syncInfoActions,
                    )
                },
            )
        }
    } else {
        super.onCreateView(inflater, container, savedInstanceState)
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        if (BuildConfig.COMPOSE_UI_ENABLED) {
            // Replaces the nested SyncInfoFragment's registration: the results come back to this destination (CP-S16)
            registerSyncInfoResults(syncInfoViewModel, SyncInfoRenderRules.currentDestinationId(SyncInfoHostConfigs.MainCard))
            // Replaces the legacy Settings and About Fragments' registrations: the entries' password dialog is shown on this
            // shell's child FragmentManager (CP-T5, CP-A5) and its `language` / `logout` / `troubleshooting` unlocks reach the
            // entry of their key through the bridge (BR-7)
            passwordUnlockBridge.register(this)
        } else {
            setupLegacyUi(view)
        }
    }

    private fun setupLegacyUi(view: View) {
        applySystemBarInsets(view)
        binding.dashboardToolbar.setOnMenuItemClickListener {
            menuItemClicked(it)
        }
        observeState()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.uiEffect.collect(::handleEffect) }
            }
        }
    }

    // MainUiEffect has no effects; collected anyway so every screen has wiring
    @Suppress("UNUSED_PARAMETER")
    private fun handleEffect(effect: MainUiEffect) = Unit

    private fun render(state: MainUiState) {
        // null: not loaded yet, the privacy notice menu item keeps its XML default (visible).
        state.isConsentRequired?.let { isConsentRequired ->
            binding.dashboardToolbar.menu
                .findItem(R.id.menuPrivacyNotice)
                .isVisible = isConsentRequired
        }
        binding.rootedDeviceError.isVisible = state.isRootedDeviceDetected
    }

    private fun menuItemClicked(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menuSettings -> navigateToSettings()
            R.id.menuPrivacyNotice -> navigateToPrivacyNotice()
        }
        return true
    }

    // Shared by both variants (section 8): the legacy menu and the Compose overflow menu navigate through the same calls.

    // Legacy path only: with the flag on, Settings is the Main Navigation 3 host's `SettingsKey` entry (PR-7, CP-M6) and the XML
    // destination is not reached.
    private fun navigateToSettings() {
        findNavController().navigateSafely(this, MainFragmentDirections.actionMainFragmentToSettingsFragment())
    }

    private fun navigateToPrivacyNotice() {
        findNavController().navigateSafely(this, MainFragmentDirections.actionMainFragmentToPrivacyNoticesFragment())
    }

    // Compose path: the Settings and About entries' navigation and effects (sections 5.5, 5.6). The legacy SettingsFragment and
    // AboutFragment keep their own calls (their path is frozen); these are the same calls from the Main destination. Finger selection
    // and About are the host's `FingerSelectionKey` (PR-8) and `AboutKey` (PR-9) entries, not shell calls.

    // The standalone sync info screen, through Main's existing action to the same destination as the legacy Settings action
    private fun navigateToSyncInfo() {
        findNavController().navigateSafely(this, MainFragmentDirections.actionMainFragmentToSyncInfoFragment())
    }

    // About's NavigateToLogoutSync: the logout graph by destination ID (section 7.3, no new action, P2-D2; the legacy
    // `action_aboutFragment_to_logout_navigation` carries no options)
    private fun navigateToLogoutSync() {
        findNavController().navigateSafely(this, R.id.logout_navigation)
    }

    // About's NavigateToTroubleshooting: the troubleshooting graph by destination ID (as above,
    // `action_aboutFragment_to_troubleshooting`)
    private fun navigateToTroubleshooting() {
        findNavController().navigateSafely(this, TroubleshootingR.id.graph_troubleshooting)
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

    // ShowPasswordDialog of Settings and About: the legacy SettingsFragment's and AboutFragment's dialog (default title, the gated
    // action's key), on this shell's child FragmentManager, where the bridge listens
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

    // ConfigUpdated (P2-D7: a platform toast)
    private fun showConfigUpdatedToast() {
        Toast
            .makeText(
                requireContext(),
                IDR.string.dashboard_preference_update_config_finished,
                Toast.LENGTH_SHORT,
            ).show()
    }

    // RelaunchApp: as the legacy SettingsFragment.clearActivityStackAndRelaunchApp (PC-51/52)
    @Suppress("DEPRECATION") // overridePendingTransition, as the legacy call
    private fun relaunchApp() {
        activity?.finishAffinity()
        activity?.startActivity(Intent(context, DashboardActivity::class.java))
        activity?.overridePendingTransition(0, 0)
    }
}
