package com.simprints.infra.events.sampledata

import android.os.Build
import com.simprints.core.domain.common.Modality
import com.simprints.core.domain.common.TemplateIdentifier.LEFT_THUMB
import com.simprints.core.domain.response.AppMatchConfidence.MEDIUM
import com.simprints.core.tools.time.Timestamp
import com.simprints.core.tools.utils.SimNetworkUtils
import com.simprints.core.tools.utils.SimNetworkUtils.Connection
import com.simprints.infra.events.event.domain.models.AgeGroupSelectionEvent
import com.simprints.infra.events.event.domain.models.AlertScreenEvent
import com.simprints.infra.events.event.domain.models.AlertScreenEvent.AlertScreenPayload.AlertScreenEventType.BLUETOOTH_NOT_ENABLED
import com.simprints.infra.events.event.domain.models.AuthenticationEvent
import com.simprints.infra.events.event.domain.models.AuthenticationEvent.AuthenticationPayload.Result.AUTHENTICATED
import com.simprints.infra.events.event.domain.models.AuthenticationEvent.AuthenticationPayload.UserInfo
import com.simprints.infra.events.event.domain.models.AuthorizationEvent
import com.simprints.infra.events.event.domain.models.AuthorizationEvent.AuthorizationPayload
import com.simprints.infra.events.event.domain.models.AuthorizationEvent.AuthorizationPayload.AuthorizationResult.AUTHORIZED
import com.simprints.infra.events.event.domain.models.BiometricReferenceCreationEvent
import com.simprints.infra.events.event.domain.models.CallbackComparisonScore
import com.simprints.infra.events.event.domain.models.CandidateReadEvent
import com.simprints.infra.events.event.domain.models.CandidateReadEvent.CandidateReadPayload.LocalResult.FOUND
import com.simprints.infra.events.event.domain.models.CandidateReadEvent.CandidateReadPayload.RemoteResult.NOT_FOUND
import com.simprints.infra.events.event.domain.models.CompletionCheckEvent
import com.simprints.infra.events.event.domain.models.ConfirmationCallbackEvent
import com.simprints.infra.events.event.domain.models.ConfirmationCalloutEventV2
import com.simprints.infra.events.event.domain.models.ConfirmationCalloutEventV3
import com.simprints.infra.events.event.domain.models.ConnectivitySnapshotEvent
import com.simprints.infra.events.event.domain.models.ConsentEvent
import com.simprints.infra.events.event.domain.models.ConsentEvent.ConsentPayload.Result.ACCEPTED
import com.simprints.infra.events.event.domain.models.ConsentEvent.ConsentPayload.Type.INDIVIDUAL
import com.simprints.infra.events.event.domain.models.DeviceConfigurationUpdatedEvent
import com.simprints.infra.events.event.domain.models.EnrolmentCallbackEvent
import com.simprints.infra.events.event.domain.models.EnrolmentCalloutEventV2
import com.simprints.infra.events.event.domain.models.EnrolmentCalloutEventV3
import com.simprints.infra.events.event.domain.models.EnrolmentEventV2
import com.simprints.infra.events.event.domain.models.EnrolmentEventV4
import com.simprints.infra.events.event.domain.models.EnrolmentLastBiometricsCalloutEventV2
import com.simprints.infra.events.event.domain.models.EnrolmentLastBiometricsCalloutEventV3
import com.simprints.infra.events.event.domain.models.EnrolmentUpdateEvent
import com.simprints.infra.events.event.domain.models.ErrorCallbackEvent
import com.simprints.infra.events.event.domain.models.ErrorCallbackEvent.ErrorCallbackPayload.Reason.DIFFERENT_PROJECT_ID_SIGNED_IN
import com.simprints.infra.events.event.domain.models.Event
import com.simprints.infra.events.event.domain.models.EventDownSyncRequestEvent
import com.simprints.infra.events.event.domain.models.EventType
import com.simprints.infra.events.event.domain.models.EventUpSyncRequestEvent
import com.simprints.infra.events.event.domain.models.ExternalCredentialCaptureEvent
import com.simprints.infra.events.event.domain.models.ExternalCredentialCaptureValueEvent
import com.simprints.infra.events.event.domain.models.ExternalCredentialConfirmationEvent
import com.simprints.infra.events.event.domain.models.ExternalCredentialConfirmationEvent.ExternalCredentialConfirmationResult
import com.simprints.infra.events.event.domain.models.ExternalCredentialSearchEvent
import com.simprints.infra.events.event.domain.models.ExternalCredentialSelectionEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureAttemptEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureBiometricsEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureConfirmationEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureConfirmationEvent.FaceCaptureConfirmationPayload.Result.CONTINUE
import com.simprints.infra.events.event.domain.models.FaceCaptureEvent
import com.simprints.infra.events.event.domain.models.FaceFallbackCaptureEvent
import com.simprints.infra.events.event.domain.models.FaceOnboardingCompleteEvent
import com.simprints.infra.events.event.domain.models.FingerComparisonStrategy
import com.simprints.infra.events.event.domain.models.FingerprintCaptureBiometricsEvent
import com.simprints.infra.events.event.domain.models.FingerprintCaptureEvent
import com.simprints.infra.events.event.domain.models.GuidSelectionEvent
import com.simprints.infra.events.event.domain.models.IdentificationCallbackEvent
import com.simprints.infra.events.event.domain.models.IdentificationCalloutEventV2
import com.simprints.infra.events.event.domain.models.IdentificationCalloutEventV3
import com.simprints.infra.events.event.domain.models.IntentParsingEvent
import com.simprints.infra.events.event.domain.models.IntentParsingEvent.IntentParsingPayload.IntegrationInfo.COMMCARE
import com.simprints.infra.events.event.domain.models.InvalidIntentEvent
import com.simprints.infra.events.event.domain.models.LicenseCheckEvent
import com.simprints.infra.events.event.domain.models.MatchEntry
import com.simprints.infra.events.event.domain.models.OneToManyMatchEvent
import com.simprints.infra.events.event.domain.models.OneToManyMatchEvent.OneToManyMatchPayload.MatchPool
import com.simprints.infra.events.event.domain.models.OneToManyMatchEvent.OneToManyMatchPayload.MatchPoolType.PROJECT
import com.simprints.infra.events.event.domain.models.OneToOneMatchEvent
import com.simprints.infra.events.event.domain.models.PersonCreationEvent
import com.simprints.infra.events.event.domain.models.RefusalCallbackEvent
import com.simprints.infra.events.event.domain.models.RefusalEvent
import com.simprints.infra.events.event.domain.models.RefusalEvent.RefusalPayload.Answer.OTHER
import com.simprints.infra.events.event.domain.models.SampleUpSyncRequestEvent
import com.simprints.infra.events.event.domain.models.ScannerConnectionEvent
import com.simprints.infra.events.event.domain.models.ScannerConnectionEvent.ScannerConnectionPayload.ScannerGeneration.VERO_1
import com.simprints.infra.events.event.domain.models.ScannerConnectionEvent.ScannerConnectionPayload.ScannerInfo
import com.simprints.infra.events.event.domain.models.ScannerFirmwareUpdateEvent
import com.simprints.infra.events.event.domain.models.SuspiciousIntentEvent
import com.simprints.infra.events.event.domain.models.VerificationCallbackEvent
import com.simprints.infra.events.event.domain.models.VerificationCalloutEventV2
import com.simprints.infra.events.event.domain.models.VerificationCalloutEventV3
import com.simprints.infra.events.event.domain.models.Vero2InfoSnapshotEvent
import com.simprints.infra.events.event.domain.models.Vero2InfoSnapshotEvent.BatteryInfo
import com.simprints.infra.events.event.domain.models.Vero2InfoSnapshotEvent.Vero2Version
import com.simprints.infra.events.event.domain.models.scope.DatabaseInfo
import com.simprints.infra.events.event.domain.models.scope.Device
import com.simprints.infra.events.event.domain.models.scope.EventScope
import com.simprints.infra.events.event.domain.models.scope.EventScopePayload
import com.simprints.infra.events.event.domain.models.scope.EventScopeType
import com.simprints.infra.events.event.domain.models.scope.Location
import com.simprints.infra.events.sampledata.SampleDefaults.CREATED_AT
import com.simprints.infra.events.sampledata.SampleDefaults.CREDENTIAL_ID
import com.simprints.infra.events.sampledata.SampleDefaults.DEFAULT_BIOMETRIC_DATA_SOURCE
import com.simprints.infra.events.sampledata.SampleDefaults.DEFAULT_LOCALE
import com.simprints.infra.events.sampledata.SampleDefaults.DEFAULT_METADATA
import com.simprints.infra.events.sampledata.SampleDefaults.DEFAULT_MODULE_ID
import com.simprints.infra.events.sampledata.SampleDefaults.DEFAULT_PROJECT_ID
import com.simprints.infra.events.sampledata.SampleDefaults.DEFAULT_USER_ID
import com.simprints.infra.events.sampledata.SampleDefaults.ENDED_AT
import com.simprints.infra.events.sampledata.SampleDefaults.EXTERNAL_CREDENTIAL
import com.simprints.infra.events.sampledata.SampleDefaults.GUID1
import com.simprints.infra.events.sampledata.SampleDefaults.GUID2
import kotlinx.serialization.json.JsonPrimitive

