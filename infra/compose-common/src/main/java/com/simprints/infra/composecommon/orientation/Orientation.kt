package com.simprints.infra.composecommon.orientation

import android.app.Activity
import android.content.pm.ActivityInfo

/**
 * Compose screens must support every orientation (docs/migration/compose-ui.md §3, adaptive layout). Host
 * Activities that are orientation-locked in the manifest call this in `onCreate` with their module's
 * `BuildConfig.COMPOSE_UI_ENABLED`; the cleanup PR removes the manifest lock and this call.
 *
 * While a module is partially migrated, its legacy screens also rotate in flag-on builds (debug/staging only).
 */
fun Activity.unlockOrientationForCompose(enabled: Boolean) {
    if (enabled) {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
}
