package com.simprints.feature.dashboard.tools

import android.app.Application
import android.content.ComponentName
import android.content.Context
import com.simprints.feature.dashboard.DashboardActivity
import org.robolectric.Shadows.shadowOf
import com.simprints.infra.resources.R as IDR

/**
 * The library manifest declares no theme; in production `:id` sets `Theme.Simprints` on the application. Robolectric does not merge
 * the app manifest, so this gives [DashboardActivity] the same theme.
 */
internal fun Context.applyDashboardAppTheme() {
    val component = ComponentName(this, DashboardActivity::class.java)
    val activityInfo = packageManager.getActivityInfo(component, 0)
    activityInfo.theme = IDR.style.Theme_Simprints
    shadowOf(packageManager).addOrUpdateActivity(activityInfo)
}

/**
 * Below API 33 `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)` (used by `BaseActivity.onStart`) needs the app-private
 * permission that androidx.core adds to the app's merged manifest. Grants it to the application ([this]) as the installed app has it.
 */
internal fun Context.grantNotExportedReceiverPermission() {
    shadowOf(this as Application).grantPermissions("$packageName.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
}