fun createSessionScope(
    id: String = GUID1,
    createdAt: Timestamp = CREATED_AT,
    projectId: String = DEFAULT_PROJECT_ID,
    isClosed: Boolean = false,
): EventScope {
    val appVersionNameArg = "appVersionName"
    val libSimprintsVersionNameArg = "libSimprintsVersionName"
    val languageArg = "language"
    val deviceArg = Device(
        Build.VERSION.SDK_INT.toString(),
        Build.MANUFACTURER + "_" + Build.MODEL,
        GUID1,
    )

    val databaseInfoArg = DatabaseInfo(2, 2)
    val locationArg = Location(0.0, 0.0)

    return EventScope(
        id = id,
        projectId = projectId,
        createdAt = createdAt,
        type = EventScopeType.SESSION,
        endedAt = ENDED_AT.takeIf { isClosed },
        payload = EventScopePayload(
            sidVersion = appVersionNameArg,
            libSimprintsVersion = libSimprintsVersionNameArg,
            language = languageArg,
            modalities = listOf(Modality.FINGERPRINT, Modality.FACE),
            device = deviceArg,
            databaseInfo = databaseInfoArg,
            location = locationArg,
            projectConfigurationUpdatedAt = "projectConfigurationUpdatedAt",
            projectConfigurationId = "projectConfigurationId",
        ),
    )
}

