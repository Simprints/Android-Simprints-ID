package com.simprints.feature.logincheck

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simprints.core.livedata.LiveDataEvent
import com.simprints.core.livedata.LiveDataEventWithContent
import com.simprints.core.livedata.send
import com.simprints.feature.login.LoginError
import com.simprints.feature.login.LoginResult
import com.simprints.feature.logincheck.usecases.AddAuthorizationEventUseCase
import com.simprints.feature.logincheck.usecases.EnsureActionFieldsTokenizedUseCase
import com.simprints.feature.logincheck.usecases.ExtractCrashKeysUseCase
import com.simprints.feature.logincheck.usecases.ExtractParametersForAnalyticsUseCase
import com.simprints.feature.logincheck.usecases.IsUserSignedInUseCase
import com.simprints.feature.logincheck.usecases.IsUserSignedInUseCase.SignedInState.MISMATCHED_PROJECT_ID
import com.simprints.feature.logincheck.usecases.IsUserSignedInUseCase.SignedInState.NOT_SIGNED_IN
import com.simprints.feature.logincheck.usecases.IsUserSignedInUseCase.SignedInState.SIGNED_IN
import com.simprints.feature.logincheck.usecases.ReportActionRequestEventsUseCase
import com.simprints.feature.logincheck.usecases.StartBackgroundSyncUseCase
import com.simprints.feature.logincheck.usecases.UpdateProjectInCurrentSessionUseCase
import com.simprints.feature.logincheck.usecases.UpdateSessionScopePayloadUseCase
import com.simprints.feature.logincheck.usecases.UpdateStoredUserIdUseCase
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ProjectState
import com.simprints.infra.enrolment.records.repository.local.migration.RealmToRoomMigrationScheduler
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.LOGIN
import com.simprints.infra.logging.Simber
import com.simprints.infra.orchestration.data.ActionRequest
import com.simprints.infra.security.SecurityManager
import com.simprints.infra.security.exceptions.RootedDeviceException
import com.simprints.infra.sync.ScheduleCommand
import com.simprints.infra.sync.SyncOrchestrator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginCheckViewModel @Inject internal constructor(
    private val savedStateHandle: SavedStateHandle,
    private val rootManager: SecurityManager,
    private val reportActionRequestEvents: ReportActionRequestEventsUseCase,
    private val extractParametersForAnalytics: ExtractParametersForAnalyticsUseCase,
    private val extractParametersForCrashReport: ExtractCrashKeysUseCase,
    private val addAuthorizationEvent: AddAuthorizationEventUseCase,
    private val isUserSignedIn: IsUserSignedInUseCase,
    private val configRepository: ConfigRepository,
    private val startBackgroundSync: StartBackgroundSyncUseCase,
    private val syncOrchestrator: SyncOrchestrator,
    private val updateDatabaseCountsInCurrentSession: UpdateSessionScopePayloadUseCase,
    private val updateProjectInCurrentSession: UpdateProjectInCurrentSessionUseCase,
    private val updateStoredUserId: UpdateStoredUserIdUseCase,
    private val realmToRoomMigrationScheduler: RealmToRoomMigrationScheduler,
    private val ensureActionFieldsTokenizedUseCase: EnsureActionFieldsTokenizedUseCase,
) : ViewModel() {
    // Kept in saved state so that the login result can still be matched to the request after process death.
    private var loginAlreadyTried: Boolean
        get() = savedStateHandle[KEY_LOGIN_ALREADY_TRIED] ?: false
        set(value) {
            savedStateHandle[KEY_LOGIN_ALREADY_TRIED] = value
        }

    val showAlert: LiveData<LiveDataEventWithContent<LoginCheckError>>
        get() = _showAlert
    private val _showAlert = MutableLiveData<LiveDataEventWithContent<LoginCheckError>>()

    val showLoginFlow: LiveData<LiveDataEventWithContent<ActionRequest>>
        get() = _showLoginFlow
    private val _showLoginFlow = MutableLiveData<LiveDataEventWithContent<ActionRequest>>()

    val proceedWithAction: LiveData<LiveDataEventWithContent<ActionRequest>>
        get() = _proceedWithAction
    private val _proceedWithAction = MutableLiveData<LiveDataEventWithContent<ActionRequest>>()

    val returnLoginNotComplete: LiveData<LiveDataEvent>
        get() = _returnLoginNotComplete
    private val _returnLoginNotComplete = MutableLiveData<LiveDataEvent>()

    fun isDeviceSafe(): Boolean = try {
        rootManager.checkIfDeviceIsRooted()
        true
    } catch (e: RootedDeviceException) {
        Simber.e("Rooted device detected on login check", e, tag = LOGIN)
        _showAlert.send(LoginCheckError.ROOTED_DEVICE)
        false
    }

    suspend fun validateSignInAndProceed(actionRequest: ActionRequest) {
        reportActionRequestEvents(actionRequest)
        extractParametersForAnalytics.invoke(actionRequest)

        when (isUserSignedIn(actionRequest)) {
            MISMATCHED_PROJECT_ID -> _showAlert.send(LoginCheckError.DIFFERENT_PROJECT_ID)
            NOT_SIGNED_IN -> startSignInAttempt(actionRequest)
            SIGNED_IN -> validateProjectAndProceed(actionRequest, isFreshLogin = false)
        }
    }

    private suspend fun startSignInAttempt(actionRequest: ActionRequest) {
        // Followup action should not trigger login, since there can not be a valid session open.
        if (loginAlreadyTried || actionRequest is ActionRequest.FollowUpAction) {
            _returnLoginNotComplete.send()
            return
        }
        Simber.i("Start log-in attempt", tag = LOGIN)
        addAuthorizationEvent(actionRequest, false)
        savedStateHandle[KEY_CACHED_REQUEST] = actionRequest
        loginAlreadyTried = true

        syncOrchestrator.execute(ScheduleCommand.Everything.unschedule())

        _showLoginFlow.send(actionRequest)
    }

    fun handleLoginResult(result: LoginResult) = viewModelScope.launch {
        Simber.i("Log-in result: $result", tag = LOGIN)
        // The orchestrator keeps its own copy of the request once it is handed over, so it is not kept here.
        val cachedRequest = savedStateHandle.remove<ActionRequest>(KEY_CACHED_REQUEST)
        val requestAction = cachedRequest?.takeIf { result.isSuccess }
        if (requestAction != null) {
            // This path is only reached after a fresh login attempt.
            validateProjectAndProceed(requestAction, isFreshLogin = true)
        } else {
            when (result.error) {
                null, LoginError.LoginNotCompleted -> {
                    if (cachedRequest != null) {
                        _returnLoginNotComplete.send()
                    } else {
                        // there is no other reasonable way to handle the error
                        _showAlert.send(LoginCheckError.UNEXPECTED_LOGIN_ERROR)
                    }
                }

                LoginError.IntegrityServiceError -> _showAlert.send(LoginCheckError.INTEGRITY_SERVICE_ERROR)
                LoginError.MissingPlayServices -> _showAlert.send(LoginCheckError.MISSING_GOOGLE_PLAY_SERVICES)
                LoginError.OutdatedPlayServices -> _showAlert.send(LoginCheckError.GOOGLE_PLAY_SERVICES_OUTDATED)
                LoginError.MissingOrOutdatedPlayServices -> _showAlert.send(LoginCheckError.MISSING_OR_OUTDATED_GOOGLE_PLAY_STORE_APP)
                LoginError.Unknown -> _showAlert.send(LoginCheckError.UNEXPECTED_LOGIN_ERROR)
            }
        }
    }

    private suspend fun validateProjectAndProceed(
        actionRequest: ActionRequest,
        isFreshLogin: Boolean,
    ) {
        when (configRepository.getProject()?.state) {
            null, ProjectState.PROJECT_ENDING -> _showAlert.send(LoginCheckError.PROJECT_ENDING)
            ProjectState.PROJECT_PAUSED -> _showAlert.send(LoginCheckError.PROJECT_PAUSED)
            ProjectState.PROJECT_ENDED -> startSignInAttempt(actionRequest)
            ProjectState.RUNNING -> proceedWithAction(ensureActionFieldsTokenizedUseCase(actionRequest), isFreshLogin)
        }
    }

    private fun proceedWithAction(
        actionRequest: ActionRequest,
        isFreshLogin: Boolean,
    ) = viewModelScope.launch {
        updateProjectInCurrentSession()
        updateStoredUserId(actionRequest.userId)
        awaitAll(
            async { updateDatabaseCountsInCurrentSession() },
            async { addAuthorizationEvent(actionRequest, true) },
            async { extractParametersForCrashReport(actionRequest) },
        )
        // After any fresh user login, make Room the default enrolment records database immediately,
        // ignoring the migration flags.
        if (isFreshLogin) {
            realmToRoomMigrationScheduler.forceRoomAsDefaultDatabase()
        }
        startBackgroundSync()
        _proceedWithAction.send(actionRequest)
    }

    companion object {
        private const val KEY_CACHED_REQUEST = "cachedRequest"
        private const val KEY_LOGIN_ALREADY_TRIED = "loginAlreadyTried"
    }
}
