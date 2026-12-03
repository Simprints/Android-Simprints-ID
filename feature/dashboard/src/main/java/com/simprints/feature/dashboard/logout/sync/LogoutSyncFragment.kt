package com.simprints.feature.dashboard.logout.sync

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.PasswordUnlockBridge
import com.simprints.feature.dashboard.databinding.FragmentLogoutSyncBinding
import com.simprints.feature.dashboard.logout.LogoutNavHost
import com.simprints.feature.dashboard.logout.LogoutShellActions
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
import com.simprints.infra.uibase.view.applySystemBarInsets
import com.simprints.infra.uibase.viewbinding.viewBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.simprints.infra.resources.R as IDR

@AndroidEntryPoint
internal class LogoutSyncFragment : Fragment(R.layout.fragment_logout_sync) {
    private val viewModel by viewModels<LogoutSyncViewModel>()
    private val binding by viewBinding(FragmentLogoutSyncBinding::bind)

    // Compose path only (handoff sections 7.4, P2-D3): the shell owns the logout panel's sync info ViewModel, with the lifetime of
    // the nested legacy SyncInfoFragment, so the pre-logout sync and its auto-logout keep running while another destination is on
    // top (CP-L4). Lazy and touched only with the flag on; the legacy path never creates it.
    private val syncInfoViewModel by viewModels<SyncInfoViewModel>()

    // Compose path only (P2-D4, BR-7): routes the Decline entry's password unlocks from this shell's child FragmentManager to the
    // entry. Lazy and touched only with the flag on.
    private val passwordUnlockBridge by lazy { PasswordUnlockBridge() }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? = if (BuildConfig.COMPOSE_UI_ENABLED) {
        // Sent before any collection, as the nested SyncInfoFragment does from its own onCreateView: pre-logout mode (CP-S17,
        // PC-39)
        syncInfoViewModel.onAction(
            SyncInfoUiAction.HostAttached(isPreLogoutUpSync = SyncInfoHostConfigs.LogoutPanel.isSyncInfoLogoutOnComplete),
        )
        val actions = LogoutShellActions(
            onNavigateUp = ::navigateUp,
            onShowDeclinePasswordDialog = ::showDeclinePasswordDialog,
        )
        val declineUnlocks = passwordUnlockBridge.declineUnlocks
        val syncInfoActions = syncInfoActions()
        simComposeView {
            LogoutNavHost(
                actions = actions,
                syncInfoPanel = {
                    SyncInfoPanel(
                        viewModel = syncInfoViewModel,
                        config = SyncInfoHostConfigs.LogoutPanel,
                        actions = syncInfoActions,
                    )
                },
                declineUnlocks = declineUnlocks,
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
            registerSyncInfoResults(syncInfoViewModel, SyncInfoRenderRules.currentDestinationId(SyncInfoHostConfigs.LogoutPanel))
            // Replaces the legacy Decline Fragment's registration: the Decline entry's password dialog is shown on this shell's
            // child FragmentManager (CP-X3)
            passwordUnlockBridge.registerForDecline(this)
        } else {
            setupLegacyUi(view)
        }
    }

    private fun setupLegacyUi(view: View) {
        applySystemBarInsets(view)
        initViews()
        observeState()
    }

    private fun initViews() = with(binding) {
        logoutSyncToolbar.setNavigationOnClickListener {
            navigateUp()
        }
        logoutWithoutSyncButton.setOnClickListener {
            navigateToDecline()
        }
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.uiEffect.collect(::handleEffect) }
            }
        }
    }

    private fun render(state: LogoutSyncUiState) {
        // null: no value yet, the button and the info text keep their XML defaults.
        val isLogoutWithoutSyncVisible = state.isLogoutWithoutSyncVisible ?: return
        val visibility = if (isLogoutWithoutSyncVisible) View.VISIBLE else View.INVISIBLE
        binding.logoutSyncInfo.visibility = visibility
        binding.logoutWithoutSyncButton.visibility = visibility
    }

    // LogoutSyncUiEffect has no effects; collected anyway so every screen has the same wiring
    @Suppress("UNUSED_PARAMETER")
    private fun handleEffect(effect: LogoutSyncUiEffect) = Unit

    // Shared by both variants (section 8): the legacy toolbar and the Compose shell lambda navigate up through the same call.
    private fun navigateUp() {
        findNavController().popBackStack()
    }

    // Legacy path only: with the flag on, Decline is the Logout Navigation 3 host's `LogoutSyncDeclineKey` entry (PR-6, CP-L3) and
    // the XML destination is not reached.
    private fun navigateToDecline() {
        findNavController().navigateSafely(
            this,
            LogoutSyncFragmentDirections.actionLogoutSyncFragmentToLogoutSyncDeclineFragment(),
        )
    }

    // Compose path: the Decline entry's ShowPasswordDialog effect (section 5.9), with the legacy Decline Fragment's arguments (the
    // logout title, no action key: every unlock is the Decline screen's)
    private fun showDeclinePasswordDialog(password: String) {
        SettingsPasswordDialogFragment
            .newInstance(
                title = IDR.string.dashboard_password_lock_title_logout,
                passwordToMatch = password,
            ).show(childFragmentManager, SettingsPasswordDialogFragment.TAG)
    }
}