fun createEventWithSessionId(
    eventId: String,
    sessionId: String,
): Event = AlertScreenEvent(
    id = eventId,
    payload = AlertScreenEvent.AlertScreenPayload(
        CREATED_AT,
        AlertScreenEvent.EVENT_VERSION,
        AlertScreenEvent.AlertScreenPayload.AlertScreenEventType.UNEXPECTED_ERROR,
    ),
    type = EventType.ALERT_SCREEN,
    scopeId = sessionId,
)

const val FACE_TEMPLATE_FORMAT = "RANK_ONE_1_23"

fun createConfirmationCallbackEvent() = ConfirmationCallbackEvent(
    CREATED_AT,
    true,
)

fun createEnrolmentCallbackEvent() = EnrolmentCallbackEvent(
    CREATED_AT,
    GUID1,
)

fun createErrorCallbackEvent() = ErrorCallbackEvent(
    CREATED_AT,
    DIFFERENT_PROJECT_ID_SIGNED_IN,
)

fun createIdentificationCallbackEvent() = IdentificationCallbackEvent(
    CREATED_AT,
    GUID1,
    listOf(CallbackComparisonScore(GUID1, 1, MEDIUM)),
)

fun createRefusalCallbackEvent() = RefusalCallbackEvent(
    CREATED_AT,
    "some_reason",
    "extra",
)

fun createVerificationCallbackEventV1() = VerificationCallbackEvent(
    CREATED_AT,
    CallbackComparisonScore(GUID1, 1, MEDIUM),
)

