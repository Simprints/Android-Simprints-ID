package com.simprints.feature.dashboard.compose

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.infra.composecommon.SimComposeRoot
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

/**
 * Tests for the dashboard Compose layout helpers: [InvisibleBox] (`View.INVISIBLE`: no drawing, semantics, touch or keyboard
 * input), [overlapNext] (negative margin) and [maxContentWidth].
 */
@OptIn(ExperimentalTestApi::class) // performKeyInput
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE) // captureToImage
class ModifiersTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var focusManager: FocusManager
    private lateinit var inputModeManager: InputModeManager

    @Test
    fun `hidden InvisibleBox keeps its size and the position of the next element`() {
        composeTestRule.setContent {
            SimComposeRoot {
                Column {
                    InvisibleBox(hidden = true, modifier = Modifier.testTag(HIDDEN).size(width = 40.dp, height = 20.dp)) {}
                    Box(Modifier.testTag(NEXT).size(10.dp))
                }
            }
        }

        composeTestRule.onNodeWithTag(HIDDEN).assertWidthIsEqualTo(40.dp).assertHeightIsEqualTo(20.dp)
        composeTestRule.onNodeWithTag(NEXT).assertTopPositionInRootIsEqualTo(20.dp)
    }

    @Test
    fun `hidden content exposes no semantics while the tagged element stays present`() {
        composeTestRule.setContent {
            SimComposeRoot {
                InvisibleBox(hidden = true, modifier = Modifier.testTag(HIDDEN)) {
                    Text("hidden label")
                }
            }
        }

        composeTestRule.onNodeWithText("hidden label").assertDoesNotExist()
        composeTestRule
            .onNodeWithTag(HIDDEN)
            .assertExists()
            .onChildren()
            .assertCountEquals(0)
    }

    @Test
    fun `hidden content draws nothing`() {
        composeTestRule.setContent {
            SimComposeRoot {
                Box(Modifier.testTag(HOST).size(40.dp).background(Color.White)) {
                    InvisibleBox(hidden = true, modifier = Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().background(Color.Red))
                    }
                }
            }
        }

        assertThat(centrePixel(HOST)).isEqualTo(Color.White)
    }

    @Test
    fun `visible content draws`() {
        composeTestRule.setContent {
            SimComposeRoot {
                Box(Modifier.testTag(HOST).size(40.dp).background(Color.White)) {
                    InvisibleBox(hidden = false, modifier = Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().background(Color.Red))
                    }
                }
            }
        }

        assertThat(centrePixel(HOST)).isEqualTo(Color.Red)
    }

    @Test
    fun `hidden content receives no clicks`() {
        assertHiddenContentIsNotClickable(size = 100.dp)
    }

    @Test
    fun `hidden content smaller than the minimum touch target receives no clicks`() {
        assertHiddenContentIsNotClickable(size = 20.dp)
    }

    @Test
    fun `a near miss beside small hidden content does not click it`() {
        var hiddenClicks = 0
        composeTestRule.setContent {
            SimComposeRoot {
                Box(Modifier.testTag(HOST).size(100.dp)) {
                    InvisibleBox(hidden = true, modifier = Modifier.size(20.dp)) {
                        Box(Modifier.fillMaxSize().clickable { hiddenClicks++ })
                    }
                }
            }
        }
        // 5dp outside the 20dp content, inside its 48dp touch target expansion.
        val nearMiss = with(composeTestRule.density) { 25.dp.toPx() }

        composeTestRule.onNodeWithTag(HOST).performTouchInput { click(Offset(nearMiss, nearMiss)) }

        composeTestRule.waitForIdle()
        assertThat(hiddenClicks).isEqualTo(0)
    }

    @Test
    fun `touches on hidden content reach the element beneath it`() {
        assertTouchesReachTheElementBeneath(hiddenSize = 100.dp)
    }

    @Test
    fun `touches on small hidden content reach the element beneath it`() {
        assertTouchesReachTheElementBeneath(hiddenSize = 20.dp)
    }

    @Test
    fun `a tap on small hidden content clicks the clickable parent`() {
        var parentClicks = 0
        var hiddenClicks = 0
        composeTestRule.setContent {
            SimComposeRoot {
                Box(Modifier.testTag(HOST).size(100.dp).clickable { parentClicks++ }) {
                    InvisibleBox(hidden = true, modifier = Modifier.size(20.dp)) {
                        Box(Modifier.fillMaxSize().clickable { hiddenClicks++ })
                    }
                }
            }
        }
        val insideHidden = with(composeTestRule.density) { 5.dp.toPx() }

        composeTestRule.onNodeWithTag(HOST).performTouchInput { click(Offset(insideHidden, insideHidden)) }

        composeTestRule.waitForIdle()
        assertThat(parentClicks).isEqualTo(1)
        assertThat(hiddenClicks).isEqualTo(0)
    }

    @Test
    fun `a drag starting on a small hidden row scrolls the parent`() {
        lateinit var scrollState: ScrollState
        composeTestRule.setContent {
            SimComposeRoot {
                scrollState = rememberScrollState()
                Column(Modifier.testTag(HOST).size(300.dp).verticalScroll(scrollState)) {
                    Spacer(Modifier.height(200.dp))
                    InvisibleBox(hidden = true, modifier = Modifier.fillMaxWidth().height(30.dp)) {
                        Box(Modifier.fillMaxSize().clickable { })
                    }
                    Spacer(Modifier.height(1000.dp))
                }
            }
        }
        val onHiddenRow = with(composeTestRule.density) { 215.dp.toPx() }
        val end = with(composeTestRule.density) { 20.dp.toPx() }

        composeTestRule.onNodeWithTag(HOST).performTouchInput { swipeUp(startY = onHiddenRow, endY = end) }

        composeTestRule.waitForIdle()
        assertThat(scrollState.value).isGreaterThan(0)
    }

    @Test
    fun `visible InvisibleBox leaves its content visible, accessible and clickable`() {
        var clicks = 0
        composeTestRule.setContent {
            SimComposeRoot {
                InvisibleBox(hidden = false, modifier = Modifier.testTag(HIDDEN)) {
                    Box(Modifier.clickable { clicks++ }) { Text("visible label") }
                }
            }
        }

        composeTestRule.onNodeWithText("visible label").assertExists()
        composeTestRule.onNodeWithText("visible label").performClick()

        composeTestRule.waitForIdle()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `content shows again and keeps its state when hidden toggles`() {
        var hidden by mutableStateOf(false)
        composeTestRule.setContent {
            SimComposeRoot {
                InvisibleBox(hidden = hidden) {
                    var count by remember { mutableIntStateOf(0) }
                    Text("count $count", Modifier.clickable { count++ })
                }
            }
        }
        composeTestRule.onNodeWithText("count 0").performClick()
        composeTestRule.onNodeWithText("count 1").assertExists()

        hidden = true
        composeTestRule.onNodeWithText("count 1").assertDoesNotExist()
        hidden = false

        composeTestRule.onNodeWithText("count 1").assertExists()
    }

    @Test
    fun `keyboard focus traversal does not reach hidden content and Enter does not click it`() {
        var focused = false
        var clicks = 0
        setKeyboardContent {
            InvisibleBox(hidden = true) {
                Box(Modifier.size(100.dp).onFocusChanged { focused = it.isFocused }.clickable { clicks++ })
            }
        }

        composeTestRule.runOnIdle { focusManager.moveFocus(FocusDirection.Next) }
        pressEnter()

        assertThat(focused).isFalse()
        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun `requestFocus on hidden content fails`() {
        var focused = false
        val focusRequester = FocusRequester()
        setKeyboardContent {
            InvisibleBox(hidden = true) {
                Box(
                    Modifier
                        .size(100.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused }
                        .clickable { },
                )
            }
        }

        composeTestRule.runOnIdle { focusRequester.requestFocus() }

        composeTestRule.waitForIdle()
        assertThat(focused).isFalse()
    }

    @Test
    fun `focused content loses focus when it becomes hidden and a later Enter does nothing`() {
        var focused = false
        var clicks = 0
        var hidden by mutableStateOf(false)
        val focusRequester = FocusRequester()
        setKeyboardContent {
            InvisibleBox(hidden = hidden) {
                Box(
                    Modifier
                        .size(100.dp)
                        .focusRequester(focusRequester)
                        .onFocusChanged { focused = it.isFocused }
                        .clickable { clicks++ },
                )
            }
        }
        composeTestRule.runOnIdle { focusRequester.requestFocus() }
        composeTestRule.waitForIdle()
        assertThat(focused).isTrue()

        hidden = true
        composeTestRule.waitForIdle()
        pressEnter()

        assertThat(focused).isFalse()
        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun `a clickable nested in a clickable inside hidden content is unreachable by keyboard`() {
        var outerFocused = false
        var innerFocused = false
        setKeyboardContent {
            InvisibleBox(hidden = true) {
                Box(Modifier.size(100.dp).onFocusChanged { outerFocused = it.isFocused }.clickable { }) {
                    Box(Modifier.size(40.dp).onFocusChanged { innerFocused = it.isFocused }.clickable { })
                }
            }
        }

        repeat(3) { composeTestRule.runOnIdle { focusManager.moveFocus(FocusDirection.Next) } }

        composeTestRule.waitForIdle()
        assertThat(outerFocused).isFalse()
        assertThat(innerFocused).isFalse()
    }

    @Test
    fun `visible content takes keyboard focus and Enter clicks it`() {
        var focused = false
        var clicks = 0
        setKeyboardContent {
            InvisibleBox(hidden = false) {
                Box(Modifier.size(100.dp).onFocusChanged { focused = it.isFocused }.clickable { clicks++ })
            }
        }

        composeTestRule.runOnIdle { focusManager.moveFocus(FocusDirection.Next) }
        pressEnter()

        assertThat(focused).isTrue()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun `overlapNext keeps the full element size and starts the next element higher`() {
        composeTestRule.setContent {
            SimComposeRoot {
                Column {
                    Box(Modifier.overlapNext(8.dp)) {
                        Box(Modifier.testTag(HEADER).fillMaxWidth().height(40.dp))
                    }
                    Box(Modifier.testTag(NEXT).fillMaxWidth().height(20.dp))
                }
            }
        }

        composeTestRule.onNodeWithTag(HEADER).assertHeightIsEqualTo(40.dp)
        composeTestRule.onNodeWithTag(NEXT).assertTopPositionInRootIsEqualTo(32.dp)
    }

    @Test
    fun `overlapNext larger than the element never reports a negative height`() {
        composeTestRule.setContent {
            SimComposeRoot {
                Column {
                    Box(Modifier.overlapNext(30.dp)) {
                        Box(Modifier.fillMaxWidth().height(20.dp))
                    }
                    Box(Modifier.testTag(NEXT).fillMaxWidth().height(20.dp))
                }
            }
        }

        composeTestRule.onNodeWithTag(NEXT).assertTopPositionInRootIsEqualTo(0.dp)
    }

    @Test
    fun `overlapNext rejects a negative overlap`() {
        assertThrows(IllegalArgumentException::class.java) { Modifier.overlapNext((-1).dp) }
    }

    @Test
    fun `maxContentWidth fills a narrow parent`() {
        composeTestRule.setContent {
            SimComposeRoot {
                Box(Modifier.width(300.dp)) { Box(Modifier.testTag(NEXT).maxContentWidth().height(10.dp)) }
            }
        }

        composeTestRule.onNodeWithTag(NEXT).assertWidthIsEqualTo(300.dp)
    }

    @Test
    fun `maxContentWidth is at most the content max width in a wide parent`() {
        composeTestRule.setContent {
            SimComposeRoot {
                // Wider than the test window
                Box(Modifier.requiredWidth(800.dp)) { Box(Modifier.testTag(NEXT).maxContentWidth().height(10.dp)) }
            }
        }

        composeTestRule.onNodeWithTag(NEXT).assertWidthIsEqualTo(DashboardDimens.contentMaxWidth)
    }

    private fun assertHiddenContentIsNotClickable(size: Dp) {
        var clicks = 0
        composeTestRule.setContent {
            SimComposeRoot {
                InvisibleBox(hidden = true, modifier = Modifier.testTag(HIDDEN).size(size)) {
                    Box(Modifier.fillMaxSize().clickable { clicks++ })
                }
            }
        }

        composeTestRule.onNodeWithTag(HIDDEN).performClick()

        composeTestRule.waitForIdle()
        assertThat(clicks).isEqualTo(0)
    }

    private fun assertTouchesReachTheElementBeneath(hiddenSize: Dp) {
        var beneathClicks = 0
        var hiddenClicks = 0
        composeTestRule.setContent {
            SimComposeRoot {
                Box {
                    Box(Modifier.testTag(BENEATH).size(hiddenSize).clickable { beneathClicks++ })
                    InvisibleBox(hidden = true, modifier = Modifier.size(hiddenSize)) {
                        Box(Modifier.fillMaxSize().clickable { hiddenClicks++ })
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag(BENEATH).performClick()

        composeTestRule.waitForIdle()
        assertThat(beneathClicks).isEqualTo(1)
        assertThat(hiddenClicks).isEqualTo(0)
    }

    private fun setKeyboardContent(content: @Composable () -> Unit) {
        composeTestRule.setContent {
            SimComposeRoot {
                focusManager = LocalFocusManager.current
                inputModeManager = LocalInputModeManager.current
                Column { content() }
            }
        }
        composeTestRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeTestRule.waitForIdle()
    }

    private fun pressEnter() {
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().performKeyInput { pressKey(Key.Enter) }
        composeTestRule.waitForIdle()
    }

    private fun centrePixel(tag: String): Color {
        val pixels = composeTestRule.onNodeWithTag(tag).captureToImage().toPixelMap()
        return pixels[pixels.width / 2, pixels.height / 2]
    }

    private companion object {
        const val HIDDEN = "hidden"
        const val NEXT = "next"
        const val BENEATH = "beneath"
        const val HEADER = "header"
        const val HOST = "host"
    }
}
