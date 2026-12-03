package com.simprints.feature.dashboard

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Build
import android.os.Looper
import android.view.WindowManager
import androidx.navigation.findNavController
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.simprints.core.tools.utils.LanguageHelper
import com.simprints.feature.dashboard.tools.applyDashboardAppTheme
import com.simprints.feature.dashboard.tools.grantNotExportedReceiverPermission
import com.simprints.feature.storage.alert.ShowStorageAlertIfNecessaryUseCase
import com.simprints.infra.authstore.AuthStore
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import io.mockk.mockk
import org.junit.After
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import javax.inject.Inject
import com.simprints.infra.resources.R as IDR

/**
 * Pins the flag-gated window setup of [DashboardActivity] (handoff PR-0, BR-8): with the Compose UI flag on, the Activity goes
 * edge-to-edge before its content view is set and lifts the manifest portrait lock; with the flag off, both stay as in release.
 */
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class DashboardActivityComposeTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    val showStorageAlertIfNecessary = mockk<ShowStorageAlertIfNecessaryUseCase>(relaxed = true)

    @Inject
    lateinit var authStore: AuthStore

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var scenario: ActivityScenario<DashboardActivity>
    private lateinit var controller: ActivityController<DashboardActivity>

    @Before
    fun setUp() {
        hiltRule.inject()
        LanguageHelper.init(context)
        context.applyDashboardAppTheme()
        context.grantNotExportedReceiverPermission()
        every { authStore.signedInProjectId } returns ""
    }

    @After
    fun tearDown() {
        if (::scenario.isInitialized) scenario.close()
        if (::controller.isInitialized) controller.pause().stop().destroy()
    }

    @Test
    fun `the manifest keeps the portrait lock in both modes until cleanup`() {
        val activityInfo = context.packageManager.getActivityInfo(ComponentName(context, DashboardActivity::class.java), 0)

        assertThat(activityInfo.screenOrientation).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
    }

    @Test
    fun `with the flag on the activity lifts the manifest portrait lock`() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)

        val activity = launchWithManifestOrientationLock()

        assertThat(activity.requestedOrientation).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun `with the flag on the activity is edge-to-edge and still hosts the dashboard graph`() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)

        scenario = ActivityScenario.launch(DashboardActivity::class.java)

        scenario.onActivity { activity ->
            assertEdgeToEdge(activity)
            // The content view set by BaseActivity(contentLayoutId) after the edge-to-edge call is intact.
            assertThat(activity.findNavController(R.id.nav_host_fragment).currentDestination?.id)
                .isEqualTo(R.id.requestLoginFragment)
        }
    }

    @Test
    @Config(sdk = [35])
    fun `with the flag on the activity is edge-to-edge and still hosts the dashboard graph on API 35`() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)

        scenario = ActivityScenario.launch(DashboardActivity::class.java)

        scenario.onActivity { activity ->
            assertEdgeToEdge(activity)
            assertThat(activity.findNavController(R.id.nav_host_fragment).currentDestination?.id)
                .isEqualTo(R.id.requestLoginFragment)
        }
    }

    @Test
    fun `with the flag on the window setup survives activity re-creation`() {
        assumeTrue(BuildConfig.COMPOSE_UI_ENABLED)
        scenario = ActivityScenario.launch(DashboardActivity::class.java)

        scenario.recreate()

        scenario.onActivity { activity ->
            assertEdgeToEdge(activity)
            assertThat(activity.findNavController(R.id.nav_host_fragment).currentDestination?.id)
                .isEqualTo(R.id.requestLoginFragment)
        }
    }

    @Test
    fun `with the flag off the activity keeps the manifest portrait lock`() {
        assumeFalse(BuildConfig.COMPOSE_UI_ENABLED)

        val activity = launchWithManifestOrientationLock()

        assertThat(activity.requestedOrientation).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
    }

    @Test
    fun `with the flag off the activity keeps the legacy window setup`() {
        assumeFalse(BuildConfig.COMPOSE_UI_ENABLED)

        scenario = ActivityScenario.launch(DashboardActivity::class.java)

        scenario.onActivity { activity ->
            assertThat(activity.window.attributes.layoutInDisplayCutoutMode)
                .isNotEqualTo(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS)
            assertThat(activity.window.navigationBarColor).isNotEqualTo(Color.TRANSPARENT)
        }
    }

    /**
     * Robolectric does not apply the manifest `screenOrientation` to the activity (it starts at -1, which equals
     * `SCREEN_ORIENTATION_UNSPECIFIED`), so set the lock the platform would set before `onCreate`.
     */
    private fun launchWithManifestOrientationLock(): DashboardActivity {
        controller = Robolectric.buildActivity(DashboardActivity::class.java)
        controller.get().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        controller.setup()
        shadowOf(Looper.getMainLooper()).idle()
        return controller.get()
    }

    /**
     * Checks the window effects of `enableEdgeToEdge` that Robolectric exposes: the display cutout mode and a transparent
     * navigation bar. The status bar colour is only checked below API 35, where the window scrim is the Simprints dark blue;
     * from API 35 the platform ignores window bar colours, so it only shows the bar is transparent. The blue status bar on
     * API 35+ comes from the Compose top app bar drawing behind it, to be proven by a Compose screenshot at API 35 in PR-1.
     */
    private fun assertEdgeToEdge(activity: DashboardActivity) {
        val window = activity.window
        assertThat(window.attributes.layoutInDisplayCutoutMode)
            .isEqualTo(WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS)
        val expectedStatusBarColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            Color.TRANSPARENT
        } else {
            context.getColor(IDR.color.simprints_blue_dark)
        }
        assertThat(window.statusBarColor).isEqualTo(expectedStatusBarColor)
        assertThat(window.navigationBarColor).isEqualTo(Color.TRANSPARENT)
    }
}
