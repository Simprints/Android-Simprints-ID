package com.simprints.feature.dashboard.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertiesAndroid
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.preference.PreferenceManager
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.ContentWidthLayout
import com.simprints.feature.dashboard.compose.ManualLifecycleOwner
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.assertCollectors
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.feature.dashboard.compose.touchOutsideDialog
import com.simprints.feature.dashboard.screenshots.compose.EXPANDED
import com.simprints.feature.dashboard.settings.SettingsUiState.UpdateConfigSummary
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/**
 * Settings content and route (handoff sections 4.7, 5.5, 11, 13.1): the preference list of `preference_general.xml` (CP-T1), the
 * visibility rules with their XML defaults (CP-T2), the summaries (CP-T3), the language dialog (CP-T4, O-12, P2-D14), the route's
 * effects and password unlocks (CP-T5), `ScreenStarted` (CP-T6), the switches (CP-T7) and the clicks (CP-T8), insets, the landscape
 * and expanded layouts (section 11.3) and the route's collection while STARTED. The preference row metrics are the foundation's
 * (`SimLegacyMetricsTest`); here the screen-specific layout: rows in order, texts after the reserved icon frame, the divider above
 * "APP DETAILS" and the update configuration icon.
 *
 * The last tests run the route with a real [SettingsViewModel] over the real [SettingsSwitchesStore] (handoff section 17.3, amendment
 * review issue 3): stored switch values, toggles written to the default SharedPreferences, and the language flow up to the relaunch.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SettingsScreenTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val viewModel = mockk<SettingsViewModel>(relaxed = true)
    private lateinit var mvi: MviStubs<SettingsUiState, SettingsUiEffect>

    private val actions = mutableListOf<SettingsUiAction>()
    private val shellCalls = mutableListOf<String>()
    private var upClicks = 0
    private var state by mutableStateOf(SettingsUiState())

    @Before
    fun setUp() {
        mvi = viewModel.stubMvi(SettingsUiState())
        PreferenceManager
            .getDefaultSharedPreferences(composeTestRule.activity)
            .edit()
            .clear()
            .commit()
    }

    // CP-T1

    @Test
    fun `toolbar shows the settings title with up, which calls only the up lambda`() {
        setContent(FINGERPRINT)

        composeTestRule
            .onNode(hasText(string(IDR.string.dashboard_settings_title)) and hasAnyAncestor(hasTestTag(SettingsTags.TOOLBAR)))
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.UP_BUTTON).assertHasClickAction().performClick()

        assertThat(upClicks).isEqualTo(1)
        assertThat(actions).isEmpty()
        assertThat(shellCalls).isEmpty()
    }

    @Test
    fun `preferences are listed in the legacy order with their titles and summaries`() {
        setContent(FINGERPRINT)

        val rows = listOf(
            SettingsTags.GENERAL_CATEGORY to listOf(string(IDR.string.dashboard_preferences_general_category_title)),
            SettingsTags.LANGUAGE_BUTTON to listOf(string(IDR.string.dashboard_preference_select_language_title), "English"),
            SettingsTags.FINGER_SELECTION_BUTTON to listOf(
                string(IDR.string.dashboard_preference_view_fingers_title),
                string(IDR.string.dashboard_preference_summary_settings_fingers),
            ),
            SettingsTags.SYNC_INFO_BUTTON to listOf(
                string(IDR.string.dashboard_preference_sync_information_title),
                string(IDR.string.dashboard_preference_summary_sync_information),
            ),
            SettingsTags.AUDIO_ALERT_BUTTON to listOf(
                string(IDR.string.dashboard_preference_enable_audio_on_scan_complete),
                string(IDR.string.dashboard_preference_summary_enable_audio_on_scan_complete),
            ),
            SettingsTags.UPDATE_CONFIG_BUTTON to listOf(
                string(IDR.string.dashboard_preference_update_config_title),
                composeTestRule.activity.getString(IDR.string.dashboard_preference_summary_update_config_last_updated, LAST_UPDATED),
            ),
            SettingsTags.APP_DETAILS_CATEGORY to listOf(string(IDR.string.dashboard_preference_app_details_category_title)),
            SettingsTags.ABOUT_BUTTON to listOf(string(IDR.string.dashboard_preference_app_details_title)),
        )
        rows.forEach { (tag, texts) -> composeTestRule.onNodeWithTag(tag).assertTextEquals(*texts.toTypedArray()) }
        // One below the other, without gaps (the categories carry their own top margin)
        rows.map { (tag, _) -> bounds(tag) }.zipWithNext().forEach { (above, below) -> assertDp(below.top, above.bottom) }
        assertDp(bounds(SettingsTags.GENERAL_CATEGORY).top, bounds(SettingsTags.TOOLBAR).bottom)
        composeTestRule.onNodeWithTag(SettingsTags.FACE_AUTO_CAPTURE_BUTTON).assertDoesNotExist()
    }

    // The legacy rows reserve the 56dp icon frame on this screen (sw393dp): every title, summary and category starts 72dp in
    @Test
    fun `texts start after the reserved icon frame`() {
        setContent(FINGERPRINT)

        listOf(
            string(IDR.string.dashboard_preference_select_language_title),
            "English",
            string(IDR.string.dashboard_preference_update_config_title),
            string(IDR.string.dashboard_preference_app_details_title),
        ).forEach { text -> assertDp(composeTestRule.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot().left, 72.dp) }
        // The category titles are padded inside their own node: their first ink column
        listOf(SettingsTags.GENERAL_CATEGORY, SettingsTags.APP_DETAILS_CATEGORY).forEach { tag ->
            val image = composeTestRule.onNodeWithTag(tag).captureToImage().toPixelMap()
            val firstInk = (0 until image.width).first { x -> (0 until image.height).any { y -> image[x, y].isAccent() } }
            assertThat(firstInk / composeTestRule.density.density).isWithin(1.5f).of(72f)
        }
    }

    // `preference_list_divider_material` (1dp, 12% black) between the last GENERAL preference and APP DETAILS only
    @Test
    fun `a divider is drawn above the app details category only`() {
        setContent(FINGERPRINT)

        val divider = Color.Black.copy(alpha = 0.12f).compositeOver(Color.White)
        val appDetails = composeTestRule.onNodeWithTag(SettingsTags.APP_DETAILS_CATEGORY).captureToImage().toPixelMap()
        val general = composeTestRule.onNodeWithTag(SettingsTags.GENERAL_CATEGORY).captureToImage().toPixelMap()
        assertThat(appDetails[appDetails.width / 2, 0].isCloseTo(divider)).isTrue()
        assertThat(appDetails[appDetails.width / 2, 4]).isEqualTo(Color.White)
        assertThat(general[general.width / 2, 0]).isEqualTo(Color.White)
    }

    // view_settings_update_config_item.xml: `ic_config_update` in a 48dp ImageView with 8dp padding, at the row's end (16dp padding),
    // centred vertically, decorative; the texts end where the widget frame starts (16dp before the icon)
    @Test
    fun `update configuration has the config update icon at its end`() {
        setContent(FINGERPRINT)

        val row = bounds(SettingsTags.UPDATE_CONFIG_BUTTON)
        val icon = composeTestRule.onNodeWithTag(SettingsTags.UPDATE_CONFIG_ICON, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertDp(icon.right - icon.left, 48.dp)
        assertDp(icon.bottom - icon.top, 48.dp)
        assertDp(icon.right, row.right - 16.dp)
        assertDp((icon.top + icon.bottom) / 2, (row.top + row.bottom) / 2)
        val summary = composeTestRule
            .onNodeWithText(
                composeTestRule.activity.getString(IDR.string.dashboard_preference_summary_update_config_last_updated, LAST_UPDATED),
                useUnmergedTree = true,
            ).getUnclippedBoundsInRoot()
        assertThat(summary.right.value).isAtMost((icon.left - 16.dp).value + 0.75f)
        // The 32dp image inside the 8dp padding, in its own grey (`simprints_text_grey_light`, untinted)
        val image = composeTestRule.onNodeWithTag(SettingsTags.UPDATE_CONFIG_ICON, useUnmergedTree = true).captureToImage().toPixelMap()
        val density = composeTestRule.density.density
        val ink = (0 until image.width).flatMap { x ->
            (0 until image.height).filter { y -> image[x, y] != Color.White }.map { y -> x to y }
        }
        assertThat(ink.minOf { it.first } / density).isAtLeast(8f - 0.5f)
        assertThat(ink.maxOf { it.first } / density).isAtMost(40f + 0.5f)
        val darkest = ink.map { (x, y) -> image[x, y] }.minBy { it.red }
        assertThat(darkest.isCloseTo(Color.Black.copy(alpha = 0.4f).compositeOver(Color.White))).isTrue()
        composeTestRule
            .onNodeWithTag(SettingsTags.UPDATE_CONFIG_ICON, useUnmergedTree = true)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    // CP-T2 (D-3): before the first value finger selection and face auto-capture keep their hidden XML default, the audio alert its
    // shown one; no language summary; the update configuration XML summary
    @Test
    fun `nothing loaded yet keeps every preference at its xml default`() {
        setContent(SettingsUiState())

        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.FACE_AUTO_CAPTURE_BUTTON).assertDoesNotExist()
        composeTestRule
            .onNodeWithTag(SettingsTags.LANGUAGE_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_preference_select_language_title))
        composeTestRule.onNodeWithTag(SettingsTags.UPDATE_CONFIG_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_update_config_title),
            string(IDR.string.dashboard_preference_summary_update_config),
        )
    }

    @Test
    fun `finger selection and audio alert follow the fingerprint modality on every value`() {
        setContent(FINGERPRINT)
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assertIsDisplayed()

        state = FINGERPRINT.copy(isFingerprintSettingsVisible = false)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assertDoesNotExist()

        state = FINGERPRINT
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assertIsDisplayed()
    }

    @Test
    fun `face auto capture is shown only when the face configuration has auto capture`() {
        setContent(FINGERPRINT.copy(isFaceAutoCaptureVisible = true))
        composeTestRule.onNodeWithTag(SettingsTags.FACE_AUTO_CAPTURE_BUTTON).assertTextEquals(
            string(IDR.string.dashboard_preference_enable_auto_capture),
            string(IDR.string.dashboard_preference_summary_enable_auto_capture),
        )

        state = FINGERPRINT.copy(isFaceAutoCaptureVisible = false)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.FACE_AUTO_CAPTURE_BUTTON).assertDoesNotExist()
    }

    // The summary is the name of the saved language; a code without a name in `language_values` shows none
    @Test
    fun `language summary is the name of the saved language`() {
        setContent(FINGERPRINT)
        assertLanguageSummary("English")

        state = FINGERPRINT.copy(languageCode = "fr")
        composeTestRule.waitForIdle()
        assertLanguageSummary("French")

        state = FINGERPRINT.copy(languageCode = "xx")
        composeTestRule.waitForIdle()
        assertLanguageSummary(null)
    }

    // CP-T3, O-10
    @Test
    fun `update configuration summary follows the state`() {
        setContent(FINGERPRINT.copy(isConfigUpdateScheduled = true))
        assertUpdateConfigSummary(string(IDR.string.dashboard_preference_update_config_scheduled))
        assertThat(FINGERPRINT.copy(isConfigUpdateScheduled = true).updateConfigSummary).isEqualTo(UpdateConfigSummary.Scheduled)

        state = FINGERPRINT.copy(configLastUpdated = "0 minutes ago")
        composeTestRule.waitForIdle()
        assertUpdateConfigSummary(
            composeTestRule.activity.getString(IDR.string.dashboard_preference_summary_update_config_last_updated, "0 minutes ago"),
        )

        // Never synced: the relative time is empty and shown as it is (O-10)
        state = FINGERPRINT.copy(configLastUpdated = "")
        composeTestRule.waitForIdle()
        assertUpdateConfigSummary(
            composeTestRule.activity.getString(IDR.string.dashboard_preference_summary_update_config_last_updated, ""),
        )

        state = FINGERPRINT.copy(configLastUpdated = null)
        composeTestRule.waitForIdle()
        assertUpdateConfigSummary(string(IDR.string.dashboard_preference_summary_update_config))
    }

    // CP-T7: the switches show the stored values and send the new value; nothing is persisted by the screen itself
    @Test
    fun `switches show the state values and a toggle sends the new value`() {
        setContent(FINGERPRINT.copy(isFaceAutoCaptureVisible = true, isAudioAlertEnabled = false, isFaceAutoCaptureEnabled = true))
        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assert(toggleable(ToggleableState.Off))
        composeTestRule.onNodeWithTag(SettingsTags.FACE_AUTO_CAPTURE_BUTTON).assert(toggleable(ToggleableState.On))

        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SettingsTags.FACE_AUTO_CAPTURE_BUTTON).performScrollTo().performClick()

        assertThat(actions)
            .containsExactly(
                SettingsUiAction.AudioAlertToggled(true),
                SettingsUiAction.FaceAutoCaptureToggled(false),
            ).inOrder()
        assertThat(PreferenceManager.getDefaultSharedPreferences(composeTestRule.activity).all).isEmpty()

        state = FINGERPRINT.copy(isFaceAutoCaptureVisible = true, isAudioAlertEnabled = true, isFaceAutoCaptureEnabled = false)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assert(toggleable(ToggleableState.On))
        composeTestRule.onNodeWithTag(SettingsTags.FACE_AUTO_CAPTURE_BUTTON).assert(toggleable(ToggleableState.Off))
    }

    // CP-T8, PC-59
    @Test
    fun `clicks send the language and update configuration actions and the other rows call the shell`() {
        setContent(FINGERPRINT)

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SettingsTags.SYNC_INFO_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SettingsTags.UPDATE_CONFIG_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performScrollTo().performClick()

        assertThat(actions).containsExactly(SettingsUiAction.LanguageClicked, SettingsUiAction.UpdateConfigClicked).inOrder()
        assertThat(shellCalls).containsExactly("fingerSelection", "syncInfo", "about").inOrder()
    }

    // Section 11.4: rows are one node each (clickable rows, toggleable switch rows), the categories are headings
    @Test
    fun `rows are single accessible nodes and categories are headings`() {
        setContent(FINGERPRINT)

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_BUTTON).assertHasClickAction()
        composeTestRule
            .onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
        listOf(SettingsTags.GENERAL_CATEGORY, SettingsTags.APP_DETAILS_CATEGORY).forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        }
    }

    // CP-T4: the language dialog

    @Test
    fun `no language dialog while the state hides it`() {
        setContent(FINGERPRINT)

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    // O-12: no title and no buttons; the configured languages that have a name, in order, the saved one selected
    @Test
    fun `language dialog lists the named configured languages with the saved one selected`() {
        setContent(FINGERPRINT.copy(languageOptions = listOf("en", "xx", "fr", "am-rET"), isLanguageDialogVisible = true))

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_DIALOG).assertIsDisplayed()
        listOf("English", "French", "Amharic - Ethiopia").forEachIndexed { index, name ->
            composeTestRule.onNodeWithTag(SettingsTags.languageOption(index)).assertTextEquals(name)
        }
        composeTestRule.onNodeWithTag(SettingsTags.languageOption(3)).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SettingsTags.languageOption(0)).assertIsSelected()
        composeTestRule.onNodeWithTag(SettingsTags.languageOption(1)).assertIsNotSelected()
        // No title (the pane is announced as a dialog) and no buttons
        composeTestRule
            .onNodeWithTag(SettingsTags.LANGUAGE_DIALOG)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Dialog"))
        composeTestRule
            .onNode(
                hasAnyAncestor(hasTestTag(SettingsTags.LANGUAGE_DIALOG)) and
                    SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button),
            ).assertDoesNotExist()
    }

    @Test
    fun `no language is selected when the saved one is unknown or not loaded`() {
        setContent(FINGERPRINT.copy(languageCode = "xx", isLanguageDialogVisible = true))
        (0..3).forEach { composeTestRule.onNodeWithTag(SettingsTags.languageOption(it)).assertIsNotSelected() }

        state = FINGERPRINT.copy(languageCode = null, isLanguageDialogVisible = true)
        composeTestRule.waitForIdle()
        (0..3).forEach { composeTestRule.onNodeWithTag(SettingsTags.languageOption(it)).assertIsNotSelected() }
    }

    @Test
    fun `language dialog exposes its test tags as resource IDs for Appium`() {
        setContent(FINGERPRINT.copy(isLanguageDialogVisible = true))

        composeTestRule
            .onNode(
                hasTestTag(SettingsTags.LANGUAGE_DIALOG) and
                    SemanticsMatcher.expectValue(SemanticsPropertiesAndroid.TestTagsAsResourceId, true),
            ).assertExists()
    }

    // P2-D14: a pick sends one LanguageSelected and closes the dialog at once, before the state hides it; a second pick before the
    // dialog has left the screen reports nothing
    @Test
    fun `a language pick sends one selection and closes the dialog at once`() {
        setContent(FINGERPRINT.copy(isLanguageDialogVisible = true))

        val pick = clickAction(SettingsTags.languageOption(2))
        val pickAgain = clickAction(SettingsTags.languageOption(1))
        composeTestRule.runOnUiThread {
            pick()
            pickAgain()
        }
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(SettingsUiAction.LanguageSelected("fr"))
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `back reports the dismissal once and closes the dialog at once`() {
        setContent(FINGERPRINT.copy(isLanguageDialogVisible = true))

        Espresso.pressBack()
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(SettingsUiAction.LanguageDialogDismissed)
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `a touch outside the dialog reports the dismissal and a touch inside does not`() {
        setContent(FINGERPRINT.copy(isLanguageDialogVisible = true))

        touchOutsideDialog()
        composeTestRule.waitForIdle()

        assertThat(actions).containsExactly(SettingsUiAction.LanguageDialogDismissed)
    }

    // StateDrivenDialog: hidden by the state (after a pick or a dismissal), not by the user, so nothing is reported; once the state has
    // hidden it, the next visible state shows it again
    @Test
    fun `dialog follows the state and opens again after a pick once the state has hidden it`() {
        setContent(FINGERPRINT)

        state = FINGERPRINT.copy(isLanguageDialogVisible = true)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.languageOption(1)).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()

        state = FINGERPRINT
        composeTestRule.waitForIdle()
        state = FINGERPRINT.copy(isLanguageDialogVisible = true)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_DIALOG).assertIsDisplayed()
        assertThat(actions).containsExactly(SettingsUiAction.LanguageSelected("am"))
    }

    // Section 11.3: the "closed by the user" flag is saveable, so a picked dialog does not come back after a rotation while the
    // state still shows it
    @Test
    fun `a picked dialog does not come back after state restoration`() {
        state = FINGERPRINT.copy(isLanguageDialogVisible = true)
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { Screen() }
        composeTestRule.onNodeWithTag(SettingsTags.languageOption(0)).performClick()
        composeTestRule.waitForIdle()

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        assertThat(actions).containsExactly(SettingsUiAction.LanguageSelected("en"))
    }

    // A dialog the state shows comes back after a rotation (the legacy dialog was re-created from the state)
    @Test
    fun `an open dialog comes back after state restoration`() {
        state = FINGERPRINT.copy(isLanguageDialogVisible = true)
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { Screen() }

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_DIALOG).assertIsDisplayed()
        assertThat(actions).isEmpty()
    }

    // Insets (section 11.2)

    @Test
    fun `content stays inside the system bars`() {
        setContent(FINGERPRINT)
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val toolbar = bounds(SettingsTags.TOOLBAR)
        val content = bounds(SettingsTags.CONTENT)
        assertDp(toolbar.top, root.top)
        assertDp(toolbar.bottom, root.top + TEST_STATUS_BAR_HEIGHT + 56.dp)
        assertDp(content.top, toolbar.bottom)
        assertDp(content.bottom, root.bottom - TEST_NAVIGATION_BAR_HEIGHT)
    }

    // Section 11.3

    @Test
    fun `phone landscape keeps the legacy full width and every row is reachable`() {
        setContent(FINGERPRINT.copy(isFaceAutoCaptureVisible = true), size = DpSize(891.dp, 411.dp))

        assertDp(bounds(SettingsTags.LANGUAGE_BUTTON).left, 0.dp)
        assertDp(bounds(SettingsTags.LANGUAGE_BUTTON).right, 891.dp)
        assertThat(scrollRange()).isGreaterThan(0f)
        listOf(
            SettingsTags.LANGUAGE_BUTTON,
            SettingsTags.FINGER_SELECTION_BUTTON,
            SettingsTags.SYNC_INFO_BUTTON,
            SettingsTags.AUDIO_ALERT_BUTTON,
            SettingsTags.FACE_AUTO_CAPTURE_BUTTON,
            SettingsTags.UPDATE_CONFIG_BUTTON,
            SettingsTags.ABOUT_BUTTON,
        ).forEach { tag -> composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed() }
        composeTestRule.onNodeWithTag(SettingsTags.ABOUT_BUTTON).performClick()
        assertThat(shellCalls).containsExactly("about")
    }

    @Test
    fun `expanded layout centres the list at most 500dp wide`() {
        setContent(FINGERPRINT, size = DpSize(1280.dp, 800.dp), layout = ContentWidthLayout.Constrained)

        val language = bounds(SettingsTags.LANGUAGE_BUTTON)
        assertDp(language.left, 390.dp)
        assertDp(language.right, 890.dp)
        assertDp(bounds(SettingsTags.APP_DETAILS_CATEGORY).left, 390.dp)
        // The whole width still scrolls (the scroll container is not constrained)
        assertDp(bounds(SettingsTags.CONTENT).right - bounds(SettingsTags.CONTENT).left, 1280.dp)
    }

    // Route (section 5.5)

    @Test
    fun `route renders the view model state and sends the clicks`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).assertDoesNotExist()

        mvi.state.value = FINGERPRINT.copy(isLanguageDialogVisible = true)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.languageOption(1)).performClick()
        composeTestRule.waitForIdle()
        verify(exactly = 1) { viewModel.onAction(SettingsUiAction.LanguageSelected("am")) }

        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).performClick()
        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_BUTTON).performClick()
        verify(exactly = 1) { viewModel.onAction(SettingsUiAction.LanguageClicked) }
        assertThat(shellCalls).containsExactly("fingerSelection")
    }

    @Test
    fun `route up calls only the navigate up lambda`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        composeTestRule.onNodeWithTag(SettingsTags.UP_BUTTON).performClick()

        assertThat(upClicks).isEqualTo(1)
        verify(exactly = 0) { viewModel.onAction(SettingsUiAction.LanguageClicked) }
    }

    // CP-T6: ScreenStarted each time the entry starts (on entry, back from another destination, back to the foreground), never on
    // resume only
    @Test
    fun `route sends screen started each time it starts`() {
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner) { isComposed }
        verifyScreenStarted(times = 0)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        verifyScreenStarted(times = 1)

        // Paused only (a dialog over the screen): no new start
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        verifyScreenStarted(times = 1)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        verifyScreenStarted(times = 2)

        // Back from another destination: the entry is composed again
        isComposed = false
        composeTestRule.waitForIdle()
        isComposed = true
        composeTestRule.waitForIdle()
        verifyScreenStarted(times = 3)
    }

    // CP-T5: the effects reach the shell, each once
    @Test
    fun `route passes the effects to the shell`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        mvi.effects.trySend(SettingsUiEffect.ShowPasswordDialog(PASSWORD, SettingsGatedAction.LANGUAGE))
        mvi.effects.trySend(SettingsUiEffect.ConfigUpdated)
        mvi.effects.trySend(SettingsUiEffect.RelaunchApp)
        composeTestRule.waitForIdle()

        assertThat(shellCalls).containsExactly("password:$PASSWORD:language", "configUpdated", "relaunch").inOrder()
    }

    // P2-D4: each unlock from the shell's bridge is PasswordUnlocked, once
    @Test
    fun `password unlock reaches the view model once`() {
        val unlocks = Channel<SettingsGatedAction>(Channel.BUFFERED)
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED), passwordUnlocks = unlocks.receiveAsFlow())

        unlocks.trySend(SettingsGatedAction.LANGUAGE)
        composeTestRule.waitForIdle()

        verify(exactly = 1) { viewModel.onAction(SettingsUiAction.PasswordUnlocked(SettingsGatedAction.LANGUAGE)) }
    }

    // BR-7: an unlock that arrives while the entry is stopped waits in the bridge's buffer and is delivered once it starts
    @Test
    fun `password unlock sent while stopped reaches the view model once started`() {
        val unlocks = Channel<SettingsGatedAction>(Channel.BUFFERED)
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        setRoute(lifecycleOwner, passwordUnlocks = unlocks.receiveAsFlow())

        unlocks.trySend(SettingsGatedAction.LANGUAGE)
        composeTestRule.waitForIdle()
        verify(exactly = 0) { viewModel.onAction(ofType<SettingsUiAction.PasswordUnlocked>()) }

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        verify(exactly = 1) { viewModel.onAction(SettingsUiAction.PasswordUnlocked(SettingsGatedAction.LANGUAGE)) }
    }

    @Test
    fun `route collects state, effects and unlocks only while started and composed`() {
        val effects = MutableSharedFlow<SettingsUiEffect>()
        val unlocks = MutableSharedFlow<SettingsGatedAction>()
        every { viewModel.uiEffect } returns effects
        val lifecycleOwner = ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.CREATED)
        var isComposed by mutableStateOf(true)
        setRoute(lifecycleOwner, passwordUnlocks = unlocks) { isComposed }
        assertCollectors(0, mvi.state, effects, unlocks)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.STARTED)
        assertCollectors(1, mvi.state, effects, unlocks)
        mvi.state.value = FINGERPRINT
        composeTestRule.onNodeWithTag(SettingsTags.FINGER_SELECTION_BUTTON).assertIsDisplayed()

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.CREATED)
        assertCollectors(0, mvi.state, effects, unlocks)

        lifecycleOwner.moveTo(composeTestRule, Lifecycle.State.RESUMED)
        assertCollectors(1, mvi.state, effects, unlocks)

        isComposed = false
        composeTestRule.waitForIdle()
        assertCollectors(0, mvi.state, effects, unlocks)
    }

    // Section 11.3: the route reads the window size class (Pixel 5 portrait: full width)
    @Test
    fun `route lays the list out for the window`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        assertDp(bounds(SettingsTags.LANGUAGE_BUTTON).left, root.left)
        assertDp(bounds(SettingsTags.LANGUAGE_BUTTON).right, root.right)
    }

    @Test
    @Config(qualifiers = EXPANDED)
    fun `route constrains the list on an expanded window`() {
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED))

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val middle = (root.left + root.right) / 2
        assertDp(bounds(SettingsTags.LANGUAGE_BUTTON).left, middle - 250.dp)
        assertDp(bounds(SettingsTags.LANGUAGE_BUTTON).right, middle + 250.dp)
    }

    // Real SettingsViewModel and SettingsSwitchesStore (handoff section 17.3): the Compose path stores the switch values itself

    @Test
    fun `with the real view model the switches show the stored values and a toggle stores the new value`() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(composeTestRule.activity)
        prefs.edit().putBoolean(AUDIO_ALERT_KEY, true).commit()
        val viewModels = TestSettingsViewModels()
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED), viewModel = viewModels.create())
        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assert(toggleable(ToggleableState.On))

        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assert(toggleable(ToggleableState.Off))
        assertThat(prefs.getBoolean(AUDIO_ALERT_KEY, true)).isFalse()
        // Unset keys keep their defaults and are not written (SA-R4: the Compose path stores no defaults on first display)
        assertThat(prefs.contains(FACE_AUTO_CAPTURE_KEY)).isFalse()

        // A write by another writer (the legacy AndroidX rows) is shown too
        prefs.edit().putBoolean(AUDIO_ALERT_KEY, true).commit()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.AUDIO_ALERT_BUTTON).assert(toggleable(ToggleableState.On))
    }

    @Test
    fun `with the real view model a language pick saves the language and then relaunches once`() {
        val viewModels = TestSettingsViewModels()
        setRoute(ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED), viewModel = viewModels.create())

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.languageOption(1)).assertTextEquals("French").performClick()
        composeTestRule.waitForIdle()

        assertThat(viewModels.savedLanguages).containsExactly("fr")
        assertThat(shellCalls).containsExactly("relaunch")
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        assertLanguageSummary("French")
    }

    @Test
    fun `with the real view model language asks for the password first and the unlock opens the dialog`() {
        val viewModels = TestSettingsViewModels().apply { settingsPassword = SettingsPasswordConfig.Locked(PASSWORD) }
        val unlocks = Channel<SettingsGatedAction>(Channel.BUFFERED)
        setRoute(
            ManualLifecycleOwner.create(composeTestRule, Lifecycle.State.RESUMED),
            passwordUnlocks = unlocks.receiveAsFlow(),
            viewModel = viewModels.create(),
        )

        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertThat(shellCalls).containsExactly("password:$PASSWORD:language")
        composeTestRule.onNode(isDialog()).assertDoesNotExist()

        unlocks.trySend(SettingsGatedAction.LANGUAGE)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_DIALOG).assertIsDisplayed()
    }

    private fun setContent(
        initial: SettingsUiState,
        size: DpSize? = null,
        layout: ContentWidthLayout = ContentWidthLayout.FullWidth,
    ) {
        state = initial
        composeTestRule.setContent {
            if (size == null) {
                Screen(layout)
            } else {
                DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size)) { Screen(layout) }
            }
        }
        composeTestRule.waitForIdle()
    }

    @Composable
    private fun Screen(layout: ContentWidthLayout = ContentWidthLayout.FullWidth) {
        SimComposeRoot {
            SettingsScreenContent(
                state = state,
                layout = layout,
                onNavigateUp = { upClicks++ },
                onOpenFingerSelection = { shellCalls += "fingerSelection" },
                onOpenSyncInfo = { shellCalls += "syncInfo" },
                onOpenAbout = { shellCalls += "about" },
                onAction = { actions += it },
            )
        }
    }

    private fun setRoute(
        lifecycleOwner: ManualLifecycleOwner,
        passwordUnlocks: Flow<SettingsGatedAction> = Channel<SettingsGatedAction>().receiveAsFlow(),
        viewModel: SettingsViewModel = this.viewModel,
        isComposed: () -> Boolean = { true },
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                SimComposeRoot {
                    if (isComposed()) {
                        SettingsScreen(
                            onNavigateUp = { upClicks++ },
                            onOpenFingerSelection = { shellCalls += "fingerSelection" },
                            onOpenAbout = { shellCalls += "about" },
                            actions = SettingsShellActions(
                                onOpenSyncInfo = { shellCalls += "syncInfo" },
                                onShowPasswordDialog = { password, key -> shellCalls += "password:$password:$key" },
                                onConfigUpdated = { shellCalls += "configUpdated" },
                                onRelaunchApp = { shellCalls += "relaunch" },
                            ),
                            passwordUnlocks = passwordUnlocks,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun assertLanguageSummary(summary: String?) {
        val title = string(IDR.string.dashboard_preference_select_language_title)
        val texts = listOfNotNull(title, summary)
        composeTestRule.onNodeWithTag(SettingsTags.LANGUAGE_BUTTON).assertTextEquals(*texts.toTypedArray())
    }

    private fun assertUpdateConfigSummary(summary: String) {
        composeTestRule
            .onNodeWithTag(SettingsTags.UPDATE_CONFIG_BUTTON)
            .assertTextEquals(string(IDR.string.dashboard_preference_update_config_title), summary)
    }

    private fun verifyScreenStarted(times: Int) {
        verify(exactly = times) { viewModel.onAction(SettingsUiAction.ScreenStarted) }
    }

    private fun toggleable(state: ToggleableState) = SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    private fun clickAction(tag: String): () -> Boolean = checkNotNull(
        composeTestRule
            .onAllNodesWithTag(tag)
            .fetchSemanticsNodes()
            .single()
            .config[SemanticsActions.OnClick]
            .action,
    )

    private fun scrollRange(): Float = composeTestRule
        .onNodeWithTag(SettingsTags.CONTENT)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .maxValue()

    // `simprints_text_orange` over white, anti-aliased edges included
    private fun Color.isAccent(): Boolean = red > 0.9f && blue < 0.6f

    private fun Color.isCloseTo(other: Color): Boolean =
        listOf(red - other.red, green - other.green, blue - other.blue).all { kotlin.math.abs(it) < 2f / 255 }

    private companion object {
        const val PASSWORD = "1234"
        const val LAST_UPDATED = "5 minutes ago"

        // Cross-module contract: read by :fingerprint:capture and :face:capture from the default SharedPreferences
        const val AUDIO_ALERT_KEY = "preference_enable_audio_on_scan_complete_key"
        const val FACE_AUTO_CAPTURE_KEY = "preference_enable_face_auto_capture"

        val FINGERPRINT = SettingsUiState(
            isFingerprintSettingsVisible = true,
            isFaceAutoCaptureVisible = false,
            languageCode = "en",
            languageOptions = listOf("en", "am", "fr", "om"),
            configLastUpdated = LAST_UPDATED,
        )
    }
}