fun createVerificationCallbackEventV2() = VerificationCallbackEvent(
    CREATED_AT,
    CallbackComparisonScore(GUID1, 1, MEDIUM),
)

fun createConfirmationCalloutEventV2() = ConfirmationCalloutEventV2(
    createdAt = CREATED_AT,
    projectId = DEFAULT_PROJECT_ID,
    selectedGuid = GUID1,
    sessionId = GUID2,
    metadata = DEFAULT_METADATA,
)

fun createConfirmationCalloutEventV3() = ConfirmationCalloutEventV3(
    createdAt = CREATED_AT,
    projectId = DEFAULT_PROJECT_ID,
    selectedGuid = GUID1,
    sessionId = GUID2,
    metadata = DEFAULT_METADATA,
)

fun createEnrolmentCalloutEventV2(projectId: String = DEFAULT_PROJECT_ID) = EnrolmentCalloutEventV2(
    CREATED_AT,
    projectId,
    DEFAULT_USER_ID,
    DEFAULT_MODULE_ID,
    DEFAULT_METADATA,
    projectId,
)

fun createEnrolmentCalloutEventV3(projectId: String = DEFAULT_PROJECT_ID) = EnrolmentCalloutEventV3(
    CREATED_AT,
    projectId,
    DEFAULT_USER_ID,
    DEFAULT_MODULE_ID,
    DEFAULT_METADATA,
    DEFAULT_BIOMETRIC_DATA_SOURCE,
    projectId,
)

fun createIdentificationCalloutEventV2() = IdentificationCalloutEventV2(
    CREATED_AT,
    DEFAULT_PROJECT_ID,
    DEFAULT_USER_ID,
    DEFAULT_MODULE_ID,
    DEFAULT_METADATA,
)

fun createIdentificationCalloutEventV3() = IdentificationCalloutEventV3(
    CREATED_AT,
    DEFAULT_PROJECT_ID,
    DEFAULT_USER_ID,
    DEFAULT_MODULE_ID,
    DEFAULT_METADATA,
    DEFAULT_BIOMETRIC_DATA_SOURCE,
)

fun createLastBiometricsEnrolmentCalloutEventV2() = EnrolmentLastBiometricsCalloutEventV2(
    CREATED_AT,
    DEFAULT_PROJECT_ID,
    DEFAULT_USER_ID,
    DEFAULT_MODULE_ID,
    DEFAULT_METADATA,
    GUID2,
)

fun createLastBiometricsEnrolmentCalloutEventV3() = EnrolmentLastBiometricsCalloutEventV3(
    CREATED_AT,
    DEFAULT_PROJECT_ID,
    DEFAULT_USER_ID,
    DEFAULT_MODULE_ID,
    DEFAULT_METADATA,
    GUID2,
)

fun createVerificationCalloutEventV2() = VerificationCalloutEventV2(
    CREATED_AT,
    DEFAULT_PROJECT_ID,
    DEFAULT_USER_ID,
    DEFAULT_MODULE_ID,
    GUID2,
    DEFAULT_METADATA,
)

fun createVerificationCalloutEventV3() = VerificationCalloutEventV3(
    CREATED_AT,
    DEFAULT_PROJECT_ID,
    DEFAULT_USER_ID,
    DEFAULT_MODULE_ID,
    GUID2,
    DEFAULT_METADATA,
    DEFAULT_BIOMETRIC_DATA_SOURCE,
)

fun createFaceCaptureBiometricsEvent() = FaceCaptureBiometricsEvent(
    CREATED_AT,
    FaceCaptureBiometricsEvent.FaceCaptureBiometricsPayload.Face(
        yaw = 1.0f,
        roll = 0.0f,
        template = "template",
        quality = 1.0f,
        format = FACE_TEMPLATE_FORMAT,
    ),
)

fun createFaceCaptureConfirmationEvent() = FaceCaptureConfirmationEvent(
    CREATED_AT,
    ENDED_AT,
    CONTINUE,
)

