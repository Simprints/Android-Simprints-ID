package com.simprints.feature.dashboard.requestlogin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.compose.runtime.mutableStateOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.simprints.core.DeviceID
import com.simprints.core.PackageVersionName
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.databinding.FragmentRequestLoginBinding
import com.simprints.feature.troubleshooting.AutoResettingClickCounter
import com.simprints.infra.authstore.AuthStore
import com.simprints.infra.composecommon.simComposeView
import com.simprints.infra.uibase.navigation.navigateSafely
import com.simprints.infra.uibase.viewbinding.viewBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.simprints.infra.resources.R as IDR

@AndroidEntryPoint
internal class RequestLoginFragment : Fragment(R.layout.fragment_request_login) {
    private val binding by viewBinding(FragmentRequestLoginBinding::bind)
    private val args: RequestLoginFragmentArgs by navArgs()

    @PackageVersionName
    @Inject
    lateinit var packageVersionName: String

    @DeviceID
    @Inject
    lateinit var deviceId: String

    @Inject
    lateinit var authStore: AuthStore

    private var wasLogoutReasonDisplayed = false

    // Compose variant only: the logout reason dialog on screen, set by the show-once decision and cleared when dismissed. Held by
    // the Fragment instance (not saved), so a re-created Fragment never shows it again, as the legacy AlertDialog (CP-R5).
    // Lazy, so Compose runtime code runs only inside COMPOSE_UI_ENABLED branches (never in release).
    private val composeLogoutReason by lazy { mutableStateOf<LogoutReason?>(null) }

    // Requires so many clicks in short window to make it less likely to open on accident
    private val clickCounter = AutoResettingClickCounter(requiredClicks = 10)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Restored once per Fragment instance, not per view: a view re-created from the back stack (for example after
        // troubleshooting) keeps the flag, so the dialog shows once per logout.
        wasLogoutReasonDisplayed = savedInstanceState?.getBoolean(KEY_WAS_LOGOUT_REASON_DISPLAYED) ?: false
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View? = if (BuildConfig.COMPOSE_UI_ENABLED) {
        simComposeView {
            RequestLoginScreen(
                deviceId = deviceId,
                versionName = packageVersionName,
                logoutReason = composeLogoutReason.value,
                onLogoClick = ::onLogoClicked,
                onLogoutReasonDismissed = { composeLogoutReason.value = null },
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
            showLogoutReasonOnce { composeLogoutReason.value = it }
        } else {
            setupLegacyUi()
        }
    }

    private fun setupLegacyUi() {
        binding.tvDeviceId.text = getString(IDR.string.dashboard_request_login_device_id, deviceId)
        binding.simprintsIdVersionTextView.text =
            String.format(getString(IDR.string.dashboard_request_login_simprints_version), packageVersionName)
        showLogoutReasonOnce(::displayLogoutReasonDialog)

        binding.loginImageViewLogo.setOnClickListener { onLogoClicked() }
    }

    /**
     * Show-once decision shared by both variants: the logout reason from the arguments is displayed at most once per Fragment
     * instance. The flag is restored in [onCreate], so neither a view re-created from the back stack nor a re-created Fragment
     * (configuration change, process death) shows it again, even if the dialog was dismissed by the re-creation (CP-R4, CP-R5).
     */
    private fun showLogoutReasonOnce(display: (LogoutReason) -> Unit) {
        args.logoutReason?.takeIf { !wasLogoutReasonDisplayed }?.let { logoutReason ->
            wasLogoutReasonDisplayed = true
            display(logoutReason)
        }
    }

    // Shared by both variants: enough quick taps on the logo open troubleshooting.
    private fun onLogoClicked() {
        if (clickCounter.handleClick(lifecycleScope)) {
            findNavController().navigateSafely(this, RequestLoginFragmentDirections.actionRequestLoginFragmentToTroubleshooting())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_WAS_LOGOUT_REASON_DISPLAYED, wasLogoutReasonDisplayed)
    }

    override fun onResume() {
        super.onResume()
        if (authStore.signedInProjectId.isNotEmpty()) {
            findNavController().navigateSafely(this, RequestLoginFragmentDirections.actionRequestLoginFragmentToMainFragment())
        }
    }

    private fun displayLogoutReasonDialog(logoutReason: LogoutReason) {
        wasLogoutReasonDisplayed = true
        AlertDialog
            .Builder(requireContext())
            .setTitle(logoutReason.title)
            .setMessage(logoutReason.body)
            .setPositiveButton(
                getString(IDR.string.dashboard_request_login_close_reason_dialog),
            ) { di, _ -> di.dismiss() }
            .create()
            .show()
    }

    companion object {
        private const val KEY_WAS_LOGOUT_REASON_DISPLAYED = "KEY_LOGOUT_REASON"
    }
}
