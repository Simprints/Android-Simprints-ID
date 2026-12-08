package com.simprints.infra.eventsync.event.usecases

import androidx.test.ext.junit.runners.*
import com.google.common.truth.Truth.*
import com.simprints.core.domain.tokenization.TokenizableString
import com.simprints.core.domain.tokenization.asTokenizableEncrypted
import com.simprints.core.domain.tokenization.asTokenizableRaw
import com.simprints.core.tools.extensions.safeSealedWhens
import com.simprints.core.tools.utils.StringTokenizer
import com.simprints.infra.config.store.models.Project
import com.simprints.infra.config.store.models.ProjectState
import com.simprints.infra.config.store.tokenization.TokenizationProcessor
import com.simprints.infra.events.event.domain.models.FaceCaptureAttemptEvent
import com.simprints.infra.events.sampledata.createAgeGroupSelectionEvent
import com.simprints.infra.events.sampledata.createAlertScreenEvent
import com.simprints.infra.events.sampledata.createAuthenticationEvent
import com.simprints.infra.events.sampledata.createAuthorizationEvent
import com.simprints.infra.events.sampledata.createBiometricReferenceCreationEvent
import com.simprints.infra.events.sampledata.createCandidateReadEvent
import com.simprints.infra.events.sampledata.createCompletionCheckEvent
import com.simprints.infra.events.sampledata.createConfirmationCallbackEvent
import com.simprints.infra.events.sampledata.createConfirmationCalloutEventV2
import com.simprints.infra.events.sampledata.createConfirmationCalloutEventV3
import com.simprints.infra.events.sampledata.createConnectivitySnapshotEvent
import com.simprints.infra.events.sampledata.createConsentEvent
import com.simprints.infra.events.sampledata.createDeviceConfigurationUpdatedEvent
import com.simprints.infra.events.sampledata.createEnrolmentCallbackEvent
import com.simprints.infra.events.sampledata.createEnrolmentCalloutEventV2
import com.simprints.infra.events.sampledata.createEnrolmentCalloutEventV3
import com.simprints.infra.events.sampledata.createEnrolmentEventV2
import com.simprints.infra.events.sampledata.createEnrolmentEventV4
import com.simprints.infra.events.sampledata.createEnrolmentUpdateEvent
import com.simprints.infra.events.sampledata.createEventDownSyncRequestEvent
import com.simprints.infra.events.sampledata.createEventUpSyncRequestEvent
import com.simprints.infra.events.sampledata.createExternalCredentialCaptureEvent
import com.simprints.infra.events.sampledata.createExternalCredentialCaptureValueEvent
import com.simprints.infra.events.sampledata.createExternalCredentialConfirmationEvent
import com.simprints.infra.events.sampledata.createExternalCredentialSearchEvent
import com.simprints.infra.events.sampledata.createExternalCredentialSelectionEvent
import com.simprints.infra.events.sampledata.createFaceCaptureAttemptEvent
import com.simprints.infra.events.sampledata.createFaceCaptureBiometricsEvent
import com.simprints.infra.events.sampledata.createFaceCaptureConfirmationEvent
import com.simprints.infra.events.sampledata.createFaceCaptureEvent
import com.simprints.infra.events.sampledata.createFaceFallbackCaptureEvent
import com.simprints.infra.events.sampledata.createFaceOnboardingCompleteEvent
import com.simprints.infra.events.sampledata.createFingerprintCaptureBiometricsEvent
import com.simprints.infra.events.sampledata.createFingerprintCaptureEvent
import com.simprints.infra.events.sampledata.createGuidSelectionEvent
import com.simprints.infra.events.sampledata.createIdentificationCallbackEvent
import com.simprints.infra.events.sampledata.createIdentificationCalloutEventV2
import com.simprints.infra.events.sampledata.createIdentificationCalloutEventV3
import com.simprints.infra.events.sampledata.createIntentParsingEvent
import com.simprints.infra.events.sampledata.createInvalidIntentEvent
import com.simprints.infra.events.sampledata.createLastBiometricsEnrolmentCalloutEventV2
import com.simprints.infra.events.sampledata.createLastBiometricsEnrolmentCalloutEventV3
import com.simprints.infra.events.sampledata.createLicenseCheckEvent
import com.simprints.infra.events.sampledata.createOneToManyMatchEvent
import com.simprints.infra.events.sampledata.createOneToOneMatchEvent
import com.simprints.infra.events.sampledata.createPersonCreationEvent
import com.simprints.infra.events.sampledata.createRefusalCallbackEvent
import com.simprints.infra.events.sampledata.createRefusalEvent
import com.simprints.infra.events.sampledata.createSampleUpSyncRequestEvent
import com.simprints.infra.events.sampledata.createScannerConnectionEvent
import com.simprints.infra.events.sampledata.createScannerFirmwareUpdateEvent
import com.simprints.infra.events.sampledata.createSuspiciousIntentEvent
import com.simprints.infra.events.sampledata.createVerificationCallbackEventV1
import com.simprints.infra.events.sampledata.createVerificationCallbackEventV2
import com.simprints.infra.events.sampledata.createVerificationCalloutEventV2
import com.simprints.infra.events.sampledata.createVerificationCalloutEventV3
import com.simprints.infra.events.sampledata.createVero2InfoSnapshotEvent
import com.simprints.infra.eventsync.event.remote.models.ApiEventPayloadType
import com.simprints.infra.eventsync.event.remote.models.ApiEventPayloadType.*
import com.simprints.infra.eventsync.event.validateAgeGroupSelectionEventApiModel
import com.simprints.infra.eventsync.event.validateAlertScreenEventApiModel
import com.simprints.infra.eventsync.event.validateAuthenticationEventApiModel
import com.simprints.infra.eventsync.event.validateAuthorizationEventApiModel
import com.simprints.infra.eventsync.event.validateBiometricReferenceCreationEventApiModel
import com.simprints.infra.eventsync.event.validateCallbackV1EventApiModel
import com.simprints.infra.eventsync.event.validateCallbackV2EventApiModel
import com.simprints.infra.eventsync.event.validateCalloutEventApiModelV2
import com.simprints.infra.eventsync.event.validateCalloutEventApiModelV3
import com.simprints.infra.eventsync.event.validateCandidateReadEventApiModel
import com.simprints.infra.eventsync.event.validateCommonParams
import com.simprints.infra.eventsync.event.validateCompletionCheckEventApiModel
import com.simprints.infra.eventsync.event.validateConnectivitySnapshotEventApiModel
import com.simprints.infra.eventsync.event.validateConsentEventApiModel
import com.simprints.infra.eventsync.event.validateDeviceConfigurationUpdatedApiModel
import com.simprints.infra.eventsync.event.validateDownSyncRequestEventApiModel
import com.simprints.infra.eventsync.event.validateEnrolmentEventV2ApiModel
import com.simprints.infra.eventsync.event.validateEnrolmentEventV4ApiModel
import com.simprints.infra.eventsync.event.validateEnrolmentUpdateEventApiModel
import com.simprints.infra.eventsync.event.validateExternalCredentialCaptureEventApiModel
import com.simprints.infra.eventsync.event.validateExternalCredentialCaptureValueEventApiModel
import com.simprints.infra.eventsync.event.validateExternalCredentialConfirmationApiModel
import com.simprints.infra.eventsync.event.validateExternalCredentialSearchApiModel
import com.simprints.infra.eventsync.event.validateExternalCredentialSelectionEventApiModel
import com.simprints.infra.eventsync.event.validateFaceCaptureAttemptEventApiModel
import com.simprints.infra.eventsync.event.validateFaceCaptureBiometricsEventApiModel
import com.simprints.infra.eventsync.event.validateFaceCaptureConfirmationEventApiModel
import com.simprints.infra.eventsync.event.validateFaceCaptureEventApiModel
import com.simprints.infra.eventsync.event.validateFaceFallbackCaptureEventApiModel
import com.simprints.infra.eventsync.event.validateFaceOnboardingCompleteEventApiModel
import com.simprints.infra.eventsync.event.validateFingerprintCaptureBiometricsEventApiModel
import com.simprints.infra.eventsync.event.validateFingerprintCaptureEventApiModel
import com.simprints.infra.eventsync.event.validateGuidSelectionEventApiModel
import com.simprints.infra.eventsync.event.validateIntentParsingEventApiModel
import com.simprints.infra.eventsync.event.validateInvalidEventApiModel
import com.simprints.infra.eventsync.event.validateOneToManyMatchEventApiModel
import com.simprints.infra.eventsync.event.validateOneToOneMatchEventApiModel
import com.simprints.infra.eventsync.event.validatePersonCreationEvent
import com.simprints.infra.eventsync.event.validateRefusalEventApiModel
import com.simprints.infra.eventsync.event.validateSampleUpSyncRequestEventApiModel
import com.simprints.infra.eventsync.event.validateScannerConnectionEventApiModel
import com.simprints.infra.eventsync.event.validateScannerFirmwareUpdateEventApiModel
import com.simprints.infra.eventsync.event.validateSuspiciousIntentEventApiModel
import com.simprints.infra.eventsync.event.validateUpSyncRequestEventApiModel
import com.simprints.infra.eventsync.event.validateVero2InfoSnapshotEventApiModel
import com.simprints.infra.serialization.SimJson
import com.simprints.testtools.unit.EncodingUtilsImplForTests
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith

