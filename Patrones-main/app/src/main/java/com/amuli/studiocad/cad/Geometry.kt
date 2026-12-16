package com.amuli.studiocad.cad

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Punto 2D en milímetros. */
data class Pt(val x: Double, val y: Double) {
    operator fun plus(o: Pt): Pt = Pt(x + o.x, y + o.y)
    operator fun minus(o: Pt): Pt = Pt(x - o.x, y - o.y)
    operator fun times(k: Double): Pt = Pt(x * k, y * k)
    fun len(): Double = sqrt(x * x + y * y)
    fun dist(o: Pt): Double = (this - o).len()
}

/**
 * Nodo Bézier. Los campos inX/inY y outX/outY son desplazamientos RELATIVOS al nodo
 * de los puntos de control. Si valen 0 el tramo es recto.
 */
data class BezierNode(
    val x: Double,
    val y: Double,
    val inX: Double = 0.0,
    val inY: Double = 0.0,
    val outX: Double = 0.0,
    val outY: Double = 0.0,
    val smooth: Boolean = false
) {
    fun pt(): Pt = Pt(x, y)
    fun ctrlIn(): Pt = Pt(x + inX, y + inY)
    fun ctrlOut(): Pt = Pt(x + outX, y + outY)
    fun hasIn(): Boolean = inX != 0.0 || inY != 0.0
    fun hasOut(): Boolean = outX != 0.0 || outY != 0.0
}

class Bounds(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double) {
    val w: Double get() = maxX - minX
    val h: Double get() = maxY - minY
}

/** Polilínea aplanada. segEdge[k] = índice de arista del segmento k (pts[k] -> pts[k+1]). */
class FlatPath(val pts: List<Pt>, val segEdge: List<Int>)

object Geo {
    fun lerp(a: Pt, b: Pt, t: Double): Pt = Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    fun cubic(p0: Pt, p1: Pt, p2: Pt, p3: Pt, t: Double): Pt {
        val u = 1.0 - t
        val a = u * u * u
        val b = 3.0 * u * u * t
        val c = 3.0 * u * t * t
        val d = t * t * t
        return Pt(
            a * p0.x + b * p1.x + c * p2.x + d * p3.x,
            a * p0.y + b * p1.y + c * p2.y + d * p3.y
        )
    }

    fun edgeIsCurved(a: BezierNode, b: BezierNode): Boolean = a.hasOut() || b.hasIn()

    fun edgePoint(a: BezierNode, b: BezierNode, t: Double): Pt {
        return cubic(a.pt(), a.ctrlOut(), b.ctrlIn(), b.pt(), t)
    }

    fun edgeLength(a: BezierNode, b: BezierNode): Double {
        if (!edgeIsCurved(a, b)) return a.pt().dist(b.pt())
        var total = 0.0
        var prev = a.pt()
        val n = 24
        for (i in 1..n) {
            val p = edgePoint(a, b, i.toDouble() / n)
            total += prev.dist(p)
            prev = p
        }
        return total
    }

    fun flatten(nodes: List<BezierNode>, closed: Boolean, steps: Int): FlatPath {
        val pts = ArrayList<Pt>()
        val seg = ArrayList<Int>()
        val n = nodes.size
        if (n == 0) return FlatPath(pts, seg)
        val edges = if (closed) n else n - 1
        for (i in 0 until edges) {
            val a = nodes[i]
            val b = nodes[(i + 1) % n]
            pts.add(a.pt())
            seg.add(i)
            if (edgeIsCurved(a, b)) {
                for (k in 1 until steps) {
                    pts.add(edgePoint(a, b, k.toDouble() / steps))
                    seg.add(i)
                }
            }
        }
        if (!closed) {
            pts.add(nodes[n - 1].pt())
        }
        return FlatPath(pts, seg)
    }

