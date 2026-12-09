package com.simprints.feature.dashboard.settings.syncinfo

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.IdRes
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.simprints.feature.dashboard.R
import com.simprints.feature.login.LoginContract
import com.simprints.feature.login.LoginParams
import com.simprints.feature.login.LoginResult
import com.simprints.feature.moduleselector.ModuleSelectorContract
import com.simprints.feature.moduleselector.ModuleSelectorResult
import com.simprints.infra.uibase.navigation.handleResult
import com.simprints.infra.uibase.navigation.toBundle
import com.simprints.feature.login.R as LoginR

/*
 * Navigation, intents and result wiring of a sync info host (handoff section 6.1). The legacy Fragments navigate with the functions
 * below; the Compose host (`DashboardFragment`) opens the same intents and registers the results with [registerSyncInfoResults]. The
 * calls keep their legacy form: `navigate`, not `navigateSafely` (CP-S19, O-8).
 */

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

internal fun Fragment.navigateToModuleSelection() {
    findNavController().navigate(R.id.action_syncInfoFragment_to_moduleSelection)
}

internal fun Fragment.navigateToStandaloneSyncInfo() {
    findNavController().navigate(R.id.syncInfoFragment)
}

internal fun Fragment.navigateToLogin(params: LoginParams) {
    findNavController().navigate(LoginR.id.graph_login, params.toBundle())
}

/**
 * Forwards the module selection and login results, received on the back-stack entry of [destinationId] (the host's
 * destination), to [onAction] as sync info actions (CP-S16). Call from `onViewCreated`: the listeners follow the view lifecycle.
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