@Suppress("IMPLICIT_CAST_TO_ANY", "KotlinConstantConditions")
@RunWith(AndroidJUnit4::class)
internal class MapDomainEventToApiUseCaseTest {
    private val project = Project(
        id = "id",
        name = "name",
        description = "description",
        state = ProjectState.RUNNING,
        creator = "creator",
        imageBucket = "url",
        baseUrl = "baseUrl",
        tokenizationKeys = emptyMap(),
    )
    private val tokenizationProcessor = TokenizationProcessor(StringTokenizer(EncodingUtilsImplForTests))
    private val tokenizeEventPayloadFieldsUseCase = TokenizeEventPayloadFieldsUseCase(tokenizationProcessor)
    private val useCase = MapDomainEventToApiUseCase(tokenizeEventPayloadFieldsUseCase)

    @Test
    fun validate_alertScreenEventApiModel() {
        val event = createAlertScreenEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateAlertScreenEventApiModel(json)
    }

    @Test
    fun validate_IntentParsingEventApiModel() {
        val event = createIntentParsingEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateIntentParsingEventApiModel(json)
    }

    @Test
    fun validate_authenticationEventApiModel() {
        val event = createAuthenticationEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateAuthenticationEventApiModel(json)
    }

    @Test
    fun validate_authorizationEventApiModel() {
        val event = createAuthorizationEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateAuthorizationEventApiModel(json)
    }

