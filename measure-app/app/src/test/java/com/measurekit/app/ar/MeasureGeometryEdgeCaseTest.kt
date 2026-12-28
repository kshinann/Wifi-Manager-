package com.measurekit.app.ar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MeasureGeometryEdgeCaseTest {
    // A 0.4 (x) × 0.3 (z) × 0.25 (y) box standing on a floor at y = -1.2 (ARCore y is up).
    private val floor = -1.2f
    private val c1 = Vec3(0f, floor, 0f)
    private val c2 = Vec3(0.4f, floor, 0f)
    private val c3 = Vec3(0.4f, floor, 0.3f)
    private val c4 = Vec3(0f, floor, 0.3f)
    private val top = Vec3(0.13f, floor + 0.25f, 0.21f)

    @Test fun walkingTheCornersEitherWayGivesTheSameVolume() {
        val cw = MeasureGeometry.box(listOf(c1, c2, c3, top))!!
        val ccw = MeasureGeometry.box(listOf(c3, c2, c1, top))!!
        assertEquals(0.4, cw.width, 1e-6)
        assertEquals(0.3, cw.depth!!, 1e-6)
        assertEquals(0.3, ccw.width, 1e-6)
        assertEquals(0.4, ccw.depth!!, 1e-6)
        assertEquals(cw.volume!!, ccw.volume!!, 1e-9)
        assertEquals(0.03, cw.volume!!, 1e-6)
    }

    @Test fun startingAtAnyCornerGivesTheSameVolume() {
        val ring = listOf(c1, c2, c3, c4)
        for (start in 0..3) {
            val pts = List(3) { ring[(start + it) % 4] } + top
            assertEquals("start $start", 0.03, MeasureGeometry.box(pts)!!.volume!!, 1e-6)
        }
    }

    @Test fun heightIsVerticalEvenIfTopPointIsOffToTheSide() {
        val b = MeasureGeometry.box(listOf(c1, c2, c3, Vec3(5f, floor + 0.25f, -3f)))!!
        assertEquals(0.25, b.height!!, 1e-6)
    }

    @Test fun heightWhenTopPointIsBelowBaseIsStillPositive() {
        assertEquals(0.25, MeasureGeometry.heightAbove(listOf(c1, c2, c3), Vec3(0f, floor - 0.25f, 0f)), 1e-6)
    }

    @Test fun heightAveragesASlightlyUnevenBase() {
        val base = listOf(c1.copy(y = floor + 0.01f), c2, c3.copy(y = floor - 0.01f))
        assertEquals(0.25, MeasureGeometry.heightAbove(base, top), 1e-6)
    }

    @Test fun threePointsGiveWidthAndDepthButNoVolume() {
        val b = MeasureGeometry.box(listOf(c1, c2, c3))!!
        assertEquals(0.4, b.width, 1e-6)
        assertEquals(0.3, b.depth!!, 1e-6)
        assertNull(b.height)
        assertNull(b.volume)
    }

    @Test fun extraPointsBeyondFourAreIgnored() {
        val b = MeasureGeometry.box(listOf(c1, c2, c3, top, Vec3(9f, 9f, 9f)))!!
        assertEquals(0.03, b.volume!!, 1e-6)
    }

    @Test fun emptyPathHasZeroLength() {
        assertEquals(0.0, MeasureGeometry.pathLength(emptyList()), 0.0)
        assertEquals(0.0, MeasureGeometry.pathLength(listOf(c1)), 0.0)
        assertEquals(emptyList<Double>(), MeasureGeometry.segments(listOf(c1)))
    }

    @Test fun pathLengthIn3d() {
        assertEquals(Math.sqrt(0.4 * 0.4 + 0.3 * 0.3) + 0.25,
            MeasureGeometry.pathLength(listOf(c1, c3, c3.copy(y = floor + 0.25f))), 1e-6)
    }

    /**
     * BUG (likely): the UI only says "Place corner 3 (depth)". If the user puts corner 3 next to
     * corner 1 instead of next to corner 2 (an L from corner 1), depth is taken as |2→3|, which is
     * the base diagonal (0.5 m instead of 0.3 m) and the volume is 67 % too big. The depth should be
     * the distance from corner 3 to the line 1–2 (that is also robust to slightly-off taps).
     */
    @Test fun thirdCornerNextToTheFirstCornerStillGivesTheDepth() {
        val b = MeasureGeometry.box(listOf(c1, c2, c4, top))!!
        assertEquals(0.3, b.depth!!, 1e-3)
        assertEquals(0.03, b.volume!!, 1e-3)
    }

    /** Same root cause: a 5 cm sideways error on corner 3 inflates the depth instead of being ignored. */
    @Test fun depthIsPerpendicularToWidth() {
        val sloppy = Vec3(0.45f, floor, 0.3f)
        val b = MeasureGeometry.box(listOf(c1, c2, sloppy, top))!!
        assertEquals(0.3, b.depth!!, 1e-3)
    }
}
