package com.simprints.face.capture.screens.livefeedback

import com.google.common.truth.Truth.*
import com.simprints.face.capture.screens.livefeedback.QualityRelaxationTracker.Frame
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation.Mode
import com.simprints.infra.config.store.models.FaceAutoCaptureQualityRelaxation.Step
import org.junit.Before
import org.junit.Test

class QualityRelaxationTrackerTest {
    private lateinit var tracker: QualityRelaxationTracker

    @Before
    fun setUp() {
        tracker = QualityRelaxationTracker()
        tracker.configure(
            FaceAutoCaptureQualityRelaxation(
                mode = Mode.LOG,
                steps = listOf(Step(STEP_1_MS, STEP_1), Step(STEP_2_MS, STEP_2)),
                minFrames = MIN_FRAMES,
            ),
            THRESHOLD,
        )
        tracker.startAttempt(ATTEMPT)
    }

    @Test
    fun `is off when not configured`() {
        tracker.configure(null, THRESHOLD)

        assertThat(onTarget(0.3f, atMs = 0)).isNull()
    }

    @Test
    fun `ignores frames of another attempt`() {
        assertThat(tracker.onFrame(ATTEMPT + 1, Frame.OnTarget(0.3f, isTooDark = false), nowMs = 0)).isNull()
    }

    @Test
    fun `configured threshold applies until the first step`() {
        val decision = badFrames(untilMs = STEP_1_MS - 100)

        assertThat(decision.threshold).isEqualTo(THRESHOLD)
        assertThat(decision.isTrigger).isFalse()
    }

    @Test
    fun `threshold drops through the steps as bad quality dwell time grows`() {
        assertThat(badFrames(untilMs = STEP_1_MS).threshold).isEqualTo(STEP_1)
        assertThat(badFrames(fromMs = STEP_1_MS + 100, untilMs = STEP_2_MS - 100).threshold).isEqualTo(STEP_1)
        val decision = badFrames(fromMs = STEP_2_MS, untilMs = STEP_2_MS * 3)

        assertThat(decision.threshold).isEqualTo(STEP_2)
        assertThat(decision.isTrigger).isFalse()
    }

    @Test
    fun `first step needs the minimum number of bad quality frames as well as the dwell time`() {
        onTarget(0.1f, atMs = 0)
        assertThat(onTarget(0.1f, atMs = STEP_1_MS)!!.threshold).isEqualTo(THRESHOLD)
        assertThat(onTarget(0.1f, atMs = STEP_1_MS + 100)!!.threshold).isEqualTo(STEP_1)
    }

    @Test
    fun `frame that passes the configured threshold triggers at the configured threshold`() {
        val decision = onTarget(0.6f, atMs = 0)!!

        assertThat(decision.isTrigger).isTrue()
        assertThat(decision.threshold).isEqualTo(THRESHOLD)
    }

    @Test
    fun `frame that passes the step reached triggers and freezes the threshold`() {
        badFrames(untilMs = STEP_1_MS)

        val trigger = onTarget(0.46f, atMs = STEP_1_MS + 100)!!
        // Would reach the second step if the tracker kept running
        val later = badFrames(fromMs = STEP_1_MS + 200, untilMs = STEP_2_MS * 2)

        assertThat(trigger.isTrigger).isTrue()
        assertThat(trigger.threshold).isEqualTo(STEP_1)
        assertThat(later.threshold).isEqualTo(STEP_1)
        assertThat(later.isTrigger).isFalse()
    }

    @Test
    fun `frame that passes the configured threshold after a step applied triggers at that step`() {
        badFrames(untilMs = STEP_1_MS)

        val decision = onTarget(0.6f, atMs = STEP_1_MS + 100)!!

        assertThat(decision.isTrigger).isTrue()
        assertThat(decision.threshold).isEqualTo(STEP_1)
    }

    @Test
    fun `best frame of the wait triggers when a step it clears applies`() {
        onTarget(0.47f, atMs = 0)
        badFrames(fromMs = 100, untilMs = STEP_1_MS - 100)

        val decision = onTarget(0.1f, atMs = STEP_1_MS)!!

        assertThat(decision.isTrigger).isTrue()
        assertThat(decision.threshold).isEqualTo(STEP_1)
    }

    @Test
    fun `best frame of the wait below the new step does not trigger`() {
        onTarget(0.42f, atMs = 0)

        val decision = badFrames(fromMs = 100, untilMs = STEP_1_MS)

        assertThat(decision.threshold).isEqualTo(STEP_1)
        assertThat(decision.isTrigger).isFalse()
    }

    @Test
    fun `best frame of the wait is remembered across worse frames`() {
        onTarget(0.42f, atMs = 0)
        onTarget(0.47f, atMs = 100)
        onTarget(0.44f, atMs = 200)

        assertThat(badFrames(fromMs = 300, untilMs = STEP_1_MS).isTrigger).isTrue()
    }

    @Test
    fun `too dark frames add no dwell time`() {
        val decision = (0L..STEP_2_MS step 100).map { onTarget(0.1f, atMs = it, isTooDark = true)!! }.last()

        assertThat(decision.threshold).isEqualTo(THRESHOLD)
        assertThat(decision.isTrigger).isFalse()
    }

