package com.simprints.feature.dashboard.settings.syncinfo

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.provider.Settings
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.navigation.Navigation
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.google.common.truth.Truth.assertThat
import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.seedNavigationResult
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.feature.login.LoginContract
import com.simprints.feature.login.LoginParams
import com.simprints.feature.login.LoginResult
import com.simprints.feature.moduleselector.ModuleSelectorContract
import com.simprints.feature.moduleselector.ModuleSelectorResult
import com.simprints.infra.uibase.navigation.toBundle
import com.simprints.testtools.hilt.HiltTestActivity
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.update
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import com.google.android.material.R as MR
import com.simprints.feature.login.R as LoginR
import com.simprints.feature.module.selector.R as ModuleSelectorR

/**
 * Compose wiring of the standalone [SyncInfoFragment] shell (handoff section 13.2, flag on): `HostAttached` before any
 * collection (CP-S17), results forwarded from its entry (CP-S16), navigation and intents in their legacy form (CP-S19) and the
 * login effect once per effect (CP-S4). Mirrors SyncInfoFragmentTest, which covers the legacy layout with the flag off. With the
 * flag on no other host nests a SyncInfoFragment: the main card's sync info belongs to the `MainFragment` shell since PR-4
 * (MainFragmentComposeTest) and the logout panel's to the `LogoutSyncFragment` shell since PR-5 (LogoutSyncFragmentComposeTest,
 * where the PR-2 logout-host tests moved).
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class SyncInfoFragmentComposeTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @BindValue
    @JvmField
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var hostActivity: FragmentActivity
    private lateinit var launchedFragment: Fragment
    private var scenario: ActivityScenario<HiltTestActivity>? = null

    // State collectors at the moment each HostAttached action arrived
    private val collectorsAtHostAttached = mutableListOf<Int>()

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        // The Compose panels show indeterminate spinners while counters are blank (see disableAnimations)
        context.disableAnimations()
        mvi = syncInfoViewModel.stubMvi(SyncInfoUiState())
        every { syncInfoViewModel.onAction(any<SyncInfoUiAction.HostAttached>()) } answers {
            collectorsAtHostAttached += mvi.state.subscriptionCount.value
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    // Shell and host configuration (CP-S17, section 8)

    @Test
    fun `standalone shell hosts the Compose screen and attaches before collecting`() {
        launch()

        assertThat(launchedFragment.requireView()).isInstanceOf(ComposeView::class.java)
        composeTestRule.onNodeWithTag(SyncInfoTags.TOOLBAR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.RECORDS_HEADER).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SyncInfoTags.STATUS_HEADER).assertDoesNotExist()
        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.HostAttached(isPreLogoutUpSync = false)) }
        assertThat(collectorsAtHostAttached).containsExactly(0)
        assertThat(mvi.state.subscriptionCount.value).isEqualTo(1)
    }

    // Results (CP-S16)

    @Test
    fun `standalone forwards the module selection and login results received on its entry`() {
        val navController = navController()
        navController.seedNavigationResult(R.id.syncInfoFragment, ModuleSelectorContract.DESTINATION, ModuleSelectorResult(isConfirmed = true))
        navController.seedNavigationResult(R.id.syncInfoFragment, LoginContract.DESTINATION, LoginResult(isSuccess = true))

        launch(navController)

        verify(exactly = 1) {
            syncInfoViewModel.onAction(SyncInfoUiAction.ModuleSelectionResultReceived(ModuleSelectorResult(isConfirmed = true)))
        }
        verify(exactly = 1) { syncInfoViewModel.onAction(SyncInfoUiAction.LoginResultReceived(LoginResult(isSuccess = true))) }
    }

    // Navigation and intents (CP-S3, CP-S6, CP-S13, CP-S19)

    @Test
    fun `no modules instruction opens module selection`() {
        render(RecordSyncVisibleState.NO_MODULES_ERROR)
        val navController = navController()
        launch(navController)

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.NO_MODULES_ERROR)).performClick()

        assertThat(navController.currentDestination?.id).isEqualTo(ModuleSelectorR.id.moduleSelectionFragment)
    }

    @Test
    fun `commcare permission instruction opens the app details settings`() {
        render(RecordSyncVisibleState.COMM_CARE_ERROR)
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.COMM_CARE_ERROR)).performClick()

        val intent = shadowOf(hostActivity).nextStartedActivity
        assertThat(intent.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(intent.data).isEqualTo(Uri.fromParts("package", context.packageName, null))
    }

    @Test
    fun `records and images offline instructions open the wireless settings`() {
        mvi.state.value = SyncInfoUiState(
            syncInfo = SyncInfo(
                isImageSyncSectionVisible = true,
                syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = RecordSyncVisibleState.OFFLINE_ERROR),
                syncInfoSectionImages = SyncInfoSectionImages(isInstructionOfflineVisible = true),
            ),
        )
        launch()

        composeTestRule.onNodeWithTag(SyncInfoTags.recordsInstruction(RecordSyncVisibleState.OFFLINE_ERROR)).performClick()
        assertThat(shadowOf(hostActivity).nextStartedActivity.action).isEqualTo(Settings.ACTION_WIRELESS_SETTINGS)
        composeTestRule.onNodeWithTag(SyncInfoTags.IMAGES_INSTRUCTION_OFFLINE).performClick()
        assertThat(shadowOf(hostActivity).nextStartedActivity.action).isEqualTo(Settings.ACTION_WIRELESS_SETTINGS)
    }

    @Test
    fun `toolbar up goes back to the previous screen`() {
        val navController = testNavController(R.navigation.graph_dashboard, R.id.settingsFragment).also {
            it.navigate(R.id.action_settingsFragment_to_syncInfoFragment)
        }
        launch(navController)

        composeTestRule.onNodeWithTag(SyncInfoTags.UP_BUTTON).performClick()

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.settingsFragment)
    }

    // Login effect (CP-S4, KI-1 fix)

    @Test
    fun `one login request navigates to login once with the login params`() {
        val navController = navController()
        launch(navController)

        sendLoginRequest()
        mvi.state.update { it.copy(syncInfo = SyncInfo(isLoginPromptSectionVisible = true)) }
        idle()

        assertLoginNavigations(navController, count = 1)
    }

    @Test
    fun `re-creating the view does not navigate to login again`() {
        val navController = navController()
        launch(navController)
        val firstView = launchedFragment.requireView()
        sendLoginRequest()

        launchedFragment.parentFragmentManager.commitNow { detach(launchedFragment) }
        launchedFragment.parentFragmentManager.commitNow { attach(launchedFragment) }
        idle()

        assertThat(launchedFragment.requireView()).isNotSameInstanceAs(firstView)
        assertThat(launchedFragment.requireView()).isInstanceOf(ComposeView::class.java)
        assertLoginNavigations(navController, count = 1)
    }

    @Test
    fun `a login request sent while the view is stopped navigates once when it starts again`() {
        val navController = navController()
        launchInScenario(navController)
        val activityScenario = checkNotNull(scenario)
        activityScenario.moveToState(Lifecycle.State.CREATED)
        sendLoginRequest()
        assertLoginNavigations(navController, count = 0)

        activityScenario.moveToState(Lifecycle.State.RESUMED)
        idle()

        assertLoginNavigations(navController, count = 1)
    }

    private fun navController(): TestNavHostController = testNavController(R.navigation.graph_dashboard, R.id.syncInfoFragment)

    private fun launch(navController: TestNavHostController = navController()) {
        launchFragmentInHiltContainer<SyncInfoFragment>(navController = navController) {
            hostActivity = requireActivity()
            launchedFragment = this
        }
        idle()
    }

    // Like launchFragmentInHiltContainer, but keeps the scenario so the activity can be stopped without destroying the view.
    private fun launchInScenario(
        navController: TestNavHostController,
        fragment: Fragment = SyncInfoFragment(),
    ) {
        val intent = Intent
            .makeMainActivity(ComponentName(context, HiltTestActivity::class.java))
            .putExtra(
                "androidx.fragment.app.testing.FragmentScenario.EmptyFragmentActivity.THEME_EXTRAS_BUNDLE_KEY",
                MR.style.Theme_MaterialComponents,
            )
        scenario = ActivityScenario.launch<HiltTestActivity>(intent).onActivity { activity ->
            fragment.viewLifecycleOwnerLiveData.observeForever { owner ->
                if (owner != null) Navigation.setViewNavController(fragment.requireView(), navController)
            }
            activity.supportFragmentManager.commitNow { add(android.R.id.content, fragment) }
            hostActivity = activity
            launchedFragment = fragment
        }
        idle()
    }

    private fun render(state: RecordSyncVisibleState) {
        mvi.state.value = SyncInfoUiState(syncInfo = SyncInfo(syncInfoSectionRecords = SyncInfoSectionRecords(recordSyncVisibleState = state)))
    }

    private fun sendLoginRequest() {
        mvi.effects.trySend(SyncInfoUiEffect.NavigateToLogin(LOGIN_PARAMS))
        idle()
    }

    // The v2 Compose test rule runs Dispatchers.Main on its test scheduler (effect collection, recomposition), so settle through
    // the rule as well as the main looper.
    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }

    @Suppress("DEPRECATION")
    private fun assertLoginNavigations(
        navController: TestNavHostController,
        count: Int,
    ) {
        val loginEntries = navController.backStack.filter { it.destination.id == LoginR.id.loginFormFragment }
        assertThat(loginEntries).hasSize(count)
        val paramsKey = LOGIN_PARAMS.toBundle().keySet().single()
        loginEntries.forEach { assertThat(it.arguments?.getSerializable(paramsKey)).isEqualTo(LOGIN_PARAMS) }
    }

    private companion object {
        val LOGIN_PARAMS = LoginParams(projectId = "projectId", userId = TokenizableString.Raw("userId"))
    }
}
