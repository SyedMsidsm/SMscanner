package io.github.syedmsidsm.smscanner.domain.scan

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

enum class CropHandle {
    TL, TR, BR, BL,
    TOP, RIGHT, BOTTOM, LEFT,
}

/**
 * Pure-Kotlin crop quad geometry, handle dragging, snapping, crossing detection,
 * and perspective warp output sizing (SPEC Block 4 step 2).
 * All coordinates are normalized to [0f..1f] relative to the upright original photo.
 */
object CropGeometry {

    val FULL_PHOTO_QUAD = Quad(
        tl = QuadPoint(0f, 0f),
        tr = QuadPoint(1f, 0f),
        br = QuadPoint(1f, 1f),
        bl = QuadPoint(0f, 1f),
    )

    fun fromNormalizedList(coords: List<Float>?): Quad? {
        if (coords == null || coords.size != 8) return null
        return Quad(
            tl = QuadPoint(coords[0].coerceIn(0f, 1f), coords[1].coerceIn(0f, 1f)),
            tr = QuadPoint(coords[2].coerceIn(0f, 1f), coords[3].coerceIn(0f, 1f)),
            br = QuadPoint(coords[4].coerceIn(0f, 1f), coords[5].coerceIn(0f, 1f)),
            bl = QuadPoint(coords[6].coerceIn(0f, 1f), coords[7].coerceIn(0f, 1f)),
        )
    }

    fun toNormalizedList(q: Quad): List<Float> = listOf(
        q.tl.x.coerceIn(0f, 1f),
        q.tl.y.coerceIn(0f, 1f),
        q.tr.x.coerceIn(0f, 1f),
        q.tr.y.coerceIn(0f, 1f),
        q.br.x.coerceIn(0f, 1f),
        q.br.y.coerceIn(0f, 1f),
        q.bl.x.coerceIn(0f, 1f),
        q.bl.y.coerceIn(0f, 1f),
    )

    fun handlePoint(q: Quad, handle: CropHandle): QuadPoint = when (handle) {
        CropHandle.TL -> q.tl
        CropHandle.TR -> q.tr
        CropHandle.BR -> q.br
        CropHandle.BL -> q.bl
        CropHandle.TOP -> midpoint(q.tl, q.tr)
        CropHandle.RIGHT -> midpoint(q.tr, q.br)
        CropHandle.BOTTOM -> midpoint(q.br, q.bl)
        CropHandle.LEFT -> midpoint(q.bl, q.tl)
    }

    /**
     * Moves either a single corner or translates both endpoints of an edge (keeping it parallel),
     * clamped inside [0, 1] and optionally snapping to [snapTarget] within [snapRadius].
     */
    fun dragHandle(
        quad: Quad,
        handle: CropHandle,
        deltaX: Float,
        deltaY: Float,
        snapTarget: Quad? = null,
        snapRadius: Float = 0.02f,
    ): Quad = when (handle) {
        CropHandle.TL -> quad.copy(tl = moveCorner(quad.tl, deltaX, deltaY, snapTarget?.tl, snapRadius))
        CropHandle.TR -> quad.copy(tr = moveCorner(quad.tr, deltaX, deltaY, snapTarget?.tr, snapRadius))
        CropHandle.BR -> quad.copy(br = moveCorner(quad.br, deltaX, deltaY, snapTarget?.br, snapRadius))
        CropHandle.BL -> quad.copy(bl = moveCorner(quad.bl, deltaX, deltaY, snapTarget?.bl, snapRadius))
        CropHandle.TOP -> {
            val (a, b) = moveEdge(quad.tl, quad.tr, deltaX, deltaY)
            quad.copy(tl = a, tr = b)
        }
        CropHandle.RIGHT -> {
            val (a, b) = moveEdge(quad.tr, quad.br, deltaX, deltaY)
            quad.copy(tr = a, br = b)
        }
        CropHandle.BOTTOM -> {
            val (a, b) = moveEdge(quad.br, quad.bl, deltaX, deltaY)
            quad.copy(br = a, bl = b)
        }
        CropHandle.LEFT -> {
            val (a, b) = moveEdge(quad.bl, quad.tl, deltaX, deltaY)
            quad.copy(bl = a, tl = b)
        }
    }