    fun bounds(pts: List<Pt>): Bounds {
        if (pts.isEmpty()) return Bounds(0.0, 0.0, 0.0, 0.0)
        var minX = pts[0].x
        var maxX = pts[0].x
        var minY = pts[0].y
        var maxY = pts[0].y
        for (p in pts) {
            minX = min(minX, p.x)
            maxX = max(maxX, p.x)
            minY = min(minY, p.y)
            maxY = max(maxY, p.y)
        }
        return Bounds(minX, minY, maxX, maxY)
    }

    /** Área con signo (fórmula del zapatero). */
    fun signedArea(pts: List<Pt>): Double {
        var s = 0.0
        val n = pts.size
        for (i in 0 until n) {
            val a = pts[i]
            val b = pts[(i + 1) % n]
            s += a.x * b.y - b.x * a.y
        }
        return s / 2.0
    }

    fun area(pts: List<Pt>): Double = abs(signedArea(pts))

    fun pathLength(pts: List<Pt>, closed: Boolean): Double {
        var s = 0.0
        for (i in 0 until pts.size - 1) s += pts[i].dist(pts[i + 1])
        if (closed && pts.size > 1) s += pts[pts.size - 1].dist(pts[0])
        return s
    }

    fun rotate(pts: List<Pt>, deg: Double): List<Pt> {
        val r = Math.toRadians(deg)
        val c = cos(r)
        val s = sin(r)
        return pts.map { Pt(it.x * c - it.y * s, it.x * s + it.y * c) }
    }

    fun rotatePt(p: Pt, deg: Double): Pt {
        val r = Math.toRadians(deg)
        val c = cos(r)
        val s = sin(r)
        return Pt(p.x * c - p.y * s, p.x * s + p.y * c)
    }

    fun translate(pts: List<Pt>, dx: Double, dy: Double): List<Pt> = pts.map { Pt(it.x + dx, it.y + dy) }

    fun angleDeg(a: Pt, b: Pt): Double = Math.toDegrees(atan2(b.y - a.y, b.x - a.x))

    private fun cross(ax: Double, ay: Double, bx: Double, by: Double): Double = ax * by - ay * bx

    /**
     * Desfase de un polígono cerrado con distancia por segmento (margen de costura).
     * dist[k] corresponde al segmento pts[k] -> pts[k+1].
     */
    fun offsetPolygon(ptsIn: List<Pt>, distIn: List<Double>): List<Pt> {
        // limpiar segmentos de longitud cero
        val pts = ArrayList<Pt>()
        val dist = ArrayList<Double>()
        val nIn = ptsIn.size
        for (i in 0 until nIn) {
            val a = ptsIn[i]
            val b = ptsIn[(i + 1) % nIn]
            if (a.dist(b) > 1e-6) {
                pts.add(a)
                dist.add(if (i < distIn.size) distIn[i] else 0.0)
            }
        }
        val n = pts.size
        if (n < 3) return ptsIn
        val sgn = if (signedArea(pts) >= 0.0) 1.0 else -1.0
        val dirX = DoubleArray(n)
        val dirY = DoubleArray(n)
        val nrmX = DoubleArray(n)
        val nrmY = DoubleArray(n)
        for (i in 0 until n) {
            val a = pts[i]
            val b = pts[(i + 1) % n]
            val l = a.dist(b)
            dirX[i] = (b.x - a.x) / l
            dirY[i] = (b.y - a.y) / l
            nrmX[i] = sgn * dirY[i]
            nrmY[i] = -sgn * dirX[i]
        }
        val out = ArrayList<Pt>()
        for (i in 0 until n) {
            val p = (i + n - 1) % n // segmento previo
            val q = i // segmento actual
            val v = pts[i]
            val dp = dist[p]
            val dq = dist[q]
            val ax = v.x + nrmX[p] * dp
            val ay = v.y + nrmY[p] * dp
            val bx = v.x + nrmX[q] * dq
            val by = v.y + nrmY[q] * dq
            val cr = cross(dirX[p], dirY[p], dirX[q], dirY[q])
            if (abs(cr) < 1e-4) {
                out.add(Pt((ax + bx) / 2.0, (ay + by) / 2.0))
            } else {
                val t = cross(bx - ax, by - ay, dirX[q], dirY[q]) / cr
                val ix = ax + dirX[p] * t
                val iy = ay + dirY[p] * t
                val md = sqrt((ix - v.x) * (ix - v.x) + (iy - v.y) * (iy - v.y))
                val limit = 3.0 * max(max(dp, dq), 1.0)
                if (md > limit) {
                    out.add(Pt(ax, ay))
                    out.add(Pt(bx, by))
                } else {
                    out.add(Pt(ix, iy))
                }
            }
        }
        return out
    }

