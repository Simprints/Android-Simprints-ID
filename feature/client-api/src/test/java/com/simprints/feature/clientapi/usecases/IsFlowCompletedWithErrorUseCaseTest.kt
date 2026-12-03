package com.simprints.feature.clientapi.usecases

import com.google.common.truth.Truth.assertThat
import com.simprints.core.domain.response.AppErrorReason
import com.simprints.infra.orchestration.data.responses.AppErrorResponse
import org.junit.Test

internal class IsFlowCompletedWithErrorUseCaseTest {
    private val useCase = IsFlowCompletedWithErrorUseCase()

    @Test
    fun `reports flow as completed when login was not completed`() {
        // Calling apps gate their forms on this flag, changing it is a breaking change for them
        assertThat(useCase(AppErrorResponse(AppErrorReason.LOGIN_NOT_COMPLETE))).isTrue()
    }

    @Test
    fun `reports flow as completed for errors raised before the request is accepted`() {
        listOf(
            AppErrorReason.UNEXPECTED_ERROR,
            AppErrorReason.DIFFERENT_PROJECT_ID_SIGNED_IN,
            AppErrorReason.PROJECT_PAUSED,
            AppErrorReason.PROJECT_ENDING,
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
            assertThat(useCase(AppErrorResponse(reason))).isTrue()
        }
    }
}
