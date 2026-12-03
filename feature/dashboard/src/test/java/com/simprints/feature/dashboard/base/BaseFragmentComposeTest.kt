package com.simprints.feature.dashboard.base

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.infra.authstore.AuthStore
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import com.simprints.testtools.hilt.moveToState
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import javax.inject.Inject

/**
 * Compose wiring of the [BaseFragment] shell (handoff section 13.2, flag on): the splash renders in Compose and the resume
 * redirect (CP-B2) is the Fragment code shared with the legacy layout. BaseFragmentTest runs the same redirects in both modes.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class BaseFragmentComposeTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @Inject
    lateinit var authStore: AuthStore

    @Before
    fun setUp() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
    }

    @Test
    fun `the shell hosts the Compose splash`() {
        every { authStore.signedInProjectId } returns ""
        lateinit var fragment: Fragment

        // Compose tests only see resumed roots. The test nav controller records the redirect without replacing the Fragment.
        launchFragmentInHiltContainer<BaseFragment>(navController = testNavController(R.navigation.graph_dashboard)) {
            fragment = this
        }

        assertThat(fragment.requireView()).isInstanceOf(ComposeView::class.java)
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertIsDisplayed()
    }

    @Test
    fun `system back is not consumed by the Compose splash and reaches the activity`() {
        every { authStore.signedInProjectId } returns ""
        lateinit var fragment: Fragment
        launchFragmentInHiltContainer<BaseFragment>(navController = testNavController(R.navigation.graph_dashboard)) {
            fragment = this
        }
        composeTestRule.onNodeWithTag(BaseTags.LOGO).assertIsDisplayed()
        val activity = fragment.requireActivity()

        // No BackHandler or other callback (CP-B3, PC-101): Navigation's default back applies, here finishing the host activity.
        assertThat(activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
        activity.onBackPressedDispatcher.onBackPressed()

        assertThat(activity.isFinishing).isTrue()
    }

    @Test
    fun `signed out on resume redirects to request login`() {
        every { authStore.signedInProjectId } returns ""
        val navController = testNavController(R.navigation.graph_dashboard)

        launchFragmentInHiltContainer<BaseFragment>(
            initialState = Lifecycle.State.STARTED,
            navController = navController,
        ) {
            activity?.moveToState(Lifecycle.State.RESUMED)
        }

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.requestLoginFragment)
    }

    @Test
    fun `signed in on resume redirects to main`() {
        every { authStore.signedInProjectId } returns "project"
        val navController = testNavController(R.navigation.graph_dashboard)

        launchFragmentInHiltContainer<BaseFragment>(
            initialState = Lifecycle.State.STARTED,
            navController = navController,
        ) {
            activity?.moveToState(Lifecycle.State.RESUMED)
        }

        assertThat(navController.currentDestination?.id).isEqualTo(R.id.mainFragment)
    }
}
