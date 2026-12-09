package com.simprints.feature.dashboard.host

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.IdRes
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.settings.syncinfo.SyncInfoUiAction
import com.simprints.feature.login.LoginContract
import com.simprints.feature.login.LoginParams
import com.simprints.feature.login.LoginResult
import com.simprints.feature.moduleselector.ModuleSelectorContract
import com.simprints.feature.moduleselector.ModuleSelectorResult
import com.simprints.infra.uibase.navigation.handleResult
import com.simprints.infra.uibase.navigation.navigateSafely
import com.simprints.infra.uibase.navigation.toBundle
import com.simprints.feature.login.R as LoginR

/*
 * Everything the dashboard reaches outside its Navigation 3 host: the other modules' XML graphs, the system settings intents and the
 * results that come back from those graphs. Every navigation uses `navigateSafely`: the Navigation 3 back stack does not change when an
 * XML graph opens, so a second tap before the shell's view goes away would otherwise open the graph twice.
 */

internal fun Fragment.navigateToPrivacyNotice() {
    findNavController().navigateSafely(this, DashboardFragmentDirections.actionDashboardFragmentToPrivacy())
}

internal fun Fragment.navigateToTroubleshooting() {
    findNavController().navigateSafely(this, DashboardFragmentDirections.actionDashboardFragmentToTroubleshooting())
}

internal fun Fragment.navigateToModuleSelection() {
    findNavController().navigateSafely(this, R.id.action_dashboardFragment_to_moduleSelection)
}

internal fun Fragment.navigateToLogin(params: LoginParams) {
    findNavController().navigateSafely(this, LoginR.id.graph_login, params.toBundle())
}

internal fun Fragment.openAppDetailsSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", requireContext().packageName, null)
        },
    )
}

internal fun Fragment.openWirelessSettings() {
    startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
}

/**
 * Forwards the module selection and login results, received on the back-stack entry of [destinationId], to [onAction] as sync info
 * actions. Call from `onViewCreated`: the listeners follow the view lifecycle.
 */
internal fun Fragment.registerSyncInfoResults(
    @IdRes destinationId: Int,
    onAction: (SyncInfoUiAction) -> Unit,
) {
    findNavController().handleResult<ModuleSelectorResult>(
        viewLifecycleOwner,
        destinationId,
        ModuleSelectorContract.DESTINATION,
    ) { result -> onAction(SyncInfoUiAction.ModuleSelectionResultReceived(result)) }

    findNavController().handleResult<LoginResult>(
        viewLifecycleOwner,
        destinationId,
        LoginContract.DESTINATION,
    ) { result -> onAction(SyncInfoUiAction.LoginResultReceived(result)) }
}
