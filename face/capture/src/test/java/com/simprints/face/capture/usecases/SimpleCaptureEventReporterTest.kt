package com.simprints.face.capture.usecases

import android.graphics.Rect
import com.google.common.truth.Truth.*
import com.simprints.core.tools.time.TimeHelper
import com.simprints.core.tools.time.Timestamp
import com.simprints.core.tools.utils.EncodingUtils
import com.simprints.face.capture.models.FaceDetection
import com.simprints.face.infra.basebiosdk.detection.Face
import com.simprints.face.infra.basebiosdk.detection.SpoofCheckResult
import com.simprints.face.infra.basebiosdk.detection.SpoofCheckResult.SkipReason
import com.simprints.infra.config.store.models.FaceConfiguration
import com.simprints.infra.config.store.models.FaceConfiguration.SpoofCheckConfiguration
import com.simprints.infra.events.event.domain.models.BiometricReferenceCreationEvent
import com.simprints.infra.events.event.domain.models.BiometricReferenceCreationEvent.BiometricReferenceCreationPayload
import com.simprints.infra.events.event.domain.models.Event
import com.simprints.infra.events.event.domain.models.FaceCaptureAttemptEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureBiometricsEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureConfirmationEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureEvent
import com.simprints.infra.events.event.domain.models.FaceFallbackCaptureEvent
import com.simprints.infra.events.event.domain.models.FaceOnboardingCompleteEvent
import com.simprints.infra.events.session.SessionEventRepository
import com.simprints.testtools.common.coroutines.TestCoroutineRule
import io.mockk.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SimpleCaptureEventReporterTest {
    @get:Rule
    val testCoroutineRule = TestCoroutineRule()

    @MockK
    lateinit var timeHelper: TimeHelper

    @MockK
    lateinit var eventRepository: SessionEventRepository

    @MockK
    lateinit var encodingUtils: EncodingUtils

    private lateinit var reporter: SimpleCaptureEventReporter

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)

        every { timeHelper.now() } returns Timestamp(1L)

        reporter = SimpleCaptureEventReporter(
            timeHelper,
            eventRepository,
            encodingUtils,
            CoroutineScope(testCoroutineRule.testCoroutineDispatcher),
        )
    }

    @Test
    fun `Adds face onboarding event`() = runTest {
        reporter.addOnboardingCompleteEvent(Timestamp(1L))
        coVerify {
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(FaceOnboardingCompleteEvent::class.java)
                },
            )
        }
    }

    @Test
    fun `Adds capture confirmation continued event`() = runTest {
        reporter.addCaptureConfirmationEvent(Timestamp(1L), true)
        coVerify {
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(FaceCaptureConfirmationEvent::class.java)
                    assertThat((it.payload as FaceCaptureConfirmationEvent.FaceCaptureConfirmationPayload).result).isEqualTo(
                        FaceCaptureConfirmationEvent.FaceCaptureConfirmationPayload.Result.CONTINUE,
                    )
                },
            )
        }
    }

    @Test
    fun `Adds capture confirmation restarted event`() = runTest {
        reporter.addCaptureConfirmationEvent(Timestamp(1L), false)
        coVerify {
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(FaceCaptureConfirmationEvent::class.java)
                    assertThat((it.payload as FaceCaptureConfirmationEvent.FaceCaptureConfirmationPayload).result).isEqualTo(
                        FaceCaptureConfirmationEvent.FaceCaptureConfirmationPayload.Result.RECAPTURE,
                    )
                },
            )
        }
    }

    @Test
    fun `Adds capture attempt event`() = runTest {
        val event = attemptEvent()

        reporter.addCaptureAttemptEvent(event)

        coVerify { eventRepository.addOrUpdateEvent(event) }
    }

    @Test
    fun `Adds recovered capture attempt event when the session does not have it`() = runTest {
        val event = attemptEvent()
        coEvery { eventRepository.getEventsInCurrentSession() } returns listOf(attemptEvent(id = "other"))

        reporter.addRecoveredCaptureAttemptEvent(event)

        coVerify { eventRepository.addOrUpdateEvent(event) }
    }

    @Test
    fun `Skips recovered capture attempt event already saved in the session`() = runTest {
        val event = attemptEvent()
        coEvery { eventRepository.getEventsInCurrentSession() } returns listOf(attemptEvent())

        reporter.addRecoveredCaptureAttemptEvent(event)

        coVerify(exactly = 0) { eventRepository.addOrUpdateEvent(any()) }
    }

    @Test
    fun `Adds fallback capture event`() = runTest {
        reporter.addFallbackCaptureEvent(Timestamp(1L), Timestamp(1L))
        coVerify {
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(FaceFallbackCaptureEvent::class.java)
                },
            )
        }
    }

    @Test
    fun `Adds capture and biometric event for valid detection`() = runTest {
        reporter.addCaptureEvents(getDetection(FaceDetection.Status.VALID), 1, 0.5f, SpoofCheckConfiguration.DISABLED)

        coVerify {
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(FaceCaptureEvent::class.java)
                },
            )
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(FaceCaptureBiometricsEvent::class.java)
                },
            )
        }
    }

    @Test
    fun `Adds capture and biometric event for valid_capturing detection`() = runTest {
        reporter.addCaptureEvents(getDetection(FaceDetection.Status.VALID_CAPTURING), 1, 0.5f, SpoofCheckConfiguration.DISABLED)

        coVerify {
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(FaceCaptureEvent::class.java)
                },
            )
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(FaceCaptureBiometricsEvent::class.java)
                },
            )
        }
    }

    @Test
    fun `Adds capture and no biometric event for invalid detections`() = runTest {
        reporter.addCaptureEvents(getDetection(FaceDetection.Status.NOFACE), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        reporter.addCaptureEvents(getDetection(FaceDetection.Status.OFFYAW), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        reporter.addCaptureEvents(getDetection(FaceDetection.Status.OFFROLL), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        reporter.addCaptureEvents(getDetection(FaceDetection.Status.TOOCLOSE), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        reporter.addCaptureEvents(getDetection(FaceDetection.Status.TOOFAR), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        reporter.addCaptureEvents(getDetection(FaceDetection.Status.BAD_QUALITY), 1, 0.5f, SpoofCheckConfiguration.DISABLED)

        coVerify(exactly = 6) {
            eventRepository.addOrUpdateEvent(withArg { assertThat(it).isInstanceOf(FaceCaptureEvent::class.java) })
        }
        coVerify(exactly = 0) {
            eventRepository.addOrUpdateEvent(withArg { assertThat(it).isInstanceOf(FaceCaptureBiometricsEvent::class.java) })
        }
    }

    @Test
    fun `Correctly marks only spoofed detections when enabled spoof check`() = runTest {
        // Should not be marked as SPOOFED
        reporter.addCaptureEvents(
            getDetection(FaceDetection.Status.VALID).copy(spoofCheckResult = SpoofCheckResult(0f, skipReason = SkipReason.IOD_TOO_SMALL)),
            1,
            0.5f,
            getEnforcedSpoofConfig(),
        )
        reporter.addCaptureEvents(
            getDetection(FaceDetection.Status.VALID).copy(spoofCheckResult = SpoofCheckResult(0.5f)),
            1,
            0.5f,
            getEnforcedSpoofConfig().copy(mode = FaceConfiguration.SpoofCheckMode.RECORDED),
        )
        reporter.addCaptureEvents(
            getDetection(FaceDetection.Status.VALID).copy(spoofCheckResult = SpoofCheckResult(0.1f)),
            1,
            0.5f,
            getEnforcedSpoofConfig(),
        )
        reporter.addCaptureEvents(
            getDetection(FaceDetection.Status.VALID).copy(spoofCheckResult = null),
            1,
            0.5f,
            getEnforcedSpoofConfig(),
        )
        // Should be marked as SPOOFED
        reporter.addCaptureEvents(
            getDetection(FaceDetection.Status.VALID).copy(spoofCheckResult = SpoofCheckResult(0.9f)),
            1,
            0.5f,
            getEnforcedSpoofConfig(),
        )

        coVerify(exactly = 4) {
            eventRepository.addOrUpdateEvent(
                match<FaceCaptureEvent> {
                    it.payload.result == FaceCaptureEvent.FaceCapturePayload.Result.VALID
                },
            )
        }
        coVerify(exactly = 1) {
            eventRepository.addOrUpdateEvent(
                match<FaceCaptureEvent> {
                    it.payload.result == FaceCaptureEvent.FaceCapturePayload.Result.SPOOFED
                },
            )
        }
    }

    private fun getEnforcedSpoofConfig(): SpoofCheckConfiguration = SpoofCheckConfiguration(
        mode = FaceConfiguration.SpoofCheckMode.ENFORCED,
        maxAttempts = 0,
        maxBitmapSize = 0,
        validationUiDurationMs = 0,
        validationErrorUiDurationMs = 0,
        threshold = 0.3f,
    )

    @Test
    fun `Adds capture event with correct auto-capture flag`() = runTest {
        listOf(true, false).forEach { isAutoCapture ->
            reporter.addCaptureEvents(getDetection(FaceDetection.Status.VALID), 1, 0.5f, SpoofCheckConfiguration.DISABLED, isAutoCapture)
            coVerify {
                eventRepository.addOrUpdateEvent(
                    withArg {
                        assertThat(it).isInstanceOf(FaceCaptureEvent::class.java)
                        assertThat((it.payload as FaceCaptureEvent.FaceCapturePayload).isAutoCapture).isEqualTo(isAutoCapture)
                    },
                )
            }
        }
    }

    @Test
    fun `Adds capture event with the effective quality threshold only when there is one`() = runTest {
        val detection = getDetection(FaceDetection.Status.NOFACE)

        reporter.addCaptureEvents(detection, 1, 0.5f, SpoofCheckConfiguration.DISABLED, isAutoCapture = true)
        reporter.addCaptureEvents(
            detection,
            1,
            0.5f,
            SpoofCheckConfiguration.DISABLED,
            isAutoCapture = true,
            effectiveQualityThreshold = 0.45f,
        )

        val events = mutableListOf<Event>()
        coVerify(exactly = 2) { eventRepository.addOrUpdateEvent(capture(events)) }
        val payloads = events.map { it.payload as FaceCaptureEvent.FaceCapturePayload }
        assertThat(payloads.map { it.effectiveQualityThreshold }).containsExactly(null, 0.45f).inOrder()
        assertThat(payloads.map { it.qualityThreshold }).containsExactly(0.5f, 0.5f)
    }

    @Test
    fun `Adds reference creation event`() = runTest {
        reporter.addBiometricReferenceCreationEvents("id", listOf("id1", "id2", "id3"))
        coVerify {
            eventRepository.addOrUpdateEvent(
                withArg {
                    assertThat(it).isInstanceOf(BiometricReferenceCreationEvent::class.java)
                    assertThat((it.payload as BiometricReferenceCreationPayload).modality)
                        .isEqualTo(BiometricReferenceCreationEvent.BiometricReferenceModality.FACE)
                },
            )
        }
    }

    @Test
    fun `Correctly maps spoof skip reasons`() = runTest {
        reporter.addCaptureEvents(getSpoofedDetection(SkipReason.NOT_AVAILABLE), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        // to null,
        reporter.addCaptureEvents(getSpoofedDetection(SkipReason.IOD_TOO_SMALL), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        // to FaceCaptureEvent.FaceCapturePayload.SpoofSkipReason.IMAGE_TOO_SMALL,
        reporter.addCaptureEvents(getSpoofedDetection(SkipReason.IOD_TOO_LARGE), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        // to FaceCaptureEvent.FaceCapturePayload.SpoofSkipReason.IOD_TOO_LARGE,
        reporter.addCaptureEvents(getSpoofedDetection(SkipReason.IMAGE_TOO_SMALL), 1, 0.5f, SpoofCheckConfiguration.DISABLED)
        // to FaceCaptureEvent.FaceCapturePayload.SpoofSkipReason.IMAGE_TOO_SMALL,

        coVerify(exactly = 1) {
            eventRepository.addOrUpdateEvent(
                match<FaceCaptureEvent> {
                    it.payload.face?.spoofSkipReason == FaceCaptureEvent.FaceCapturePayload.SpoofSkipReason.IMAGE_TOO_SMALL
                },
            )
        }
        coVerify(exactly = 1) {
            eventRepository.addOrUpdateEvent(
                match<FaceCaptureEvent> {
                    it.payload.face?.spoofSkipReason == FaceCaptureEvent.FaceCapturePayload.SpoofSkipReason.IOD_TOO_SMALL
                },
            )
        }
        coVerify(exactly = 1) {
            eventRepository.addOrUpdateEvent(
                match<FaceCaptureEvent> {
                    it.payload.face?.spoofSkipReason == FaceCaptureEvent.FaceCapturePayload.SpoofSkipReason.IOD_TOO_LARGE
                },
            )
        }
        coVerify(exactly = 1) {
            eventRepository.addOrUpdateEvent(match { it is FaceCaptureEvent && it.payload.face?.spoofSkipReason == null })
        }
    }

    private fun getSpoofedDetection(reason: SkipReason) = getDetection(FaceDetection.Status.VALID).also {
        it.spoofCheckResult = SpoofCheckResult(0f, reason)
    }

    private fun getDetection(status: FaceDetection.Status) = FaceDetection(
        mockk(),
        mockk(),
        getFace(),
        status,
        mockk(),
        Timestamp(1L),
        false,
        "id",
        Timestamp(1L),
    )

    private fun getFace(
        age: Float? = null,
        gender: Face.Gender? = null,
    ) = Face(
        100,
        100,
        Rect(0, 0, 0, 0),
        0f,
        0f,
        0f,
        byteArrayOf(),
        "",
        age,
        gender,
    )

    @Test
    fun `Adds capture event with age and gender when available`() = runTest {
        val detection = getDetection(FaceDetection.Status.VALID).copy(
            face = getFace(age = 25f, gender = Face.Gender(maleProbability = 0.7f, femaleProbability = 0.3f)),
        )

        reporter.addCaptureEvents(detection, 1, 0.5f, SpoofCheckConfiguration.DISABLED)

        coVerify {
            eventRepository.addOrUpdateEvent(
                match<FaceCaptureEvent> {
                    it.payload.face?.age == 25f &&
                        it.payload.face?.gender?.male == 0.7f &&
                        it.payload.face?.gender?.female == 0.3f
                },
            )
        }
    }

    @Test
    fun `Adds capture event with null age and gender when not available`() = runTest {
        val detection = getDetection(FaceDetection.Status.VALID).copy(face = getFace(age = null, gender = null))

        reporter.addCaptureEvents(detection, 1, 0.5f, SpoofCheckConfiguration.DISABLED)

        coVerify {
            eventRepository.addOrUpdateEvent(
                match<FaceCaptureEvent> {
                    it.payload.face?.age == null && it.payload.face?.gender == null
                },
            )
        }
    }

    private fun attemptEvent(id: String = "attempt-id") = FaceCaptureAttemptEvent(
        startTime = Timestamp(1L),
        endTime = Timestamp(2L),
        attemptNb = 0,
        bioSdk = "RANK_ONE",
        targetFrameWidth = 556,
        targetFrameHeight = 556,
        totalFramesAnalysed = 0,
        validFrameCount = 0,
        timeToFirstValidMs = null,
        rejectionStats = FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RejectionStats(),
        qualityAllFrames = null,
        statusRuns = emptyList(),
        statusRunsTruncated = false,
        id = id,
    )
}