    @Test
    fun validate_calloutEventForVerificationApiModelV2() {
        val event = createVerificationCalloutEventV2()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV2(json)
    }

    @Test
    fun validate_calloutEventForVerificationApiModelV3() {
        val event = createVerificationCalloutEventV3()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV3(json)
    }

    @Test
    fun validate_calloutEventForIdentificationApiModelV2() {
        val event = createIdentificationCalloutEventV2()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV2(json)
    }

    @Test
    fun validate_calloutEventForIdentificationApiModelV3() {
        val event = createIdentificationCalloutEventV3()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV3(json)
    }

    @Test
    fun validate_calloutEventForEnrolLastBiometricsModelV2() {
        val event = createLastBiometricsEnrolmentCalloutEventV2()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV2(json)
    }

    @Test
    fun validate_calloutEventForEnrolLastBiometricsModelV3() {
        val event = createLastBiometricsEnrolmentCalloutEventV3()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV3(json)
    }

    @Test
    fun validate_calloutEventForConfirmationApiModelV2() {
        val event = createConfirmationCalloutEventV2()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV2(json)
    }

    @Test
    fun validate_calloutEventForConfirmationApiModelV3() {
        val event = createConfirmationCalloutEventV3()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV3(json)
    }

    @Test
    fun validate_calloutEventForEnrolmentApiModelV2() {
        val event = createEnrolmentCalloutEventV2()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV2(json)
    }

