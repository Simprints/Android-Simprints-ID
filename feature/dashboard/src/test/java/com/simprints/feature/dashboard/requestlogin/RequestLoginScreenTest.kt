package com.simprints.feature.dashboard.requestlogin

import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.compose.ComposeTestRuleHelpers
import com.simprints.feature.dashboard.compose.TEST_NAVIGATION_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.TEST_STATUS_BAR_HEIGHT
import com.simprints.feature.dashboard.compose.assertDp
import com.simprints.feature.dashboard.compose.exposesTagsAsResourceIds
import com.simprints.feature.dashboard.compose.simulateSystemBars
import com.simprints.feature.dashboard.compose.touchOutsideDialog
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.simprints.infra.resources.R as IDR

/**
 * [RequestLoginScreenContent] against fragment_request_login.xml and the legacy reason dialog (handoff CP-R1, CP-R2, CP-R4 rendering,
 * P2-D13 insets, P2-D15 logo semantics, section 11.3 window sizes). The show-once decision and the tap counter live in the
 * Fragment and are covered by RequestLoginFragmentComposeTest.
 */
@OptIn(ExperimentalTestApi::class) // performMouseInput, performKeyInput
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // captureToImage
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class RequestLoginScreenTest : ComposeTestRuleHelpers {
    @get:Rule
    override val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private var logoClicks = 0
    private var dismissals = 0

    @Test
    fun `renders the legacy texts with the device ID and version`() {
        setScreen()

        composeTestRule
            .onNodeWithTag(RequestLoginTags.LIBSIMPRINTS_LABEL)
            .assertIsDisplayed()
            .assertTextEquals(string(IDR.string.dashboard_request_login_libsimprints_label))
        composeTestRule
            .onNodeWithTag(RequestLoginTags.VERSION_LABEL)
            .assertIsDisplayed()
            .assertTextEquals("Simprints ID: $VERSION")
        composeTestRule
            .onNodeWithTag(RequestLoginTags.MESSAGE_LABEL)
            .assertIsDisplayed()
            .assertTextEquals(string(IDR.string.dashboard_request_login_message))
        composeTestRule
            .onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL)
            .assertIsDisplayed()
            .assertTextEquals("DeviceID: $DEVICE_ID")
    }

    @Test
    fun `keeps the legacy order, logo size and vertical gaps in a centred column`() {
        setScreen()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val logo = composeTestRule
            .onNodeWithTag(RequestLoginTags.LOGO_BUTTON)
            .assertWidthIsEqualTo(100.dp)
            .assertHeightIsEqualTo(100.dp)
            .getUnclippedBoundsInRoot()
        val label = bounds(RequestLoginTags.LIBSIMPRINTS_LABEL)
        val version = bounds(RequestLoginTags.VERSION_LABEL)
        val message = bounds(RequestLoginTags.MESSAGE_LABEL)
        val deviceId = bounds(RequestLoginTags.DEVICE_ID_LABEL)

        assertDp(label.top - logo.bottom, 32.dp, tolerance = DP_TOLERANCE)
        assertDp(version.top - label.bottom, 4.dp, tolerance = DP_TOLERANCE)
        assertDp(message.top - version.bottom, 16.dp, tolerance = DP_TOLERANCE)
        assertDp(deviceId.top - message.bottom, 16.dp, tolerance = DP_TOLERANCE)
        // Every element is horizontally centred; the column is vertically centred above the 16dp bottom padding.
        listOf(logo, label, version, message, deviceId).forEach {
            assertDp((it.left + it.right) / 2, (root.left + root.right) / 2, tolerance = DP_TOLERANCE)
        }
        assertDp((logo.top + deviceId.bottom) / 2, (root.top + root.bottom - 16.dp) / 2, tolerance = DP_TOLERANCE)
    }

    @Test
    fun `background is the legacy blue over the whole screen`() {
        setScreen()

        val image = composeTestRule.onRoot().captureToImage().toPixelMap()

        assertThat(image[0, 0]).isEqualTo(legacyBlue())
        assertThat(image[image.width - 1, image.height - 1]).isEqualTo(legacyBlue())
    }

    @Test
    fun `device ID text is selectable and can be copied`() {
        setScreen()

        selectAllAndCopy(RequestLoginTags.DEVICE_ID_LABEL)

        assertThat(clipboardText()).isEqualTo("DeviceID: $DEVICE_ID")
    }

    @Test
    fun `other texts are not selectable, as in the legacy layout`() {
        setScreen()

        selectAllAndCopy(RequestLoginTags.MESSAGE_LABEL)

        assertThat(clipboardText()).isNull()
    }

    @Test
    fun `logo click calls the lambda and the logo stays an unlabelled hidden entry`() {
        setScreen()

        composeTestRule
            .onNodeWithTag(RequestLoginTags.LOGO_BUTTON)
            .assertHasClickAction()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))
            .performClick()
            .performClick()

        assertThat(logoClicks).isEqualTo(2)
    }

    @Test
    fun `no logout reason shows no dialog`() {
        setScreen(logoutReason = null)

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `logout reason shows a dialog with its title, body and a close button`() {
        setScreen(logoutReason = LOGOUT_REASON)

        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText(LOGOUT_REASON.title).assertIsDisplayed()
        composeTestRule.onNodeWithText(LOGOUT_REASON.body).assertIsDisplayed()
        composeTestRule
            .onNodeWithTag(RequestLoginTags.CLOSE_BUTTON)
            .assertIsDisplayed()
            .assertHasClickAction()
            .assertTextEquals(string(IDR.string.dashboard_request_login_close_reason_dialog).uppercase())
        assertThat(dismissals).isEqualTo(0)
    }

    @Test
    fun `logout reason dialog exposes its test tags as resource IDs for Appium`() {
        setScreen(logoutReason = LOGOUT_REASON)

        // The dialog has its own window, so it must expose the tags itself (PG-7); simComposeView only covers the screen.
        composeTestRule
            .onNode(hasTestTag(RequestLoginTags.LOGOUT_REASON_DIALOG) and exposesTagsAsResourceIds())
            .assertExists()
        composeTestRule.onNode(hasTestTag(RequestLoginTags.CLOSE_BUTTON) and hasClickAction()).assertExists()
        assertThat(RequestLoginTags.LOGOUT_REASON_DIALOG).isEqualTo("request_login_lbl_logout_reason_dialog")
        assertThat(RequestLoginTags.CLOSE_BUTTON).isEqualTo("request_login_btn_close")
    }

    @Test
    fun `close button reports the dismissal and the dialog goes once the reason is cleared`() {
        var logoutReason by mutableStateOf<LogoutReason?>(LOGOUT_REASON)
        composeTestRule.setContent {
            SimComposeRoot {
                RequestLoginScreenContent(
                    deviceId = DEVICE_ID,
                    versionName = VERSION,
                    logoutReason = logoutReason,
                    onLogoClick = {},
                    onLogoutReasonDismissed = {
                        dismissals++
                        logoutReason = null
                    },
                )
            }
        }

        composeTestRule.onNodeWithTag(RequestLoginTags.CLOSE_BUTTON).performClick()

        assertThat(dismissals).isEqualTo(1)
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
    }

    @Test
    fun `back reports the dismissal of the dialog`() {
        setScreen(logoutReason = LOGOUT_REASON)
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()

        Espresso.pressBack()
        composeTestRule.waitForIdle()

        assertThat(dismissals).isEqualTo(1)
    }

    @Test
    fun `a touch outside the dialog reports the dismissal and a touch inside does not`() {
        setScreen(logoutReason = LOGOUT_REASON)
        composeTestRule.onNodeWithText(LOGOUT_REASON.body).performClick()
        composeTestRule.waitForIdle()
        assertThat(dismissals).isEqualTo(0)

        touchOutsideDialog()
        composeTestRule.waitForIdle()

        assertThat(dismissals).isEqualTo(1)
    }

    @Test
    fun `background fills the window behind the system bars and the column is centred in the safe area`() {
        setScreen()
        composeTestRule.activity.simulateSystemBars()
        composeTestRule.waitForIdle()

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val logo = bounds(RequestLoginTags.LOGO_BUTTON)
        val deviceId = bounds(RequestLoginTags.DEVICE_ID_LABEL)
        val safeTop = root.top + TEST_STATUS_BAR_HEIGHT
        val safeBottom = root.bottom - TEST_NAVIGATION_BAR_HEIGHT - 16.dp
        assertDp((logo.top + deviceId.bottom) / 2, (safeTop + safeBottom) / 2, tolerance = DP_TOLERANCE)
        val image = composeTestRule.onRoot().captureToImage().toPixelMap()
        assertThat(image[image.width / 2, 1]).isEqualTo(legacyBlue())
        assertThat(image[image.width / 2, image.height - 2]).isEqualTo(legacyBlue())
    }

    @Test
    fun `phone landscape scrolls so that every text and the logo stay reachable`() {
        setScreen(size = DpSize(891.dp, 411.dp), logoutReason = null)

        listOf(
            RequestLoginTags.LOGO_BUTTON,
            RequestLoginTags.LIBSIMPRINTS_LABEL,
            RequestLoginTags.VERSION_LABEL,
            RequestLoginTags.MESSAGE_LABEL,
            RequestLoginTags.DEVICE_ID_LABEL,
        ).forEach { tag -> composeTestRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed() }
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).performScrollTo().performClick()
        assertThat(logoClicks).isEqualTo(1)
    }

    @Test
    fun `expanded width keeps the column at most 500dp wide and centred`() {
        setScreen(size = DpSize(1280.dp, 800.dp), deviceId = "a-very-long-device-identifier-".repeat(4))

        val message = bounds(RequestLoginTags.MESSAGE_LABEL)
        val deviceId = composeTestRule
            .onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        listOf(message, deviceId).forEach { text ->
            // ForcedSize lays the content out at a scaled density, so sizes can be off by a fraction of a dp.
            assertThat((text.right - text.left).value).isAtMost(500.5f)
            assertDp((text.left + text.right) / 2, 1280.dp / 2, tolerance = DP_TOLERANCE)
        }
    }

    private fun setScreen(
        logoutReason: LogoutReason? = null,
        deviceId: String = DEVICE_ID,
        size: DpSize? = null,
    ) {
        composeTestRule.setContent {
            WithSize(size) {
                SimComposeRoot {
                    RequestLoginScreenContent(
                        deviceId = deviceId,
                        versionName = VERSION,
                        logoutReason = logoutReason,
                        onLogoClick = { logoClicks++ },
                        onLogoutReasonDismissed = { dismissals++ },
                    )
                }
            }
        }
    }

    @Composable
    private fun WithSize(
        size: DpSize?,
        content: @Composable () -> Unit,
    ) {
        if (size == null) content() else DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(size), content)
    }

    /**
     * Selects the node's text by dragging the mouse across it and copies it with Ctrl+C, as android:textIsSelectable allows.
     * A mouse drag is used because a touch long press shows the platform magnifier, which crashes under Robolectric.
     */
    private fun selectAllAndCopy(tag: String) {
        composeTestRule.onNodeWithTag(tag).performMouseInput {
            moveTo(topLeft + Offset(1f, 1f))
            press()
            moveTo(bottomRight - Offset(1f, 1f))
            release()
        }
        composeTestRule.onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.C) } }
        composeTestRule.waitForIdle()
    }

    private fun clipboardText(): String? = composeTestRule.activity
        .getSystemService(ClipboardManager::class.java)
        .primaryClip
        ?.getItemAt(0)
        ?.text
        ?.toString()

    private fun legacyBlue() = Color(composeTestRule.activity.getColor(IDR.color.simprints_blue))

    private companion object {
        const val DEVICE_ID = "deviceId"
        const val VERSION = "2026.4.0"
        val LOGOUT_REASON = LogoutReason(title = "Logged out", body = "The project configuration has changed.")
    }
}

// Within 1dp: pixel rounding, and ForcedSize lays the content out at a scaled density.
private const val DP_TOLERANCE = 1f
