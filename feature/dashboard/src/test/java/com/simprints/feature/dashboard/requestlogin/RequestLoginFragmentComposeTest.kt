package com.simprints.feature.dashboard.requestlogin

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.fragment.app.Fragment
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.tools.di.FakeCoreModule
import com.simprints.infra.authstore.AuthStore
import com.simprints.testtools.hilt.FRAGMENT_TAG
import com.simprints.testtools.hilt.HiltTestActivity
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import com.simprints.testtools.hilt.moveToState
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDialog
import javax.inject.Inject
import com.google.android.material.R as MR
import com.simprints.feature.troubleshooting.R as TroubleshootingR
import com.simprints.infra.resources.R as IDR

/**
 * Compose wiring of the [RequestLoginFragment] shell (handoff section 13.2, flag on): the injected values reach the screen, and
 * the logo counter, the resume redirect and the logout reason show-once decision are the Fragment code shared with the legacy
 * layout (CP-R3…CP-R6). Mirrors RequestLoginFragmentTest, which covers the same behaviour with the flag off.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class RequestLoginFragmentComposeTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @Inject
    lateinit var authStore: AuthStore

    private val context: Context = ApplicationProvider.getApplicationContext()

    private var scenario: ActivityScenario<HiltTestActivity>? = null

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        every { authStore.signedInProjectId } returns ""
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
    }

    @Test
    fun `the shell hosts the Compose screen with the injected device ID and version`() {
        lateinit var fragment: Fragment
        launchFragmentInHiltContainer<RequestLoginFragment>(fragmentArgs = Bundle()) { fragment = this }

        assertThat(fragment.requireView()).isInstanceOf(ComposeView::class.java)
        composeTestRule
            .onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL)
            .assertIsDisplayed()
            .assertTextEquals(context.getString(IDR.string.dashboard_request_login_device_id, FakeCoreModule.DEVICE_ID))
        composeTestRule
            .onNodeWithTag(RequestLoginTags.VERSION_LABEL)
            .assertTextEquals("Simprints ID: ${FakeCoreModule.PACKAGE_VERSION_NAME}")
    }

    @Test
    fun `signed out on resume stays on request login`() {
        val navController = testNavController(R.navigation.graph_dashboard, R.id.requestLoginFragment)

        launchFragmentInHiltContainer<RequestLoginFragment>(
            initialState = Lifecycle.State.STARTED,
            navController = navController,
            fragmentArgs = Bundle(),
        ) {
            activity?.moveToState(Lifecycle.State.RESUMED)
        }

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.requestLoginFragment)
    }

    @Test
    fun `signed in on resume redirects to main`() {
        every { authStore.signedInProjectId } returns "project"
        val navController = testNavController(R.navigation.graph_dashboard, R.id.requestLoginFragment)

        launchFragmentInHiltContainer<RequestLoginFragment>(
            initialState = Lifecycle.State.STARTED,
            navController = navController,
            fragmentArgs = Bundle(),
        ) {
            activity?.moveToState(Lifecycle.State.RESUMED)
        }

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.mainFragment)
    }

    @Test
    fun `ten quick taps on the Compose logo navigate to the troubleshooting graph`() {
        val navController = testNavController(R.navigation.graph_dashboard, R.id.requestLoginFragment)
        launchFragmentInHiltContainer<RequestLoginFragment>(navController = navController, fragmentArgs = Bundle())

        tapLogo(times = 10)

        assertThat(navController.currentDestination?.id).isEqualTo(TroubleshootingR.id.troubleshootingFragment)
        assertThat(navController.currentDestination?.parent?.id).isEqualTo(TroubleshootingR.id.graph_troubleshooting)
        assertThat(navController.previousBackStackEntry?.destination?.id).isEqualTo(R.id.requestLoginFragment)
    }

    @Test
    fun `nine quick taps on the Compose logo stay on request login`() {
        val navController = testNavController(R.navigation.graph_dashboard, R.id.requestLoginFragment)
        val backStackBefore = navController.backStack.map { it.destination.id }
        launchFragmentInHiltContainer<RequestLoginFragment>(navController = navController, fragmentArgs = Bundle())

        tapLogo(times = 9)

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.requestLoginFragment)
        assertThat(navController.backStack.map { it.destination.id }).containsExactlyElementsIn(backStackBefore).inOrder()
    }

    @Test
    fun `no logout reason argument shows no dialog`() {
        launchFragmentInHiltContainer<RequestLoginFragment>(fragmentArgs = RequestLoginFragmentArgs(logoutReason = null).toBundle())

        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `logout reason argument shows a dialog with its title and body that the close button dismisses`() {
        launchFragmentInHiltContainer<RequestLoginFragment>(
            fragmentArgs = RequestLoginFragmentArgs(logoutReason = LOGOUT_REASON).toBundle(),
        )

        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithText(LOGOUT_REASON.title).assertIsDisplayed()
        composeTestRule.onNodeWithText(LOGOUT_REASON.body).assertIsDisplayed()
        closeDialog()

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `a touch outside the logout reason dialog dismisses it`() {
        launchFragmentInHiltContainer<RequestLoginFragment>(
            fragmentArgs = RequestLoginFragmentArgs(logoutReason = LOGOUT_REASON).toBundle(),
        )
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()

        // Above and left of the dialog window: the dimmed screen around it.
        val dialog = checkNotNull(ShadowDialog.getLatestDialog())
        val time = SystemClock.uptimeMillis()
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP).forEach { action ->
            MotionEvent.obtain(time, time, action, -50f, -50f, 0).also(dialog::dispatchTouchEvent).recycle()
        }

        composeTestRule.onNode(isDialog()).assertDoesNotExist()
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
    }

    @Test
    fun `system back is not consumed by the Compose screen and reaches the activity`() {
        lateinit var fragment: Fragment
        launchFragmentInHiltContainer<RequestLoginFragment>(fragmentArgs = Bundle()) { fragment = this }
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        val activity = fragment.requireActivity()

        // No BackHandler or other callback (CP-R7, PC-101): Navigation's default back applies, here finishing the host activity.
        assertThat(activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        activity.onBackPressedDispatcher.onBackPressed()

        assertThat(activity.isFinishing).isTrue()
    }

    @Test
    fun `logout reason dialog is not shown again when the fragment is re-created with saved state`() {
        val activityScenario = launchRecreatableRequestLogin(logoutReason = LOGOUT_REASON)
        val originalFragment = activityScenario.requestLoginFragment()
        composeTestRule.onNodeWithTag(RequestLoginTags.LOGOUT_REASON_DIALOG).assertIsDisplayed()

        // The dialog is still open: re-creation dismisses it, and it does not come back (CP-R5).
        activityScenario.recreate()

        val recreatedFragment = activityScenario.requestLoginFragment()
        assertThat(recreatedFragment).isNotSameInstanceAs(originalFragment)
        assertThat(RequestLoginFragmentArgs.fromBundle(recreatedFragment.requireArguments()).logoutReason)
            .isEqualTo(LOGOUT_REASON)
        assertThat(recreatedFragment.requireView()).isInstanceOf(ComposeView::class.java)
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    @Test
    fun `logout reason dialog is not shown again when the view is re-created after it was closed`() {
        lateinit var fragment: Fragment
        launchFragmentInHiltContainer<RequestLoginFragment>(
            fragmentArgs = RequestLoginFragmentArgs(logoutReason = LOGOUT_REASON).toBundle(),
        ) { fragment = this }
        val firstView = fragment.requireView()
        closeDialog()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()

        // Same Fragment, new view: what a back-stack return from troubleshooting does.
        fragment.parentFragmentManager.commitNow { detach(fragment) }
        fragment.parentFragmentManager.commitNow { attach(fragment) }

        assertThat(fragment.requireView()).isNotSameInstanceAs(firstView)
        composeTestRule.onNodeWithTag(RequestLoginTags.DEVICE_ID_LABEL).assertIsDisplayed()
        composeTestRule.onNode(isDialog()).assertDoesNotExist()
    }

    /** Taps back to back without advancing the clock between taps, so all taps fall inside the counter window. */
    private fun tapLogo(times: Int) {
        repeat(times) { composeTestRule.onNodeWithTag(RequestLoginTags.LOGO_BUTTON).performClick() }
    }

    private fun closeDialog() {
        composeTestRule.onNodeWithTag(RequestLoginTags.CLOSE_BUTTON).performClick()
    }

    /**
     * Same setup as [launchFragmentInHiltContainer], but keeps the [ActivityScenario] so the test can call `recreate()`,
     * which saves and restores the fragment's instance state like a configuration change.
     */
    private fun launchRecreatableRequestLogin(logoutReason: LogoutReason?): ActivityScenario<HiltTestActivity> {
        val intent = Intent
            .makeMainActivity(ComponentName(context, HiltTestActivity::class.java))
            .putExtra(
                "androidx.fragment.app.testing.FragmentScenario.EmptyFragmentActivity.THEME_EXTRAS_BUNDLE_KEY",
                MR.style.Theme_MaterialComponents,
            )
        val activityScenario = ActivityScenario.launch<HiltTestActivity>(intent)
        scenario = activityScenario
        activityScenario.onActivity { activity ->
            val fragment = activity.supportFragmentManager.fragmentFactory.instantiate(
                checkNotNull(RequestLoginFragment::class.java.classLoader),
                RequestLoginFragment::class.java.name,
            )
            fragment.arguments = RequestLoginFragmentArgs(logoutReason = logoutReason).toBundle()
            activity.supportFragmentManager
                .beginTransaction()
                .add(android.R.id.content, fragment, FRAGMENT_TAG)
                .commitNow()
        }
        return activityScenario
    }

    private fun ActivityScenario<HiltTestActivity>.requestLoginFragment(): Fragment {
        lateinit var fragment: Fragment
        onActivity { activity ->
            fragment = checkNotNull(activity.supportFragmentManager.findFragmentByTag(FRAGMENT_TAG))
        }
        assertThat(fragment).isInstanceOf(RequestLoginFragment::class.java)
        return fragment
    }

    private companion object {
        val LOGOUT_REASON = LogoutReason(title = "T", body = "B")
    }
}
