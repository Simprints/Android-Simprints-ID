package com.simprints.infra.composecommon

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.fragment.app.Fragment
import androidx.fragment.app.testing.launchFragmentInContainer
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.composecommon.theme.SimPalette
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SimComposeViewTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `root exposes test tags as resource ids`() {
        composeTestRule.setContent {
            SimComposeRoot { Text("content", Modifier.testTag("screen_lbl_content")) }
        }

        composeTestRule.onNodeWithTag("screen_lbl_content").assertIsDisplayed()
        composeTestRule
            .onNode(SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true))
            .assertExists()
    }

    @Test
    fun `root provides SimTheme`() {
        var primary: Any? = null
        var interactive: Any? = null
        composeTestRule.setContent {
            SimComposeRoot {
                primary = SimTheme.colors.primary
                interactive = SimTheme.extendedColors.interactive
            }
        }

        composeTestRule.waitForIdle()
        assertThat(primary).isEqualTo(SimPalette.Blue)
        assertThat(interactive).isEqualTo(SimPalette.Orange)
    }

    @Test
    fun `fragment shell hosts a ComposeView`() {
        val scenario = launchFragmentInContainer<ShellFragment>()

        scenario.onFragment { fragment ->
            assertThat(fragment.view).isInstanceOf(ComposeView::class.java)
        }
    }

    class ShellFragment : Fragment() {
        override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?,
        ): View = simComposeView { Text("shell") }
    }
}
