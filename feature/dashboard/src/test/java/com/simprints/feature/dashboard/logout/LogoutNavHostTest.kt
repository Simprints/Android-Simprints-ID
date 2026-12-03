package com.simprints.feature.dashboard.logout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.logout.sync.LogoutSyncTags
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiState
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineTags
import com.simprints.feature.dashboard.logout.syncdecline.LogoutSyncDeclineViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.infra.composecommon.SimComposeRoot
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ProjectConfiguration
import com.simprints.infra.config.store.models.SettingsPasswordConfig
import com.simprints.infra.sync.OneTime
import com.simprints.infra.sync.SyncOrchestrator
import com.simprints.testtools.hilt.HiltTestActivity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Logout Navigation 3 host (handoff sections 7.2, 7.5, 13.1): the start entry is the logout sync screen wired to the shell's
 * actions and pre-logout panel slot; "log out without sync" pushes the Decline entry (CP-L3), whose cancel, up and back pop it;
 * back at the start entry is not handled by the host, so it falls through to the Navigation default that pops
 * `logout_navigation` (section 7.5); each entry has its own `hiltViewModel()` (BR-6) and the Decline one is cleared when popped
 * (section 7.4); the Decline entry's password effect reaches the shell and the shell's unlocks confirm the logout (CP-X3); the
 * back stack and the entries' saved state are restored (StateRestorationTester). XML round trips, rotation and process death
 * are in LogoutNavRoundTripTest.
 *
 * The Decline ViewModels are real, one per entry (TestDeclineViewModelModule), so the test sees which instance each entry gets;
 * a `@BindValue` would hand every ViewModel store the same instance and hide a scope change (PR-5 test rule).
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class LogoutNavHostTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltTestActivity>()

    @BindValue
    @JvmField
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<LogoutSyncUiState, *>
    private var upClicks = 0
    private val passwordDialogs = mutableListOf<String>()
    private val actions = LogoutShellActions(
        onNavigateUp = { upClicks++ },
        onShowDeclinePasswordDialog = { passwordDialogs += it },
    )
    private val declineUnlocks = Channel<Unit>(Channel.BUFFERED)

    // The Decline ViewModels' collaborators, and every Decline ViewModel Hilt created, in creation order
    private var settingsPassword: SettingsPasswordConfig = SettingsPasswordConfig.NotSet
    private val syncOrchestrator = mockk<SyncOrchestrator>(relaxed = true) {
        every { execute(any<OneTime>()) } returns Job().apply { complete() }
    }
    private val configRepository = mockk<ConfigRepository> {
        coEvery { getProjectConfiguration() } answers {
            mockk<ProjectConfiguration> { every { general.settingsPassword } returns settingsPassword }
        }
    }
    private val declineViewModels = mutableListOf<LogoutSyncDeclineViewModel>()
    private val clearedDeclineViewModels = mutableListOf<LogoutSyncDeclineViewModel>()

    init {
        current = this
    }

    @Before
    fun setUp() {
        hiltRule.inject()
        mvi = logoutSyncViewModel.stubMvi(LogoutSyncUiState(isLogoutWithoutSyncVisible = true))
    }

    @Test
    fun `start entry is the logout sync screen with the shell's panel in its card`() {
        setHost()

        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag(PANEL) and hasAnyAncestor(hasTestTag(LogoutSyncTags.SYNC_CARD))).assertIsDisplayed()
        assertThat(declineViewModels).isEmpty()
    }

    // The entry's ViewModel is the one Hilt provides (hiltViewModel() inside the entry): its state is rendered
    @Test
    fun `start entry renders the state of its own view model`() {
        setHost()
        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertIsDisplayed()

        mvi.state.value = LogoutSyncUiState(isLogoutWithoutSyncVisible = false)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(LogoutSyncTags.INFO).assertDoesNotExist()
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).assertDoesNotExist()
    }

    @Test
    fun `up at the start entry calls the shell's navigation`() {
        setHost()

        composeTestRule.onNodeWithTag(LogoutSyncTags.UP_BUTTON).performClick()

        assertThat(upClicks).isEqualTo(1)
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
    }

    // Section 7.5: only the start entry, so back falls through to the Fragment / Activity
    @Test
    fun `back at the start entry is not handled by the host`() {
        setHost()

        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertThat(composeTestRule.activity.isFinishing).isTrue()
        assertThat(upClicks).isEqualTo(0)
    }

    // CP-L3
    @Test
    fun `log out without sync pushes the decline entry with its own view model`() {
        setHost()

        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertDoesNotExist()
        assertThat(declineViewModels).hasSize(1)
        assertThat(upClicks).isEqualTo(0)
    }

    @Test
    fun `decline cancel pops back to the logout sync screen`() {
        setHost()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
    }

    @Test
    fun `decline toolbar up pops back to the logout sync screen, not the shell's up`() {
        setHost()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.UP_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
        assertThat(upClicks).isEqualTo(0)
    }

    // Section 7.5: with Decline on top the host handles back (an enabled callback), and pops only Decline
    @Test
    fun `back with decline on top pops the decline entry`() {
        setHost()
        openDecline()
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()

        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
        assertThat(composeTestRule.activity.isFinishing).isFalse()
    }

    // As the legacy navigateSafely: a second tap before the screen changed pushes nothing more
    @Test
    fun `a double tap on log out without sync opens one decline screen`() {
        setHost()

        clickTwiceBeforeTheNextFrame(LogoutSyncTags.DECLINE_BUTTON)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()

        assertOnLogoutSync()
    }

    // A second tap on the leaving Decline screen pops nothing more (the start entry stays: an empty back stack would crash)
    @Test
    fun `a double tap on decline cancel pops only the decline entry`() {
        setHost()
        openDecline()

        clickTwiceBeforeTheNextFrame(LogoutSyncDeclineTags.CANCEL_BUTTON)

        assertOnLogoutSync()
    }

    // Section 7.4: the Decline ViewModel lives as long as its entry; a new visit gets a new one
    @Test
    fun `popping the decline entry clears its view model and a new visit gets a new one`() {
        setHost()
        openDecline()
        val first = declineViewModels.single()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CANCEL_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertThat(clearedDeclineViewModels).containsExactly(first)

        openDecline()
        assertThat(declineViewModels).hasSize(2)
        assertThat(declineViewModels.last()).isNotSameInstanceAs(first)
        assertThat(clearedDeclineViewModels).containsExactly(first)
    }

    // CP-X3: with a password, the Decline ViewModel's effect reaches the shell's password dialog call
    @Test
    fun `decline log out with a password asks the shell for the password dialog`() {
        settingsPassword = SettingsPasswordConfig.Locked(PASSWORD)
        setHost()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertThat(passwordDialogs).containsExactly(PASSWORD)
        verify(exactly = 0) { syncOrchestrator.execute(OneTime.Logout.start()) }
    }

    // CP-X3, PC-84: an unlock from the shell's bridge reaches the Decline entry and logs out
    @Test
    fun `an unlock from the shell confirms the logout in the decline entry`() {
        setHost()
        openDecline()

        declineUnlocks.trySend(Unit)
        composeTestRule.waitForIdle()

        verify(exactly = 1) { syncOrchestrator.execute(OneTime.Logout.start()) }
    }

    // CP-X2: without a password the confirmation dialog shows; its log out logs out
    @Test
    fun `decline log out without a password confirms in the dialog`() {
        setHost()
        openDecline()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.CONFIRM_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.DIALOG_LOG_OUT_BUTTON).performClick()
        composeTestRule.waitForIdle()

        verify(exactly = 1) { syncOrchestrator.execute(OneTime.Logout.start()) }
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.LOGOUT_CONFIRMATION_DIALOG).assertDoesNotExist()
        assertThat(passwordDialogs).isEmpty()
    }

    @Test
    fun `back stack and the logout entry's saved state are restored`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        composeTestRule
            .onNodeWithTag(LogoutSyncTags.CONTENT)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        composeTestRule.waitForIdle()
        val scrolled = scroll(LogoutSyncTags.CONTENT)
        assertThat(scrolled).isGreaterThan(0f)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(LogoutSyncTags.CONTENT)).isEqualTo(scrolled)
    }

    // H2 (host level; rotation and process death in LogoutNavRoundTripTest): the pushed entry is part of the saved back stack.
    // A small window, so the Decline content scrolls.
    @Test
    @Config(qualifiers = "w360dp-h320dp")
    fun `decline on top and its saved state are restored, and back still returns to logout sync`() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent { HostContent() }
        openDecline()
        composeTestRule
            .onNodeWithTag(LogoutSyncDeclineTags.CONTENT)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100f) }
        composeTestRule.waitForIdle()
        val scrolled = scroll(LogoutSyncDeclineTags.CONTENT)
        assertThat(scrolled).isGreaterThan(0f)

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
        assertThat(scroll(LogoutSyncDeclineTags.CONTENT)).isEqualTo(scrolled)
        composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        composeTestRule.waitForIdle()
        assertOnLogoutSync()
    }

    private fun setHost() {
        composeTestRule.setContent { HostContent() }
        composeTestRule.waitForIdle()
    }

    private fun openDecline() {
        composeTestRule.onNodeWithTag(LogoutSyncTags.DECLINE_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertIsDisplayed()
    }

    // Two taps on the same button before the screen changes (as a fast double tap or a tap during the transition): the node's
    // click action twice in one main-thread turn
    private fun clickTwiceBeforeTheNextFrame(tag: String) {
        val onClick = checkNotNull(
            composeTestRule
                .onNodeWithTag(tag)
                .fetchSemanticsNode()
                .config[SemanticsActions.OnClick]
                .action,
        )
        composeTestRule.runOnUiThread {
            onClick()
            onClick()
        }
        composeTestRule.waitForIdle()
    }

    private fun assertOnLogoutSync() {
        composeTestRule.onNodeWithTag(LogoutSyncTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(LogoutSyncDeclineTags.TOOLBAR).assertDoesNotExist()
        // Only the start entry is left: back is not handled by the host any more
        assertThat(composeTestRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    @Composable
    private fun HostContent() {
        SimComposeRoot {
            LogoutNavHost(
                actions = actions,
                // Taller than the screen, so the logout column scrolls
                syncInfoPanel = {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1200.dp)
                            .testTag(PANEL),
                    )
                },
                declineUnlocks = declineUnlocks.receiveAsFlow(),
            )
        }
    }

    private fun scroll(tag: String): Float = composeTestRule
        .onNodeWithTag(tag)
        .fetchSemanticsNode()
        .config[SemanticsProperties.VerticalScrollAxisRange]
        .value()

    // A real Decline ViewModel with the collaborators above, as Hilt would build it
    private fun newDeclineViewModel() = LogoutSyncDeclineViewModel(
        configRepository = configRepository,
        syncOrchestrator = syncOrchestrator,
    ).also { viewModel ->
        declineViewModels += viewModel
        viewModel.addCloseable { clearedDeclineViewModels += viewModel }
    }

    /** Hilt creates a new Decline ViewModel for every ViewModel store that asks for one, as in the app. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object TestDeclineViewModelModule {
        @Provides
        fun declineViewModel(): LogoutSyncDeclineViewModel = current.newDeclineViewModel()
    }

    private companion object {
        const val PANEL = "test_sync_panel"
        const val PASSWORD = "1234"

        lateinit var current: LogoutNavHostTest
    }
}
