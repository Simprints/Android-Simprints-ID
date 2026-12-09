package com.simprints.feature.dashboard.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleResumeEffect

/**
 * Calls [onResume] each time the lifecycle owner resumes, and once on entering composition while it is already resumed. The
 * latest [onResume] is called, so a new lambda does not restart the effect.
 */
@Composable
internal fun OnResumeEffect(onResume: () -> Unit) {
    val currentOnResume by rememberUpdatedState(onResume)
    LifecycleResumeEffect(Unit) {
        currentOnResume()
        onPauseOrDispose { }
    }
}
