package com.simprints.feature.dashboard.compose

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnResumeEffectTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val calls = mutableListOf<String>()

    @Test
    fun `calls onResume only once resumed`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.STARTED)
        setContent(lifecycleOwner) { calls += "first" }
        assertThat(calls).isEmpty()

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)

        assertThat(calls).containsExactly("first")
    }

    @Test
    fun `calls onResume on entering composition while resumed and again on each resume`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED)
        setContent(lifecycleOwner) { calls += "first" }
        assertThat(calls).containsExactly("first")

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)

        assertThat(calls).containsExactly("first", "first")
    }

    @Test
    fun `a new lambda does not restart the effect and the latest one is called on the next resume`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED)
        var label by mutableStateOf("first")
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                val current = label
                OnResumeEffect { calls += current }
            }
        }
        composeTestRule.waitForIdle()

        label = "second"
        composeTestRule.waitForIdle()
        assertThat(calls).containsExactly("first")

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)

        assertThat(calls).containsExactly("first", "second").inOrder()
    }

    private fun setContent(
        lifecycleOwner: ManualLifecycleOwner,
        onResume: () -> Unit,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                OnResumeEffect(onResume)
            }
        }
        composeTestRule.waitForIdle()
    }
}
