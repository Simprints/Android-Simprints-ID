package com.simprints.feature.clientapi.usecases

import com.simprints.core.ExcludedFromGeneratedTestCoverageReports
import com.simprints.core.domain.response.AppErrorReason
import com.simprints.infra.orchestration.data.responses.AppErrorResponse
import javax.inject.Inject

@ExcludedFromGeneratedTestCoverageReports("Code is basically a just mapping of constants to boolean")
internal class IsFlowCompletedWithErrorUseCase @Inject constructor() {
    operator fun invoke(errorResponse: AppErrorResponse) = when (errorResponse.reason) {
        AppErrorReason.UNEXPECTED_ERROR,
        AppErrorReason.DIFFERENT_PROJECT_ID_SIGNED_IN,
        AppErrorReason.DIFFERENT_USER_ID_SIGNED_IN,
        AppErrorReason.BLUETOOTH_NOT_SUPPORTED,
        AppErrorReason.BLUETOOTH_NO_PERMISSION,
        AppErrorReason.GUID_NOT_FOUND_ONLINE,
        AppErrorReason.GUID_NOT_FOUND_OFFLINE,
        AppErrorReason.PROJECT_PAUSED,
        AppErrorReason.PROJECT_ENDING,
        AppErrorReason.AGE_GROUP_NOT_SUPPORTED,
        AppErrorReason.INVALID_INTENT_ACTION,
        AppErrorReason.INVALID_STATE_FOR_INTENT_ACTION,
        AppErrorReason.INVALID_METADATA,
        AppErrorReason.INVALID_MODULE_ID,
        AppErrorReason.INVALID_PROJECT_ID,
        AppErrorReason.INVALID_SELECTED_ID,
        AppErrorReason.INVALID_SESSION_ID,
        AppErrorReason.INVALID_USER_ID,
        AppErrorReason.INVALID_VERIFY_ID,
        // Callers have received "completed" for an abandoned login since 2023.4.0 and CommCare/ODK forms may rely on it
        AppErrorReason.LOGIN_NOT_COMPLETE,
        -> true

        AppErrorReason.ROOTED_DEVICE,
        AppErrorReason.ENROLMENT_LAST_BIOMETRICS_FAILED,
        AppErrorReason.FINGERPRINT_CONFIGURATION_ERROR,
        AppErrorReason.LICENSE_MISSING,
        AppErrorReason.LICENSE_INVALID,
        AppErrorReason.FACE_CONFIGURATION_ERROR,
        AppErrorReason.BACKEND_MAINTENANCE_ERROR,
        -> false
    }
}