    @Test
    fun validate_calloutEventForEnrolmentApiModelV3() {
        val event = createEnrolmentCalloutEventV3()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCalloutEventApiModelV3(json)
    }

    @Test
    fun validate_callbackEventForEnrolmentApiModel() {
        val event = createEnrolmentCallbackEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCallbackV1EventApiModel(json)
    }

    @Test
    fun validate_callbackEventForErrorApiModel() {
        val event = createEnrolmentCallbackEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCallbackV1EventApiModel(json)
    }

    @Test
    fun validate_callbackEventForIdentificationApiV2Model() {
        val event = createIdentificationCallbackEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCallbackV2EventApiModel(json)
    }

    @Test
    fun validate_callbackEventForVerificationV1ApiModel() {
        val event = createVerificationCallbackEventV1()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCallbackV1EventApiModel(json)
    }

    @Test
    fun validate_callbackEventForVerificationV2ApiModel() {
        val event = createVerificationCallbackEventV2()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCallbackV2EventApiModel(json)
    }

    @Test
    fun validate_callbackEventForRefusalApiModel() {
        val event = createRefusalCallbackEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCallbackV1EventApiModel(json)
    }

    @Test
    fun validate_callbackEventForConfirmationApiModel() {
        val event = createConfirmationCallbackEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCallbackV1EventApiModel(json)
    }

    @Test
    fun validate_candidateReadEventApiModel() {
        val event = createCandidateReadEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCandidateReadEventApiModel(json)
    }

    @Test
    fun validate_connectivitySnapshotEventApiModel() {
        val event = createConnectivitySnapshotEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateConnectivitySnapshotEventApiModel(json)
    }

    @Test
    fun validate_consentEventApiModel() {
        val event = createConsentEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateConsentEventApiModel(json)
    }

    @Test
    fun validateEnrolmentV2_enrolmentEventApiModel() {
        val event = createEnrolmentEventV2()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateEnrolmentEventV2ApiModel(json)
    }

    @Test
    fun validateEnrolmentV4_enrolmentEventApiModel() {
        val event = createEnrolmentEventV4()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateEnrolmentEventV4ApiModel(json)
    }

    @Test
    fun validate_completionCheckEventApiModel() {
        val event = createCompletionCheckEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateCompletionCheckEventApiModel(json)
    }

    @Test
    fun validate_fingerprintCaptureEventApiModel() {
        val event = createFingerprintCaptureEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateFingerprintCaptureEventApiModel(json)
    }

    @Test
    fun validate_guidSelectionEventApiModel() {
        val event = createGuidSelectionEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateGuidSelectionEventApiModel(json)
    }

    @Test
    fun validate_oneToManyMatchEventApiModel() {
        val event = createOneToManyMatchEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateOneToManyMatchEventApiModel(json)
    }

    @Test
    fun validate_oneToOneMatchEventApiModel() {
        val event = createOneToOneMatchEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateOneToOneMatchEventApiModel(json)
    }

    @Test
    fun validate_personCreationEventApiModel() {
        val event = createPersonCreationEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validatePersonCreationEvent(json)
    }

    @Test
    fun validate_refusalEventApiModel() {
        val event = createRefusalEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateRefusalEventApiModel(json)
    }

    @Test
    fun validate_suspiciousIntentEventApiModel() {
        val event = createSuspiciousIntentEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateSuspiciousIntentEventApiModel(json)
    }

    @Test
    fun validate_scannerConnectionEventApiModel() {
        val event = createScannerConnectionEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateScannerConnectionEventApiModel(json)
    }

    @Test
    fun validate_vero2InfoSnapshotEvent() {
        val event = createVero2InfoSnapshotEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateVero2InfoSnapshotEventApiModel(json)
    }

    @Test
    fun validate_scannerFirmwareUpdateEvent() {
        val event = createScannerFirmwareUpdateEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateScannerFirmwareUpdateEventApiModel(json)
    }

    @Test
    fun validate_invalidEventApiModel() {
        val event = createInvalidIntentEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateInvalidEventApiModel(json)
    }

    @Test
    fun validate_FaceOnboardingCompleteEventApiModel() {
        val event = createFaceOnboardingCompleteEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateFaceOnboardingCompleteEventApiModel(json)
    }

