package com.simprints.face.capture.screens.livefeedback

import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simprints.core.DispatcherBG
import com.simprints.core.domain.common.FlowType
import com.simprints.core.domain.permission.PermissionStatus
import com.simprints.core.tools.extensions.area
import com.simprints.core.tools.time.TimeHelper
import com.simprints.face.capture.models.FaceDetection
import com.simprints.face.capture.models.FaceTarget
import com.simprints.face.capture.models.SymmetricTarget
import com.simprints.face.capture.screens.CaptureAttemptTracker
import com.simprints.face.capture.usecases.GetSpoofCheckConfigurationUseCase
import com.simprints.face.capture.usecases.IsUsingAutoCaptureUseCase
import com.simprints.face.capture.usecases.SimpleCaptureEventReporter
import com.simprints.face.infra.basebiosdk.detection.Face
import com.simprints.face.infra.basebiosdk.detection.FaceDetector
import com.simprints.face.infra.biosdkresolver.ResolveFaceBioSdkUseCase
import com.simprints.infra.config.store.ConfigRepository
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_CAPTURE_MAX_AREA_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_CAPTURE_MAX_ROLL_DEGREES_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_CAPTURE_MAX_YAW_DEGREES_DEFAULT
import com.simprints.infra.config.store.models.ExperimentalProjectConfiguration.Companion.FACE_CAPTURE_MIN_AREA_DEFAULT
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation
import com.simprints.infra.config.store.models.FaceConfiguration.SpoofCheckConfiguration
import com.simprints.infra.config.store.models.FaceConfiguration.SpoofCheckMode
import com.simprints.infra.config.store.models.FaceLightingConditionsAssessmentMode
import com.simprints.infra.config.store.models.ModalitySdkType
import com.simprints.infra.config.store.models.experimental
import com.simprints.infra.logging.LoggingConstants.CrashReportTag.FACE_CAPTURE
import com.simprints.infra.logging.Simber
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTimedValue

@HiltViewModel
internal class LiveFeedbackViewModel @Inject constructor(
    private val resolveFaceBioSdk: ResolveFaceBioSdkUseCase,
    private val configRepository: ConfigRepository,
    private val eventReporter: SimpleCaptureEventReporter,
    private val timeHelper: TimeHelper,
    private val isUsingAutoCaptureUseCase: IsUsingAutoCaptureUseCase,
    private val getSpoofCheckConfiguration: GetSpoofCheckConfigurationUseCase,
    private val captureAttemptTracker: CaptureAttemptTracker,
    private val faceLightingCheck: FaceLightingCheck,
    @param:DispatcherBG private val bgDispatcher: CoroutineDispatcher,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var samplesToCapture: Int = 1
    private var qualityThreshold: Float = 0f

    @Volatile
    private var faceTarget = FaceTarget(
        SymmetricTarget(FACE_CAPTURE_MAX_YAW_DEGREES_DEFAULT),
        SymmetricTarget(FACE_CAPTURE_MAX_ROLL_DEGREES_DEFAULT),
        FACE_CAPTURE_MIN_AREA_DEFAULT..FACE_CAPTURE_MAX_AREA_DEFAULT,
    )
    private val fallbackCaptureEventStartTime = timeHelper.now()
    private var shouldSendFallbackCaptureEvent: AtomicBoolean = AtomicBoolean(true)
    private var fallbackCapture: FaceDetection? = null

    val userCaptures = mutableListOf<FaceDetection>()
    var sortedQualifyingCaptures = listOf<FaceDetection>()

    // Once set (under [capturesLock]) frames no longer touch the captures, so finishing can safely read them
    private val capturesLock = Any()
    private val isFinishing = AtomicBoolean(false)

    /**
     * The single source of truth for the whole screen.
     * The fragment renders this deterministically; all transitions funnel through [emit].
     */

    val state: StateFlow<LiveFeedbackState>
        field = MutableStateFlow(LiveFeedbackState.initial())
    val permissionActions: SharedFlow<PermissionAction>
        field = MutableSharedFlow<PermissionAction>(extraBufferCapacity = 1)

    var isAutoCapture: Boolean = false
    private var spoofCheckConfig: SpoofCheckConfiguration = SpoofCheckConfiguration.DISABLED
    private var spoofCheckCount: Int = 0

    private var captureImagingStartTime: Long = 0
    private var validationStartTime: Long = 0
    var isAutoCaptureHeldOff = true
        private set
    private var autoCaptureImagingTimeoutJob: Job? = null
    private var autoCaptureImagingDurationMillis: Long = FACE_AUTO_CAPTURE_IMAGING_DURATION_MILLIS_DEFAULT
    private lateinit var faceDetector: FaceDetector
    private var hasAutoRequestedPermission = false

    private val attemptRecorder = AutoCaptureAttemptRecorder(savedStateHandle, eventReporter, timeHelper, viewModelScope)
    private val qualityRelaxation = QualityRelaxationTracker()

    // Quality threshold the captures of the attempt are judged against, set when imaging starts and in force
    // for the whole imaging window. Null when quality relaxation does not run for the attempt.
    @Volatile
    private var imagingQualityThreshold: Float? = null

    private val phase: LiveFeedbackState.Phase
        get() = state.value.phase

    private fun emit(
        phase: LiveFeedbackState.Phase = state.value.phase,
        feedback: LiveFeedbackState.Feedback = state.value.feedback,
        permissionStatus: PermissionStatus = state.value.permissionStatus,
        detectionForTint: FaceDetection? = null,
        result: List<FaceDetection> = state.value.result,
    ) {
        state.update { currentState ->
            currentState.copy(
                phase = phase,
                feedback = feedback,
                isAutoCapture = isAutoCapture,
                permissionStatus = permissionStatus,
                progress = computeProgress(phase, detectionForTint),
                result = result,
            )
        }
    }

    suspend fun initAutoCapture() {
        val config = configRepository.getProjectConfiguration()
        isAutoCapture = isUsingAutoCaptureUseCase(config)
        if (isAutoCapture) {
            // Await until capture button is pressed
            holdOffAutoCapture()
        }
        emit() // Reset UI state with correct auto-capture value
    }

    fun onScreenResumed(permissionStatus: PermissionStatus) {
        emit(permissionStatus = permissionStatus)
        if (permissionStatus == PermissionStatus.Granted) {
            hasAutoRequestedPermission = false
            return
        }
        if (permissionStatus == PermissionStatus.Denied && !hasAutoRequestedPermission) {
            hasAutoRequestedPermission = true
            permissionActions.tryEmit(PermissionAction.RequestCameraPermission)
        }
    }

    fun onPermissionResult(permissionStatus: PermissionStatus) {
        emit(permissionStatus = permissionStatus)
        if (permissionStatus == PermissionStatus.Granted) {
            hasAutoRequestedPermission = false
        }
    }

    fun onPermissionButtonClicked() {
        when (state.value.permissionStatus) {
            PermissionStatus.DeniedNeverAskAgain -> permissionActions.tryEmit(PermissionAction.OpenAppSettings)
            PermissionStatus.Granted -> Unit
            PermissionStatus.Denied -> permissionActions.tryEmit(PermissionAction.RequestCameraPermission)
        }
    }

    /** @param flowType null when the flow is not known */
    fun initCapture(
        bioSdk: ModalitySdkType,
        samplesToCapture: Int,
        flowType: FlowType? = null,
    ) {
        Simber.i("Initialise face detection", tag = FACE_CAPTURE)
        this.samplesToCapture = samplesToCapture
        attemptRecorder.setBioSdk(bioSdk)
        viewModelScope.launch {
            faceDetector = resolveFaceBioSdk(bioSdk).detector

            val config = configRepository.getProjectConfiguration()
            spoofCheckConfig = getSpoofCheckConfiguration(config, bioSdk)
            qualityThreshold = config.face?.getSdkConfiguration(bioSdk)?.qualityThreshold ?: 0f
            val experimentalConfig = config.experimental()
            autoCaptureImagingDurationMillis = experimentalConfig.faceAutoCaptureImagingDurationMillis
            faceTarget = FaceTarget(
                SymmetricTarget(experimentalConfig.faceCaptureMaxYawDegrees),
                SymmetricTarget(experimentalConfig.faceCaptureMaxRollDegrees),
                experimentalConfig.faceCaptureAcceptedAreaRange,
            )
            faceLightingCheck.configure(experimentalConfig)
            attemptRecorder.setLightingMode(faceLightingCheck.mode)
            val relaxation = getQualityRelaxation(experimentalConfig, flowType)
            // Recorder first: a frame analysed in between could otherwise trigger the tracker while the recorder drops it
            attemptRecorder.setQualityRelaxation(relaxation?.mode, qualityThreshold)
            qualityRelaxation.configure(relaxation, qualityThreshold)
        }
    }

    /** Null when quality relaxation is off, not valid or does not cover the flow. */
    private fun getQualityRelaxation(
        experimentalConfig: ExperimentalProjectConfiguration,
        flowType: FlowType?,
    ): FaceAutoCaptureQualityRelaxation? = when (val result = experimentalConfig.faceAutoCaptureQualityRelaxation(qualityThreshold)) {
        FaceAutoCaptureQualityRelaxation.ParseResult.Off -> null

        is FaceAutoCaptureQualityRelaxation.ParseResult.Invalid -> {
            Simber.i("Quality relaxation is off, its configuration is not valid: ${result.reason}", tag = FACE_CAPTURE)
            null
        }

        is FaceAutoCaptureQualityRelaxation.ParseResult.Valid -> result.config.takeIf { it.appliesTo(flowType) }
    }

    fun holdOffAutoCapture() {
        if (isAutoCapture) {
            if (phase != LiveFeedbackState.Phase.NOT_STARTED) {
                return // too late - imaging has already started
            }
            isAutoCaptureHeldOff = true
            // End the attempt at the pause so paused time is not counted as a rejection
            attemptRecorder.finish()
            qualityRelaxation.stopAttempt()
            emit(phase = LiveFeedbackState.Phase.NOT_STARTED, feedback = LiveFeedbackState.Feedback.NONE) // reset view
        }
    }

    fun startCapture() {
        // Single path for every new capture attempt
        captureAttemptTracker.onNewCaptureAttemptStarted()
        if (isAutoCapture) {
            // Before the attempt, so that every frame of the attempt finds the relaxation started
            qualityRelaxation.startAttempt(captureAttemptTracker.attemptNumber)
            attemptRecorder.start(captureAttemptTracker.attemptNumber)
            isAutoCaptureHeldOff = false
        } else {
            emit(phase = LiveFeedbackState.Phase.CAPTURING)
        }
    }

    /**
     * Evaluates existing state to determine if the capture session is logically finished
     */
    private fun isCaptureComplete(): Boolean {
        if (phase != LiveFeedbackState.Phase.CAPTURING) return false

        return if (isAutoCapture) {
            // Auto mode finishes when the imaging duration expires
            (timeHelper.now().ms - captureImagingStartTime) >= autoCaptureImagingDurationMillis
        } else {
            // Manual mode finishes when the requested sample count is met
            userCaptures.size >= samplesToCapture
        }
    }

    /**
     * Processes the image. Called on the CameraX analyzer executor (off the main thread).
     */
    fun process(
        originalBitmap: Bitmap,
        croppedBitmap: Bitmap,
    ) {
        // Drop frames if capture is complete to avoid race conditions.
        if (isCaptureComplete()) {
            originalBitmap.recycle()
            croppedBitmap.recycle()
            return
        }
        // Skip processing and only update progress bar while spoof check is running
        if (phase == LiveFeedbackState.Phase.VALIDATING) {
            emit(phase = LiveFeedbackState.Phase.VALIDATING)
            originalBitmap.recycle()
            croppedBitmap.recycle()
            return
        } else if (phase == LiveFeedbackState.Phase.VALIDATION_FAILED) {
            originalBitmap.recycle()
            croppedBitmap.recycle()
            return
        }

        val attempt = attemptRecorder.activeAttempt
        val captureStartTime = timeHelper.now()
        val targetFrameWidth = croppedBitmap.width
        val targetFrameHeight = croppedBitmap.height
        val potentialFace = faceDetector.analyze(croppedBitmap)
        // Monotonic time, so a wall clock correction cannot stall the lighting check or the quality relaxation
        val frameNowMs = captureStartTime.msSinceBoot ?: captureStartTime.ms
        // Measure before getFaceDetectionFromPotentialFace, which recycles the frame when there is no face
        val lighting = measureLightingIfDue(croppedBitmap, potentialFace, frameNowMs)

        // Judged against the configured quality threshold
        val detection = getFaceDetectionFromPotentialFace(originalBitmap, croppedBitmap, potentialFace)
        detection.detectionStartTime = captureStartTime
        detection.detectionEndTime = timeHelper.now()

        // Read once so frame recording and the imaging-start decision agree
        val isHeldOff = isAutoCaptureHeldOff
        val isCurrentAttempt = attempt === attemptRecorder.activeAttempt
        val isLightingHintShown = updateLightingHint(detection, isHeldOff, frameNowMs)
        var relaxation: QualityRelaxationTracker.Decision? = null
        if (isAutoCapture && !isHeldOff && isCurrentAttempt && attempt != null) {
            relaxation = qualityRelaxation.onFrame(attempt.attemptNb, detection.toRelaxationFrame(), frameNowMs)
            // The attempt is reported against the configured threshold whatever threshold is in force
            attemptRecorder.record(
                attempt = attempt,
                faceDetection = detection,
                frameTime = captureStartTime,
                frameWidth = targetFrameWidth,
                frameHeight = targetFrameHeight,
                lighting = lighting,
                isLightingHintShown = isLightingHintShown,
                relaxation = relaxation,
            )
        }
        // What capture makes of the frame: only frames of the attempt are judged against a relaxed threshold
        val faceDetection = relaxation?.let { detection.judgedAgainst(it.enforcedThreshold) } ?: detection

        var newPhase = phase
        var feedback = state.value.feedback

        if (isAutoCapture) {
            if (!isHeldOff) {
                feedback = faceDetection.status.toFeedback(isLightingHintShown)
                if (
                    (faceDetection.status == FaceDetection.Status.VALID || relaxation?.promotedFrame != null) &&
                    phase == LiveFeedbackState.Phase.NOT_STARTED &&
                    isCurrentAttempt
                ) {
                    newPhase = LiveFeedbackState.Phase.CAPTURING
                    captureImagingStartTime = captureStartTime.ms
                    imagingQualityThreshold = relaxation?.enforcedThreshold
                    // Imaging starts with the kept frame, so show it as valid even though this frame is not
                    if (relaxation?.promotedFrame != null) feedback = LiveFeedbackState.Feedback.VALID
                    autoCaptureImagingTimeoutJob = viewModelScope.launch {
                        delay(autoCaptureImagingDurationMillis)
                        finishCapture(captureAttemptTracker.attemptNumber)
                    }
                }
            }
        } else {
            feedback = if (fallbackCapture != null && faceDetection.status == FaceDetection.Status.BAD_QUALITY) {
                // In some environment it might be difficult to maintain the image quality for long enough to press capture button,
                // therefore once we have at least one good quality fallback capture, the user can ignore the "bad_quality" state
                // and proceed with capture as long as the face is in the correct position.
                LiveFeedbackState.Feedback.VALID
            } else {
                faceDetection.status.toFeedback(isLightingHintShown)
            }
        }

        synchronized(capturesLock) {
            // Capture finished while this frame was analysed
            if (isFinishing.get()) return
            when (newPhase) {
                // The fallback capture is never taken at a relaxed threshold
                LiveFeedbackState.Phase.NOT_STARTED -> updateFallbackCaptureIfValid(detection)
                LiveFeedbackState.Phase.CAPTURING -> {
                    if (isAutoCapture) {
                        // The best frame of the wait is the first candidate, then frames are ranked by quality as usual
                        relaxation?.promotedFrame?.let { updateUserCapturesWith(it) }
                        if (isQualifying(faceDetection)) {
                            updateUserCapturesWith(faceDetection)
                        }
                    } else {
                        userCaptures.add(faceDetection)
                        if (userCaptures.size == samplesToCapture) {
                            finishCapture(captureAttemptTracker.attemptNumber)
                        }
                    }
                }

                else -> { // no-op
                }
            }
        }

        emit(phase = newPhase, feedback = feedback, detectionForTint = faceDetection)
    }

    /**
     * Skipped while capturing or validating, and while auto-capture is held off, to keep frame processing fast.
     */
    private fun measureLightingIfDue(
        croppedBitmap: Bitmap,
        potentialFace: Face?,
        nowMs: Long,
    ): FaceLightingCheck.Measurement? {
        if (phase != LiveFeedbackState.Phase.NOT_STARTED || (isAutoCapture && isAutoCaptureHeldOff)) return null
        // Lighting stats are only recorded for auto-capture attempts, so log mode has nothing to do in manual capture
        if (!isAutoCapture && faceLightingCheck.mode == FaceLightingConditionsAssessmentMode.LOG) return null
        return faceLightingCheck.measureIfDue(croppedBitmap, potentialFace?.relativeBoundingBox, nowMs)
    }

    private fun FaceDetection.toRelaxationFrame(): QualityRelaxationTracker.Frame = when (status) {
        FaceDetection.Status.NOFACE -> QualityRelaxationTracker.Frame.NoFace

        FaceDetection.Status.TOOFAR,
        FaceDetection.Status.TOOCLOSE,
        FaceDetection.Status.OFFYAW,
        FaceDetection.Status.OFFROLL,
        -> QualityRelaxationTracker.Frame.OffTarget

        FaceDetection.Status.BAD_QUALITY,
        FaceDetection.Status.VALID,
        FaceDetection.Status.VALID_CAPTURING,
        -> QualityRelaxationTracker.Frame.OnTarget(
            quality = face?.quality ?: 0f,
            isTooDark = faceLightingCheck.isTooDark,
            detection = this,
        )
    }

    /** A well positioned frame that only its quality holds back passes once it clears [threshold]. */
    private fun FaceDetection.judgedAgainst(threshold: Float): FaceDetection {
        val quality = face?.quality ?: return this
        if (status != FaceDetection.Status.BAD_QUALITY || quality < threshold) return this
        val isCapturing = phase == LiveFeedbackState.Phase.CAPTURING
        return copy(status = if (isCapturing) FaceDetection.Status.VALID_CAPTURING else FaceDetection.Status.VALID)
    }

    private fun updateLightingHint(
        faceDetection: FaceDetection,
        isHeldOff: Boolean,
        nowMs: Long,
    ): Boolean {
        // Measurements stop outside NOT_STARTED, so a cached result must not drive the hint there
        if (phase != LiveFeedbackState.Phase.NOT_STARTED || (isAutoCapture && isHeldOff)) {
            faceLightingCheck.reset()
            return false
        }
        val isNoFace = faceDetection.status == FaceDetection.Status.NOFACE
        // Keep the debouncer updated on every frame, but the hint is only visible in place of the no-face message
        return faceLightingCheck.updateHint(isNoFace = isNoFace, nowMs = nowMs) && isNoFace
    }

    private fun computeProgress(
        phase: LiveFeedbackState.Phase,
        detection: FaceDetection?,
    ): Progress = Progress(
        value = normalizedProgress(phase),
        tint = when {
            phase == LiveFeedbackState.Phase.VALIDATING -> Progress.Tint.VALIDATION
            detection?.status == FaceDetection.Status.VALID_CAPTURING -> Progress.Tint.VALID
            else -> Progress.Tint.DEFAULT
        },
        visible = phase == LiveFeedbackState.Phase.CAPTURING || phase == LiveFeedbackState.Phase.VALIDATING,
    )

    private fun normalizedProgress(phase: LiveFeedbackState.Phase): Float = when {
        phase == LiveFeedbackState.Phase.VALIDATING ->
            ((timeHelper.now().ms - validationStartTime).toFloat() / spoofCheckConfig.validationUiDurationMs).coerceIn(0f, 1f)

        isAutoCapture ->
            ((timeHelper.now().ms - captureImagingStartTime).toFloat() / autoCaptureImagingDurationMillis).coerceIn(0f, 1f)

        else -> userCaptures.size.toFloat() / samplesToCapture
    }

    private fun isQualifying(faceDetection: FaceDetection): Boolean {
        if (autoCaptureImagingTimeoutJob?.isActive != true) {
            return false
        }
        if (!faceDetection.hasValidStatus()) {
            return false
        }
        val betterPreviousCaptureCount = userCaptures.count { previousCapture ->
            (previousCapture.face?.quality ?: -1f) > (faceDetection.face?.quality ?: -1f)
        }
        return betterPreviousCaptureCount < samplesToCapture
    }

    private fun updateUserCapturesWith(faceDetection: FaceDetection) {
        if (userCaptures.count() == samplesToCapture) {
            userCaptures.indices
                .minByOrNull { index ->
                    userCaptures[index].face?.quality ?: -1f
                }?.takeIf { it >= 0 }
                ?.let { worseQualityCaptureIndex ->
                    userCaptures[worseQualityCaptureIndex] = faceDetection
                }
        } else {
            userCaptures.add(faceDetection)
        }
    }

    /**
     * If any of the user captures are good, use them. If not, use the fallback capture.
     */
    private fun finishCapture(attemptNumber: Int) {
        synchronized(capturesLock) {
            if (!isFinishing.compareAndSet(false, true)) return
        }
        Simber.i("Finish capture", tag = FACE_CAPTURE)
        attemptRecorder.finish()
        viewModelScope.launch {
            enrichCapturesWithAgeAndGender()
            if (spoofCheckConfig.mode == SpoofCheckMode.DISABLED) {
                sendEventsAndFinish(attemptNumber)
            } else {
                runSpoofChecksOnCaptures()

                if (spoofCheckConfig.mode == SpoofCheckMode.RECORDED) {
                    sendEventsAndFinish(attemptNumber)
                } else {
                    val spoofCheckPassed = userCaptures.map { it.spoofCheckResult }.all {
                        Simber.i("Spoof check result for capture: $it", tag = FACE_CAPTURE)
                        it != null && it.skipReason == null && spoofCheckConfig.threshold > it.score
                    }

                    Simber.i("Spoof check passed: $spoofCheckPassed (check count: $spoofCheckCount)", tag = FACE_CAPTURE)
                    // Only attempt up to configured amount of times to prevent hard-blocking user
                    if (spoofCheckCount >= spoofCheckConfig.maxAttempts || spoofCheckPassed) {
                        sendEventsAndFinish(attemptNumber)
                    } else {
                        showValidationErrorAndReset()
                    }
                }
            }
        }
    }

    private suspend fun sendEventsAndFinish(attemptNumber: Int) {
        sortedQualifyingCaptures = userCaptures
            .filter { isAutoCapture || it.hasValidStatus() } // Auto-capture images are pre-qualified
            .sortedByDescending { it.face?.quality }
            .ifEmpty { listOfNotNull(fallbackCapture) }

        sendCaptureEvents(attemptNumber)
        emit(phase = LiveFeedbackState.Phase.FINISHED, result = sortedQualifyingCaptures)
    }

    private suspend fun runSpoofChecksOnCaptures() = withContext(bgDispatcher) {
        spoofCheckCount++
        validationStartTime = timeHelper.now().ms
        emit(phase = LiveFeedbackState.Phase.VALIDATING)

        val duration = measureTimedValue {
            for ((index, bitmap) in userCaptures.map { it.original }.withIndex()) {
                val result = faceDetector.spoofCheck(bitmap, spoofCheckConfig.maxBitmapSize)
                Simber.i("Spoof result: $result", tag = FACE_CAPTURE)
                userCaptures[index].spoofCheckResult = result
            }
        }

        // Show the UI for at least a moment for it to register with the user
        val delay = maxOf(spoofCheckConfig.validationUiDurationMs - duration.duration.inWholeMilliseconds, 0)
        Simber.i("Spoof check performed in ${duration.duration}, waiting for ${delay}ms", tag = FACE_CAPTURE)
        if (delay > 0) delay(delay.milliseconds)
    }

    private suspend fun showValidationErrorAndReset() {
        emit(phase = LiveFeedbackState.Phase.VALIDATION_FAILED)
        val duration = measureTimedValue {
            // Still track the capture attempt events for analytics and troubleshooting
            sendCaptureEvents(captureAttemptTracker.attemptNumber)

            userCaptures.forEach {
                it.original.recycle()
                it.bitmap.recycle()
            }
            userCaptures.clear()
            fallbackCapture?.original?.recycle()
            fallbackCapture?.bitmap?.recycle()
            fallbackCapture = null

            // Reset state
            isAutoCaptureHeldOff = true
            sortedQualifyingCaptures = emptyList()
        }
        val delay = maxOf(spoofCheckConfig.validationErrorUiDurationMs - duration.duration.inWholeMilliseconds, 0)
        Simber.i("Captures tracked in ${duration.duration}, waiting for ${delay}ms", tag = FACE_CAPTURE)
        if (delay > 0) delay(delay.milliseconds)

        isFinishing.set(false)
        emit(phase = LiveFeedbackState.Phase.NOT_STARTED, feedback = LiveFeedbackState.Feedback.NONE, result = emptyList())
    }

    private fun getFaceDetectionFromPotentialFace(
        original: Bitmap,
        bitmap: Bitmap,
        potentialFace: Face?,
    ): FaceDetection = if (potentialFace == null) {
        original.recycle()
        bitmap.recycle()
        FaceDetection(
            original = original,
            bitmap = bitmap,
            face = null,
            status = FaceDetection.Status.NOFACE,
            detectionStartTime = timeHelper.now(),
            detectionEndTime = timeHelper.now(),
        )
    } else {
        getFaceDetection(original, bitmap, potentialFace)
    }

    private fun getFaceDetection(
        original: Bitmap,
        bitmap: Bitmap,
        potentialFace: Face,
    ): FaceDetection {
        val areaOccupied = potentialFace.relativeBoundingBox.area()
        val status = when {
            areaOccupied < faceTarget.areaRange.start -> FaceDetection.Status.TOOFAR
            areaOccupied > faceTarget.areaRange.endInclusive -> FaceDetection.Status.TOOCLOSE
            potentialFace.yaw !in faceTarget.yawTarget -> FaceDetection.Status.OFFYAW
            potentialFace.roll !in faceTarget.rollTarget -> FaceDetection.Status.OFFROLL
            potentialFace.quality < qualityThreshold -> FaceDetection.Status.BAD_QUALITY
            phase == LiveFeedbackState.Phase.CAPTURING -> FaceDetection.Status.VALID_CAPTURING
            else -> FaceDetection.Status.VALID
        }

        return FaceDetection(
            original = original,
            bitmap = bitmap,
            face = potentialFace,
            status = status,
            detectionStartTime = timeHelper.now(),
            detectionEndTime = timeHelper.now(),
        )
    }

    /**
     * While the user has not started the capture flow, we save fallback images. If the capture doesn't
     * get any good images, at least one good image will be saved
     */
    private fun updateFallbackCaptureIfValid(faceDetection: FaceDetection) {
        val fallbackQuality = fallbackCapture?.face?.quality ?: -1f // To ensure that detection is better with defaults
        val detectionQuality = faceDetection.face?.quality ?: 0f

        if (faceDetection.hasValidStatus() && detectionQuality >= fallbackQuality) {
            Simber.i("Fallback capture updated", tag = FACE_CAPTURE)
            fallbackCapture = faceDetection.apply { isFallback = true }
            createFirstFallbackCaptureEvent(faceDetection)
        }
    }

    /**
     * Send a fallback capture event only once
     */
    private fun createFirstFallbackCaptureEvent(faceDetection: FaceDetection) {
        if (shouldSendFallbackCaptureEvent.getAndSet(false)) {
            eventReporter.addFallbackCaptureEvent(
                fallbackCaptureEventStartTime,
                faceDetection.detectionEndTime,
            )
        }
    }

    /**
     * Since events are saved in a blocking way in [SimpleCaptureEventReporter.addCaptureEvents],
     * this method fans the writes out as parallel jobs on the background dispatcher so that
     * neither the main thread nor the camera pipeline is blocked.
     */
    private suspend fun sendCaptureEvents(attemptNumber: Int) = withContext(bgDispatcher) {
        userCaptures
            .map { async { sendCaptureEvent(it, attemptNumber) } }
            .plus(async { sendCaptureEvent(fallbackCapture, attemptNumber) })
            .awaitAll()
    }

    private suspend fun enrichCapturesWithAgeAndGender() = withContext(bgDispatcher) {
        userCaptures.forEachIndexed { index, faceDetection ->
            userCaptures[index] = enrichWithAgeAndGender(faceDetection) ?: faceDetection
        }
        fallbackCapture = enrichWithAgeAndGender(fallbackCapture)
    }

    private fun enrichWithAgeAndGender(faceDetection: FaceDetection?): FaceDetection? {
        val face = faceDetection?.face ?: return faceDetection
        val ageAndGender = faceDetector.analyze(faceDetection.bitmap, estimateAgeAndGender = true) ?: return faceDetection
        return faceDetection.copy(face = face.copy(age = ageAndGender.age, gender = ageAndGender.gender))
    }

    private suspend fun sendCaptureEvent(
        faceDetection: FaceDetection?,
        attemptNumber: Int,
    ) {
        if (faceDetection == null) return
        eventReporter.addCaptureEvents(
            faceDetection,
            attemptNumber,
            qualityThreshold,
            spoofCheckConfig,
            isAutoCapture = isAutoCapture,
            // The fallback capture is taken before the attempt, at the configured threshold
            effectiveQualityThreshold = imagingQualityThreshold?.let { if (faceDetection.isFallback) qualityThreshold else it },
        )
    }

    override fun onCleared() {
        attemptRecorder.finish()
        super.onCleared()
    }

    companion object {
        private const val VALID_ROLL_DELTA = 15f
        private const val VALID_YAW_DELTA = 30f
    }

    enum class PermissionAction {
        RequestCameraPermission,
        OpenAppSettings,
    }
}