fun createFaceCaptureEvent() = FaceCaptureEvent(
    startTime = CREATED_AT,
    endTime = ENDED_AT,
    attemptNb = 0,
    qualityThreshold = 1F,
    result = FaceCaptureEvent.FaceCapturePayload.Result.VALID,
    isAutoCapture = false,
    isFallback = true,
    face = FaceCaptureEvent.FaceCapturePayload.Face(
        yaw = 0F,
        roll = 1F,
        quality = 2F,
        format = FACE_TEMPLATE_FORMAT,
        spoofScore = 0.5f,
        spoofSkipReason = FaceCaptureEvent.FaceCapturePayload.SpoofSkipReason.IMAGE_TOO_SMALL,
    ),
)

fun createFaceFallbackCaptureEvent() = FaceFallbackCaptureEvent(
    CREATED_AT,
    ENDED_AT,
)

fun createFaceCaptureAttemptEvent() = FaceCaptureAttemptEvent(
    startTime = CREATED_AT,
    endTime = ENDED_AT,
    attemptNb = 0,
    bioSdk = "RANK_ONE",
    targetFrameWidth = 556,
    targetFrameHeight = 556,
    totalFramesAnalysed = 47,
    validFrameCount = 15,
    timeToFirstValidMs = 950L,
    rejectionStats = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RejectionStats(
        tooFar = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RejectionMetric(
            count = 12,
            firstSeenMs = 0L,
            longestRunMs = 400L,
            minValue = 0.12f,
            maxValue = 0.18f,
            medianValue = 0.15f,
        ),
        offYaw = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RejectionMetric(
            count = 20,
            firstSeenMs = 400L,
            longestRunMs = 550L,
            minValue = -41.0f,
            maxValue = 36.5f,
            medianValue = -34.0f,
        ),
    ),
    qualityAllFrames = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.ValueStats(
        minValue = 0.41f,
        maxValue = 0.97f,
        medianValue = 0.83f,
    ),
    statusRuns = listOf(
        FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.StatusRun(
            FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RunStatus.TOO_FAR,
            12,
            400L,
        ),
        FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.StatusRun(
            FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RunStatus.OFF_YAW,
            20,
            550L,
        ),
        FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.StatusRun(
            FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RunStatus.VALID,
            15,
            1650L,
        ),
    ),
    statusRunsTruncated = false,
    lightingStats = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.LightingStats(
        mode = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.LightingCheckMode.HINT,
        framesMeasured = 11,
        tooDarkFrameCount = 3,
        noFaceWhileTooDarkCount = 2,
        brightnessMin = 21,
        brightnessMedian = 96,
        brightnessMax = 141,
        contrastMedian = 88,
        hintShownMs = 600L,
    ),
    // No bad quality frames, so no relaxation step applied
    qualityRelaxationMode = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.QualityRelaxationMode.LOG,
    effectiveQualityThreshold = 0.5f,
    timeToFirstRelaxedValidMs = 950L,
)

fun createFaceOnboardingCompleteEvent() = FaceOnboardingCompleteEvent(
    CREATED_AT,
    ENDED_AT,
)

fun createAlertScreenEvent() = AlertScreenEvent(
    CREATED_AT,
    BLUETOOTH_NOT_ENABLED,
)

fun createAuthenticationEvent() = AuthenticationEvent(
    CREATED_AT,
    ENDED_AT,
    UserInfo(DEFAULT_PROJECT_ID, DEFAULT_USER_ID),
    AUTHENTICATED,
)

fun createAuthorizationEvent() = AuthorizationEvent(
    CREATED_AT,
    AUTHORIZED,
    AuthorizationPayload.UserInfo(DEFAULT_PROJECT_ID, DEFAULT_USER_ID),
)

fun createCandidateReadEvent() = CandidateReadEvent(
    CREATED_AT,
    ENDED_AT,
    GUID1,
    FOUND,
    NOT_FOUND,
)

fun createCompletionCheckEvent() = CompletionCheckEvent(
    CREATED_AT,
    true,
)

fun createConnectivitySnapshotEvent() = ConnectivitySnapshotEvent(
    CREATED_AT,
    listOf(
        Connection(
            SimNetworkUtils.ConnectionType.MOBILE,
            SimNetworkUtils.ConnectionState.CONNECTED,
        ),
    ),
)

