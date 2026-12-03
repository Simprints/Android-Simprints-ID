package com.simprints.feature.dashboard.screenshots.compose

import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory

/*
 * Screenshots of the Compose screens (handoff section 13.5, P2-D9). They use the legacy reference names (`<screen>_<state>`) in
 * `src/test/screenshots/compose/`, so each image can be compared side by side with the legacy one in `src/test/screenshots/`,
 * plus `_landscape` and `_expanded` variants of each screen's main state. Record with
 * `./gradlew :feature:dashboard:recordRoborazziDebug --tests '*ComposeScreenshotTest*' -Psimprints.compose.feature-dashboard=true`.
 */

// Phone landscape: the legacy Pixel 5 device turned sideways.
internal const val PIXEL_5_LANDSCAPE = "w851dp-h393dp-normal-long-notround-land-440dpi-keyshidden-nonav"

// Expanded width (tablet landscape).
internal const val EXPANDED = RobolectricDeviceQualifiers.MediumTablet

@OptIn(ExperimentalRoborazziApi::class)
internal fun composeScreenshotPath(name: String) = "${roborazziSystemPropertyOutputDirectory()}/compose/$name.png"
