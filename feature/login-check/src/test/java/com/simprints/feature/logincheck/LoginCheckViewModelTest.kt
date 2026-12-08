package com.simprints.feature.logincheck

import android.os.Bundle
import android.os.Parcel
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.*
import com.jraska.livedata.test
import com.simprints.feature.login.LoginError
import com.simprints.feature.login.LoginResult
import com.simprints.feature.logincheck.usecases.ActionFactory
import com.simprints.feature.logincheck.usecases.AddAuthorizationEventUseCase
import com.simprints.feature.logincheck.usecases.EnsureActionFieldsTokenizedUseCase
import com.simprints.feature.logincheck.usecases.ExtractCrashKeysUseCase
import com.simprints.feature.logincheck.usecases.ExtractParametersForAnalyticsUseCase
import com.simprints.feature.logincheck.usecases.IsUserSignedInUseCase
import com.simprints.feature.logincheck.usecases.ReportActionRequestEventsUseCase
import com.simprints.feature.logincheck.usecases.StartBackgroundSyncUseCase
import com.simprints.feature.logincheck.usecases.UpdateProjectInCurrentSessionUseCase
import com.simprints.feature.logincheck.usecases.UpdateSessionScopePayloadUseCase
import com.simprints.feature.logincheck.usecases.UpdateStoredUserIdUseCase
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ProjectState
import com.simprints.infra.enrolment.records.repository.local.migration.RealmToRoomMigrationScheduler
import com.simprints.infra.orchestration.data.ActionRequest
import com.simprints.infra.security.SecurityManager
import com.simprints.infra.security.exceptions.RootedDeviceException
import com.simprints.infra.sync.ScheduleCommand
import com.simprints.infra.sync.SyncOrchestrator
import com.simprints.testtools.common.coroutines.TestCoroutineRule
import io.mockk.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
internal class LoginCheckViewModelTest {
    @get:Rule
    val rule = InstantTaskExecutorRule()

    @get:Rule
    val testCoroutineRule = TestCoroutineRule()

    @MockK
    lateinit var rootMatchers: SecurityManager

    @MockK
    lateinit var reportActionRequestEventsUseCase: ReportActionRequestEventsUseCase

    @MockK
    lateinit var extractParametersForAnalyticsUseCase: ExtractParametersForAnalyticsUseCase

    @MockK
    lateinit var extractCrashKeysUseCase: ExtractCrashKeysUseCase

    @MockK
    lateinit var addAuthorizationEventUseCase: AddAuthorizationEventUseCase

    @MockK
    lateinit var isUserSignedInUseCase: IsUserSignedInUseCase

    @MockK
    lateinit var configRepository: ConfigRepository

    @MockK
    lateinit var startBackgroundSync: StartBackgroundSyncUseCase

    @MockK
    lateinit var syncOrchestrator: SyncOrchestrator

    @MockK
    lateinit var updateSessionScopePayloadUseCase: UpdateSessionScopePayloadUseCase

    @MockK
    lateinit var updateProjectStateUseCase: UpdateProjectInCurrentSessionUseCase

    @MockK
    lateinit var updateStoredUserIdUseCase: UpdateStoredUserIdUseCase

    @MockK
    lateinit var realmToRoomMigrationScheduler: RealmToRoomMigrationScheduler

    @MockK
    lateinit var ensureActionFieldsTokenizedUseCase: EnsureActionFieldsTokenizedUseCase

    private lateinit var viewModel: LoginCheckViewModel

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        every { syncOrchestrator.execute(any<ScheduleCommand>()) } returns Job().apply { complete() }

        viewModel = createViewModel(SavedStateHandle())

