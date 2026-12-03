package com.simprints.feature.dashboard.compose

import android.content.Context
import android.provider.Settings

/**
 * Turns animations off, as the "Remove animations" developer option does (animator duration scale 0). Call before launching a
 * Fragment whose `ComposeView` may show an indeterminate progress indicator or a pulsing bar.
 *
 * Compositions created by a Compose test rule's `setContent` cancel infinite animations themselves. A `ComposeView` created by
 * a Fragment shell does not, and its infinite transitions request a frame on every frame, so Robolectric's
 * `ShadowLooper.idle()` (also run by `ActivityScenario` and `launchFragmentInHiltContainer`) never returns. With the scale at 0
 * an infinite transition jumps to its end state and stops requesting frames.
 */
internal fun Context.disableAnimations() {
    Settings.Global.putFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
}
