package com.measurekit.app.speed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedTrapEdgeCaseTest {
    private val n = 64
    private val frame = 10_000_000L // 100 fps
    private val empty = FloatArray(n) { 100f }

    /** Line with the first [k] samples covered by a bright object: score = k / n. */
    private fun covered(k: Int) = FloatArray(n) { if (it < k) 220f else 100f }

    private class Driver(val trap: SpeedTrap, val frameNanos: Long) {
        var f = 0L
        val readings = mutableListOf<SpeedReading>()
        fun step(a: FloatArray, b: FloatArray, distance: Double = 10.0, threshold: Float = 0.15f): SpeedReading? =
            trap.onFrame(f++ * frameNanos, a, b, distance, threshold)?.also { readings += it }
        fun repeat(frames: Int, a: FloatArray, b: FloatArray, distance: Double = 10.0, threshold: Float = 0.15f) {
            repeat(frames) { step(a, b, distance, threshold) }
        }
    }

    private fun driver(trap: SpeedTrap = SpeedTrap()) = Driver(trap, frame)

    @Test fun phasesFollowTheStateMachine() {
        val d = driver()
        d.repeat(10, empty, empty)
        assertEquals("ready", d.trap.phase)
        d.repeat(5, covered(20), empty)
        assertEquals("timing", d.trap.phase)
        d.repeat(5, empty, covered(20))
        assertEquals("cooldown", d.trap.phase)
        assertEquals(1, d.readings.size)
        d.repeat(60, empty, empty) // 0.6 s clear > 0.5 s re-arm
        assertEquals("ready", d.trap.phase)
    }

    @Test fun scoreExactlyAtThresholdCountsAsCrossing() {
        val d = driver()
        d.repeat(10, empty, empty)
        // 16/64 = 0.25 exactly.
        d.repeat(3, covered(16), empty, threshold = 0.25f)
        assertEquals("timing", d.trap.phase)
        d.repeat(3, empty, covered(16), threshold = 0.25f)
        assertEquals(1, d.readings.size)
    }

    @Test fun scoreJustBelowThresholdIsIgnored() {
        val d = driver()
        d.repeat(10, empty, empty)
        d.repeat(3, covered(15), empty, threshold = 0.25f)
        assertEquals("ready", d.trap.phase)
    }

    @Test fun crossingTimeIsInterpolatedBetweenFrames() {
        // Frames 100 ms apart (10 fps). A's score jumps 0 → 0.5 between frames 10 and 11, and the
        // threshold is 0.125, so A is crossed a quarter of the way through: 1.025 s.
        // B jumps 0 → 0.25 between frames 20 and 21 with the same threshold: 2.05 s.
        val d = Driver(SpeedTrap(), 100_000_000L)
        d.repeat(11, empty, empty, threshold = 0.125f)
        d.step(covered(32 - 1), empty, threshold = 0.125f) // 31/64 (keep below half for the median)
        d.repeat(9, empty, empty, threshold = 0.125f)
        d.step(empty, covered(16), threshold = 0.125f)
        val r = d.readings.single()
        val tA = 1.0 + 0.1 * (0.125 / (31.0 / 64))
        val tB = 2.0 + 0.1 * (0.125 / 0.25)
        assertEquals(tB - tA, r.seconds, 1e-6)
        assertEquals(10.0 / (tB - tA), r.speedMs, 1e-3)
    }

    @Test fun objectSlowerThanTimeoutGivesNoReadingAndTrapRecovers() {
        val trap = SpeedTrap(timeoutNanos = 2_000_000_000L)
        val d = driver(trap)
        d.repeat(10, empty, empty)
        d.repeat(5, covered(20), empty) // A at 0.10 s
        d.repeat(250, empty, empty) // 2.5 s later: timed out
        assertEquals("ready", trap.phase)
        d.repeat(5, empty, covered(20)) // B for the slow object: starts a new (B-first) timing
        assertTrue(d.readings.isEmpty())
        d.repeat(250, empty, empty) // times out again
        assertEquals("ready", trap.phase)
        // A normal object afterwards is still measured.
        d.repeat(5, covered(20), empty)
        d.repeat(45, empty, empty)
        d.repeat(5, empty, covered(20))
        val r = d.readings.single()
        assertEquals(Direction.A_TO_B, r.direction)
        assertEquals(0.5, r.seconds, 1e-6)
        assertEquals(20.0, r.speedMs, 1e-6)
    }

    @Test fun crossingJustInsideTimeoutIsMeasured() {
        val trap = SpeedTrap(timeoutNanos = 1_000_000_000L)
        val d = driver(trap)
        d.repeat(10, empty, empty)
        d.repeat(5, covered(20), empty)
        d.repeat(95, empty, empty)
        d.repeat(5, empty, covered(20))
        assertEquals(1, d.readings.size)
        assertEquals(1.0, d.readings[0].seconds, 1e-6)
    }

    @Test fun zeroOrNegativeDistanceGivesNoReadingButStillCyclesTheTrap() {
        for (distance in listOf(0.0, -5.0, Double.NaN)) {
            val d = driver()
            d.repeat(10, empty, empty, distance)
            d.repeat(5, covered(20), empty, distance)
            d.repeat(5, empty, covered(20), distance)
            assertTrue("distance $distance", d.readings.isEmpty())
            assertEquals("cooldown", d.trap.phase)
            d.repeat(60, empty, empty, distance)
            assertEquals("ready", d.trap.phase)
        }
    }

    @Test fun cooldownWaitsUntilBothLinesAreClear() {
        val d = driver()
        d.repeat(10, empty, empty)
        d.repeat(5, covered(20), empty)
        d.repeat(5, covered(20), covered(20)) // long object on both lines
        assertEquals(1, d.readings.size)
        d.repeat(15, covered(20), covered(20))
        assertEquals("cooldown", d.trap.phase)
        d.repeat(30, empty, empty) // 0.3 s clear
        assertEquals("cooldown", d.trap.phase)
        d.repeat(1, empty, covered(20)) // blip resets the clear timer
        d.repeat(40, empty, empty)
        assertEquals("cooldown", d.trap.phase)
        d.repeat(15, empty, empty)
        assertEquals("ready", d.trap.phase)
    }

    @Test fun rearmedTrapMeasuresTheNextObjectInTheOtherDirection() {
        val d = driver()
        d.repeat(10, empty, empty)
        d.repeat(5, covered(20), empty)
        d.repeat(20, empty, empty)
        d.repeat(5, empty, covered(20))
        d.repeat(100, empty, empty)
        d.repeat(5, empty, covered(20))
        d.repeat(40, empty, empty)
        d.repeat(5, covered(20), empty)
        assertEquals(2, d.readings.size)
        assertEquals(Direction.A_TO_B, d.readings[0].direction)
        assertEquals(Direction.B_TO_A, d.readings[1].direction)
        assertEquals(0.25, d.readings[0].seconds, 1e-6)
        assertEquals(0.45, d.readings[1].seconds, 1e-6)
    }

    @Test fun resetDuringTimingDiscardsTheFirstCrossing() {
        val d = driver()
        d.repeat(10, empty, empty)
        d.repeat(5, covered(20), empty)
        assertEquals("timing", d.trap.phase)
        d.trap.reset()
        assertEquals("ready", d.trap.phase)
        d.repeat(10, empty, empty)
        d.repeat(5, empty, covered(20))
        assertTrue(d.readings.isEmpty())
        assertEquals("timing", d.trap.phase) // B is now the first gate
    }

    @Test fun firstFrameAfterResetNeverTriggers() {
        val d = driver()
        // Object already on the line when the trap starts: learnt as background, no crossing.
        d.repeat(5, covered(20), covered(20))
        assertEquals("ready", d.trap.phase)
        assertEquals(0f, d.trap.lastScoreA, 0f)
    }

    @Test fun readingTimestampIsTheFrameTime() {
        val d = driver()
        d.repeat(10, empty, empty)
        d.repeat(5, covered(20), empty)
        d.repeat(5, empty, empty)
        val r = d.step(empty, covered(20))!!
        assertEquals(20 * frame, r.timestampNanos)
    }

    @Test fun detectorFadesAParkedObjectIntoTheBackground() {
        val det = GateDetector()
        det.score(empty, 0.15f)
        val parked = covered(20)
        val first = det.score(parked, 0.15f)
        assertTrue(first >= 0.15f)
        var last = first
        repeat(2000) { last = det.score(parked, 0.15f) }
        assertEquals(0f, last, 0f)
    }

    @Test fun detectorRestartsWhenSampleCountChanges() {
        val det = GateDetector()
        det.score(empty, 0.15f)
        assertEquals(0f, det.score(FloatArray(32) { 200f }, 0.15f), 0f)
    }

    /**
     * Design limitation (reproduced): the brightness-shift estimate is the median difference, so an
     * object that covers more than half of a gate line is mistaken for an exposure change. A uniform
     * object covering 80 % of the line scores 0.2 instead of 0.8, below the default threshold
     * (sensitivity 0.6 → 0.23), and is never detected. Typical when a car passes close to the camera.
     */
    @Test fun objectCoveringMostOfTheLineIsDetectedAtDefaultSensitivity() {
        val defaultThreshold = 0.5f - 0.45f * 0.6f
        val det = GateDetector()
        det.score(empty, defaultThreshold)
        val big = FloatArray(n) { if (it < (n * 0.8).toInt()) 30f else 100f }
        val score = det.score(big, defaultThreshold)
        assertTrue("score $score for an object covering 80 % of the line", score >= defaultThreshold)
    }

    @Test fun nullReadingWhenNoSecondCrossing() {
        val d = driver()
        d.repeat(10, empty, empty)
        assertNull(d.step(covered(20), empty))
    }
}