fun createConsentEvent() = ConsentEvent(
    CREATED_AT,
    ENDED_AT,
    INDIVIDUAL,
    ACCEPTED,
)

fun createEnrolmentEventV2() = EnrolmentEventV2(
    CREATED_AT,
    GUID1,
    DEFAULT_PROJECT_ID,
    DEFAULT_MODULE_ID,
    DEFAULT_USER_ID,
    GUID2,
)

fun createEnrolmentEventV4() = EnrolmentEventV4(
    CREATED_AT,
    GUID1,
    DEFAULT_PROJECT_ID,
    DEFAULT_MODULE_ID,
    DEFAULT_USER_ID,
    listOf(GUID1, GUID2),
    listOf(CREDENTIAL_ID),
)

fun createFingerprintCaptureEvent() = FingerprintCaptureEvent(
    createdAt = CREATED_AT,
    endTime = ENDED_AT,
    finger = LEFT_THUMB,
    qualityThreshold = 10,
    result = FingerprintCaptureEvent.FingerprintCapturePayload.Result.BAD_QUALITY,
    fingerprint = FingerprintCaptureEvent.FingerprintCapturePayload.Fingerprint(
        LEFT_THUMB,
        8,
        "ISO_19794_2",
    ),
    payloadId = "payloadId",
)

fun createFingerprintCaptureBiometricsEvent() = FingerprintCaptureBiometricsEvent(
    createdAt = CREATED_AT,
    fingerprint = FingerprintCaptureBiometricsEvent.FingerprintCaptureBiometricsPayload.Fingerprint(
        LEFT_THUMB,
        "sometemplate",
        10,
        "ISO_19794_2",
    ),
    payloadId = "payloadId",
)

fun createGuidSelectionEvent() = GuidSelectionEvent(CREATED_AT, GUID1)

fun createIntentParsingEvent() = IntentParsingEvent(CREATED_AT, COMMCARE)

fun createInvalidIntentEvent() = InvalidIntentEvent(
    CREATED_AT,
    "action",
    mapOf("extra_key" to JsonPrimitive("extra_value")),
)

fun createOneToManyMatchEvent() = OneToManyMatchEvent(
    CREATED_AT,
    ENDED_AT,
    MatchPool(PROJECT, 100),
    "RANK_ONE",
    listOf(MatchEntry(GUID1, 0F)),
    GUID2,
)

fun createOneToOneMatchEvent() = OneToOneMatchEvent(
    CREATED_AT,
    ENDED_AT,
    GUID1,
    "SIM_AFIS",
    MatchEntry(GUID1, 10F),
    FingerComparisonStrategy.CROSS_FINGER_USING_MEAN_OF_MAX,
    GUID2,
)

fun createPersonCreationEvent() = PersonCreationEvent(
    CREATED_AT,
    listOf(GUID1, GUID2),
    GUID1,
    listOf(GUID1, GUID2),
    GUID2,
)

fun createRefusalEvent() = RefusalEvent(
    CREATED_AT,
    ENDED_AT,
    OTHER,
    "other_text",
)

fun createScannerConnectionEvent() = ScannerConnectionEvent(
    CREATED_AT,
    ScannerInfo("scanner_id", "macaddress", VERO_1, "version"),
)

fun createScannerFirmwareUpdateEvent() = ScannerFirmwareUpdateEvent(
    CREATED_AT,
    ENDED_AT,
    "chip",
    "targetAppVersion",
    "error",
)

fun createSuspiciousIntentEvent() = SuspiciousIntentEvent(
    CREATED_AT,
    mapOf("extra_key" to JsonPrimitive("extra_value")),
)

fun createVero2InfoSnapshotEvent() = Vero2InfoSnapshotEvent(
    CREATED_AT,
    version = Vero2Version.Vero2NewApiVersion("E-1", "cypressApp", "stmApp", "un20App"),
    battery = BatteryInfo(0, 1, 2, 3),
)