    @Test
    fun validate_FaceCaptureAttemptEventApiModel() {
        val event = createFaceCaptureAttemptEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateFaceCaptureAttemptEventApiModel(json)
    }

    @Test
    fun `face capture attempt maps each quality relaxation field`() {
        val event = createFaceCaptureAttemptEvent().let {
            it.copy(
                payload = it.payload.copy(
                    qualityRelaxationMode = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.QualityRelaxationMode.ON,
                    effectiveQualityThreshold = 0.45f,
                    timeToFirstRelaxedValidMs = 700L,
                ),
            )
        }

        val json = JSONObject(SimJson.encodeToString(useCase(event, project)))

        with(json.getJSONObject("payload")) {
            assertThat(getString("qualityRelaxationMode")).isEqualTo("ON")
            assertThat(getDouble("effectiveQualityThreshold")).isWithin(0.001).of(0.45)
            assertThat(getLong("timeToFirstRelaxedValidMs")).isEqualTo(700L)
            assertThat(getLong("timeToFirstValidMs")).isEqualTo(950L)
        }
    }

    @Test
    fun `face capture attempt has no quality relaxation fields when the relaxation is off`() {
        val event = createFaceCaptureAttemptEvent().let {
            it.copy(
                payload = it.payload.copy(
                    qualityRelaxationMode = null,
                    effectiveQualityThreshold = null,
                    timeToFirstRelaxedValidMs = null,
                ),
            )
        }

        val json = JSONObject(SimJson.encodeToString(useCase(event, project)))

        with(json.getJSONObject("payload")) {
            assertThat(has("qualityRelaxationMode")).isFalse()
            assertThat(has("effectiveQualityThreshold")).isFalse()
            assertThat(has("timeToFirstRelaxedValidMs")).isFalse()
            assertThat(length()).isEqualTo(13)
        }
    }

    @Test
    fun validate_FaceFallbackCaptureEventApiModel() {
        val event = createFaceFallbackCaptureEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateFaceFallbackCaptureEventApiModel(json)
    }

    @Test
    fun validate_FaceCaptureEventApiModel() {
        val event = createFaceCaptureEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateFaceCaptureEventApiModel(json)
    }

    @Test
    fun `face capture carries the effective quality threshold only when it is set`() {
        val event = createFaceCaptureEvent()
        val relaxedEvent = event.copy(payload = event.payload.copy(effectiveQualityThreshold = 0.45f))

        val payload = JSONObject(SimJson.encodeToString(useCase(event, project))).getJSONObject("payload")
        val relaxedPayload = JSONObject(SimJson.encodeToString(useCase(relaxedEvent, project))).getJSONObject("payload")

        assertThat(payload.has("effectiveQualityThreshold")).isFalse()
        assertThat(relaxedPayload.getDouble("effectiveQualityThreshold")).isWithin(0.001).of(0.45)
        assertThat(relaxedPayload.getDouble("qualityThreshold")).isWithin(0.001).of(1.0)
        assertThat(relaxedPayload.length()).isEqualTo(payload.length() + 1)
    }

    @Test
    fun validate_FaceCaptureConfirmationEventApiModel() {
        val event = createFaceCaptureConfirmationEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateFaceCaptureConfirmationEventApiModel(json)
    }

    @Test
    fun validate_FaceCaptureBiometricsEventApiModel() {
        val event = createFaceCaptureBiometricsEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateFaceCaptureBiometricsEventApiModel(json)
    }

    @Test
    fun validate_FingerprintCaptureBiometricsEventApiModel() {
        val event = createFingerprintCaptureBiometricsEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateFingerprintCaptureBiometricsEventApiModel(json)
    }

    @Test
    fun validate_DownSyncRequestEventApiModel() {
        val event = createEventDownSyncRequestEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateDownSyncRequestEventApiModel(json)
    }

    @Test
    fun validate_UpSyncRequestEventApiModel() {
        val event = createEventUpSyncRequestEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateUpSyncRequestEventApiModel(json)
    }

