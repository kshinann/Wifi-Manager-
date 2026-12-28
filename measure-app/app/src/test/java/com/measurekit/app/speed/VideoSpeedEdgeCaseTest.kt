package com.measurekit.app.speed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoSpeedEdgeCaseTest {
    private val o = PixelPoint(0f, 0f)

    private fun speed(
        p1: PixelPoint = o, t1: Double = 0.0, p2: PixelPoint = PixelPoint(300f, 400f), t2: Double = 1.0,
        refA: PixelPoint = o, refB: PixelPoint = PixelPoint(0f, 100f), refMeters: Double = 1.0, slow: Double = 1.0,
    ) = VideoSpeed.speedMs(p1, t1, p2, t2, refA, refB, refMeters, slow)

    @Test fun diagonalMotion() {
        // 500 px at 100 px/m = 5 m in 1 s.
        assertEquals(5.0, speed()!!, 1e-9)
    }

    @Test fun markingTheLaterFrameFirstGivesTheSameSpeed() {
        assertEquals(speed()!!, speed(p1 = PixelPoint(300f, 400f), t1 = 1.0, p2 = o, t2 = 0.0)!!, 1e-12)
    }

    @Test fun referenceDirectionDoesNotMatter() {
        assertEquals(speed()!!, speed(refA = PixelPoint(0f, 100f), refB = o)!!, 1e-12)
        assertEquals(speed()!!, speed(refA = PixelPoint(10f, 10f), refB = PixelPoint(70f, 90f))!!, 1e-9)
    }

    @Test fun slowMotionDividesFileTime() {
        assertEquals(40.0, speed(slow = 8.0)!!, 1e-9)
    }

    @Test fun invalidInputsGiveNull() {
        assertNull(speed(slow = 0.0))
        assertNull(speed(slow = -8.0))
        assertNull(speed(refMeters = 0.0))
        assertNull(speed(refMeters = -1.0))
        assertNull(speed(t2 = 0.0))
        assertNull(speed(refB = o))
    }

    @Test fun objectThatDidNotMoveIsZero() {
        assertEquals(0.0, speed(p2 = o)!!, 0.0)
    }

    @Test fun slowMotionFactorEdgeCases() {
        assertEquals(2.0, VideoSpeed.slowMotionFactor(60.0, 30.0), 1e-9)
        assertEquals(4.0, VideoSpeed.slowMotionFactor(120.0, 30.0), 1e-9)
        assertEquals(8.0, VideoSpeed.slowMotionFactor(239.76, 29.97), 1e-9)
        // NTSC-ish rounding noise is not slow motion.
        assertEquals(1.0, VideoSpeed.slowMotionFactor(30.0, 29.97), 1e-9)
        assertEquals(1.0, VideoSpeed.slowMotionFactor(31.0, 30.0), 1e-9)
        // Time-lapse (capture slower than playback) is not handled as slow motion.
        assertEquals(1.0, VideoSpeed.slowMotionFactor(1.0, 30.0), 1e-9)
        assertEquals(1.0, VideoSpeed.slowMotionFactor(240.0, 0.0), 1e-9)
        assertEquals(1.0, VideoSpeed.slowMotionFactor(240.0, -30.0), 1e-9)
        assertEquals(1.0, VideoSpeed.slowMotionFactor(240.0, null), 1e-9)
        assertEquals(1.0, VideoSpeed.slowMotionFactor(0.0, 30.0), 1e-9)
    }
}
