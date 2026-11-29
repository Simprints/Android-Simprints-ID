package com.simprints.feature.clientapi.mappers.response

import com.simprints.core.domain.response.AppErrorReason
import com.simprints.feature.clientapi.exceptions.InvalidRequestException
import com.simprints.feature.clientapi.mappers.request.requestFactories.ConfirmIdentityActionFactory
import com.simprints.feature.clientapi.models.CommCareConstants
import com.simprints.feature.clientapi.models.LibSimprintsConstants
import com.simprints.feature.clientapi.models.OdkConstants
import com.simprints.infra.orchestration.data.ActionResponse
import com.simprints.testtools.common.syntax.assertThrows
import io.mockk.*
import io.mockk.impl.annotations.MockK
import org.junit.Before
import org.junit.Test

class ActionToIntentMapperTest {
    @MockK
    private lateinit var odkResponseMapper: OdkResponseMapper

    @MockK
    private lateinit var commCareResponseMapper: CommCareResponseMapper

    @MockK
    private lateinit var libSimprintsResponseMapper: LibSimprintsResponseMapper

    private lateinit var mapper: ActionToIntentMapper

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)

        mapper = ActionToIntentMapper(
            mapOdkResponse = odkResponseMapper,
            mapCommCareResponse = commCareResponseMapper,
            mapLibSimprintsResponse = libSimprintsResponseMapper,
        )
    }

    @Test
    fun `Maps ODK package name to correct mapper`() {
        mapper(setupActionResponse(OdkConstants.PACKAGE_NAME))

        verify(exactly = 1) { odkResponseMapper(any()) }
        verify(exactly = 0) { commCareResponseMapper(any()) }
        verify(exactly = 0) { libSimprintsResponseMapper(any()) }
    }

    @Test
    fun `Maps CommCare package name to correct mapper`() {
        mapper(setupActionResponse(CommCareConstants.PACKAGE_NAME))

        verify(exactly = 0) { odkResponseMapper(any()) }
        verify(exactly = 1) { commCareResponseMapper(any()) }
        verify(exactly = 0) { libSimprintsResponseMapper(any()) }
    }

    @Test
    fun `Maps LibSimprints package name to correct mapper`() {
        mapper(setupActionResponse(LibSimprintsConstants.PACKAGE_NAME))

        verify(exactly = 0) { odkResponseMapper(any()) }
        verify(exactly = 0) { commCareResponseMapper(any()) }
        verify(exactly = 1) { libSimprintsResponseMapper(any()) }
    }

    @Test
    fun `Throws exception for invalid package name`() {
        assertThrows<InvalidRequestException> {
            mapper(setupActionResponse("invalid"))
        }
    }

    @Test
    fun `Maps error response with invalid package name to LibSimprints mapper`() {
        listOf("invalid", "").forEach { packageName ->
            mapper(
                ActionResponse.ErrorActionResponse(
                    actionIdentifier = ConfirmIdentityActionFactory.getIdentifier().copy(packageName = packageName),
                    sessionId = "sessionId",
                    reason = AppErrorReason.INVALID_INTENT_ACTION,
                    flowCompleted = true,
                ),
            )
        }

        verify(exactly = 0) { odkResponseMapper(any()) }
        verify(exactly = 0) { commCareResponseMapper(any()) }
        verify(exactly = 2) { libSimprintsResponseMapper(any()) }
    }

    private fun setupActionResponse(packageName: String) = ActionResponse.ConfirmActionResponse(
        actionIdentifier = ConfirmIdentityActionFactory.getIdentifier().copy(packageName = packageName),
        sessionId = "sessionId",
        confirmed = true,
        subjectActions = null,
        externalCredential = null,
    )
}
