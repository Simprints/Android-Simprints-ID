package com.simprints.feature.dashboard.compose

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.simprints.testtools.hilt.HiltTestActivity

/**
 * `HiltTestActivity` (used by `launchFragmentInHiltContainer` and the Fragment tests) never calls `setContentView`, so its
 * window has none of the view tree owners `ComponentActivity` installs there. A Navigation 3 `NavDisplay` needs one of them,
 * the `NavigationEventDispatcherOwner` (back handling); without it composition fails with "No NavigationEventDispatcher was
 * provided". In production `DashboardActivity` sets its content view (BaseActivity), so the owners are there.
 *
 * Installs the owners, as `setContentView` would, on every `HiltTestActivity` created until the returned handle is closed,
 * including activities re-created by `ActivityScenario.recreate()`. Other activities (`DashboardActivity`) are left alone, so a
 * test of a real activity still proves that the activity installs the owners itself. Call before launching; close in `@After`.
 */
internal fun Application.installViewTreeOwnersOnNewActivities(): AutoCloseable {
    val callbacks = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) {
            if (activity is HiltTestActivity) activity.initializeViewTreeOwners()
        }

        override fun onActivityStarted(activity: Activity) = Unit

        override fun onActivityResumed(activity: Activity) = Unit

        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivityStopped(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(
            activity: Activity,
            outState: Bundle,
        ) = Unit

        override fun onActivityDestroyed(activity: Activity) = Unit
    }
    registerActivityLifecycleCallbacks(callbacks)
    return AutoCloseable { unregisterActivityLifecycleCallbacks(callbacks) }
}