        coEvery { ensureActionFieldsTokenizedUseCase.invoke(any()) } answers { firstArg() }
    }

    private fun createViewModel(savedStateHandle: SavedStateHandle) = LoginCheckViewModel(
        savedStateHandle = savedStateHandle,
        rootManager = rootMatchers,
        reportActionRequestEvents = reportActionRequestEventsUseCase,
        extractParametersForAnalytics = extractParametersForAnalyticsUseCase,
        extractParametersForCrashReport = extractCrashKeysUseCase,
        addAuthorizationEvent = addAuthorizationEventUseCase,
        isUserSignedIn = isUserSignedInUseCase,
        configRepository = configRepository,
        startBackgroundSync = startBackgroundSync,
        syncOrchestrator = syncOrchestrator,
        updateDatabaseCountsInCurrentSession = updateSessionScopePayloadUseCase,
        updateProjectInCurrentSession = updateProjectStateUseCase,
        updateStoredUserId = updateStoredUserIdUseCase,
        realmToRoomMigrationScheduler = realmToRoomMigrationScheduler,
        ensureActionFieldsTokenizedUseCase = ensureActionFieldsTokenizedUseCase,
    )

    @Test
    fun `Triggers alert if device is rooted`() = runTest {
        every { rootMatchers.checkIfDeviceIsRooted() } throws RootedDeviceException()

        assertThat(viewModel.isDeviceSafe()).isFalse()

        viewModel.showAlert.test().assertValue { it.peekContent() == LoginCheckError.ROOTED_DEVICE }
    }

    @Test
    fun `Correctly reports safe device if not rooted`() = runTest {
        assertThat(viewModel.isDeviceSafe()).isTrue()

        viewModel.showAlert.test().assertNoValue()
    }

    @Test
    fun `Reports action event and extracts analytics for valid action`() = runTest {
        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        coVerify {
            reportActionRequestEventsUseCase.invoke(any())
            extractParametersForAnalyticsUseCase.invoke(any())
        }
    }

    @Test
    fun `Triggers alert if mismatched project IDs`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.MISMATCHED_PROJECT_ID

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.DIFFERENT_PROJECT_ID }
    }

    @Test
    fun `Returns error response if not signed in and followup action`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getConfirmationRequest())

        viewModel.returnLoginNotComplete.test().assertHasValue()
    }

    @Test
    fun `Returns error response if there are several login attempts`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        viewModel.returnLoginNotComplete.test().assertHasValue()
    }

    @Test
    fun `Triggers login flow if not signed in and flow action`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        coVerify {
            addAuthorizationEventUseCase.invoke(any(), eq(false))
        }
        verify { syncOrchestrator.execute(ScheduleCommand.Everything.unschedule()) }
        viewModel.showLoginFlow
            .test()
            .assertValue { it.peekContent() == ActionFactory.getIdentifyRequest() }
    }

    @Test
    fun `Returns error response if login attempt not complete`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(LoginResult(false, LoginError.LoginNotCompleted))

        viewModel.returnLoginNotComplete.test().assertHasValue()
    }

    @Test
    fun `Returns error response if login attempt not complete after process death`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN
        val savedStateHandle = SavedStateHandle()
        createViewModel(savedStateHandle).validateSignInAndProceed(ActionFactory.getIdentifyRequest(EXTRAS))

        val restoredViewModel = createViewModel(savedStateHandle.restoredAfterProcessDeath())
        restoredViewModel.handleLoginResult(LoginResult(false, LoginError.LoginNotCompleted))

        restoredViewModel.returnLoginNotComplete.test().assertHasValue()
        restoredViewModel.showAlert.test().assertNoValue()
    }

    @Test
    fun `Proceeds with cached request after successful login and process death`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.RUNNING
        val savedStateHandle = SavedStateHandle()
        createViewModel(savedStateHandle).validateSignInAndProceed(ActionFactory.getIdentifyRequest(EXTRAS))

        val restoredViewModel = createViewModel(savedStateHandle.restoredAfterProcessDeath())
        restoredViewModel.handleLoginResult(LoginResult(true, null))

        restoredViewModel.proceedWithAction
            .test()
            .assertValue { it.peekContent() == ActionFactory.getIdentifyRequest(EXTRAS) }
    }

    @Test
    fun `Returns error response if login is required again after process death`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.PROJECT_ENDED
        val savedStateHandle = SavedStateHandle()
        createViewModel(savedStateHandle).validateSignInAndProceed(ActionFactory.getIdentifyRequest(EXTRAS))

        val restoredViewModel = createViewModel(savedStateHandle.restoredAfterProcessDeath())
        restoredViewModel.handleLoginResult(LoginResult(true, null))

        restoredViewModel.returnLoginNotComplete.test().assertHasValue()
        restoredViewModel.showLoginFlow.test().assertNoValue()
    }

    @Test
    fun `Does not keep the request in saved state once the login result is handled`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.RUNNING
        val savedStateHandle = SavedStateHandle()
        val viewModel = createViewModel(savedStateHandle)
        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest(EXTRAS))
        assertThat(savedStateHandle.keys().map { savedStateHandle.get<Any>(it) }).contains(ActionFactory.getIdentifyRequest(EXTRAS))

        viewModel.handleLoginResult(LoginResult(true, null))

        assertThat(savedStateHandle.keys().map { savedStateHandle.get<Any>(it) }).doesNotContain(ActionFactory.getIdentifyRequest(EXTRAS))
        viewModel.proceedWithAction.test().assertHasValue()
    }

    // Saved state only survives process death after being written to and read back from a Parcel.
    private fun SavedStateHandle.restoredAfterProcessDeath(): SavedStateHandle {
        val parcel = Parcel.obtain()
        try {
            parcel.writeBundle(savedStateProvider().saveState())
            parcel.setDataPosition(0)
            val restored = parcel.readBundle(ActionRequest::class.java.classLoader) ?: Bundle()
            return SavedStateHandle(restored.keySet().associateWith { restored.get(it) })
        } finally {
            parcel.recycle()
        }
    }

    @Test
    fun `Triggers alert if login if failed to cache request`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.handleLoginResult(LoginResult(true, null))

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.UNEXPECTED_LOGIN_ERROR }
    }

    @Test
    fun `Triggers alert if login attempt failed with integrity error`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(LoginResult(false, LoginError.IntegrityServiceError))

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.INTEGRITY_SERVICE_ERROR }
    }

    @Test
    fun `Triggers alert if login attempt failed with missing play services`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(LoginResult(false, LoginError.MissingPlayServices))

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.MISSING_GOOGLE_PLAY_SERVICES }
    }

    @Test
    fun `Triggers alert if login attempt failed with outdated play services`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(LoginResult(false, LoginError.OutdatedPlayServices))

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.GOOGLE_PLAY_SERVICES_OUTDATED }
    }

    @Test
    fun `Triggers alert if login attempt failed with missing or outdated play services`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(
            LoginResult(
                false,
                LoginError.MissingOrOutdatedPlayServices,
            ),
        )

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.MISSING_OR_OUTDATED_GOOGLE_PLAY_STORE_APP }
    }

    @Test
    fun `Triggers alert if login attempt failed with unknown error`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(LoginResult(false, LoginError.Unknown))

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.UNEXPECTED_LOGIN_ERROR }
    }

    @Test
    fun `Correctly handles successful login attempt`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(LoginResult(true, null))

        coVerify { configRepository.getProject() }
    }

    @Test
    fun `Forces Room as default database after a fresh login`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.RUNNING

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(LoginResult(true, null))

        coVerify(exactly = 1) { realmToRoomMigrationScheduler.forceRoomAsDefaultDatabase() }
    }

    @Test
    fun `Awaits forceRoomAsDefaultDatabase before starting background sync on a fresh login`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.RUNNING

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())
        viewModel.handleLoginResult(LoginResult(true, null))

        // The migration flag must be flipped to COMPLETED before background sync starts writing to the DB.
        coVerifyOrder {
            realmToRoomMigrationScheduler.forceRoomAsDefaultDatabase()
            startBackgroundSync.invoke()
        }
    }

    @Test
    fun `Correctly handles signed in users`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        coVerify { configRepository.getProject() }
    }

    @Test
    fun `Does nothing to migration flags when the user is already logged in`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.RUNNING

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        coVerify(exactly = 0) { realmToRoomMigrationScheduler.forceRoomAsDefaultDatabase() }
    }

    @Test
    fun `Triggers alert if project is paused`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.PROJECT_PAUSED

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.PROJECT_PAUSED }
    }

    @Test
    fun `Triggers alert if project is not available`() = runTest {
        coEvery { configRepository.getProject() } returns null
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.SIGNED_IN

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.PROJECT_ENDING }
    }

    @Test
    fun `Triggers alert if project is ending`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.PROJECT_ENDING

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        viewModel.showAlert
            .test()
            .assertValue { it.peekContent() == LoginCheckError.PROJECT_ENDING }
    }

    @Test
    fun `Triggers login attempt if project has ended`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.PROJECT_ENDED

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        viewModel.showLoginFlow
            .test()
            .assertValue { it.peekContent() == ActionFactory.getIdentifyRequest() }
    }

    @Test
    fun `Correctly handles if user signed in active project`() = runTest {
        coEvery { isUserSignedInUseCase.invoke(any()) } returns IsUserSignedInUseCase.SignedInState.SIGNED_IN
        coEvery { configRepository.getProject()?.state } returns ProjectState.RUNNING

        viewModel.validateSignInAndProceed(ActionFactory.getIdentifyRequest())

        coVerify {
            updateProjectStateUseCase.invoke()
            updateStoredUserIdUseCase.invoke(any())
            updateSessionScopePayloadUseCase.invoke()
            updateStoredUserIdUseCase.invoke(any())
            addAuthorizationEventUseCase.invoke(any(), eq(true))
            extractCrashKeysUseCase.invoke(any())
            startBackgroundSync.invoke()
            ensureActionFieldsTokenizedUseCase.invoke(any())
        }
        coVerify(exactly = 0) { realmToRoomMigrationScheduler.forceRoomAsDefaultDatabase() }

        viewModel.proceedWithAction
            .test()
            .assertValue { it.peekContent() == ActionFactory.getIdentifyRequest() }
    }

    companion object {
        private val EXTRAS = mapOf("key" to "value")
    }
}
