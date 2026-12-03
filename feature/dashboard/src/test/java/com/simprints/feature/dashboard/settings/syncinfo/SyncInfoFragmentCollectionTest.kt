package com.simprints.feature.dashboard.settings.syncinfo

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.fragment.app.Fragment
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.navigation.Navigation
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.compose.assertCollectors
import com.simprints.feature.dashboard.compose.disableAnimations
import com.simprints.feature.dashboard.compose.installViewTreeOwnersOnNewActivities
import com.simprints.feature.dashboard.logout.sync.LogoutSyncFragment
import com.simprints.feature.dashboard.logout.sync.LogoutSyncUiState
import com.simprints.feature.dashboard.logout.sync.LogoutSyncViewModel
import com.simprints.feature.dashboard.main.MainFragment
import com.simprints.feature.dashboard.main.MainUiState
import com.simprints.feature.dashboard.main.MainViewModel
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityUiState
import com.simprints.feature.dashboard.main.dailyactivity.DailyActivityViewModel
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsUiState
import com.simprints.feature.dashboard.main.projectdetails.ProjectDetailsViewModel
import com.simprints.feature.dashboard.tools.MviStubs
import com.simprints.feature.dashboard.tools.stubMvi
import com.simprints.testtools.hilt.HiltTestActivity
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.mockk
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import com.google.android.material.R as MR

/**
 * CP-S18 / O-11 parity, run unguarded with the flag off (legacy layout) and on (Compose): the sync info state is subscribed to at
 * the same points in both variants (only while the host's view is STARTED: the standalone [SyncInfoFragment], and the main card
 * and logout panel, which are nested SyncInfoFragments in the legacy layout and, with the flag on, the main shell's own panel
 * (PR-4) and the logout shell's own panel (PR-5)), so the ViewModel's 5 s stop timeout and the initial-sync re-check on a stream
 * restart fire on the same returns.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class SyncInfoFragmentCollectionTest {
    @get:Rule(order = 0)
    var hiltRule = HiltAndroidRule(this)

    // Manages Dispatchers.Main and the Compose clocks the same way in both modes, so the test does not depend on the state other
    // test classes leave behind.
    @get:Rule(order = 1)
    val composeTestRule = createEmptyComposeRule()

    @BindValue
    @JvmField
    internal val syncInfoViewModel = mockk<SyncInfoViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val mainViewModel = mockk<MainViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val projectDetailsViewModel = mockk<ProjectDetailsViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val dailyActivityViewModel = mockk<DailyActivityViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val logoutSyncViewModel = mockk<LogoutSyncViewModel>(relaxed = true)

    private lateinit var mvi: MviStubs<SyncInfoUiState, SyncInfoUiEffect>
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<HiltTestActivity>? = null
    private lateinit var fragment: Fragment
    private var viewTreeOwners: AutoCloseable? = null

    @Before
    fun setUp() {
        hiltRule.inject()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().build())
        // The Compose panels show indeterminate spinners while counters are blank (see disableAnimations)
        context.disableAnimations()
        // The main and logout Navigation 3 hosts need the owners DashboardActivity installs (see installViewTreeOwnersOnNewActivities)
        viewTreeOwners = (context as Application).installViewTreeOwnersOnNewActivities()
        mainViewModel.stubMvi(MainUiState())
        projectDetailsViewModel.stubMvi(ProjectDetailsUiState())
        dailyActivityViewModel.stubMvi(DailyActivityUiState())
        logoutSyncViewModel.stubMvi(LogoutSyncUiState())
        mvi = syncInfoViewModel.stubMvi(SyncInfoUiState())
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        viewTreeOwners?.close()
    }

    @Test
    fun `standalone collects while started, stops while stopped and when its view is destroyed`() {
        launch(SyncInfoFragment(), R.id.syncInfoFragment)
        assertCollectors(1, mvi.state)

        moveTo(Lifecycle.State.CREATED)
        assertCollectors(0, mvi.state)

        moveTo(Lifecycle.State.RESUMED)
        assertCollectors(1, mvi.state)

        // Navigating away keeps the Fragment on the back stack and destroys its view; coming back re-creates it.
        fragment.parentFragmentManager.commitNow { detach(fragment) }
        idle()
        assertCollectors(0, mvi.state)
        fragment.parentFragmentManager.commitNow { attach(fragment) }
        idle()
        assertCollectors(1, mvi.state)
    }

    @Test
    fun `main card panel collects only while the main screen is started`() {
        launch(MainFragment(), R.id.mainFragment)
        assertCollectors(1, mvi.state)

        moveTo(Lifecycle.State.CREATED)
        assertCollectors(0, mvi.state)

        moveTo(Lifecycle.State.RESUMED)
        assertCollectors(1, mvi.state)
    }

    @Test
    fun `logout panel collects only while the logout screen is started`() {
        launch(LogoutSyncFragment(), R.id.logOutSyncFragment)
        assertCollectors(1, mvi.state)

        moveTo(Lifecycle.State.CREATED)
        assertCollectors(0, mvi.state)

        moveTo(Lifecycle.State.RESUMED)
        assertCollectors(1, mvi.state)
    }

    private fun launch(
        host: Fragment,
        destination: Int,
    ) {
        val navController = if (destination == R.id.logOutSyncFragment) {
            testNavController(R.navigation.graph_dashboard, R.id.aboutFragment).also {
                it.navigate(R.id.action_aboutFragment_to_logout_navigation)
            }
        } else {
            testNavController(R.navigation.graph_dashboard, destination)
        }
        val intent = Intent
            .makeMainActivity(ComponentName(context, HiltTestActivity::class.java))
            .putExtra(
                "androidx.fragment.app.testing.FragmentScenario.EmptyFragmentActivity.THEME_EXTRAS_BUNDLE_KEY",
                MR.style.Theme_MaterialComponents,
            )
        scenario = ActivityScenario.launch<HiltTestActivity>(intent).onActivity { activity ->
            host.viewLifecycleOwnerLiveData.observeForever { owner ->
                if (owner != null) Navigation.setViewNavController(host.requireView(), navController)
            }
            activity.supportFragmentManager.commitNow { add(android.R.id.content, host) }
        }
        fragment = host
        idle()
    }

    // Activity stop/start (app to background and back): the Fragment views are kept.
    private fun moveTo(state: Lifecycle.State) {
        checkNotNull(scenario).moveToState(state)
        idle()
    }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        composeTestRule.waitForIdle()
    }
}
