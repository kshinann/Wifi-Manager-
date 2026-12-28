package com.measurekit.app.ar

import kotlin.math.abs
import kotlin.math.sqrt

/** A point in ARCore world space, in metres. ARCore's Y axis points up (against gravity). */
data class Vec3(val x: Float, val y: Float, val z: Float) {
    fun distanceTo(o: Vec3): Double {
        val dx = (x - o.x).toDouble()
        val dy = (y - o.y).toDouble()
        val dz = (z - o.z).toDouble()
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}

enum class ArMode { LENGTH, BOX }

/**
 * Box measured from points: 1→2 is the width; corner 3, next to either end of that edge, gives the
 * depth (its distance from the 1–2 edge);
 * the 4th point sits on the top surface and gives the height above the base.
 */
data class BoxDims(val width: Double, val depth: Double?, val height: Double?) {
    val volume: Double? get() = if (depth != null && height != null) width * depth * height else null
}

object MeasureGeometry {
    const val BOX_POINTS = 4

    fun pathLength(points: List<Vec3>): Double =
        points.zipWithNext { a, b -> a.distanceTo(b) }.sum()

    fun segments(points: List<Vec3>): List<Double> =
        points.zipWithNext { a, b -> a.distanceTo(b) }

    fun heightAbove(base: List<Vec3>, top: Vec3): Double =
        abs(top.y - base.map { it.y }.average())

    /**
     * Distance from [p] to the line through [a] and [b]. Used for the box depth, so corner 3 can be
     * next to either end of the width edge, and a slightly sloppy tap doesn't inflate the depth.
     */
    fun distanceToLine(p: Vec3, a: Vec3, b: Vec3): Double {
        val ux = (b.x - a.x).toDouble(); val uy = (b.y - a.y).toDouble(); val uz = (b.z - a.z).toDouble()
        val vx = (p.x - a.x).toDouble(); val vy = (p.y - a.y).toDouble(); val vz = (p.z - a.z).toDouble()
        val len = sqrt(ux * ux + uy * uy + uz * uz)
        if (len == 0.0) return p.distanceTo(a)
        val cx = uy * vz - uz * vy
        val cy = uz * vx - ux * vz
        val cz = ux * vy - uy * vx
        return sqrt(cx * cx + cy * cy + cz * cz) / len
    }

    /** Returns null until at least two base corners are placed. */
    fun box(points: List<Vec3>): BoxDims? {
        if (points.size < 2) return null
        val width = points[0].distanceTo(points[1])
        val depth = if (points.size >= 3) distanceToLine(points[2], points[0], points[1]) else null
        val height = if (points.size >= 4) heightAbove(points.take(3), points[3]) else null
        return BoxDims(width, depth, height)
    }
}