fun createEventDownSyncRequestEvent() = EventDownSyncRequestEvent(
    createdAt = CREATED_AT,
    endedAt = ENDED_AT,
    requestId = GUID1,
    query = EventDownSyncRequestEvent.QueryParameters(
        moduleId = DEFAULT_MODULE_ID.value,
        attendantId = DEFAULT_USER_ID.value,
        subjectId = GUID2,
        modes = listOf("mode"),
        lastEventId = GUID1,
    ),
    responseStatus = 404,
    errorType = "Not found",
    msToFirstResponseByte = 100,
    eventRead = 10,
)

fun createEventUpSyncRequestEvent() = EventUpSyncRequestEvent(
    createdAt = CREATED_AT,
    endedAt = ENDED_AT,
    requestId = GUID1,
    content = EventUpSyncRequestEvent.UpSyncContent(
        sessionCount = 1,
        eventUpSyncCount = 2,
        eventDownSyncCount = 3,
        sampleUpSyncCount = 4,
        deviceCount = 5,
    ),
    responseStatus = 200,
    errorType = "OK",
)

fun createSampleUpSyncRequestEvent() = SampleUpSyncRequestEvent(
    createdAt = CREATED_AT,
    endedAt = ENDED_AT,
    requestId = GUID1,
    sampleId = GUID2,
    size = 100,
    errorType = "OK",
)

fun createLicenseCheckEvent() = LicenseCheckEvent(
    createdAt = CREATED_AT,
    status = LicenseCheckEvent.LicenseStatus.VALID,
    vendor = "NEC_FINGERPRINT",
)

fun createAgeGroupSelectionEvent() = AgeGroupSelectionEvent(
    createdAt = CREATED_AT,
    endedAt = ENDED_AT,
    subjectAgeGroup = AgeGroupSelectionEvent.AgeGroup(1, 2),
)

fun createBiometricReferenceCreationEvent() = BiometricReferenceCreationEvent(
    startTime = CREATED_AT,
    referenceId = GUID1,
    modality = BiometricReferenceCreationEvent.BiometricReferenceModality.FACE,
    captureIds = listOf(GUID1, GUID2),
)

fun createEnrolmentUpdateEvent() = EnrolmentUpdateEvent(
    createdAt = CREATED_AT,
    subjectId = GUID1,
    externalCredentialIdsToAdd = listOf(CREDENTIAL_ID),
)

fun createExternalCredentialSelectionEvent() = ExternalCredentialSelectionEvent(
    createdAt = CREATED_AT,
    endedAt = CREATED_AT,
    skipReason = ExternalCredentialSelectionEvent.SkipReason.OTHER,
    skipOther = DEFAULT_METADATA,
)

fun createExternalCredentialCaptureValueEvent() = ExternalCredentialCaptureValueEvent(
    createdAt = CREATED_AT,
    payloadId = CREDENTIAL_ID,
    credential = EXTERNAL_CREDENTIAL,
)

fun createExternalCredentialCaptureEvent() = ExternalCredentialCaptureEvent(
    startTime = CREATED_AT,
    payloadId = CREDENTIAL_ID,
    endTime = CREATED_AT,
    autoCaptureStartTime = CREATED_AT,
    autoCaptureEndTime = CREATED_AT,
    ocrErrorCount = 0,
    capturedTextLength = 0,
    credentialTextLength = 0,
    selectionId = GUID1,
)

fun createExternalCredentialSearchEvent() = ExternalCredentialSearchEvent(
    createdAt = CREATED_AT,
    endedAt = CREATED_AT,
    probeExternalCredentialId = GUID1,
    candidateIds = listOf(GUID1, GUID2),
)

fun createExternalCredentialConfirmationEvent() = ExternalCredentialConfirmationEvent(
    createdAt = CREATED_AT,
    endedAt = CREATED_AT,
    result = ExternalCredentialConfirmationResult.CONTINUE,
    userInteractedWithImage = true,
)

fun createDeviceConfigurationUpdatedEvent() = DeviceConfigurationUpdatedEvent(
    createdAt = CREATED_AT,
    language = DEFAULT_LOCALE,
    downSyncModules = listOf(DEFAULT_MODULE_ID),
    sourceUpdate = DeviceConfigurationUpdatedEvent.DeviceConfigurationUpdateSource.REMOTE,
)
