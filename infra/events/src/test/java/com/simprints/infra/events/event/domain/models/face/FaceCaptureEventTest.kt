package com.simprints.infra.events.event.domain.models.face

import androidx.annotation.Keep
import com.google.common.truth.Truth.*
import com.simprints.infra.events.event.domain.models.Event
import com.simprints.infra.events.event.domain.models.EventType
import com.simprints.infra.events.event.domain.models.FaceCaptureEvent
import com.simprints.infra.events.sampledata.FACE_TEMPLATE_FORMAT
import com.simprints.infra.events.sampledata.SampleDefaults
import com.simprints.infra.events.sampledata.createFaceCaptureEvent
import com.simprints.infra.serialization.SimJson
import org.junit.Test

@Keep
class FaceCaptureEventTest {
    @Test
    fun create_FaceCaptureEvent() {
        val genderArg = FaceCaptureEvent.FaceCapturePayload.Gender(
            male = 0.6f,
            female = 0.4f,
        )
        val faceArg = FaceCaptureEvent.FaceCapturePayload.Face(
            yaw = 0F,
            roll = 1F,
            quality = 2F,
            format = FACE_TEMPLATE_FORMAT,
            spoofScore = 0.5f,
            spoofSkipReason = FaceCaptureEvent.FaceCapturePayload.SpoofSkipReason.IMAGE_TOO_SMALL,
            age = 25F,
            gender = genderArg,
        )
        val event = FaceCaptureEvent(
            startTime = SampleDefaults.CREATED_AT,
            endTime = SampleDefaults.ENDED_AT,
            attemptNb = 0,
            qualityThreshold = 1F,
            result = FaceCaptureEvent.FaceCapturePayload.Result.VALID,
            isAutoCapture = false,
            isFallback = true,
            face = faceArg,
        )

        assertThat(event.id).isNotNull()
        assertThat(event.type).isEqualTo(EventType.FACE_CAPTURE)
        with(event.payload) {
            assertThat(createdAt).isEqualTo(SampleDefaults.CREATED_AT)
            assertThat(endedAt).isEqualTo(SampleDefaults.ENDED_AT)
            assertThat(eventVersion).isEqualTo(FaceCaptureEvent.EVENT_VERSION)
            assertThat(type).isEqualTo(EventType.FACE_CAPTURE)
            assertThat(attemptNb).isEqualTo(0)
            assertThat(qualityThreshold).isEqualTo(1F)
            assertThat(result).isEqualTo(FaceCaptureEvent.FaceCapturePayload.Result.VALID)
            assertThat(isFallback).isEqualTo(true)
            assertThat(face).isEqualTo(faceArg)
            assertThat(face?.age).isEqualTo(25F)
            assertThat(face?.gender).isEqualTo(genderArg)
            assertThat(effectiveQualityThreshold).isNull()
        }
    }

    @Test
    fun `effective quality threshold is absent from the JSON unless it is set`() {
        val event = createFaceCaptureEvent()
        val relaxedEvent = event.copy(payload = event.payload.copy(effectiveQualityThreshold = 0.45f))

        val decoded: Event = SimJson.decodeFromString(event.toJson())
        val decodedRelaxed: Event = SimJson.decodeFromString(relaxedEvent.toJson())

        assertThat(event.toJson()).doesNotContain("effectiveQualityThreshold")
        assertThat((decoded as FaceCaptureEvent).payload.effectiveQualityThreshold).isNull()
        assertThat((decodedRelaxed as FaceCaptureEvent).payload.effectiveQualityThreshold).isEqualTo(0.45f)
        assertThat(decodedRelaxed.payload.qualityThreshold).isEqualTo(1F)
    }
}
