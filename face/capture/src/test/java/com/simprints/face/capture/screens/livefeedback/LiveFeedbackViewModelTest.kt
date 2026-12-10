package com.simprints.face.capture.screens.livefeedback

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.*
import com.google.common.truth.Truth.*
import com.simprints.core.domain.common.FlowType
import com.simprints.core.domain.permission.PermissionStatus
import com.simprints.core.tools.time.TimeHelper
import com.simprints.core.tools.time.Timestamp
import com.simprints.face.capture.models.FaceDetection
import com.simprints.face.capture.screens.CaptureAttemptTracker
import com.simprints.face.capture.usecases.GetSpoofCheckConfigurationUseCase
import com.simprints.face.capture.usecases.IsUsingAutoCaptureUseCase
import com.simprints.face.capture.usecases.SimpleCaptureEventReporter
import com.simprints.face.infra.basebiosdk.detection.Face
import com.simprints.face.infra.basebiosdk.detection.FaceDetector
import com.simprints.face.infra.basebiosdk.detection.SpoofCheckResult
import com.simprints.face.infra.biosdkresolver.ResolveFaceBioSdkUseCase
import com.simprints.infra.camera.lighting.LightingStats
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration
import com.simprints.infra.config.store.models.FaceConfiguration
import com.simprints.infra.config.store.models.FaceConfiguration.SpoofCheckConfiguration
import com.simprints.infra.config.store.models.FaceLightingConditionsAssessmentMode
import com.simprints.infra.config.store.models.ModalitySdkType
import com.simprints.infra.events.event.domain.models.FaceCaptureAttemptEvent
import com.simprints.infra.events.event.domain.models.FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.QualityRelaxationMode
import com.simprints.testtools.common.coroutines.TestCoroutineRule
import io.mockk.*
import io.mockk.impl.annotations.MockK
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/**
 * Behaviour-pinning tests for the refactored [LiveFeedbackViewModel], written from
 * scratch against its single-source-of-truth [LiveFeedbackViewModel.state] API.
 *
 * These validate the state machine, feedback mapping and progress derivation that the
 * refactored UI relies on. The pre-existing view-model tests are intentionally not reused.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
internal class LiveFeedbackViewModelTest {
    @get:Rule
    val rule = InstantTaskExecutorRule()

    @get:Rule
    val testCoroutineRule = TestCoroutineRule()

    @MockK
    lateinit var faceDetector: FaceDetector

    @MockK
    lateinit var frame: Bitmap

    @MockK
    lateinit var resolveFaceBioSdkUseCase: ResolveFaceBioSdkUseCase

    @MockK
    lateinit var configRepository: ConfigRepository

    @MockK
    lateinit var eventReporter: SimpleCaptureEventReporter

    @MockK
    lateinit var timeHelper: TimeHelper

    @MockK
    private lateinit var isUsingAutoCapture: IsUsingAutoCaptureUseCase

    @MockK
    private lateinit var getSpoofCheckConfiguration: GetSpoofCheckConfigurationUseCase

    @MockK
    private lateinit var faceLightingCheck: FaceLightingCheck

    private lateinit var viewModel: LiveFeedbackViewModel

    private val testCaptureAttemptTracker = CaptureAttemptTracker()

    private lateinit var savedStateHandle: SavedStateHandle

    // Clock of the quality relaxation tests
    private var clockMs = 0L

    @Before
    fun setUp() {
        MockKAnnotations.init(this, relaxed = true)
        coEvery { resolveFaceBioSdkUseCase.invoke(any()) } returns mockk {
            every { detector } returns faceDetector
        }
        coEvery {
            configRepository
                .getProjectConfiguration()
                .face
                ?.getSdkConfiguration(any())
                ?.qualityThreshold
        } returns QUALITY_THRESHOLD
        every { isUsingAutoCapture.invoke(any()) } returns false
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns SpoofCheckConfiguration.DISABLED
        every { faceLightingCheck.mode } returns FaceLightingConditionsAssessmentMode.OFF
        every { faceLightingCheck.measureIfDue(any(), any(), any()) } returns null
        every { faceLightingCheck.updateHint(any(), any()) } returns false

        every { timeHelper.now() } returnsMany (0..1000L).map { Timestamp(it) }
        justRun { frame.recycle() }
        savedStateHandle = SavedStateHandle()

        viewModel = LiveFeedbackViewModel(
            resolveFaceBioSdkUseCase,
            configRepository,
            eventReporter,
            timeHelper,
            isUsingAutoCapture,
            getSpoofCheckConfiguration,
            testCaptureAttemptTracker,
            faceLightingCheck,
            testCoroutineRule.testCoroutineDispatcher,
            savedStateHandle,
        )
    }

    @Test
    fun `initial state is NOT_STARTED with no feedback and hidden progress`() = runTest {
        with(viewModel.state.value) {
            assertThat(phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
            assertThat(feedback).isEqualTo(LiveFeedbackState.Feedback.NONE)
            assertThat(isAutoCapture).isFalse()
            assertThat(progress.visible).isFalse()
        }
    }

    @Test
    fun `initAutoCapture reflects auto-capture flag in state`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true

        viewModel.initAutoCapture()
        advanceUntilIdle()

        assertThat(viewModel.state.value.isAutoCapture).isTrue()
        assertThat(viewModel.isAutoCapture).isTrue()
    }

    @Test
    fun `onScreenResumed with denied permission auto-requests only once`() = runTest {
        val actions = mutableListOf<LiveFeedbackViewModel.PermissionAction>()
        backgroundScope.launch(testCoroutineRule.testCoroutineDispatcher) {
            viewModel.permissionActions.toList(actions)
        }

        viewModel.onScreenResumed(PermissionStatus.Denied)
        viewModel.onScreenResumed(PermissionStatus.Denied)
        advanceUntilIdle()

        assertThat(actions).containsExactly(LiveFeedbackViewModel.PermissionAction.RequestCameraPermission)
        assertThat(viewModel.state.value.permissionStatus).isEqualTo(PermissionStatus.Denied)
    }

    @Test
    fun `permission button opens settings when permission is denied forever`() = runTest {
        val actions = mutableListOf<LiveFeedbackViewModel.PermissionAction>()
        backgroundScope.launch(testCoroutineRule.testCoroutineDispatcher) {
            viewModel.permissionActions.toList(actions)
        }

        viewModel.onPermissionResult(PermissionStatus.DeniedNeverAskAgain)
        viewModel.onPermissionButtonClicked()
        advanceUntilIdle()

        assertThat(actions).containsExactly(LiveFeedbackViewModel.PermissionAction.OpenAppSettings)
    }

    @Test
    fun `manual - valid face before start keeps NOT_STARTED, shows VALID feedback and stores fallback`() = runTest {
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)

        with(viewModel.state.value) {
            assertThat(phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
            assertThat(feedback).isEqualTo(LiveFeedbackState.Feedback.VALID)
            assertThat(progress.visible).isFalse()
        }
        coVerify { eventReporter.addFallbackCaptureEvent(any(), any()) }
    }

    @Test
    fun `manual - starting capture moves to CAPTURING and valid frames become VALID_CAPTURING`() = runTest {
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)

        with(viewModel.state.value) {
            assertThat(phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
            assertThat(feedback).isEqualTo(LiveFeedbackState.Feedback.VALID_CAPTURING)
            assertThat(progress.visible).isTrue()
            assertThat(progress.tint).isEqualTo(Progress.Tint.VALID)
        }
    }

    @Test
    fun `manual - face acceptance thresholds are read from experimental config`() = runTest {
        coEvery { configRepository.getProjectConfiguration().custom } returns mapOf(
            ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_YAW_DEGREES to JsonPrimitive(10),
            ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_ROLL_DEGREES to JsonPrimitive(25),
            ExperimentalProjectConfiguration.FACE_CAPTURE_MIN_AREA to JsonPrimitive(0.1f),
            ExperimentalProjectConfiguration.FACE_CAPTURE_MAX_AREA to JsonPrimitive(0.4f),
        )
        every { faceDetector.analyze(frame) } returnsMany listOf(
            getFace(yaw = 20f), // off yaw with config, valid with defaults
            getFace(roll = 20f), // valid with config, off roll with defaults
            getFace(Rect(0, 0, 35, 35)), // valid with config, too far with defaults
            getFace(Rect(0, 0, 70, 70)), // too close with config, valid with defaults
        )
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        repeat(4) { viewModel.process(frame, frame) }

        val feedbacks = states.map { it.feedback }
        assertThat(feedbacks).containsExactly(
            LiveFeedbackState.Feedback.NONE,
            LiveFeedbackState.Feedback.LOOK_STRAIGHT,
            LiveFeedbackState.Feedback.VALID,
            LiveFeedbackState.Feedback.TOO_CLOSE,
        )
    }

    @Test
    fun `manual - invalid faces map to the correct feedback`() = runTest {
        every { faceDetector.analyze(frame) } returnsMany listOf(
            getFace(Rect(0, 0, 30, 30)), // too far
            getFace(Rect(0, 0, 80, 80)), // too close
            getFace(yaw = 45f), // off yaw
            getFace(roll = 45f), // off roll
            getFace(quality = 0f),
            null, // no face
        )
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        repeat(6) { viewModel.process(frame, frame) }

        val feedbacks = states.map { it.feedback }
        assertThat(feedbacks).containsExactly(
            LiveFeedbackState.Feedback.NONE,
            LiveFeedbackState.Feedback.TOO_FAR,
            LiveFeedbackState.Feedback.TOO_CLOSE,
            LiveFeedbackState.Feedback.LOOK_STRAIGHT,
            LiveFeedbackState.Feedback.BAD_QUALITY,
            LiveFeedbackState.Feedback.NO_FACE,
        )
        coVerify(exactly = 0) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `manual - bad quality faces considered valid after a valid fallback capture`() = runTest {
        every { faceDetector.analyze(frame) } returnsMany listOf(
            getFace(quality = 0f),
            getFace(),
            getFace(yaw = 45f), // to switch out the result
            getFace(quality = 0f),
        )
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        repeat(5) { viewModel.process(frame, frame) }

        val feedbacks = states.map { it.feedback }
        assertThat(feedbacks).containsExactly(
            LiveFeedbackState.Feedback.NONE,
            LiveFeedbackState.Feedback.BAD_QUALITY,
            LiveFeedbackState.Feedback.VALID,
            LiveFeedbackState.Feedback.LOOK_STRAIGHT,
            LiveFeedbackState.Feedback.VALID,
        )
    }

    @Test
    fun `manual - progress reflects captured sample ratio`() = runTest {
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.startCapture()
        viewModel.process(frame, frame)

        assertThat(viewModel.state.value.progress.value).isEqualTo(0.5f)
    }

    @Test
    fun `manual - capturing enough samples finishes and publishes sorted result`() = runTest {
        val validFace = getFace()
        every { faceDetector.analyze(frame) } returns validFace
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)

        val phases = states.map { it.phase }
        assertThat(phases)
            .containsAtLeast(
                LiveFeedbackState.Phase.NOT_STARTED,
                LiveFeedbackState.Phase.CAPTURING,
                LiveFeedbackState.Phase.FINISHED,
            ).inOrder()

        assertThat(viewModel.userCaptures).hasSize(2)
        assertThat(viewModel.sortedQualifyingCaptures).hasSize(2)
        assertThat(viewModel.state.value.result).hasSize(2)
        coVerify(exactly = 3) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `manual - frames arriving while finishing is still in progress are dropped, not appended`() = runTest {
        val validFace = getFace()
        every { faceDetector.analyze(frame) } returns validFace
        // Simulate the camera delivering another frame while finishCapture()
        every { faceDetector.analyze(frame, estimateAgeAndGender = true) } answers {
            assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
            viewModel.process(frame, frame)
            validFace
        }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame) // reaches the requested sample count and triggers finishCapture()

        assertThat(viewModel.userCaptures).hasSize(1)
        assertThat(viewModel.sortedQualifyingCaptures).hasSize(1)
        verify(exactly = 1) { faceDetector.analyze(frame) }
        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `manual - frame analysed while another frame finishes the capture is not added`() = runTest {
        // Queued background work keeps the finishing coroutine suspended while the phase is still CAPTURING
        viewModel = LiveFeedbackViewModel(
            resolveFaceBioSdkUseCase,
            configRepository,
            eventReporter,
            timeHelper,
            isUsingAutoCapture,
            getSpoofCheckConfiguration,
            testCaptureAttemptTracker,
            faceLightingCheck,
            StandardTestDispatcher(testScheduler),
            savedStateHandle,
        )
        // The second frame is still being analysed when the third one completes the capture
        every { faceDetector.analyze(frame) } returns getFace() andThenAnswer {
            viewModel.process(frame, frame)
            getFace()
        } andThen getFace()

        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)
        advanceUntilIdle()

        assertThat(viewModel.sortedQualifyingCaptures).hasSize(2)
        coVerify(exactly = 2) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `auto - does not start until start capture is pressed`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        // Guidance is suppressed before imaging starts in auto-capture.
        assertThat(viewModel.state.value.feedback).isEqualTo(LiveFeedbackState.Feedback.NONE)
    }

    @Test
    fun `auto - held off capture does not start`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.holdOffAutoCapture()
        viewModel.process(frame, frame)

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
    }

    @Test
    fun `auto - valid face after start begins CAPTURING and finishes after imaging duration`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace()
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame)

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)

        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        assertThat(states.map { it.phase })
            .containsAtLeast(
                LiveFeedbackState.Phase.CAPTURING,
                LiveFeedbackState.Phase.FINISHED,
            ).inOrder()
        coVerify { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `auto - frames arriving while finishing is still in progress are dropped, not appended`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        val validFace = getFace()
        every { faceDetector.analyze(frame) } returns validFace

        var elapsedMs = 0L
        every { timeHelper.now() } answers { Timestamp(elapsedMs) }

        // Simulate a frame arriving while finishCapture() is still running
        every { faceDetector.analyze(frame, estimateAgeAndGender = true) } answers {
            assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
            viewModel.process(frame, frame)
            validFace
        }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame) // begins CAPTURING at t=0

        elapsedMs = AUTO_CAPTURE_IMAGING_DURATION_MS + 1
        advanceTimeBy((AUTO_CAPTURE_IMAGING_DURATION_MS + 1).milliseconds) // fires the timeout job -> finishCapture()

        // Only the original sample was ever captured - the frame injected mid-finish was dropped.
        assertThat(viewModel.userCaptures).hasSize(1)
        verify(exactly = 1) { faceDetector.analyze(frame) }
    }

    @Test
    fun `auto - invalid faces map to the correct feedback`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returnsMany listOf(
            getFace(Rect(0, 0, 30, 30)), // too far
            getFace(Rect(0, 0, 80, 80)), // too close
            getFace(yaw = 45f), // off yaw
            getFace(roll = 45f), // off roll
            getFace(quality = 0f), // bad quality
            null, // no face
        )
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        repeat(6) {
            viewModel.process(frame, frame)
        }
        advanceUntilIdle()

        val feedbacks = states.map { it.feedback }
        assertThat(feedbacks).containsAtLeast(
            LiveFeedbackState.Feedback.NONE, // This may repeat multiple time so cannot do exact comparison
            LiveFeedbackState.Feedback.TOO_FAR,
            LiveFeedbackState.Feedback.TOO_CLOSE,
            LiveFeedbackState.Feedback.LOOK_STRAIGHT,
            LiveFeedbackState.Feedback.BAD_QUALITY,
            LiveFeedbackState.Feedback.NO_FACE,
        )
        coVerify(exactly = 0) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `auto - returns correct amount of valid faces after finishing`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returnsMany listOf(
            getFace(Rect(0, 0, 30, 30)), // too far
            getFace(quality = 0.95f), // good
            getFace(quality = 0f), // bad quality
            getFace(quality = 0.9f), // good, but will be replaced
            getFace(quality = 0.97f), // good
            null, // no face
        )
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.startCapture()
        repeat(7) {
            viewModel.process(frame, frame)
        }
        advanceUntilIdle()

        assertThat(viewModel.sortedQualifyingCaptures).hasSize(2)
        assertThat(viewModel.sortedQualifyingCaptures.map { it.face?.quality }).containsExactly(0.97f, 0.95f)
        coVerify(exactly = 2) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `auto - frame analysed while the capture is finishing is not added`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returnsMany listOf(
            getFace(quality = 0.8f),
            getFace(quality = 0.7f),
            getFace(quality = 0.99f), // would replace the worst capture if it was not dropped
        )
        // Reported from within finishCapture(), while the timeout job is still active and the phase is still CAPTURING
        every { eventReporter.addCaptureAttemptEvent(any()) } answers {
            viewModel.process(frame, frame)
            mockk()
        }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)
        advanceTimeBy((AUTO_CAPTURE_IMAGING_DURATION_MS + 1).milliseconds) // fires the timeout job -> finishCapture()
        advanceUntilIdle()

        verify(exactly = 3) { faceDetector.analyze(frame) }
        assertThat(viewModel.sortedQualifyingCaptures.map { it.face?.quality }).containsExactly(0.8f, 0.7f)
        coVerify(exactly = 2) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `spoof RECORDED finishes regardless of score`() = runTest {
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig()
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.9f)
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        assertThat(states.map { it.phase }).contains(LiveFeedbackState.Phase.VALIDATING)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.FINISHED)
        assertThat(viewModel.sortedQualifyingCaptures[0].spoofCheckResult?.score).isEqualTo(0.9f)
    }

    @Test
    fun `spoof ENFORCED passing finishes capture`() = runTest {
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig(FaceConfiguration.SpoofCheckMode.ENFORCED)
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.1f)

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.FINISHED)
    }

    @Test
    fun `spoof ENFORCED failing goes through VALIDATION_FAILED and resets to NOT_STARTED`() = runTest {
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig(FaceConfiguration.SpoofCheckMode.ENFORCED)
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.9f)
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        assertThat(states.map { it.phase }).contains(LiveFeedbackState.Phase.VALIDATION_FAILED)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        assertThat(viewModel.userCaptures).isEmpty()
        assertThat(viewModel.sortedQualifyingCaptures).isEmpty()
    }

    @Test
    fun `spoof ENFORCED failing max attempts finishes capture`() = runTest {
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig(FaceConfiguration.SpoofCheckMode.ENFORCED)
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.9f)

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)

        // Attempt 1
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)

        // Attempt 2 reaches maxAttempts
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.FINISHED)
    }

    @Test
    fun `auto - spoof ENFORCED failing resets finishing so the retry can capture and finish`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig(FaceConfiguration.SpoofCheckMode.ENFORCED)
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.9f)
        every { timeHelper.now() } answers { Timestamp(testScheduler.currentTime) }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)

        // Attempt 1 fails the spoof check and resets
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)

        // Attempt 2 reaches maxAttempts, so it must be captured and finish
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.FINISHED)
        assertThat(viewModel.sortedQualifyingCaptures).hasSize(1)
    }

    @Test
    fun `spoof ENFORCED failing retry reports an incrementing attempt number`() = runTest {
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig(FaceConfiguration.SpoofCheckMode.ENFORCED)
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.9f)
        val attemptNumbers = mutableListOf<Int>()
        coEvery {
            eventReporter.addCaptureEvents(any(), capture(attemptNumbers), any(), any(), any())
        } just runs

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)

        // Attempt 0 fails spoof check
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        // Attempt 1 (retry) reaches maxAttempts and finishes
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        assertThat(attemptNumbers).containsAtLeast(0, 1)
    }

    @Test
    fun `frames are skipped while validating and progress uses the validation tint`() = runTest {
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig()
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } answers {
            // A frame arriving mid-validation must not trigger another analysis.
            viewModel.process(frame, frame)
            assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.VALIDATING)
            assertThat(viewModel.state.value.progress.tint).isEqualTo(Progress.Tint.VALIDATION)
            SpoofCheckResult(score = 0.1f)
        }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        verify(exactly = 1) { faceDetector.analyze(frame) }
    }

    @Test
    fun `event saving - fallback capture event is saved only once across multiple valid pre-start frames`() = runTest {
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)

        // A single fallback event despite several valid frames, and no capture events yet.
        coVerify(exactly = 1) { eventReporter.addFallbackCaptureEvent(any(), any()) }
        coVerify(exactly = 0) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `event saving - single sample capture saves one capture event and the fallback`() = runTest {
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame) // fallback frame before start
        viewModel.startCapture()
        viewModel.process(frame, frame) // captured sample

        // 1 captured sample + 1 fallback capture.
        coVerify(exactly = 2) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { eventReporter.addFallbackCaptureEvent(any(), any()) }
    }

    @Test
    fun `event saving - captured samples are stored as non-fallback with one event per sample plus fallback`() = runTest {
        val validFace = getFace()
        every { faceDetector.analyze(frame) } returns validFace
        every { faceDetector.analyze(any(), estimateAgeAndGender = true) } returns null

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.process(frame, frame) // fallback frame before start
        viewModel.startCapture()
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)

        assertThat(viewModel.userCaptures).hasSize(2)
        assertThat(viewModel.userCaptures.none { it.isFallback }).isTrue()
        with(viewModel.sortedQualifyingCaptures) {
            assertThat(this).hasSize(2)
            assertThat(all { it.face == validFace }).isTrue()
            assertThat(none { it.isFallback }).isTrue()
        }
        // 2 captures + 1 fallback.
        coVerify(exactly = 3) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { eventReporter.addFallbackCaptureEvent(any(), any()) }
    }

    @Test
    fun `event saving - enriches only the final accepted captures with age and gender`() = runTest {
        val validFace = getFace()
        val enrichedFace = getFace().copy(age = 34f, gender = Face.Gender(0.2f, 0.8f))
        every { faceDetector.analyze(frame) } returns validFace
        every { faceDetector.analyze(any(), estimateAgeAndGender = true) } returns enrichedFace

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.RANK_ONE, 1)
        viewModel.process(frame, frame) // fallback frame before start
        viewModel.startCapture()
        viewModel.process(frame, frame) // captured sample -> finishes

        with(viewModel.sortedQualifyingCaptures) {
            assertThat(this).hasSize(1)
            assertThat(first().face?.age).isEqualTo(34f)
            assertThat(first().face?.gender).isEqualTo(Face.Gender(0.2f, 0.8f))
        }
        // Once for the captured sample and once for the fallback capture.
        verify(exactly = 2) { faceDetector.analyze(any(), estimateAgeAndGender = true) }
    }

    @Test
    fun `event saving - age and gender estimation runs during CAPTURING for every spoof-check retry`() = runTest {
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig(FaceConfiguration.SpoofCheckMode.ENFORCED)
        every { faceDetector.analyze(frame) } returns getFace()
        every { faceDetector.analyze(any(), estimateAgeAndGender = true) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.9f) // always fails

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)

        // Attempt 1 fails and gets discarded, but enrichment already ran while still CAPTURING,
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        // Once for the captured sample and once for the fallback capture.
        verify(exactly = 2) { faceDetector.analyze(any(), estimateAgeAndGender = true) }

        // Attempt 2 reaches maxAttempts and finishes despite still failing spoof check.
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.FINISHED)

        // Enrichment runs again for the second attempt's captures + fallback.
        verify(exactly = 4) { faceDetector.analyze(any(), estimateAgeAndGender = true) }
    }

    @Test
    fun `event saving - disabled spoof check never shows VALIDATING phase or the orange validation tint`() = runTest {
        // Default configuration from setUp() is SpoofCheckConfiguration.DISABLED.
        val validFace = getFace()
        every { faceDetector.analyze(frame) } returns validFace
        every { faceDetector.analyze(any(), estimateAgeAndGender = true) } returns validFace
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame) // fallback frame before start
        viewModel.startCapture()
        viewModel.process(frame, frame) // captured sample -> finishes
        advanceUntilIdle()

        assertThat(states.map { it.phase }).contains(LiveFeedbackState.Phase.FINISHED)
        // Age/gender enrichment must never trigger
        assertThat(states.map { it.phase }).doesNotContain(LiveFeedbackState.Phase.VALIDATING)
        assertThat(states.map { it.progress.tint }).doesNotContain(Progress.Tint.VALIDATION)
        coVerify(exactly = 0) { faceDetector.spoofCheck(any(), any()) }
    }

    @Test
    fun `event saving - falls back to the fallback capture when no captured sample qualifies`() = runTest {
        every { faceDetector.analyze(frame) } returnsMany listOf(
            getFace(), // valid fallback frame before start
            null, // invalid captured sample (no face)
        )

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame) // fallback frame
        viewModel.startCapture()
        viewModel.process(frame, frame) // invalid capture -> finishes

        with(viewModel.sortedQualifyingCaptures) {
            assertThat(this).hasSize(1)
            assertThat(first().isFallback).isTrue()
        }
        coVerify(exactly = 1) { eventReporter.addFallbackCaptureEvent(any(), any()) }
        // Invalid capture + fallback are both tracked for analytics.
        coVerify(exactly = 2) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `event saving - auto capture saves an event per stored sample plus the fallback`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame) // pre-start fallback frame (held off)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        // 1 stored sample + 1 fallback.
        coVerify(exactly = 2) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { eventReporter.addFallbackCaptureEvent(any(), any()) }
    }

    @Test
    fun `attempt event - auto capture emits one attempt event on finish with per-reason counts`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returnsMany listOf(
            getFace(Rect(0, 0, 30, 30)),
            getFace(yaw = 45f),
            getFace(),
        )

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        repeat(3) { viewModel.process(frame, frame) }
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        with(slot.captured.payload) {
            assertThat(attemptNb).isEqualTo(0)
            assertThat(bioSdk).isEqualTo("SIM_FACE")
            assertThat(totalFramesAnalysed).isEqualTo(3)
            assertThat(validFrameCount).isEqualTo(1)
            assertThat(timeToFirstValidMs).isNotNull()
            assertThat(rejectionStats.tooFar?.count).isEqualTo(1)
            assertThat(rejectionStats.offYaw?.count).isEqualTo(1)
            assertThat(rejectionStats.tooFar?.minValue).isWithin(0.001f).of(0.09f)
            assertThat(rejectionStats.offYaw?.minValue).isEqualTo(45f)
            assertThat(statusRuns.map { it.status })
                .containsExactly(
                    FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RunStatus.TOO_FAR,
                    FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RunStatus.OFF_YAW,
                    FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RunStatus.VALID,
                ).inOrder()
            assertThat(qualityAllFrames).isNotNull()
        }
    }

    @Test
    fun `attempt event - frames analysed before the capture button are not part of the attempt`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.RANK_ONE, 1)
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.totalFramesAnalysed).isEqualTo(1)
        assertThat(slot.captured.payload.bioSdk).isEqualTo("RANK_ONE")
    }

    @Test
    fun `attempt event - manual capture emits no attempt event`() = runTest {
        every { faceDetector.analyze(frame) } returns getFace()
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        // process() emits CAPTURING after finishCapture(), so check collected phases
        assertThat(states.map { it.phase }).contains(LiveFeedbackState.Phase.FINISHED)
        coVerify(atLeast = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any()) }
        verify(exactly = 0) { eventReporter.addCaptureAttemptEvent(any()) }
    }

    @Test
    fun `attempt event - leaving the screen with an attempt that never reached a valid frame emits it as abandoned`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace(Rect(0, 0, 30, 30))

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        repeat(4) { viewModel.process(frame, frame) }
        advanceUntilIdle()
        verify(exactly = 0) { eventReporter.addCaptureAttemptEvent(any()) }

        ViewModelStore().apply {
            put("vm", viewModel)
            clear()
        }

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        with(slot.captured.payload) {
            assertThat(totalFramesAnalysed).isEqualTo(4)
            assertThat(validFrameCount).isEqualTo(0)
            assertThat(timeToFirstValidMs).isNull()
            assertThat(rejectionStats.tooFar?.count).isEqualTo(4)
        }
    }

    @Test
    fun `attempt event - starting a new attempt flushes an unfinished one as abandoned`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace(Rect(0, 0, 30, 30))

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        viewModel.holdOffAutoCapture()
        viewModel.startCapture()

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.attemptNb).isEqualTo(0)
        assertThat(slot.captured.payload.totalFramesAnalysed).isEqualTo(1)
    }

    @Test
    fun `attempt event - a frame whose analysis started before the capture button is not part of the attempt`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        var calls = 0
        every { faceDetector.analyze(frame) } answers {
            if (calls++ == 0) viewModel.startCapture()
            getFace(Rect(0, 0, 30, 30))
        }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)
        ViewModelStore().apply {
            put("vm", viewModel)
            clear()
        }

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.totalFramesAnalysed).isEqualTo(1)
    }

    @Test
    fun `attempt event - a frame in flight when a new attempt starts is attributed to neither attempt`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        var calls = 0
        every { faceDetector.analyze(frame) } answers {
            if (calls++ == 1) {
                viewModel.holdOffAutoCapture()
                viewModel.startCapture()
            }
            getFace(Rect(0, 0, 30, 30))
        }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        viewModel.process(frame, frame)

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.attemptNb).isEqualTo(0)
        assertThat(slot.captured.payload.totalFramesAnalysed).isEqualTo(1)

        val persisted = AutoCaptureAttemptStats.restore(savedStateHandle[AutoCaptureAttemptRecorder.KEY_ATTEMPT_STATS]!!)!!
        assertThat(persisted.attemptNb).isEqualTo(1)
        assertThat(persisted.toEvent(Timestamp(0L)).payload.totalFramesAnalysed).isEqualTo(0)
    }

    @Test
    fun `attempt event - starting an attempt persists it before any frame is analysed`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()

        val persisted = AutoCaptureAttemptStats.restore(savedStateHandle[AutoCaptureAttemptRecorder.KEY_ATTEMPT_STATS]!!)
        assertThat(persisted?.attemptNb).isEqualTo(0)
    }

    @Test
    fun `attempt event - ends when imaging ends, not after spoof validation`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig()
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.1f)
        every { timeHelper.now() } answers { Timestamp(testScheduler.currentTime) }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        with(slot.captured.payload) {
            assertThat(endedAt).isEqualTo(Timestamp(AUTO_CAPTURE_IMAGING_DURATION_MS))
            assertThat(statusRuns.sumOf { it.durationMs }).isEqualTo(AUTO_CAPTURE_IMAGING_DURATION_MS)
        }
    }

    @Test
    fun `attempt event - a valid frame whose analysis started before the capture button does not start imaging`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        var calls = 0
        every { faceDetector.analyze(frame) } answers {
            if (calls++ == 0) viewModel.startCapture()
            getFace()
        }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)

        viewModel.process(frame, frame)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.totalFramesAnalysed).isEqualTo(1)
        assertThat(slot.captured.payload.validFrameCount).isEqualTo(1)
    }

    @Test
    fun `attempt event - leaving the screen during validation keeps the imaging end time`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig()
        every { faceDetector.analyze(frame) } returns getFace()
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.1f)
        every { timeHelper.now() } answers { Timestamp(testScheduler.currentTime) }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceTimeBy((AUTO_CAPTURE_IMAGING_DURATION_MS + 500).milliseconds)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.VALIDATING)
        ViewModelStore().apply {
            put("vm", viewModel)
            clear()
        }

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.endedAt).isEqualTo(Timestamp(AUTO_CAPTURE_IMAGING_DURATION_MS))
    }

    @Test
    fun `attempt event - pausing before imaging ends the attempt at the pause`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace(Rect(0, 0, 30, 30))
        var nowMs = 0L
        every { timeHelper.now() } answers { Timestamp(nowMs) }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        nowMs = 100
        viewModel.process(frame, frame)
        nowMs = 200
        viewModel.holdOffAutoCapture()

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.endedAt).isEqualTo(Timestamp(200))
        assertThat(
            slot.captured.payload.rejectionStats.tooFar
                ?.longestRunMs,
        ).isEqualTo(100)
        assertThat(savedStateHandle.contains(AutoCaptureAttemptRecorder.KEY_ATTEMPT_STATS)).isFalse()

        nowMs = 5_000
        viewModel.startCapture()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(any()) }
    }

    @Test
    fun `attempt event - an attempt persisted before process death is emitted when the view model is recreated`() = runTest {
        val persisted = AutoCaptureAttemptStats(
            attemptNb = 3,
            bioSdk = "RANK_ONE",
            startTime = Timestamp(10L),
        )
        val handle = SavedStateHandle(mapOf(AutoCaptureAttemptRecorder.KEY_ATTEMPT_STATS to persisted.snapshot()))

        LiveFeedbackViewModel(
            resolveFaceBioSdkUseCase,
            configRepository,
            eventReporter,
            timeHelper,
            isUsingAutoCapture,
            getSpoofCheckConfiguration,
            testCaptureAttemptTracker,
            faceLightingCheck,
            testCoroutineRule.testCoroutineDispatcher,
            handle,
        )

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addRecoveredCaptureAttemptEvent(capture(slot)) }
        verify(exactly = 0) { eventReporter.addCaptureAttemptEvent(any()) }
        assertThat(slot.captured.id).isEqualTo(persisted.toEvent(Timestamp(10L)).id)
        assertThat(slot.captured.payload.attemptNb).isEqualTo(3)
        assertThat(slot.captured.payload.createdAt).isEqualTo(Timestamp(10L))
        assertThat(handle.contains(AutoCaptureAttemptRecorder.KEY_ATTEMPT_STATS)).isFalse()
    }

    @Test
    fun `manual - too-dark hint replaces only the no-face feedback`() = runTest {
        every { faceLightingCheck.updateHint(any(), any()) } returns true
        every { faceDetector.analyze(frame) } returnsMany listOf(null, getFace(Rect(0, 0, 30, 30)), getFace())
        val states = collectStates()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        repeat(3) { viewModel.process(frame, frame) }

        assertThat(states.map { it.feedback }).containsExactly(
            LiveFeedbackState.Feedback.NONE,
            LiveFeedbackState.Feedback.TOO_DARK,
            LiveFeedbackState.Feedback.TOO_FAR,
            LiveFeedbackState.Feedback.VALID,
        )
    }

    @Test
    fun `lighting - measured on the face box before the frame is recycled`() = runTest {
        val face = getFace()
        every { faceDetector.analyze(frame) } returns face

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.process(frame, frame)

        verify { faceLightingCheck.measureIfDue(frame, face.relativeBoundingBox, any()) }
        verify { faceLightingCheck.updateHint(isNoFace = false, nowMs = any()) }
    }

    @Test
    fun `lighting - not measured in log mode with manual capture`() = runTest {
        every { faceLightingCheck.mode } returns FaceLightingConditionsAssessmentMode.LOG
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.process(frame, frame)

        verify(exactly = 0) { faceLightingCheck.measureIfDue(any(), any(), any()) }
    }

    @Test
    fun `lighting - uses time since boot when available`() = runTest {
        every { timeHelper.now() } returns Timestamp(ms = 5_000L, msSinceBoot = 70L)
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.process(frame, frame)

        verify { faceLightingCheck.measureIfDue(any(), any(), 70L) }
        verify { faceLightingCheck.updateHint(any(), 70L) }
    }

    @Test
    fun `lighting - not measured while capturing`() = runTest {
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.startCapture()
        viewModel.process(frame, frame)

        verify(exactly = 0) { faceLightingCheck.measureIfDue(any(), any(), any()) }
    }

    @Test
    fun `lighting - auto-capture held off resets the check and shows no hint`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns null

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.process(frame, frame)

        verify(exactly = 0) { faceLightingCheck.measureIfDue(any(), any(), any()) }
        verify(exactly = 0) { faceLightingCheck.updateHint(any(), any()) }
        verify { faceLightingCheck.reset() }
    }

    @Test
    fun `lighting - no hint while capturing`() = runTest {
        every { faceLightingCheck.updateHint(any(), any()) } returns true
        every { faceDetector.analyze(frame) } returns null
        val states = collectStates()

        viewModel.initCapture(ModalitySdkType.SIM_FACE, 2)
        viewModel.startCapture()
        viewModel.process(frame, frame)

        assertThat(states.last().feedback).isEqualTo(LiveFeedbackState.Feedback.NO_FACE)
        verify(exactly = 0) { faceLightingCheck.updateHint(any(), any()) }
        verify { faceLightingCheck.reset() }
    }

    @Test
    fun `attempt event - hint time stops when a face is found even while the hint is still debounced`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceLightingCheck.mode } returns FaceLightingConditionsAssessmentMode.HINT
        every { faceLightingCheck.updateHint(any(), any()) } returns true
        every { faceDetector.analyze(frame) } returnsMany listOf(null, getFace(Rect(0, 0, 30, 30)))
        var nowMs = 0L
        every { timeHelper.now() } answers { Timestamp(nowMs) }

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        nowMs = 100
        viewModel.process(frame, frame)
        nowMs = 300
        viewModel.process(frame, frame)
        nowMs = 400
        viewModel.holdOffAutoCapture()

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.lightingStats?.hintShownMs).isEqualTo(200)
    }

    @Test
    fun `attempt event - carries lighting stats when the lighting check runs`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceLightingCheck.mode } returns FaceLightingConditionsAssessmentMode.HINT
        every { faceLightingCheck.measureIfDue(any(), any(), any()) } returns
            FaceLightingCheck.Measurement(LightingStats(p5 = 2, median = 20, p95 = 40), isTooDark = true)
        every { faceLightingCheck.updateHint(any(), any()) } returns true
        every { faceDetector.analyze(frame) } returnsMany listOf(null, null, getFace())

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        repeat(3) { viewModel.process(frame, frame) }
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        with(slot.captured.payload.lightingStats!!) {
            assertThat(mode).isEqualTo(FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.LightingCheckMode.HINT)
            assertThat(framesMeasured).isEqualTo(3)
            assertThat(tooDarkFrameCount).isEqualTo(3)
            assertThat(noFaceWhileTooDarkCount).isEqualTo(2)
            assertThat(brightnessMedian).isEqualTo(20)
            assertThat(contrastMedian).isEqualTo(38)
        }
    }

    @Test
    fun `attempt event - no lighting stats when the lighting check is off`() = runTest {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        assertThat(slot.captured.payload.lightingStats).isNull()
    }

    @Test
    fun `quality relaxation - log mode reports the step reached and leaves capture unchanged`() = runTest {
        enableQualityRelaxation()
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.46f)

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 5_000)

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        assertThat(viewModel.state.value.feedback).isEqualTo(LiveFeedbackState.Feedback.BAD_QUALITY)
        viewModel.holdOffAutoCapture()
        with(attemptEvent().payload) {
            assertThat(qualityRelaxationMode).isEqualTo(QualityRelaxationMode.LOG)
            assertThat(effectiveQualityThreshold).isEqualTo(0.45f)
            assertThat(timeToFirstRelaxedValidMs).isEqualTo(4_000L)
            assertThat(validFrameCount).isEqualTo(0)
            assertThat(timeToFirstValidMs).isNull()
            assertThat(rejectionStats.badQuality?.count).isEqualTo(51)
        }
        coVerify(exactly = 0) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `quality relaxation - log mode captures at the configured threshold and reports it on the captures`() = runTest {
        enableQualityRelaxation()
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.46f)

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 5_000)
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.6f)
        processFrames(fromMs = 5_100, untilMs = 5_100)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), QUALITY_THRESHOLD, any(), true, QUALITY_THRESHOLD) }
        with(attemptEvent().payload) {
            assertThat(qualityRelaxationMode).isEqualTo(QualityRelaxationMode.LOG)
            assertThat(effectiveQualityThreshold).isEqualTo(0.45f)
            assertThat(timeToFirstRelaxedValidMs).isEqualTo(4_000L)
            assertThat(timeToFirstValidMs).isEqualTo(5_100L)
            assertThat(validFrameCount).isEqualTo(1)
        }
    }

    @Test
    fun `quality relaxation - nothing is reported when it is not configured`() = runTest {
        every { faceDetector.analyze(frame) } returns getFace()

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 0)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), isNull()) }
        with(attemptEvent().payload) {
            assertThat(qualityRelaxationMode).isNull()
            assertThat(effectiveQualityThreshold).isNull()
            assertThat(timeToFirstRelaxedValidMs).isNull()
        }
    }

    @Test
    fun `quality relaxation - off for a flow that is not listed`() = runTest {
        enableQualityRelaxation(flows = """["ENROL", "VERIFY"]""")

        assertThat(attemptReachingFirstStep(FlowType.IDENTIFY).payload.qualityRelaxationMode).isNull()
    }

    @Test
    fun `quality relaxation - runs for a listed flow`() = runTest {
        enableQualityRelaxation(flows = """["ENROL", "VERIFY"]""")

        assertThat(attemptReachingFirstStep(FlowType.VERIFY).payload.effectiveQualityThreshold).isEqualTo(0.45f)
    }

    @Test
    fun `quality relaxation - off for an unknown flow when flows are listed`() = runTest {
        enableQualityRelaxation(flows = """["ENROL", "IDENTIFY", "VERIFY"]""")

        assertThat(attemptReachingFirstStep(flowType = null).payload.qualityRelaxationMode).isNull()
    }

    @Test
    fun `quality relaxation - runs for an unknown flow when no flows are listed`() = runTest {
        enableQualityRelaxation()

        assertThat(attemptReachingFirstStep(flowType = null).payload.effectiveQualityThreshold).isEqualTo(0.45f)
    }

    @Test
    fun `quality relaxation - off when its configuration is not valid`() = runTest {
        // A step must be below the configured threshold
        enableQualityRelaxation(steps = """[{"afterMs": 4000, "threshold": 0.6}]""")

        with(attemptReachingFirstStep().payload) {
            assertThat(qualityRelaxationMode).isNull()
            assertThat(effectiveQualityThreshold).isNull()
        }
    }

    @Test
    fun `quality relaxation - on mode starts imaging at the step reached`() = runTest {
        enableQualityRelaxation(mode = "ON")
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.46f)

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 3_900)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        processFrames(fromMs = 4_000, untilMs = 4_100)

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
        assertThat(viewModel.state.value.feedback).isEqualTo(LiveFeedbackState.Feedback.VALID_CAPTURING)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        assertThat(viewModel.sortedQualifyingCaptures.map { it.face?.quality }).containsExactly(0.46f)
        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) {
            eventReporter.addCaptureEvents(match { it.hasValidStatus() }, any(), QUALITY_THRESHOLD, any(), true, 0.45f)
        }
        with(attemptEvent().payload) {
            assertThat(qualityRelaxationMode).isEqualTo(QualityRelaxationMode.ON)
            assertThat(effectiveQualityThreshold).isEqualTo(0.45f)
            assertThat(timeToFirstRelaxedValidMs).isEqualTo(4_000L)
            // The attempt is still judged against the configured threshold
            assertThat(validFrameCount).isEqualTo(0)
            assertThat(timeToFirstValidMs).isNull()
            assertThat(rejectionStats.badQuality?.count).isEqualTo(42)
            assertThat(statusRuns.map { it.status })
                .containsExactly(FaceCaptureAttemptEvent.FaceCaptureAttemptPayload.RunStatus.BAD_QUALITY)
        }
    }

    @Test
    fun `quality relaxation - on mode starts imaging with the best frame of the wait when a step it clears applies`() = runTest {
        enableQualityRelaxation(mode = "ON")
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.47f)

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 0)
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.1f)
        processFrames(fromMs = 100, untilMs = 3_900)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        processFrames(fromMs = 4_000, untilMs = 4_000)

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
        assertThat(viewModel.state.value.feedback).isEqualTo(LiveFeedbackState.Feedback.VALID)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)
        with(viewModel.sortedQualifyingCaptures.single()) {
            assertThat(face?.quality).isEqualTo(0.47f)
            assertThat(status).isEqualTo(FaceDetection.Status.VALID)
        }
        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), 0.45f) }
        assertThat(attemptEvent().payload.timeToFirstRelaxedValidMs).isEqualTo(4_000L)
    }

    @Test
    fun `quality relaxation - on mode keeps the threshold of the trigger for the whole imaging window`() = runTest {
        enableQualityRelaxation(
            mode = "ON",
            steps = """[{"afterMs": 1000, "threshold": 0.45}, {"afterMs": 2000, "threshold": 0.4}]""",
        )
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.3f)

        startAutoCapture(samplesToCapture = 2)
        processFrames(fromMs = 0, untilMs = 900)
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.46f)
        processFrames(fromMs = 1_000, untilMs = 1_000)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
        // Would pass the second step, which the dwell time would reach during imaging if it kept running
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.42f)
        processFrames(fromMs = 1_100, untilMs = 3_900)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        assertThat(viewModel.sortedQualifyingCaptures.map { it.face?.quality }).containsExactly(0.46f)
        assertThat(attemptEvent().payload.effectiveQualityThreshold).isEqualTo(0.45f)
    }

    @Test
    fun `quality relaxation - on mode reports the configured threshold when no step applied`() = runTest {
        enableQualityRelaxation(mode = "ON")
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.6f)

        startAutoCapture()
        processFrames(fromMs = 100, untilMs = 100)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), QUALITY_THRESHOLD) }
        with(attemptEvent().payload) {
            assertThat(qualityRelaxationMode).isEqualTo(QualityRelaxationMode.ON)
            assertThat(effectiveQualityThreshold).isEqualTo(QUALITY_THRESHOLD)
            assertThat(timeToFirstRelaxedValidMs).isEqualTo(100L)
            assertThat(timeToFirstValidMs).isEqualTo(100L)
        }
    }

    @Test
    fun `quality relaxation - on mode reports the fallback capture at the configured threshold`() = runTest {
        enableQualityRelaxation(mode = "ON")
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.6f)

        initAutoCapture()
        viewModel.process(frame, frame) // fallback capture, taken before the capture button
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.46f)
        viewModel.startCapture()
        processFrames(fromMs = 0, untilMs = 4_000)
        advanceTimeBy(AUTO_CAPTURE_IMAGING_DURATION_MS + 1)

        coVerify(exactly = 2) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), any()) }
        coVerify(exactly = 1) { eventReporter.addCaptureEvents(match { it.isFallback }, any(), any(), any(), any(), QUALITY_THRESHOLD) }
        coVerify(exactly = 1) { eventReporter.addCaptureEvents(match { !it.isFallback }, any(), any(), any(), any(), 0.45f) }
    }

    @Test
    fun `quality relaxation - on mode judges frames against the configured threshold while capture is paused`() = runTest {
        enableQualityRelaxation(mode = "ON")
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.44f)

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 5_000) // the first step is reached, but not passed
        viewModel.holdOffAutoCapture()
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.46f)
        processFrames(fromMs = 5_100, untilMs = 5_300)

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        verify(exactly = 0) { eventReporter.addFallbackCaptureEvent(any(), any()) }
        assertThat(attemptEvent().payload.effectiveQualityThreshold).isEqualTo(0.45f)
    }

    @Test
    fun `quality relaxation - on mode starts again from the configured threshold after a failed spoof check`() = runTest {
        enableQualityRelaxation(mode = "ON")
        every { getSpoofCheckConfiguration.invoke(any(), any()) } returns spoofConfig(FaceConfiguration.SpoofCheckMode.ENFORCED)
        coEvery { faceDetector.spoofCheck(any(), any()) } returns SpoofCheckResult(score = 0.9f)
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.46f)

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 4_000)
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.CAPTURING)
        advanceUntilIdle() // imaging ends, the spoof check fails and capture is reset
        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        coVerify(exactly = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), 0.45f) }

        processFrames(fromMs = 4_100, untilMs = 4_300) // before the capture button is pressed again
        viewModel.startCapture()
        processFrames(fromMs = 4_400, untilMs = 4_600)

        assertThat(viewModel.state.value.phase).isEqualTo(LiveFeedbackState.Phase.NOT_STARTED)
        verify(exactly = 0) { eventReporter.addFallbackCaptureEvent(any(), any()) }
    }

    @Test
    fun `quality relaxation - manual capture is not affected`() = runTest {
        enableQualityRelaxation()
        every { faceDetector.analyze(frame) } returns getFace()

        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, 1, FlowType.IDENTIFY)
        viewModel.startCapture()
        viewModel.process(frame, frame)
        advanceUntilIdle()

        coVerify(atLeast = 1) { eventReporter.addCaptureEvents(any(), any(), any(), any(), false, isNull()) }
        coVerify(exactly = 0) { eventReporter.addCaptureEvents(any(), any(), any(), any(), any(), isNull(inverse = true)) }
    }

    @Test
    fun `quality relaxation - frames that are too dark add no dwell time`() = runTest {
        enableQualityRelaxation()
        every { faceLightingCheck.isTooDark } returns true

        with(attemptReachingFirstStep().payload) {
            assertThat(effectiveQualityThreshold).isEqualTo(QUALITY_THRESHOLD)
            assertThat(timeToFirstRelaxedValidMs).isNull()
        }
    }

    @Test
    fun `quality relaxation - frames that fail geometry add no dwell time`() = runTest {
        enableQualityRelaxation()
        every { faceDetector.analyze(frame) } returns getFace(Rect(0, 0, 30, 30), quality = 0.46f) // too far

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 5_000)
        viewModel.holdOffAutoCapture()

        assertThat(attemptEvent().payload.effectiveQualityThreshold).isEqualTo(QUALITY_THRESHOLD)
    }

    @Test
    fun `quality relaxation - losing the face for long enough resets the dwell time`() = runTest {
        enableQualityRelaxation()
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.1f)

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 3_000)
        every { faceDetector.analyze(frame) } returns null
        processFrames(fromMs = 3_100, untilMs = 3_100 + QualityRelaxationTracker.NO_FACE_RESET_MS)
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.1f)
        processFrames(fromMs = 5_200, untilMs = 7_200)
        viewModel.holdOffAutoCapture()

        // Would be at the first step if the gap had only paused the dwell time
        assertThat(attemptEvent().payload.effectiveQualityThreshold).isEqualTo(QUALITY_THRESHOLD)
    }

    @Test
    fun `quality relaxation - dwell time restarts with each attempt`() = runTest {
        enableQualityRelaxation()
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.1f)

        startAutoCapture()
        processFrames(fromMs = 0, untilMs = 3_000)
        viewModel.holdOffAutoCapture()
        viewModel.startCapture()
        processFrames(fromMs = 3_100, untilMs = 6_100)
        viewModel.holdOffAutoCapture()

        val events = mutableListOf<FaceCaptureAttemptEvent>()
        verify(exactly = 2) { eventReporter.addCaptureAttemptEvent(capture(events)) }
        assertThat(events.map { it.payload.effectiveQualityThreshold }).containsExactly(QUALITY_THRESHOLD, QUALITY_THRESHOLD)
    }

    @Test
    fun `quality relaxation - dwell time is measured on the time since boot`() = runTest {
        enableQualityRelaxation()
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.1f)

        startAutoCapture()
        // The wall clock does not move
        (0L..5_000L step 100).forEach { bootMs ->
            every { timeHelper.now() } returns Timestamp(ms = 0L, msSinceBoot = bootMs)
            viewModel.process(frame, frame)
        }
        viewModel.holdOffAutoCapture()

        assertThat(attemptEvent().payload.effectiveQualityThreshold).isEqualTo(0.45f)
    }

    private fun enableQualityRelaxation(
        mode: String = "LOG",
        steps: String = """[{"afterMs": 4000, "threshold": 0.45}, {"afterMs": 8000, "threshold": 0.4}]""",
        flows: String? = null,
    ) {
        val flowsJson = flows?.let { ", \"flows\": $it" }.orEmpty()
        coEvery { configRepository.getProjectConfiguration().custom } returns mapOf(
            ExperimentalProjectConfiguration.FACE_AUTO_CAPTURE_QUALITY_RELAXATION to
                Json.parseToJsonElement("""{"mode": "$mode", "steps": $steps, "minFrames": 3$flowsJson}"""),
        )
    }

    /** Sets up auto-capture on a clock that only [processFrames] moves. */
    private suspend fun initAutoCapture(
        flowType: FlowType? = FlowType.IDENTIFY,
        samplesToCapture: Int = 1,
    ) {
        every { isUsingAutoCapture.invoke(any()) } returns true
        every { timeHelper.now() } answers { Timestamp(clockMs) }
        viewModel.initAutoCapture()
        viewModel.initCapture(ModalitySdkType.SIM_FACE, samplesToCapture, flowType)
    }

    /** Starts an auto-capture attempt at time 0. */
    private suspend fun startAutoCapture(
        flowType: FlowType? = FlowType.IDENTIFY,
        samplesToCapture: Int = 1,
    ) {
        initAutoCapture(flowType, samplesToCapture)
        viewModel.startCapture()
    }

    /** Analyses a frame every 100 ms. */
    private fun processFrames(
        fromMs: Long,
        untilMs: Long,
    ) = (fromMs..untilMs step 100).forEach {
        clockMs = it
        viewModel.process(frame, frame)
    }

    /** An attempt whose frames stay just below the configured threshold for long enough to reach the first step. */
    private suspend fun attemptReachingFirstStep(flowType: FlowType? = FlowType.IDENTIFY): FaceCaptureAttemptEvent {
        every { faceDetector.analyze(frame) } returns getFace(quality = 0.46f)
        startAutoCapture(flowType)
        processFrames(fromMs = 0, untilMs = 5_000)
        viewModel.holdOffAutoCapture()
        return attemptEvent()
    }

    private fun attemptEvent(): FaceCaptureAttemptEvent {
        val slot = slot<FaceCaptureAttemptEvent>()
        verify(exactly = 1) { eventReporter.addCaptureAttemptEvent(capture(slot)) }
        return slot.captured
    }

    private fun TestScope.collectStates(): List<LiveFeedbackState> {
        val states = mutableListOf<LiveFeedbackState>()
        backgroundScope.launch(testCoroutineRule.testCoroutineDispatcher) {
            viewModel.state.toList(states)
        }
        return states
    }

    private fun getFace(
        rect: Rect = Rect(0, 0, 60, 60),
        quality: Float = 1f,
        yaw: Float = 0f,
        roll: Float = 0f,
    ) = Face(100, 100, rect, yaw, roll, quality, Random.nextBytes(20), "format")

    private fun spoofConfig(mode: FaceConfiguration.SpoofCheckMode = FaceConfiguration.SpoofCheckMode.RECORDED): SpoofCheckConfiguration =
        SpoofCheckConfiguration(
            mode = mode,
            threshold = 0.5f,
            maxAttempts = 2,
            maxBitmapSize = 1500,
            validationUiDurationMs = 1000,
            validationErrorUiDurationMs = 1000,
        )

    companion object {
        private const val QUALITY_THRESHOLD = 0.5f
        private const val AUTO_CAPTURE_IMAGING_DURATION_MS = 3000L
    }
}
