package com.simprints.feature.dashboard

import android.os.Bundle
import androidx.navigation.findNavController
import com.simprints.core.tools.activity.BaseActivity
import com.simprints.feature.dashboard.requestlogin.LogoutReason
import com.simprints.feature.dashboard.requestlogin.RequestLoginFragmentArgs
import com.simprints.feature.storage.alert.ShowStorageAlertIfNecessaryUseCase
import com.simprints.infra.composecommon.insets.enableSimEdgeToEdge
import com.simprints.infra.composecommon.orientation.unlockOrientationForCompose
import com.simprints.infra.logging.Simber
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.simprints.infra.resources.R as IDR

@AndroidEntryPoint
class DashboardActivity : BaseActivity(R.layout.activity_dashboard_main) {
    @Inject
    lateinit var showStorageAlertIfNecessary: ShowStorageAlertIfNecessaryUseCase

    override fun onCreate(savedInstanceState: Bundle?) {
        // Both are no-ops unless the Compose UI flag is on (never in release). Edge-to-edge must run before the content view is
        // set, which BaseActivity(contentLayoutId) does inside super.onCreate. The manifest portrait lock stays for the legacy path.
        enableSimEdgeToEdge(BuildConfig.COMPOSE_UI_ENABLED)
        unlockOrientationForCompose(BuildConfig.COMPOSE_UI_ENABLED)
        super.onCreate(savedInstanceState)
    }

    override fun onStart() {
        super.onStart()
        showStorageAlertIfNecessary()
    }

    override fun onLogout(isProjectEnded: Boolean) {
        val logoutReason = if (isProjectEnded) {
            LogoutReason(
                title = getString(IDR.string.dashboard_sync_project_ending_alert_title),
                body = getString(IDR.string.dashboard_sync_project_ending_message),
            )
        } else {
            null
        }
        try {
            findNavController(R.id.nav_host_fragment).navigate(
                R.id.action_to_requestLoginFragment,
                RequestLoginFragmentArgs(logoutReason = logoutReason).toBundle(),
            )
        } catch (t: IllegalArgumentException) {
            Simber.i("Already on login screen or navigation graph not ready", t)
        }
    }
}
