package com.simprints.face.capture.screens.livefeedback

import com.simprints.face.capture.models.FaceDetection
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation.Mode

/**
 * Staged relaxation of the auto-capture quality threshold.
 *
 * In poor light or on a weak camera a well positioned face can stay below the quality threshold for a
 * whole attempt, so imaging never starts. While that lasts, dwell time builds up and the threshold
 * drops through the configured steps, down to the last one. Imaging then starts at the step reached,
 * which stays in force for the whole imaging window.
 *
 * Dwell time only counts frames that are well positioned, below the configured threshold and not too dark.
 * Other frames pause it, and losing the face for [NO_FACE_RESET_MS] resets it.
 * Any frame without a well positioned face forgets the best frame of the wait, as the face may no longer be the same.
 *
 * In log mode nothing changes for capture: the tracker only reports what would have happened.
 */
internal class QualityRelaxationTracker {
    private var settings: Settings? = null
    private var attemptNb: Int? = null

    private var dwellMs = 0L
    private var badQualityFrames = 0
    private var lastCountedMs: Long? = null
    private var noFaceSinceMs: Long? = null
    private var step = 0

    // Best frame of the wait so far. The frame itself is only kept when the relaxation is applied, where it can start imaging.
    private var bestQuality: Float? = null
    private var bestFrame: FaceDetection? = null

    // Set on the frame that starts imaging, or would have in log mode, and kept until the attempt ends
    private var frozenDecision: Decision? = null

    /** @param config null when the relaxation is off */
    @Synchronized
    fun configure(
        config: FaceAutoCaptureQualityRelaxation?,
        qualityThreshold: Float,
    ) {
        val newSettings = config?.let { Settings(it, qualityThreshold) }
        if (newSettings == settings) return
        settings = newSettings
        // The step reached may not exist in the new steps
        resetDwell()
    }

    /** Frames of any other attempt are ignored from now on. */
    @Synchronized
    fun startAttempt(attemptNb: Int) {
        this.attemptNb = attemptNb
        frozenDecision = null
        noFaceSinceMs = null
        resetDwell()
    }

    /** Frames are ignored until the next attempt, and the kept frame is released. */
    @Synchronized
    fun stopAttempt() {
        attemptNb = null
        resetDwell()
    }

    /**
     * Call once per frame of an auto-capture attempt, in order.
     *
     * @param nowMs monotonic time of the frame
     * @return what applies to this frame, or null when the relaxation is off or the frame is not from the current attempt
     */
    @Synchronized
    fun onFrame(
        attemptNb: Int,
        frame: Frame,
        nowMs: Long,
    ): Decision? {
        if (attemptNb != this.attemptNb) return null
        // Imaging keeps the threshold it started with, even if the configuration changes meanwhile
        frozenDecision?.let { return it }
        val settings = settings ?: return null

        if (frame !is Frame.OnTarget) forgetBestFrame()
        if (frame is Frame.NoFace) {
            val sinceMs = noFaceSinceMs ?: nowMs.also { noFaceSinceMs = it }
            if (nowMs - sinceMs >= NO_FACE_RESET_MS) resetDwell()
            lastCountedMs = null
            return settings.decision()
        }
        // The face is back: after a long gap the scene has probably changed
        noFaceSinceMs?.let { if (nowMs - it >= NO_FACE_RESET_MS) resetDwell() }
        noFaceSinceMs = null

        if (frame !is Frame.OnTarget) {
            lastCountedMs = null
            return settings.decision()
        }
        if (frame.quality >= settings.qualityThreshold) return settings.trigger()

        if (frame.isTooDark) {
            // Relax in dim light, but not in light that is too dark to match well
            lastCountedMs = null
        } else {
            lastCountedMs?.let { dwellMs += (nowMs - it).coerceAtLeast(0L) }
            lastCountedMs = nowMs
            badQualityFrames++
        }

        val previousStep = step
        step = settings.stepAt(dwellMs, badQualityFrames)
        val threshold = settings.thresholdOf(step)

        // The threshold only drops when a step applies, so that is the only time the best frame of the wait can clear it
        val isBestFrameUsable = !settings.isApplied || bestFrame != null
        val hasBestFrameCleared = step > previousStep && isBestFrameUsable && bestQuality?.let { it >= threshold } == true
        if (hasBestFrameCleared || frame.quality >= threshold) {
            return settings.trigger(promotedFrame = bestFrame?.takeIf { hasBestFrameCleared })
        }

        val best = bestQuality
        if (!frame.isTooDark && (best == null || frame.quality > best)) {
            bestQuality = frame.quality
            bestFrame = frame.detection?.takeIf { settings.isApplied }
        }
        return settings.decision()
    }

    private fun resetDwell() {
        dwellMs = 0L
        badQualityFrames = 0
        lastCountedMs = null
        step = 0
        forgetBestFrame()
    }

    private fun forgetBestFrame() {
        bestQuality = null
        bestFrame = null
    }

    private fun Settings.trigger(promotedFrame: FaceDetection? = null): Decision {
        frozenDecision = decision()
        forgetBestFrame()
        return decision(isTrigger = true, promotedFrame = promotedFrame?.copy(status = FaceDetection.Status.VALID))
    }

    private fun Settings.decision(
        isTrigger: Boolean = false,
        promotedFrame: FaceDetection? = null,
    ): Decision {
        val threshold = thresholdOf(step)
        return Decision(
            threshold = threshold,
            enforcedThreshold = if (isApplied) threshold else qualityThreshold,
            isTrigger = isTrigger,
            promotedFrame = promotedFrame,
        )
    }

    sealed interface Frame {
        data object NoFace : Frame

        /** A face that fails the distance, yaw or roll check. */
        data object OffTarget : Frame

        /** @param detection the frame itself, so that the best one of the wait can be kept to start imaging with */
        data class OnTarget(
            val quality: Float,
            val isTooDark: Boolean,
            val detection: FaceDetection? = null,
        ) : Frame
    }

    /**
     * @param threshold threshold of the step reached: the configured one until the first step applies.
     *        It no longer changes once a frame has passed it.
     * @param enforcedThreshold threshold to judge this frame against: [threshold], or the configured one in log mode
     * @param isTrigger imaging starts on this frame under [threshold], or would have in log mode. At most one frame per attempt.
     * @param promotedFrame the best frame of the wait, when it clears the step that has just applied: imaging starts
     *        with it as the first candidate, whatever the status of the current frame. Never set in log mode.
     */
    data class Decision(
        val threshold: Float,
        val enforcedThreshold: Float,
        val isTrigger: Boolean,
        val promotedFrame: FaceDetection?,
    )

    private data class Settings(
        val config: FaceAutoCaptureQualityRelaxation,
        val qualityThreshold: Float,
    ) {
        /** Whether the relaxed threshold is used for capture, rather than only reported. */
        val isApplied = config.mode == Mode.ON

        fun stepAt(
            dwellMs: Long,
            badQualityFrames: Int,
        ): Int = if (badQualityFrames < config.minFrames) 0 else config.steps.count { dwellMs >= it.afterMs }

        fun thresholdOf(step: Int): Float = if (step == 0) qualityThreshold else config.steps[step - 1].threshold
    }

    companion object {
        internal const val NO_FACE_RESET_MS = 2_000L
    }
}
