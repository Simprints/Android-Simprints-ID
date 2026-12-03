package com.simprints.feature.dashboard.screenshots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.simprints.feature.dashboard.BuildConfig
import com.simprints.feature.dashboard.R
import com.simprints.feature.dashboard.requestlogin.LogoutReason
import com.simprints.feature.dashboard.requestlogin.RequestLoginFragment
import com.simprints.feature.dashboard.requestlogin.RequestLoginFragmentArgs
import com.simprints.infra.authstore.AuthStore
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import io.mockk.every
import org.junit.Assume.assumeFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

// Device id and app version come from FakeCoreModule ("deviceId", "version").
@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel5)
class RequestLoginScreenshotTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var authStore: AuthStore

    @Before
    fun setUp() {
        // Legacy reference images only (handoff P2-D8): never re-recorded from the Compose path.
        assumeFalse(BuildConfig.COMPOSE_UI_ENABLED)
        hiltRule.inject()
        // Not signed in, so the screen stays.
        every { authStore.signedInProjectId } returns ""
    }

    @Test
    fun default() {
        launch(logoutReason = null)

        captureRoot("request_login_default")
    }

    // The logout reason dialog comes from the navigation arguments, shown once over the screen.
    @Test
    fun `logout reason dialog`() {
        launch(
            logoutReason = LogoutReason(
                title = "Logged out",
                body = "The project configuration has changed. Please log in again.",
            ),
        )

        captureScreen("request_login_logout_reason")
    }

    private fun launch(logoutReason: LogoutReason?) = launchFragmentInHiltContainer<RequestLoginFragment>(
        fragmentArgs = RequestLoginFragmentArgs(logoutReason = logoutReason).toBundle(),
        themeResId = APP_THEME,
        navController = testNavController(R.navigation.graph_dashboard, R.id.requestLoginFragment),
    )
}
