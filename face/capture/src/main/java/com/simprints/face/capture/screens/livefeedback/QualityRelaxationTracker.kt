package com.simprints.face.capture.screens.livefeedback

import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation

/**
 * Staged relaxation of the auto-capture quality threshold.
 *
 * In poor light or on a weak camera a well positioned face can stay below the quality threshold for a
 * whole attempt, so imaging never starts. While that lasts, dwell time builds up and the threshold
 * drops through the configured steps, down to the last one. Imaging would then start at the step reached.
 *
 * Dwell time only counts frames that are well positioned, below the configured threshold and not too dark.
 * Other frames pause it, and losing the face for [NO_FACE_RESET_MS] resets it.
 *
 * The tracker only reports what would happen: it changes nothing for capture.
 */
internal class QualityRelaxationTracker {
    private var settings: Settings? = null
    private var attemptNb: Int? = null

    private var dwellMs = 0L
    private var badQualityFrames = 0
    private var lastCountedMs: Long? = null
    private var noFaceSinceMs: Long? = null
    private var step = 0

    // Best quality of the wait so far
    private var bestQuality: Float? = null

    // Set on the frame that would start imaging
    private var isFrozen = false

    /** @param config null when the relaxation is off */
    @Synchronized
    fun configure(
        config: FaceAutoCaptureQualityRelaxation?,
        qualityThreshold: Float,
    ) {
        settings = config?.let { Settings(it, qualityThreshold) }
    }

    /** Frames of any other attempt are ignored from now on. */
    @Synchronized
    fun startAttempt(attemptNb: Int) {
        this.attemptNb = attemptNb
        isFrozen = false
        noFaceSinceMs = null
        resetDwell()
    }

    /** Frames are ignored until the next attempt. */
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
        val settings = settings ?: return null
        if (attemptNb != this.attemptNb) return null
        if (isFrozen) return settings.decision()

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
        val hasBestFrameCleared = step > previousStep && bestQuality?.let { it >= threshold } == true
        if (hasBestFrameCleared || frame.quality >= threshold) return settings.trigger()

        val best = bestQuality
        if (!frame.isTooDark && (best == null || frame.quality > best)) bestQuality = frame.quality
        return settings.decision()
    }

    private fun resetDwell() {
        dwellMs = 0L
        badQualityFrames = 0
        lastCountedMs = null
        step = 0
        bestQuality = null
    }

    private fun Settings.trigger(): Decision {
        isFrozen = true
        bestQuality = null
        return decision(isTrigger = true)
    }

    private fun Settings.decision(isTrigger: Boolean = false) = Decision(threshold = thresholdOf(step), isTrigger = isTrigger)

    sealed interface Frame {
        data object NoFace : Frame

        /** A face that fails the distance, yaw or roll check. */
        data object OffTarget : Frame

        data class OnTarget(
            val quality: Float,
            val isTooDark: Boolean,
        ) : Frame
    }

    /**
     * @param threshold threshold of the step reached: the configured one until the first step applies.
     *        It no longer changes once a frame has passed it.
     * @param isTrigger imaging would start on this frame under [threshold]. At most one frame per attempt.
     */
    data class Decision(
        val threshold: Float,
        val isTrigger: Boolean,
    )

    private class Settings(
        val config: FaceAutoCaptureQualityRelaxation,
        val qualityThreshold: Float,
    ) {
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