    @Test
    fun validate_SampleUpSyncRequestEventApiModel() {
        val event = createSampleUpSyncRequestEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateSampleUpSyncRequestEventApiModel(json)
    }

    @Test
    fun validate_ageGroupSelectionEventApiModel() {
        val event = createAgeGroupSelectionEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateAgeGroupSelectionEventApiModel(json)
    }

    @Test
    fun validate_biometricReferenceCreationEventApiModel() {
        val event = createBiometricReferenceCreationEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateBiometricReferenceCreationEventApiModel(json)
    }

    @Test
    fun validate_enrolmentUpdateEventApiModel() {
        val event = createEnrolmentUpdateEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateEnrolmentUpdateEventApiModel(json)
    }

    @Test
    fun validate_externalCredentialSelectionEventApiModel() {
        val event = createExternalCredentialSelectionEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateExternalCredentialSelectionEventApiModel(json)
    }

    @Test
    fun validate_externalCredentialCaptureValueEventApiModel() {
        val event = createExternalCredentialCaptureValueEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateExternalCredentialCaptureValueEventApiModel(json)
    }

    @Test
    fun validate_externalCredentialCaptureEventApiModel() {
        val event = createExternalCredentialCaptureEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateExternalCredentialCaptureEventApiModel(json)
    }

    @Test
    fun validate_externalCredentialSearchEventApiModel() {
        val event = createExternalCredentialSearchEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateExternalCredentialSearchApiModel(json)
    }

    @Test
    fun validate_externalCredentialConfirmationEventApiModel() {
        val event = createExternalCredentialConfirmationEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateExternalCredentialConfirmationApiModel(json)
    }

    @Test
    fun validate_deviceConfigurationUpdatedEventApiModel() {
        val event = createDeviceConfigurationUpdatedEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateDeviceConfigurationUpdatedApiModel(json)
    }

    @Test
    fun `when no modules are selected, then downSyncModules should be omitted from the ApiEvent`() {
        val event = createDeviceConfigurationUpdatedEvent().let {
            it.copy(payload = it.payload.copy(configuration = it.payload.configuration.copy(downSyncModules = null)))
        }
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        assertThat(json.getJSONObject("payload").getJSONObject("configuration").has("downSyncModules")).isFalse()
        assertThat(json.getJSONArray("tokenizedFields").length()).isEqualTo(0)
    }

    @Test
    fun `when event contains tokenized attendant id, then ApiEvent should contain tokenizedField`() {
        validateUserIdTokenization(attendantId = "attendantId".asTokenizableEncrypted())
    }

    @Test
    fun `when event contains raw attendant id, then tokenizedField in ApiEvent should be empty`() {
        validateUserIdTokenization(attendantId = "attendantId".asTokenizableRaw())
    }

    @Test
    fun `when event contains tokenized module id, then ApiEvent should contain tokenizedField`() {
        validateModuleIdTokenization(moduleId = "moduleId".asTokenizableEncrypted())
    }

    @Test
    fun `when event contains raw module id, then tokenizedField in ApiEvent should be empty`() {
        validateModuleIdTokenization(moduleId = "moduleId".asTokenizableRaw())
    }

    @Test
    fun validate_licenseCheckEventApiModel() {
        val event = createLicenseCheckEvent()
        val apiEvent = useCase(event, project)
        val json = JSONObject(SimJson.encodeToString(apiEvent))

        validateLicenseCheckEventApiModel(json)
    }

    private fun validateLicenseCheckEventApiModel(json: JSONObject) {
        validateCommonParams(json, "LicenseCheck", 1)
        assertThat(json.getJSONObject("payload").getString("status")).isEqualTo("VALID")
    }

    private fun validateModuleIdTokenization(moduleId: TokenizableString) {
        val event = createEnrolmentEventV2().let {
            it.copy(payload = it.payload.copy(moduleId = moduleId))
        }
        with(useCase(event, project).tokenizedFields) {
            when (moduleId) {
                is TokenizableString.Raw -> {
                    assertThat(size).isEqualTo(0)
                }

                is TokenizableString.Tokenized -> {
                    assertThat(first()).isEqualTo("moduleId")
                    assertThat(size).isEqualTo(1)
                }
            }
        }
    }

