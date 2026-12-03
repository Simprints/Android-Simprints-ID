package com.simprints.feature.orchestrator

import androidx.fragment.app.Fragment
import androidx.fragment.app.commitNow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.MutableLiveData
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.simprints.core.domain.response.AppErrorReason
import com.simprints.core.livedata.LiveDataEventWithContent
import com.simprints.feature.alert.AlertContract
import com.simprints.feature.alert.AlertResult
import com.simprints.feature.alert.alertConfiguration
import com.simprints.feature.alert.toArgs
import com.simprints.feature.clientapi.ClientApiViewModel
import com.simprints.feature.logincheck.LoginCheckViewModel
import com.simprints.feature.orchestrator.cache.OrchestratorCache
import com.simprints.feature.orchestrator.model.OrchestratorResult
import com.simprints.infra.config.store.LastCallingPackageStore
import com.simprints.infra.orchestration.data.ActionRequest
import com.simprints.infra.orchestration.data.responses.AppErrorResponse
import com.simprints.infra.orchestration.data.responses.AppResponse
import com.simprints.infra.uibase.navigation.setResult
import com.simprints.testtools.hilt.launchFragmentInHiltContainer
import com.simprints.testtools.hilt.moveToState
import com.simprints.testtools.hilt.testNavController
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
@Config(application = HiltTestApplication::class)
internal class OrchestratorFragmentTest {
    @get:Rule
    var hiltRule = HiltAndroidRule(this)

    @BindValue
    @JvmField
    internal val loginCheckVm = mockk<LoginCheckViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val clientApiVm = mockk<ClientApiViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val orchestratorVm = mockk<OrchestratorViewModel>(relaxed = true)

    @BindValue
    @JvmField
    internal val orchestratorCache = mockk<OrchestratorCache>(relaxed = true)

    @BindValue
    @JvmField
    internal val lastCallingPackageStore = mockk<LastCallingPackageStore>(relaxed = true)

    private val navController = testNavController(R.navigation.graph_orchestration)

    @Before
    fun setUp() {
        hiltRule.inject()
        // Intent processing is not under test here
        every { orchestratorVm.isRequestProcessed } returns true
    }

    @Test
    fun `returns specific reason for every invalid request error without action request`() {
        listOf(
            AppErrorReason.INVALID_INTENT_ACTION,
            AppErrorReason.INVALID_STATE_FOR_INTENT_ACTION,
            AppErrorReason.INVALID_METADATA,
            AppErrorReason.INVALID_MODULE_ID,
            AppErrorReason.INVALID_PROJECT_ID,
            AppErrorReason.INVALID_SELECTED_ID,
            AppErrorReason.INVALID_SESSION_ID,
            AppErrorReason.INVALID_USER_ID,
            AppErrorReason.INVALID_VERIFY_ID,
        ).forEach { reason ->
            launchWithAppResponse(request = null, response = AppErrorResponse(reason))

            verify(exactly = 1) { clientApiVm.handleErrorResponse(any(), AppErrorResponse(reason)) }
        }
    }

    @Test
    fun `returns specific reason for every login check error without action request`() {
        listOf(
            AppErrorReason.LOGIN_NOT_COMPLETE,
            AppErrorReason.DIFFERENT_PROJECT_ID_SIGNED_IN,
            AppErrorReason.PROJECT_PAUSED,
            AppErrorReason.PROJECT_ENDING,
            AppErrorReason.ROOTED_DEVICE,
        ).forEach { reason ->
            launchWithAppResponse(request = null, response = AppErrorResponse(reason))

            verify(exactly = 1) { clientApiVm.handleErrorResponse(any(), AppErrorResponse(reason)) }
        }
    }

    @Test
    fun `returns unexpected error for non-error response without action request`() {
        launchWithAppResponse(request = null, response = mockk<AppResponse>())

        verify(exactly = 1) { clientApiVm.handleErrorResponse(any(), AppErrorResponse(AppErrorReason.UNEXPECTED_ERROR)) }
    }

    @Test
    fun `returns error reason as is when action request is present`() {
        launchWithAppResponse(request = mockk(relaxed = true), response = AppErrorResponse(AppErrorReason.PROJECT_PAUSED))

        verify(exactly = 1) { clientApiVm.handleErrorResponse(any(), AppErrorResponse(AppErrorReason.PROJECT_PAUSED)) }
    }

    @Test
    fun `passes reason of the closed alert to orchestrator as error response`() {
        launchAndCloseAlert(reason = AppErrorReason.INVALID_SELECTED_ID)

        verify(exactly = 1) { orchestratorVm.handleErrorResponse(AppErrorResponse(AppErrorReason.INVALID_SELECTED_ID)) }
    }

    @Test
    fun `passes unexpected error to orchestrator when closed alert has no reason`() {
        launchAndCloseAlert(reason = null)

        verify(exactly = 1) { orchestratorVm.handleErrorResponse(AppErrorResponse(AppErrorReason.UNEXPECTED_ERROR)) }
    }

    @Test
    fun `marks request as processed without handling intent when device is not safe`() {
        every { orchestratorVm.isRequestProcessed } returns false
        every { loginCheckVm.isDeviceSafe() } returns false

        launchFragmentInHiltContainer<OrchestratorFragment>(navController = navController)

        verify(exactly = 1) { orchestratorVm.isRequestProcessed = true }
        coVerify(exactly = 0) { clientApiVm.handleIntent(any(), any()) }
    }

    /**
     * Test nav controller does not run fragment transactions, so the alert screen is represented by a stand-in fragment
     * and the view of the orchestrator fragment is destroyed and recreated explicitly, as it is when alert replaces it.
     */
    private fun launchAndCloseAlert(reason: AppErrorReason?) {
        launchFragmentInHiltContainer<OrchestratorFragment>(navController = navController) {
            val activity = requireActivity()
            val alertScreen = Fragment()
            activity.supportFragmentManager.commitNow { add(alertScreen, "alert") }

            navController.navigate(
                R.id.action_orchestratorFragment_to_alert,
                alertConfiguration { appErrorReason = reason }.toArgs(),
            )
            activity.moveToState(Lifecycle.State.CREATED)

            // Same calls as the alert screen makes when it is closed
            navController.setResult(alertScreen, AlertResult(AlertContract.ALERT_BUTTON_PRESSED_BACK, reason))
            navController.popBackStack()

            activity.moveToState(Lifecycle.State.RESUMED)
        }
    }

    private fun launchWithAppResponse(
        request: ActionRequest?,
        response: AppResponse,
    ) {
        every { orchestratorVm.appResponse } returns MutableLiveData(
            LiveDataEventWithContent(OrchestratorResult(request, response)),
        )
        launchFragmentInHiltContainer<OrchestratorFragment>(navController = navController)
    }
}
