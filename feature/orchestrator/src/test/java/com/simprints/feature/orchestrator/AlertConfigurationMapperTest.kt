package com.simprints.feature.orchestrator

import com.google.common.truth.Truth.assertThat
import com.simprints.core.domain.response.AppErrorReason
import com.simprints.feature.clientapi.models.ClientApiError
import com.simprints.feature.logincheck.LoginCheckError
import org.junit.Test

internal class AlertConfigurationMapperTest {
    private val mapper = AlertConfigurationMapper()

    @Test
    fun `maps every client api error to the same-named app error reason`() {
        val expectedReasons = mapOf(
            ClientApiError.INVALID_INTENT_ACTION to AppErrorReason.INVALID_INTENT_ACTION,
            ClientApiError.INVALID_STATE_FOR_INTENT_ACTION to AppErrorReason.INVALID_STATE_FOR_INTENT_ACTION,
            ClientApiError.INVALID_METADATA to AppErrorReason.INVALID_METADATA,
            ClientApiError.INVALID_MODULE_ID to AppErrorReason.INVALID_MODULE_ID,
            ClientApiError.INVALID_PROJECT_ID to AppErrorReason.INVALID_PROJECT_ID,
            ClientApiError.INVALID_SELECTED_ID to AppErrorReason.INVALID_SELECTED_ID,
            ClientApiError.INVALID_SESSION_ID to AppErrorReason.INVALID_SESSION_ID,
            ClientApiError.INVALID_USER_ID to AppErrorReason.INVALID_USER_ID,
            ClientApiError.INVALID_VERIFY_ID to AppErrorReason.INVALID_VERIFY_ID,
        )
        // A newly added error must get an explicit expectation above
        assertThat(expectedReasons.keys).containsExactlyElementsIn(ClientApiError.entries)

        val actualReasons = ClientApiError.entries.associateWith { mapper.buildAlertConfig(it).appErrorReason }

        assertThat(actualReasons).containsExactlyEntriesIn(expectedReasons)
    }

    @Test
    fun `maps every login check error to the expected app error reason`() {
        val expectedReasons = mapOf(
            LoginCheckError.DIFFERENT_PROJECT_ID to AppErrorReason.DIFFERENT_PROJECT_ID_SIGNED_IN,
            LoginCheckError.PROJECT_PAUSED to AppErrorReason.PROJECT_PAUSED,
            LoginCheckError.PROJECT_ENDING to AppErrorReason.PROJECT_ENDING,
            LoginCheckError.MISSING_GOOGLE_PLAY_SERVICES to AppErrorReason.UNEXPECTED_ERROR,
            LoginCheckError.GOOGLE_PLAY_SERVICES_OUTDATED to AppErrorReason.UNEXPECTED_ERROR,
            LoginCheckError.INTEGRITY_SERVICE_ERROR to AppErrorReason.UNEXPECTED_ERROR,
            LoginCheckError.MISSING_OR_OUTDATED_GOOGLE_PLAY_STORE_APP to AppErrorReason.UNEXPECTED_ERROR,
            LoginCheckError.UNEXPECTED_LOGIN_ERROR to AppErrorReason.UNEXPECTED_ERROR,
            LoginCheckError.ROOTED_DEVICE to AppErrorReason.ROOTED_DEVICE,
        )
        // A newly added error must get an explicit expectation above
        assertThat(expectedReasons.keys).containsExactlyElementsIn(LoginCheckError.entries)

        val actualReasons = LoginCheckError.entries.associateWith { mapper.buildAlertConfig(it).appErrorReason }

        assertThat(actualReasons).containsExactlyEntriesIn(expectedReasons)
    }
}
