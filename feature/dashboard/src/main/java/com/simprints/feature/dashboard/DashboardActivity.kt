package com.simprints.feature.dashboard

import android.os.Bundle
import androidx.navigation.findNavController
import com.simprints.core.tools.activity.BaseActivity
import com.simprints.feature.dashboard.host.DashboardFragmentArgs
import com.simprints.feature.dashboard.requestlogin.LogoutReason
import com.simprints.feature.dashboard.requestlogin.RequestLoginFragmentArgs
import com.simprints.feature.storage.alert.ShowStorageAlertIfNecessaryUseCase
import com.simprints.infra.composecommon.insets.enableSimEdgeToEdge
import com.simprints.infra.composecommon.orientation.unlockOrientationForCompose
import com.simprints.infra.logging.Simber
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.simprints.infra.resources.R as IDR

/**
 * With the Compose UI flag on, the Activity hosts graph_dashboard_compose.xml, whose start destination `DashboardFragment` is the
 * single entry into Compose: every dashboard screen is a Navigation 3 entry inside it. With the flag off (always in release), it hosts
 * the legacy graph_dashboard.xml. The flag is a compile-time constant, so release folds the Compose branches away.
 */
@AndroidEntryPoint
class DashboardActivity : BaseActivity(
    if (BuildConfig.COMPOSE_UI_ENABLED) R.layout.activity_dashboard_compose else R.layout.activity_dashboard_main,
) {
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
            if (BuildConfig.COMPOSE_UI_ENABLED) {
                // Replaces the whole stack with a new Compose host that starts at the request login entry
                findNavController(R.id.nav_host_fragment).navigate(
                    R.id.action_to_dashboardFragment,
                    DashboardFragmentArgs(isLoggedOut = true, logoutReason = logoutReason).toBundle(),
                )
            } else {
                findNavController(R.id.nav_host_fragment).navigate(
                    R.id.action_to_requestLoginFragment,
                    RequestLoginFragmentArgs(logoutReason = logoutReason).toBundle(),
                )
            }
        } catch (t: IllegalArgumentException) {
            Simber.i("Already on login screen or navigation graph not ready", t)
        }
    }
}