    private fun segIntersect(a: Pt, b: Pt, c: Pt, d: Pt): Boolean {
        val d1 = cross(b.x - a.x, b.y - a.y, c.x - a.x, c.y - a.y)
        val d2 = cross(b.x - a.x, b.y - a.y, d.x - a.x, d.y - a.y)
        val d3 = cross(d.x - c.x, d.y - c.y, a.x - c.x, a.y - c.y)
        val d4 = cross(d.x - c.x, d.y - c.y, b.x - c.x, b.y - c.y)
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
    }

    fun pointInPolygon(p: Pt, poly: List<Pt>): Boolean {
        var inside = false
        var j = poly.size - 1
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[j]
            if ((a.y > p.y) != (b.y > p.y) &&
                p.x < (b.x - a.x) * (p.y - a.y) / (b.y - a.y) + a.x
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    fun polygonsOverlap(p: List<Pt>, q: List<Pt>): Boolean {
        if (p.size < 3 || q.size < 3) return false
        val bp = bounds(p)
        val bq = bounds(q)
        if (bp.maxX < bq.minX || bq.maxX < bp.minX || bp.maxY < bq.minY || bq.maxY < bp.minY) return false
        for (i in p.indices) {
            val a = p[i]
            val b = p[(i + 1) % p.size]
            for (j in q.indices) {
                val c = q[j]
                val d = q[(j + 1) % q.size]
                if (segIntersect(a, b, c, d)) return true
            }
        }
        if (pointInPolygon(p[0], q)) return true
        if (pointInPolygon(q[0], p)) return true
        return false
    }

    /** Distancia de un punto a un segmento y parámetro t del punto más cercano. */
    fun distToSegment(p: Pt, a: Pt, b: Pt): Pair<Double, Double> {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val l2 = dx * dx + dy * dy
        var t = if (l2 < 1e-9) 0.0 else ((p.x - a.x) * dx + (p.y - a.y) * dy) / l2
        t = t.coerceIn(0.0, 1.0)
        val cx = a.x + dx * t
        val cy = a.y + dy * t
        val d = sqrt((p.x - cx) * (p.x - cx) + (p.y - cy) * (p.y - cy))
        return Pair(d, t)
    }

    /** Simplificación Ramer-Douglas-Peucker. */
    fun simplify(pts: List<Pt>, eps: Double): List<Pt> {
        if (pts.size < 3) return pts
        var idx = -1
        var maxD = 0.0
        val a = pts[0]
        val b = pts[pts.size - 1]
        for (i in 1 until pts.size - 1) {
            val d = distToSegment(pts[i], a, b).first
            if (d > maxD) {
                maxD = d
                idx = i
            }
        }
        if (maxD > eps && idx > 0) {
            val left = simplify(pts.subList(0, idx + 1), eps)
            val right = simplify(pts.subList(idx, pts.size), eps)
            val res = ArrayList<Pt>(left)
            res.addAll(right.subList(1, right.size))
            return res
        }
        return listOf(a, b)
    }

    fun ceilDiv(a: Double, b: Double): Int = ceil(a / b).toInt()
}
