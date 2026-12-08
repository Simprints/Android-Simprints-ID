package com.simprints.face.capture.usecases

import com.simprints.core.SessionCoroutineScope
import com.simprints.core.tools.time.TimeHelper
import com.simprints.core.tools.time.Timestamp
import com.simprints.core.tools.utils.EncodingUtils
import com.simprints.face.capture.models.FaceDetection
import com.simprints.face.infra.basebiosdk.detection.SpoofCheckResult
import com.simprints.infra.config.store.models.FaceConfiguration
import com.simprints.infra.events.event.domain.models.BiometricReferenceCreationEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureAttemptEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureBiometricsEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureConfirmationEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureConfirmationEvent.FaceCaptureConfirmationPayload.Result
import com.simprints.infra.events.event.domain.models.FaceCaptureEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureEvent.FaceCapturePayload
import com.simprints.infra.events.event.domain.models.FaceFallbackCaptureEvent
import com.simprints.infra.events.event.domain.models.FaceOnboardingCompleteEvent
import com.simprints.infra.events.session.SessionEventRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

internal class SimpleCaptureEventReporter @Inject constructor(
    private val timeHelper: TimeHelper,
    private val eventRepository: SessionEventRepository,
    private val encodingUtils: EncodingUtils,
    @param:SessionCoroutineScope private val sessionCoroutineScope: CoroutineScope,
) {
    fun addOnboardingCompleteEvent(startTime: Timestamp) = sessionCoroutineScope.launch {
        eventRepository.addOrUpdateEvent(FaceOnboardingCompleteEvent(startTime, timeHelper.now()))
    }

    fun addCaptureConfirmationEvent(
        startTime: Timestamp,
        isContinue: Boolean,
    ) = sessionCoroutineScope.launch {
        eventRepository.addOrUpdateEvent(
            FaceCaptureConfirmationEvent(
                startTime,
                timeHelper.now(),
                if (isContinue) Result.CONTINUE else Result.RECAPTURE,
            ),
        )
    }

    fun addFallbackCaptureEvent(
        startTime: Timestamp,
        endTime: Timestamp,
    ) = sessionCoroutineScope.launch {
        eventRepository.addOrUpdateEvent(FaceFallbackCaptureEvent(startTime, endTime))
    }

    fun addCaptureAttemptEvent(event: FaceCaptureAttemptEvent) = sessionCoroutineScope.launch {
        eventRepository.addOrUpdateEvent(event)
    }

    // Saved state can predate the attempt's completion, so never overwrite an already saved attempt
    fun addRecoveredCaptureAttemptEvent(event: FaceCaptureAttemptEvent) = sessionCoroutineScope.launch {
        if (eventRepository.getEventsInCurrentSession().none { it.id == event.id }) {
            eventRepository.addOrUpdateEvent(event)
        }
    }

    /** @param effectiveQualityThreshold the threshold the capture was judged against, only when quality relaxation runs */
    suspend fun addCaptureEvents(
        faceDetection: FaceDetection,
        attempt: Int,
        qualityThreshold: Float,
        spoofConfig: FaceConfiguration.SpoofCheckConfiguration,
        isAutoCapture: Boolean = false,
        effectiveQualityThreshold: Float? = null,
    ) {
        val faceCaptureEvent = FaceCaptureEvent(
            startTime = faceDetection.detectionStartTime,
            endTime = faceDetection.detectionEndTime,
            attemptNb = attempt,
            qualityThreshold = qualityThreshold,
            result = mapDetectionStatusToPayloadResult(faceDetection, spoofConfig),
            isAutoCapture = isAutoCapture,
            isFallback = faceDetection.isFallback,
            face = mapDetectionToCapturePayloadFace(faceDetection = faceDetection),
            effectiveQualityThreshold = effectiveQualityThreshold,
            payloadId = faceDetection.id,
        )

        eventRepository.addOrUpdateEvent(faceCaptureEvent)
        if (faceDetection.hasValidStatus()) {
            eventRepository.addOrUpdateEvent(
                FaceCaptureBiometricsEvent(
                    faceDetection.detectionStartTime,
                    mapDetectionToCaptureBometricPayloadFace(faceDetection),
                    payloadId = faceDetection.id,
                ),
            )
        }
    }

    private fun mapDetectionStatusToPayloadResult(
        faceDetection: FaceDetection,
        spoofConfig: FaceConfiguration.SpoofCheckConfiguration,
    ) = if (isFaceSpoofed(faceDetection, spoofConfig)) {
        FaceCapturePayload.Result.SPOOFED
    } else {
        when (faceDetection.status) {
            FaceDetection.Status.VALID -> FaceCapturePayload.Result.VALID
            FaceDetection.Status.VALID_CAPTURING -> FaceCapturePayload.Result.VALID
            FaceDetection.Status.NOFACE -> FaceCapturePayload.Result.INVALID
            FaceDetection.Status.OFFYAW -> FaceCapturePayload.Result.OFF_YAW
            FaceDetection.Status.OFFROLL -> FaceCapturePayload.Result.OFF_ROLL
            FaceDetection.Status.TOOCLOSE -> FaceCapturePayload.Result.TOO_CLOSE
            FaceDetection.Status.TOOFAR -> FaceCapturePayload.Result.TOO_FAR
            FaceDetection.Status.BAD_QUALITY -> FaceCapturePayload.Result.BAD_QUALITY
        }
    }

    private fun isFaceSpoofed(
        faceDetection: FaceDetection,
        spoofConfig: FaceConfiguration.SpoofCheckConfiguration,
    ): Boolean {
        if (spoofConfig.mode != FaceConfiguration.SpoofCheckMode.ENFORCED) return false
        val spoofResult = faceDetection.spoofCheckResult ?: return false
        if (spoofResult.skipReason != null) return false

        return spoofResult.score > spoofConfig.threshold
    }

    private fun mapDetectionToCapturePayloadFace(faceDetection: FaceDetection) = faceDetection.face?.let {
        FaceCapturePayload.Face(
            yaw = it.yaw,
            roll = it.roll,
            quality = it.quality,
            format = it.format,
            spoofScore = faceDetection.spoofCheckResult?.score,
            spoofSkipReason = mapSpoofReason(faceDetection.spoofCheckResult?.skipReason),
            age = it.age,
            gender = it.gender?.let { gender ->
                FaceCapturePayload.Gender(
                    male = gender.maleProbability,
                    female = gender.femaleProbability,
                )
            },
        )
    }

    private fun mapDetectionToCaptureBometricPayloadFace(faceDetection: FaceDetection) = faceDetection.face?.let {
        FaceCaptureBiometricsEvent.FaceCaptureBiometricsPayload.Face(
            it.yaw,
            it.roll,
            encodingUtils.byteArrayToBase64(it.template),
            it.quality,
            it.format,
        )
    }!!

    private fun mapSpoofReason(reason: SpoofCheckResult.SkipReason?): FaceCapturePayload.SpoofSkipReason? = when (reason) {
        SpoofCheckResult.SkipReason.IMAGE_TOO_SMALL -> FaceCapturePayload.SpoofSkipReason.IMAGE_TOO_SMALL
        SpoofCheckResult.SkipReason.IOD_TOO_SMALL -> FaceCapturePayload.SpoofSkipReason.IOD_TOO_SMALL
        SpoofCheckResult.SkipReason.IOD_TOO_LARGE -> FaceCapturePayload.SpoofSkipReason.IOD_TOO_LARGE
        else -> null
    }

    fun addBiometricReferenceCreationEvents(
        referenceId: String,
        captureIds: List<String>,
    ) = sessionCoroutineScope.launch {
        eventRepository.addOrUpdateEvent(
            BiometricReferenceCreationEvent(
                startTime = timeHelper.now(),
                referenceId = referenceId,
                modality = BiometricReferenceCreationEvent.BiometricReferenceModality.FACE,
                captureIds = captureIds,
            ),
        )
    }
}