    @Test
    fun `too dark frame is not remembered as the best of the wait`() {
        onTarget(0.47f, atMs = 0, isTooDark = true)

        val decision = badFrames(fromMs = 100, untilMs = 100 + STEP_1_MS)

        assertThat(decision.threshold).isEqualTo(STEP_1)
        assertThat(decision.isTrigger).isFalse()
    }

    @Test
    fun `too dark frame still triggers at a step already reached`() {
        badFrames(untilMs = STEP_1_MS)

        val decision = onTarget(0.46f, atMs = STEP_1_MS + 100, isTooDark = true)!!

        assertThat(decision.isTrigger).isTrue()
        assertThat(decision.threshold).isEqualTo(STEP_1)
    }

    @Test
    fun `dwell time pauses on frames that fail geometry`() {
        badFrames(untilMs = 2_000)
        (2_100L..10_000L step 100).forEach { tracker.onFrame(ATTEMPT, Frame.OffTarget, it) }

        // The time off target is not counted, nor is the interval that ends on the first frame back
        assertThat(badFrames(fromMs = 10_100, untilMs = 12_000).threshold).isEqualTo(THRESHOLD)
        assertThat(badFrames(fromMs = 12_100, untilMs = 12_200).threshold).isEqualTo(STEP_1)
    }

    @Test
    fun `short no face gap pauses the dwell time`() {
        badFrames(untilMs = 3_000)
        noFace(fromMs = 3_100, untilMs = 4_900)

        assertThat(badFrames(fromMs = 5_000, untilMs = 6_000).threshold).isEqualTo(STEP_1)
    }

    @Test
    fun `long no face gap resets the dwell time and forgets the best frame`() {
        onTarget(0.47f, atMs = 0)
        badFrames(fromMs = 100, untilMs = 3_000)
        noFace(fromMs = 3_100, untilMs = 3_100 + QualityRelaxationTracker.NO_FACE_RESET_MS)

        val restarted = badFrames(fromMs = 5_200, untilMs = 5_100 + STEP_1_MS)
        val decision = onTarget(0.1f, atMs = 5_200 + STEP_1_MS)!!

        assertThat(restarted.threshold).isEqualTo(THRESHOLD)
        assertThat(decision.threshold).isEqualTo(STEP_1)
        assertThat(decision.isTrigger).isFalse()
    }

    @Test
    fun `no face gap is measured even when no frame arrives during it`() {
        badFrames(untilMs = STEP_1_MS + 1_000)
        tracker.onFrame(ATTEMPT, Frame.NoFace, STEP_1_MS + 1_100)

        val decision = onTarget(0.1f, atMs = STEP_1_MS + 1_100 + QualityRelaxationTracker.NO_FACE_RESET_MS)!!

        assertThat(decision.threshold).isEqualTo(THRESHOLD)
    }

    @Test
    fun `threshold falls back to the configured one after a reset`() {
        badFrames(untilMs = STEP_1_MS)

        val decision = noFace(fromMs = STEP_1_MS + 100, untilMs = STEP_1_MS + 100 + QualityRelaxationTracker.NO_FACE_RESET_MS)

        assertThat(decision.threshold).isEqualTo(THRESHOLD)
    }

    @Test
    fun `new attempt resets the dwell time and unfreezes the threshold`() {
        badFrames(untilMs = STEP_1_MS)
        onTarget(0.46f, atMs = STEP_1_MS + 100)

        tracker.startAttempt(ATTEMPT + 1)

        assertThat(tracker.onFrame(ATTEMPT, Frame.OnTarget(0.1f, isTooDark = false), STEP_1_MS + 200)).isNull()
        val decision = tracker.onFrame(ATTEMPT + 1, Frame.OnTarget(0.46f, isTooDark = false), STEP_1_MS + 300)!!
        assertThat(decision.threshold).isEqualTo(THRESHOLD)
        assertThat(decision.isTrigger).isFalse()
    }

    @Test
    fun `stopped attempt ignores frames until the next one starts`() {
        badFrames(untilMs = STEP_1_MS)

        tracker.stopAttempt()

        assertThat(onTarget(0.46f, atMs = STEP_1_MS + 100)).isNull()
        tracker.startAttempt(ATTEMPT)
        assertThat(onTarget(0.46f, atMs = STEP_1_MS + 200)!!.threshold).isEqualTo(THRESHOLD)
    }

    private fun onTarget(
        quality: Float,
        atMs: Long,
        isTooDark: Boolean = false,
    ) = tracker.onFrame(ATTEMPT, Frame.OnTarget(quality, isTooDark), atMs)

    /** A well positioned frame far below every step, every 100 ms. Returns the last decision. */
    private fun badFrames(
        fromMs: Long = 0,
        untilMs: Long,
    ): QualityRelaxationTracker.Decision = (fromMs..untilMs step 100).map { onTarget(0.1f, atMs = it)!! }.last()

    private fun noFace(
        fromMs: Long,
        untilMs: Long,
    ): QualityRelaxationTracker.Decision = (fromMs..untilMs step 100).map { tracker.onFrame(ATTEMPT, Frame.NoFace, it)!! }.last()

    companion object {
        private const val ATTEMPT = 3
        private const val THRESHOLD = 0.5f
        private const val STEP_1_MS = 4_000L
        private const val STEP_1 = 0.45f
        private const val STEP_2_MS = 8_000L
        private const val STEP_2 = 0.4f
        private const val MIN_FRAMES = 3
    }
}
