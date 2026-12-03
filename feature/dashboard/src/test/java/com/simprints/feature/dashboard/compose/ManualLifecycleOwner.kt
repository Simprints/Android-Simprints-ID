package com.simprints.feature.dashboard.compose

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry

/**
 * A lifecycle owner that a test moves between states, provided to a route through `LocalLifecycleOwner`. It stands in for the
 * Fragment view lifecycle that hosts the route, so tests can check what a route does while CREATED, STARTED and RESUMED.
 * Create it with [create]; state changes run on the UI thread and the test waits for the composition to settle.
 */
internal class ManualLifecycleOwner private constructor() : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle = registry

    fun moveTo(
        composeTestRule: ComposeTestRule,
        state: Lifecycle.State,
    ) {
        composeTestRule.runOnUiThread { registry.currentState = state }
        composeTestRule.waitForIdle()
    }

    companion object {
        fun create(
            composeTestRule: ComposeTestRule,
            state: Lifecycle.State,
        ): ManualLifecycleOwner {
            lateinit var owner: ManualLifecycleOwner
            composeTestRule.runOnUiThread { owner = ManualLifecycleOwner().also { it.registry.currentState = state } }
            return owner
        }
    }
}
