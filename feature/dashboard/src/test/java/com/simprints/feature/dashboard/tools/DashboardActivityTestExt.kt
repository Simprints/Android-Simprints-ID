package com.simprints.feature.dashboard.tools

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.Parcel
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
import com.simprints.feature.dashboard.DashboardActivity
import com.simprints.feature.dashboard.R
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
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

/** The activity's NavController (`nav_host_fragment`), read on the main thread. */
internal fun ActivityScenario<DashboardActivity>.dashboardNavController(): NavController {
    lateinit var navController: NavController
    onActivity { navController = it.findNavController(R.id.nav_host_fragment) }
    return navController
}

/** The activity's NavController (`nav_host_fragment`) of an activity built by Robolectric (process death tests). */
internal fun ActivityController<DashboardActivity>.dashboardNavController(): NavController = get().findNavController(R.id.nav_host_fragment)

/** The Fragment of the current XML destination of `nav_host_fragment`. */
internal fun FragmentActivity.currentDestinationFragment(): Fragment = checkNotNull(
    supportFragmentManager
        .findFragmentById(R.id.nav_host_fragment)
        ?.childFragmentManager
        ?.primaryNavigationFragment,
)

/** The Fragment of the current XML destination of `nav_host_fragment`, read on the main thread. */
internal fun ActivityScenario<DashboardActivity>.currentDestinationFragment(): Fragment {
    lateinit var fragment: Fragment
    onActivity { fragment = it.currentDestinationFragment() }
    return fragment
}

/** Process death writes the saved state to a parcel; does the same, so only parcelable state comes back. */
internal fun Bundle.parcelled(): Bundle {
    val parcel = Parcel.obtain()
    try {
        writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        return checkNotNull(Bundle.CREATOR.createFromParcel(parcel)).also { it.classLoader = DashboardActivity::class.java.classLoader }
    } finally {
        parcel.recycle()
    }
}

/** The saved state of [this] activity as process death would keep it (written to a parcel), then the activity destroyed. */
internal fun ActivityController<DashboardActivity>.saveAndDestroyForProcessDeath(): Bundle {
    val saved = Bundle().also { saveInstanceState(it) }.parcelled()
    pause().stop().destroy()
    return saved
}
