package com.simprints.infra.events.event.domain.models

import androidx.annotation.Keep
import com.simprints.core.tools.time.Timestamp
import com.simprints.core.tools.utils.randomUUID
import com.simprints.infra.events.event.domain.models.EventType.Companion.FACE_CAPTURE_KEY
import com.simprints.infra.events.event.domain.models.EventType.FACE_CAPTURE
import com.simprints.infra.events.event.domain.models.FaceCaptureEvent.FaceCapturePayload.Face
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Keep
@Serializable
@SerialName(FACE_CAPTURE_KEY)
data class FaceCaptureEvent(
    override val id: String = randomUUID(),
    override val payload: FaceCapturePayload,
    override val type: EventType,
    override var scopeId: String? = null,
    override var projectId: String? = null,
) : Event() {
    constructor(
        startTime: Timestamp,
        endTime: Timestamp,
        attemptNb: Int,
        qualityThreshold: Float,
        result: FaceCapturePayload.Result,
        isAutoCapture: Boolean,
        isFallback: Boolean,
        face: Face?,
        effectiveQualityThreshold: Float? = null,
        id: String = randomUUID(),
        payloadId: String = randomUUID(),
    ) : this(
        id,
        FaceCapturePayload(
            createdAt = startTime,
            endedAt = endTime,
            eventVersion = EVENT_VERSION,
            attemptNb = attemptNb,
            qualityThreshold = qualityThreshold,
            result = result,
            isAutoCapture = isAutoCapture,
            isFallback = isFallback,
            face = face,
            effectiveQualityThreshold = effectiveQualityThreshold,
            id = payloadId,
        ),
        FACE_CAPTURE,
    )

    @Keep
    @Serializable
    data class FaceCapturePayload(
        val id: String,
        override val createdAt: Timestamp,
        override var endedAt: Timestamp?,
        override val eventVersion: Int,
        val attemptNb: Int,
        val qualityThreshold: Float,
        val result: Result,
        val isAutoCapture: Boolean = false,
        val isFallback: Boolean,
        val face: Face?,
        /**
         * Present only when auto-capture quality relaxation runs: the quality threshold in force when imaging was triggered.
         * Equals [qualityThreshold] when no relaxation step applied, and always in log mode.
         */
        val effectiveQualityThreshold: Float? = null,
        override val type: EventType = FACE_CAPTURE,
    ) : EventPayload() {
        override fun toSafeString(): String =
            "result: $result, attempt nr: $attemptNb, auto-capture: $isAutoCapture, fallback: $isFallback, " +
                "quality: ${face?.quality},  format: ${face?.format}, spoof score: ${face?.spoofScore}"

        @Keep
        @Serializable
        data class Face(
            val yaw: Float,
            var roll: Float,
            val quality: Float,
            val format: String,
            val spoofScore: Float? = null,
            val spoofSkipReason: SpoofSkipReason? = null,
            val age: Float? = null,
            val gender: Gender? = null,
        )

        @Keep
        @Serializable
        data class Gender(
            val male: Float,
            val female: Float,
        )

        @Keep
        @Serializable
        enum class Result {
            VALID,
            INVALID,
            BAD_QUALITY,
            OFF_YAW,
            OFF_ROLL,
            TOO_CLOSE,
            TOO_FAR,
            SPOOFED,
        }

        @Keep
        @Serializable
        enum class SpoofSkipReason {
            IMAGE_TOO_SMALL,
            IOD_TOO_SMALL,
            IOD_TOO_LARGE,
        }
    }

    companion object {
        const val EVENT_VERSION = 4
    }
}