    /**
     * Returns true if the quad is self-intersecting, concave/folded, or collapsed to near-zero area.
     */
    fun isCrossedOrInvalid(q: Quad): Boolean {
        if (q.area() < 0.005f) return true
        // Non-adjacent edges must not intersect
        if (segmentsIntersect(q.tl, q.tr, q.br, q.bl)) return true
        if (segmentsIntersect(q.tr, q.br, q.bl, q.tl)) return true
        // All 4 cross products around the loop must have the same strict sign (strictly convex)
        val pts = q.points()
        var positive = 0
        var negative = 0
        for (i in 0 until 4) {
            val a = pts[i]
            val b = pts[(i + 1) % 4]
            val c = pts[(i + 2) % 4]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (cross > 1e-6f) positive++
            else if (cross < -1e-6f) negative++
            else return true
        }
        return positive != 4 && negative != 4
    }

    /**
     * Computes perspective-warped output dimensions preserving the physical aspect ratio of the page,
     * capped at [maxLongSide] (3508 px = A4 at 300 dpi).
     */
    fun computeWarpSize(
        quad: Quad,
        srcWidth: Int,
        srcHeight: Int,
        maxLongSide: Int = 3508,
    ): Pair<Int, Int> {
        val sw = srcWidth.coerceAtLeast(1).toDouble()
        val sh = srcHeight.coerceAtLeast(1).toDouble()
        fun dist(a: QuadPoint, b: QuadPoint): Double =
            hypot((b.x - a.x) * sw, (b.y - a.y) * sh)

        val topW = dist(quad.tl, quad.tr)
        val botW = dist(quad.bl, quad.br)
        val leftH = dist(quad.tl, quad.bl)
        val rightH = dist(quad.tr, quad.br)

        var outW = max(topW, botW).coerceAtLeast(64.0)
        var outH = max(leftH, rightH).coerceAtLeast(64.0)
        val longSide = max(outW, outH)
        if (longSide > maxLongSide) {
            val scale = maxLongSide.toDouble() / longSide
            outW *= scale
            outH *= scale
        }
        return outW.roundToInt().coerceAtLeast(64) to outH.roundToInt().coerceAtLeast(64)
    }

    private fun midpoint(a: QuadPoint, b: QuadPoint) =
        QuadPoint((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f)

    private fun moveCorner(
        p: QuadPoint,
        dx: Float,
        dy: Float,
        snap: QuadPoint?,
        snapRadius: Float,
    ): QuadPoint {
        val nx = (p.x + dx).coerceIn(0f, 1f)
        val ny = (p.y + dy).coerceIn(0f, 1f)
        if (snap != null && hypot((nx - snap.x).toDouble(), (ny - snap.y).toDouble()) <= snapRadius) {
            return QuadPoint(snap.x.coerceIn(0f, 1f), snap.y.coerceIn(0f, 1f))
        }
        return QuadPoint(nx, ny)
    }

    private fun moveEdge(
        a: QuadPoint,
        b: QuadPoint,
        dx: Float,
        dy: Float,
    ): Pair<QuadPoint, QuadPoint> {
        // Clamp delta jointly so the edge stays strictly parallel and inside [0, 1]
        val minDx = max(-a.x, -b.x)
        val maxDx = kotlin.math.min(1f - a.x, 1f - b.x)
        val minDy = max(-a.y, -b.y)
        val maxDy = kotlin.math.min(1f - a.y, 1f - b.y)
        val cdx = dx.coerceIn(minDx, maxDx)
        val cdy = dy.coerceIn(minDy, maxDy)
        return QuadPoint(a.x + cdx, a.y + cdy) to QuadPoint(b.x + cdx, b.y + cdy)
    }

    private fun segmentsIntersect(a: QuadPoint, b: QuadPoint, c: QuadPoint, d: QuadPoint): Boolean {
        fun ccw(p1: QuadPoint, p2: QuadPoint, p3: QuadPoint): Float =
            (p3.y - p1.y) * (p2.x - p1.x) - (p2.y - p1.y) * (p3.x - p1.x)
        val d1 = ccw(a, b, c)
        val d2 = ccw(a, b, d)
        val d3 = ccw(c, d, a)
        val d4 = ccw(c, d, b)
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) &&
            ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
    }

    fun isFullPhoto(q: Quad, eps: Float = 0.005f): Boolean =
        abs(q.tl.x) < eps && abs(q.tl.y) < eps &&
            abs(q.tr.x - 1f) < eps && abs(q.tr.y) < eps &&
            abs(q.br.x - 1f) < eps && abs(q.br.y - 1f) < eps &&
            abs(q.bl.x) < eps && abs(q.bl.y - 1f) < eps
}
