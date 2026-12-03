package com.simprints.infra.composecommon.components

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.composecommon.theme.SimTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SimComponentsTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `button shows an all-caps label and reports clicks`() {
        var clicks = 0
        composeTestRule.setContent { SimTheme { SimButton("Sync now", { clicks++ }) } }

        composeTestRule.onNodeWithText("SYNC NOW").performClick()

        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `disabled button does not report clicks`() {
        var clicks = 0
        composeTestRule.setContent { SimTheme { SimButton("Sync now", { clicks++ }, enabled = false) } }

        composeTestRule.onNodeWithText("SYNC NOW").assertIsNotEnabled().performClick()

        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun `top app bar up navigation and overflow actions`() {
        var up = 0
        var settings = 0
        composeTestRule.setContent {
            SimTheme {
                SimTopAppBar(
                    title = "Dashboard",
                    onNavigateUp = { up++ },
                    overflowActions = listOf(SimMenuAction("Settings", { settings++ }, testTag = "dashboard_btn_settings")),
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Navigate up").performClick()
        composeTestRule.onNodeWithContentDescription("More options").performClick()
        composeTestRule.onNodeWithTag("dashboard_btn_settings").performClick()

        assertThat(up).isEqualTo(1)
        assertThat(settings).isEqualTo(1)
    }

    @Test
    fun `top app bar tags its up button when asked`() {
        var up = 0
        composeTestRule.setContent {
            SimTheme { SimTopAppBar(title = "Sync", onNavigateUp = { up++ }, navigationIconTestTag = "sync_info_btn_up") }
        }

        composeTestRule
            .onNodeWithTag("sync_info_btn_up")
            .assertContentDescriptionEquals("Navigate up")
            .assertHasClickAction()
            .performClick()

        assertThat(up).isEqualTo(1)
    }

    @Test
    fun `top app bar without an up tag adds no tag`() {
        composeTestRule.setContent { SimTheme { SimTopAppBar(title = "Sync", onNavigateUp = {}) } }

        composeTestRule.onNodeWithContentDescription("Navigate up").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.TestTag))
    }

    @Test
    fun `top app bar overflow menu exposes its entries' tags as resource ids and tags its button when asked`() {
        var settings = 0
        composeTestRule.setContent {
            SimTheme {
                SimTopAppBar(
                    title = "Dashboard",
                    overflowActions = listOf(SimMenuAction("Settings", { settings++ }, testTag = "main_btn_settings")),
                    overflowIconTestTag = "main_btn_menu",
                )
            }
        }

        composeTestRule
            .onNodeWithTag("main_btn_menu")
            .assertContentDescriptionEquals("More options")
            .assertHasClickAction()
            .performClick()
        composeTestRule
            .onNode(hasTestTag("main_btn_settings") and hasAnyAncestor(exposesTagsAsResourceIds()))
            .assertIsDisplayed()
            .performClick()

        assertThat(settings).isEqualTo(1)
        composeTestRule.onNodeWithTag("main_btn_settings").assertDoesNotExist()
    }

    @Test
    fun `top app bar without an overflow tag adds no tag`() {
        composeTestRule.setContent {
            SimTheme { SimTopAppBar(title = "Dashboard", overflowActions = listOf(SimMenuAction("Settings", {}))) }
        }

        composeTestRule.onNodeWithContentDescription("More options").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.TestTag))
    }

    @Test
    fun `switch preference toggles from the whole row`() {
        var checked = false
        composeTestRule.setContent {
            SimTheme { SimSwitchPreference(title = "Audio", checked = checked, onCheckedChange = { checked = it }) }
        }

        composeTestRule.onNodeWithText("Audio").performClick()

        assertThat(checked).isTrue()
    }

    @Test
    fun `switch preference exposes its state`() {
        composeTestRule.setContent {
            SimTheme {
                Column {
                    SimSwitchPreference(title = "On", checked = true, onCheckedChange = {})
                    SimSwitchPreference(title = "Off", checked = false, onCheckedChange = {})
                }
            }
        }

        composeTestRule.onNode(hasText("On")).assertIsOn()
        composeTestRule.onNode(hasText("Off")).assertIsOff()
    }

    @Test
    fun `single choice dialog reports the selected option`() {
        var selected = -1
        composeTestRule.setContent {
            SimTheme {
                SimSingleChoiceDialog(
                    title = "Language",
                    options = listOf("English", "Français"),
                    selectedIndex = 0,
                    onSelect = { selected = it },
                    onDismissRequest = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Français").performClick()

        assertThat(selected).isEqualTo(1)
    }

    @Test
    fun `single choice dialog without title shows only the options`() {
        composeTestRule.setContent {
            SimTheme {
                SimSingleChoiceDialog(
                    title = null,
                    options = listOf("English", "Français"),
                    selectedIndex = 0,
                    onSelect = {},
                    onDismissRequest = {},
                )
            }
        }

        composeTestRule.onNodeWithText("English").assertExists()
        composeTestRule.onNodeWithText("Language").assertDoesNotExist()
    }

    @Test
    fun `alert dialog exposes its tags as resource ids and tags its buttons`() {
        composeTestRule.setContent {
            SimTheme {
                SimAlertDialog(
                    message = "Logged out",
                    confirmText = "Close",
                    onConfirm = {},
                    onDismissRequest = {},
                    modifier = Modifier.testTag("screen_lbl_dialog"),
                    dismissText = "Cancel",
                    confirmTestTag = "screen_btn_close",
                    dismissTestTag = "screen_btn_cancel",
                )
            }
        }

        composeTestRule
            .onNode(hasTestTag("screen_lbl_dialog") and exposesTagsAsResourceIds())
            .assertExists()
        composeTestRule.onNodeWithTag("screen_btn_close").assertTextEquals("CLOSE")
        composeTestRule.onNodeWithTag("screen_btn_cancel").assertTextEquals("CANCEL")
    }

    @Test
    fun `single choice dialog exposes its tags as resource ids and tags its options`() {
        composeTestRule.setContent {
            SimTheme {
                SimSingleChoiceDialog(
                    title = null,
                    options = listOf("English", "Français"),
                    selectedIndex = 0,
                    onSelect = {},
                    onDismissRequest = {},
                    modifier = Modifier.testTag("settings_lbl_language_dialog"),
                    optionTestTag = { "settings_item_language_$it" },
                )
            }
        }

        composeTestRule
            .onNode(hasTestTag("settings_lbl_language_dialog") and exposesTagsAsResourceIds())
            .assertExists()
        composeTestRule.onNodeWithTag("settings_item_language_1").assertIsDisplayed()
    }

    private fun exposesTagsAsResourceIds() = SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true)
}
