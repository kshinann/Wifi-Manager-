package com.measurekit.app.liquid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sqrt

/** Checks the closed-form volumes against a numeric integration of the cross-section area. */
class ContainerIntegrationTest {
    /** Composite Simpson's rule. */
    private fun integrate(a: Double, b: Double, steps: Int = 20_000, f: (Double) -> Double): Double {
        if (b <= a) return 0.0
        val h = (b - a) / steps
        var s = f(a) + f(b)
        for (i in 1 until steps) s += f(a + i * h) * if (i % 2 == 1) 4 else 2
        return s * h / 3
    }

    @Test fun horizontalCylinderMatchesIntegration() {
        for ((d, len) in listOf(1.0 to 2.0, 0.6 to 3.5, 2.4 to 0.7)) {
            val tank = Container.HorizontalCylinder(d, len)
            val r = d / 2
            // Width of the liquid surface at height y above the bottom.
            val width = { y: Double -> 2 * sqrt((r * r - (y - r) * (y - r)).coerceAtLeast(0.0)) }
            for (i in 0..20) {
                val h = d * i / 20
                val expected = integrate(0.0, h, f = width) * len
                assertEquals("d=$d h=$h", expected, tank.liquidVolume(h), 1e-6 * tank.capacity)
            }
        }
    }

    @Test fun horizontalCylinderIsMonotonicAndSymmetric() {
        val t = Container.HorizontalCylinder(1.0, 1.0)
        var prev = -1.0
        for (i in 0..1000) {
            val v = t.liquidVolume(i / 1000.0)
            assertTrue(v >= prev)
            prev = v
        }
        for (i in 0..10) {
            val h = i / 20.0
            assertEquals(t.capacity, t.liquidVolume(h) + t.liquidVolume(1.0 - h), 1e-9)
        }
    }

    @Test fun horizontalCylinderOutsideRangeIsClamped() {
        val t = Container.HorizontalCylinder(1.0, 2.0)
        assertEquals(0.0, t.liquidVolume(-0.3), 0.0)
        assertEquals(t.capacity, t.liquidVolume(1.7), 1e-12)
        assertEquals(0.0, Container.HorizontalCylinder(0.0, 2.0).liquidVolume(0.5), 0.0)
    }

    @Test fun frustumMatchesIntegration() {
        for ((d1, d2, h) in listOf(Triple(0.06, 0.09, 0.12), Triple(0.3, 0.2, 0.4), Triple(0.0, 0.2, 0.3))) {
            val cup = Container.Frustum(d1, d2, h)
            val area = { y: Double -> val r = d1 / 2 + (d2 / 2 - d1 / 2) * y / h; PI * r * r }
            for (i in 0..10) {
                val fill = h * i / 10
                assertEquals(integrate(0.0, fill, f = area), cup.liquidVolume(fill), 1e-9)
            }
        }
    }

    @Test fun degenerateContainersDoNotDivideByZero() {
        assertEquals(0.0, Container.Frustum(0.1, 0.1, 0.0).capacity, 0.0)
        assertEquals(0.0, Container.Frustum(0.1, 0.1, 0.0).fillFraction(1.0), 0.0)
        assertEquals(0.0, Container.Box(0.0, 1.0, 1.0).fillFraction(0.5), 0.0)
        assertEquals(0.0, Container.Cylinder(0.0, 1.0).fillFraction(0.5), 0.0)
    }

    @Test fun fillFractionIsLinearForPrisms() {
        assertEquals(0.25, Container.Box(0.3, 0.2, 0.4).fillFraction(0.1), 1e-12)
        assertEquals(0.75, Container.Cylinder(0.3, 0.4).fillFraction(0.3), 1e-12)
        assertEquals(1.0, Container.Cylinder(0.3, 0.4).fillFraction(9.0), 0.0)
        assertEquals(0.0, Container.Cylinder(0.3, 0.4).fillFraction(-1.0), 0.0)
    }

    @Test fun cupWiderAtTheTopIsLessThanHalfFullAtHalfHeight() {
        assertTrue(Container.Frustum(0.06, 0.09, 0.12).fillFraction(0.06) < 0.5)
        assertTrue(Container.Frustum(0.09, 0.06, 0.12).fillFraction(0.06) > 0.5)
    }
}