    private fun validateUserIdTokenization(attendantId: TokenizableString) {
        val event = createEnrolmentEventV2().let {
            it.copy(payload = it.payload.copy(attendantId = attendantId))
        }
        with(useCase(event, project).tokenizedFields) {
            when (attendantId) {
                is TokenizableString.Raw -> {
                    assertThat(size).isEqualTo(0)
                }

                is TokenizableString.Tokenized -> {
                    assertThat(first()).isEqualTo("attendantId")
                    assertThat(size).isEqualTo(1)
                }
            }
        }
    }

    // Never invoked, but used to enforce the implementation of a test for every event event class
    fun enforceThatAnyTestHasATest() {
        val type: ApiEventPayloadType? = null
        when (type) {
            Callout -> Throwable("Callout has multiple version - there is a version for each")
            Callback -> Throwable("Callback has multiple version - there is a version for each")
            Authentication -> validate_authenticationEventApiModel()
            Consent -> validate_consentEventApiModel()
            Enrolment -> validateEnrolmentV2_enrolmentEventApiModel()
            Authorization -> validate_authorizationEventApiModel()
            FingerprintCapture -> validate_fingerprintCaptureEventApiModel()
            OneToOneMatch -> validate_oneToOneMatchEventApiModel()
            OneToManyMatch -> validate_oneToManyMatchEventApiModel()
            PersonCreation -> validate_personCreationEventApiModel()
            AlertScreen -> validate_alertScreenEventApiModel()
            GuidSelection -> validate_guidSelectionEventApiModel()
            ConnectivitySnapshot -> validate_connectivitySnapshotEventApiModel()
            Refusal -> validate_refusalEventApiModel()
            CandidateRead -> validate_candidateReadEventApiModel()
            ScannerConnection -> validate_scannerConnectionEventApiModel()
            Vero2InfoSnapshot -> validate_vero2InfoSnapshotEvent()
            ScannerFirmwareUpdate -> validate_scannerFirmwareUpdateEvent()
            InvalidIntent -> validate_IntentParsingEventApiModel()
            SuspiciousIntent -> validate_suspiciousIntentEventApiModel()
            IntentParsing -> validate_IntentParsingEventApiModel()
            CompletionCheck -> validate_completionCheckEventApiModel()
            FaceOnboardingComplete -> validate_FaceOnboardingCompleteEventApiModel()
            FaceFallbackCapture -> validate_FaceFallbackCaptureEventApiModel()
            FaceCapture -> validate_FaceCaptureEventApiModel()
            FaceCaptureConfirmation -> validate_FaceCaptureConfirmationEventApiModel()
            FingerprintCaptureBiometrics -> validate_FingerprintCaptureBiometricsEventApiModel()
            FaceCaptureBiometrics -> validate_FaceCaptureBiometricsEventApiModel()
            FaceCaptureAttempt -> validate_FaceCaptureAttemptEventApiModel()
            EventDownSyncRequest -> validate_DownSyncRequestEventApiModel()
            EventUpSyncRequest -> validate_UpSyncRequestEventApiModel()
            SampleUpSyncRequest -> validate_SampleUpSyncRequestEventApiModel()
            LicenseCheck -> validate_licenseCheckEventApiModel()
            AgeGroupSelection -> validate_ageGroupSelectionEventApiModel()
            BiometricReferenceCreation -> validate_biometricReferenceCreationEventApiModel()
            EnrolmentUpdate -> validate_enrolmentUpdateEventApiModel()
            ExternalCredentialSelection -> validate_externalCredentialSelectionEventApiModel()
            ExternalCredentialCaptureValue -> validate_externalCredentialCaptureValueEventApiModel()
            ExternalCredentialCapture -> validate_externalCredentialCaptureEventApiModel()
            ExternalCredentialSearch -> validate_externalCredentialSearchEventApiModel()
            ExternalCredentialConfirmation -> validate_externalCredentialConfirmationEventApiModel()
            DeviceConfigurationUpdated -> validate_deviceConfigurationUpdatedEventApiModel()
            null -> TODO()
        }.safeSealedWhens
    }
}
