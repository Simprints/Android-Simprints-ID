package com.simprints.infra.composecommon

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ObserveEffectsTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var lifecycleOwner: TestLifecycleOwner
    private val effects = Channel<String>(Channel.BUFFERED)
    private val received = mutableListOf<String>()

    @Before
    fun setUp() {
        composeTestRule.runOnUiThread { lifecycleOwner = TestLifecycleOwner() }
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                ObserveEffects(effects.receiveAsFlow()) { received += it }
            }
        }
    }

    @Test
    fun `delivers effects while started`() {
        moveTo(Lifecycle.State.RESUMED)

        effects.trySend("first")
        composeTestRule.waitForIdle()

        assertThat(received).containsExactly("first")
    }

    @Test
    fun `buffers effects while stopped and delivers them once started again`() {
        moveTo(Lifecycle.State.RESUMED)
        moveTo(Lifecycle.State.CREATED)

        effects.trySend("while-stopped")
        composeTestRule.waitForIdle()
        assertThat(received).isEmpty()

        moveTo(Lifecycle.State.STARTED)
        composeTestRule.waitForIdle()
        assertThat(received).containsExactly("while-stopped")
    }

    private fun moveTo(state: Lifecycle.State) {
        composeTestRule.runOnUiThread { lifecycleOwner.registry.currentState = state }
        composeTestRule.waitForIdle()
    }

    private class TestLifecycleOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this).apply { currentState = Lifecycle.State.CREATED }
        override val lifecycle: Lifecycle = registry
    }
}
