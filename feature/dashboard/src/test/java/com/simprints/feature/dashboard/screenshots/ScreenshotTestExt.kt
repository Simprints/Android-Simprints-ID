package com.simprints.feature.dashboard.screenshots

import android.os.Looper
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import org.robolectric.Shadows.shadowOf
import com.simprints.infra.resources.R as IDR

/*
 * Reference screenshots of the legacy XML screens (Compose migration Phase 2). Record with
 * `./gradlew :feature:dashboard:recordRoborazziDebug --tests '*ScreenshotTest*'`; images land in `src/test/screenshots`.
 * File names are `<screen>_<state>.png` so that the Compose screens can be compared against them.
 */

// The theme DashboardActivity runs with in the app (id/AndroidManifest.xml).
internal val APP_THEME = IDR.style.Theme_Simprints

// The output directory the simprints.testing.screenshot plugin configures (src/test/screenshots).
@OptIn(ExperimentalRoborazziApi::class)
private fun screenshotPath(name: String) = "${roborazziSystemPropertyOutputDirectory()}/$name.png"

/** Captures the focused window's root view (the activity, toolbar included). */
internal fun captureRoot(name: String) {
    shadowOf(Looper.getMainLooper()).idle()
    onView(isRoot()).captureRoboImage(screenshotPath(name))
}

/** Captures every window on screen composited, so that dialogs and popups are drawn over the activity. */
@OptIn(ExperimentalRoborazziApi::class)
internal fun captureScreen(name: String) {
    shadowOf(Looper.getMainLooper()).idle()
    captureScreenRoboImage(screenshotPath(name))
}
