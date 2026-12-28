package com.measurekit.app.speed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GateGeometryTest {
    /**
     * Rotates a W×H "buffer" clockwise by [degrees] (a multiple of 90) the way the display does,
     * so we can check uprightToBuffer against an actual image rather than against itself.
     * Returns upright[y][x] = buffer value.
     */
    private fun rotateCw(buffer: Array<IntArray>, degrees: Int): Array<IntArray> {
        var img = buffer
        repeat(((degrees % 360 + 360) % 360) / 90) {
            val h = img.size
            val w = img[0].size
            // 90° CW: new[x][h-1-y] = old[y][x]; new is w rows × h cols.
            val out = Array(w) { IntArray(h) }
            for (y in 0 until h) for (x in 0 until w) out[x][h - 1 - y] = img[y][x]
            img = out
        }
        return img
    }

    private fun checkAgainstImage(rotation: Int) {
        val w = 7
        val h = 5
        val buffer = Array(h) { y -> IntArray(w) { x -> y * 100 + x } }
        val upright = rotateCw(buffer, rotation)
        val uh = upright.size
        val uw = upright[0].size
        for (uy in 0 until uh) for (ux in 0 until uw) {
            val u = ux.toFloat() / (uw - 1)
            val v = uy.toFloat() / (uh - 1)
            val (bx, by) = GateGeometry.uprightToBuffer(u, v, rotation)
            val px = Math.round(bx * (w - 1))
            val py = Math.round(by * (h - 1))
            assertEquals("rotation $rotation at upright ($ux,$uy)", upright[uy][ux], buffer[py][px])
        }
    }

    @Test fun matchesRealRotation0() = checkAgainstImage(0)
    @Test fun matchesRealRotation90() = checkAgainstImage(90)
    @Test fun matchesRealRotation180() = checkAgainstImage(180)
    @Test fun matchesRealRotation270() = checkAgainstImage(270)

    @Test fun negativeAndLargeRotationsNormalise() {
        val p = 0.2f to 0.7f
        for ((weird, normal) in listOf(-90 to 270, -180 to 180, -270 to 90, -360 to 0, 360 to 0, 450 to 90, 720 to 0, 630 to 270, -450 to 270)) {
            assertEquals(
                "rotation $weird",
                GateGeometry.uprightToBuffer(p.first, p.second, normal),
                GateGeometry.uprightToBuffer(p.first, p.second, weird),
            )
        }
        checkAgainstImage(-90)
        checkAgainstImage(450)
    }

    @Test fun asymmetricPointForEachRotation() {
        assertEquals(0.2f to 0.7f, GateGeometry.uprightToBuffer(0.2f, 0.7f, 0))
        val r90 = GateGeometry.uprightToBuffer(0.2f, 0.7f, 90)
        assertEquals(0.7f, r90.first, 1e-6f)
        assertEquals(0.8f, r90.second, 1e-6f)
        val r180 = GateGeometry.uprightToBuffer(0.2f, 0.7f, 180)
        assertEquals(0.8f, r180.first, 1e-6f)
        assertEquals(0.3f, r180.second, 1e-6f)
        val r270 = GateGeometry.uprightToBuffer(0.2f, 0.7f, 270)
        assertEquals(0.3f, r270.first, 1e-6f)
        assertEquals(0.2f, r270.second, 1e-6f)
    }

    @Test fun mappingStaysInsideTheUnitSquare() {
        for (r in listOf(0, 90, 180, 270)) for (i in 0..10) for (j in 0..10) {
            val (x, y) = GateGeometry.uprightToBuffer(i / 10f, j / 10f, r)
            assertTrue(x in 0f..1f && y in 0f..1f)
        }
    }

    @Test fun samplePointsSpanTheLineWithMargins() {
        val pts = GateGeometry.gateSamplePoints(0.4f, GateAxis.HORIZONTAL_MOTION)
        assertEquals(64, pts.size)
        assertEquals(0.03f, pts.first().second, 1e-6f)
        assertEquals(0.97f, pts.last().second, 1e-6f)
        assertTrue(pts.zipWithNext().all { (a, b) -> b.second > a.second })
    }
}
