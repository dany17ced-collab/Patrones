package com.amuli.studiocad.nesting

import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.Pt
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/** fabricW en mm. folded = tela doblada / tubular (se corta a doble capa). */
data class NestConfig(
    val fabricW: Double,
    val margin: Double,
    val gap: Double,
    val folded: Boolean
)

/** qty = cantidad total de esa pieza a cortar. */
class CutItem(val piece: PatternPiece, val qty: Int)

/** (x, y) = esquina superior izquierda del contorno de corte ya rotado, en mm de la mesa. */
data class Placement(val uid: Int, val piece: PatternPiece, val rot: Int, val x: Double, val y: Double)

class PlacedGeom(
    val pl: Placement,
    val cut: List<Pt>,
    val sew: List<Pt>,
    val grainA: Pt,
    val grainB: Pt,
    val notches: List<Pt>
)

class NestMetrics(
    val lengthMm: Double,
    val efficiency: Double,
    val wastePct: Double,
    val unplaced: Int
)

object Nester {
    private const val STEPS = 10
    private const val CELL = 10.0
    private const val NONE = Int.MAX_VALUE

    private class NestUnit(val piece: PatternPiece, val poly: List<Pt>, val area: Double)

    fun geom(pl: Placement, cfg: NestConfig): PlacedGeom {
        val p = pl.piece
        val mirror = !cfg.folded
        val cutBase = p.cutPolygon(mirror, STEPS)
        val sewBase = p.sewPolygon(mirror, STEPS)
        val rot = pl.rot.toDouble()
        val cutR = Geo.rotate(cutBase, rot)
        val b = Geo.bounds(cutR)
        val dx = pl.x - b.minX
        val dy = pl.y - b.minY
        val cut = Geo.translate(cutR, dx, dy)
        val sew = Geo.translate(Geo.rotate(sewBase, rot), dx, dy)
        val ga = Geo.rotatePt(Pt(p.grain.x1, p.grain.y1), rot)
        val gb = Geo.rotatePt(Pt(p.grain.x2, p.grain.y2), rot)
        val notchPts = ArrayList<Pt>()
        for (n in p.notches) {
            val np = Geo.rotatePt(p.notchPoint(n), rot)
            notchPts.add(Pt(np.x + dx, np.y + dy))
        }
        return PlacedGeom(
            pl, cut, sew,
            Pt(ga.x + dx, ga.y + dy), Pt(gb.x + dx, gb.y + dy), notchPts
        )
    }

    fun geoms(pls: List<Placement>, cfg: NestConfig): List<PlacedGeom> = pls.map { geom(it, cfg) }

    fun metrics(gs: List<PlacedGeom>, cfg: NestConfig, unplaced: Int): NestMetrics {
        var maxY = 0.0
        var used = 0.0
        for (g in gs) {
            val b = Geo.bounds(g.cut)
            maxY = max(maxY, b.maxY)
            used += Geo.area(g.cut)
        }
        if (gs.isEmpty()) return NestMetrics(0.0, 0.0, 0.0, unplaced)
        if (cfg.folded) used *= 2.0
        val length = maxY + cfg.margin
        val eff = (used / (cfg.fabricW * length) * 100.0).coerceIn(0.0, 100.0)
        return NestMetrics(length, eff, 100.0 - eff, unplaced)
    }

    fun overlapping(gs: List<PlacedGeom>): Set<Int> {
        val res = HashSet<Int>()
        for (i in gs.indices) {
            for (j in i + 1 until gs.size) {
                if (Geo.polygonsOverlap(gs[i].cut, gs[j].cut)) {
                    res.add(gs[i].pl.uid)
                    res.add(gs[j].pl.uid)
                }
            }
        }
        return res
    }

    /** Devuelve (placements, cantidad sin ubicar). */
    fun nest(items: List<CutItem>, cfg: NestConfig): Pair<List<Placement>, Int> {
        val layoutW = if (cfg.folded) cfg.fabricW / 2.0 else cfg.fabricW
        val leftMargin = if (cfg.folded) 0.0 else cfg.margin
        val cols = max(1, ((layoutW - leftMargin - cfg.margin) / CELL).toInt())
        val skyline = IntArray(cols)
        val g = ceil(cfg.gap / 2.0 / CELL).toInt()

        val units = ArrayList<NestUnit>()
        for (item in items) {
            val piece = item.piece
            val count = if (cfg.folded && !piece.onFold) (item.qty + 1) / 2 else item.qty
            if (count <= 0) continue
            val poly = piece.cutPolygon(!cfg.folded, STEPS)
            val area = Geo.area(poly)
            for (k in 0 until count) units.add(NestUnit(piece, poly, area))
        }
        units.sortByDescending { it.area }

        val out = ArrayList<Placement>()
        var unplaced = 0
        var uid = 1
        for (u in units) {
            val foldPiece = cfg.folded && u.piece.onFold
            val rots: List<Int> = if (foldPiece) listOf(0) else if (u.piece.rotationFree) listOf(0, 90, 180, 270) else listOf(0, 180)
            var bestScore = Long.MAX_VALUE
            var bestX = 0
            var bestY = 0
            var bestRot = -1
            var bestProfBot: IntArray? = null
            var bestProfTop: IntArray? = null
            for (rot in rots) {
                val rp = Geo.rotate(u.poly, rot.toDouble())
                val b = Geo.bounds(rp)
                val norm = Geo.translate(rp, -b.minX, -b.minY)
                val pw = max(1, ceil(b.w / CELL).toInt())
                val top = IntArray(pw)
                val bot = IntArray(pw)
                for (c in 0 until pw) {
                    val xc = (c + 0.5) * CELL
                    var mn = Double.MAX_VALUE
                    var mx = -Double.MAX_VALUE
                    var found = false
                    for (i in norm.indices) {
                        val p = norm[i]
                        val q = norm[(i + 1) % norm.size]
                        if ((p.x <= xc) != (q.x <= xc)) {
                            val t = (xc - p.x) / (q.x - p.x)
                            val y = p.y + (q.y - p.y) * t
                            if (y < mn) mn = y
                            if (y > mx) mx = y
                            found = true
                        }
                    }
                    if (found) {
                        top[c] = floor(mn / CELL).toInt()
                        bot[c] = ceil(mx / CELL).toInt()
                    } else {
                        top[c] = NONE
                        bot[c] = NONE
                    }
                }
                val pw2 = pw + 2 * g
                val top3 = IntArray(pw2)
                val bot3 = IntArray(pw2)
                for (c2 in 0 until pw2) {
                    var mnT = NONE
                    var mxB = -1
                    for (j in (c2 - 2 * g)..c2) {
                        if (j < 0 || j >= pw) continue
                        if (top[j] == NONE) continue
                        if (top[j] < mnT) mnT = top[j]
                        if (bot[j] > mxB) mxB = bot[j]
                    }
                    if (mnT == NONE) {
                        top3[c2] = NONE
                        bot3[c2] = NONE
                    } else {
                        top3[c2] = mnT
                        bot3[c2] = mxB + 2 * g
                    }
                }
                val xMin = if (foldPiece) -g else 0
                val xMax = if (foldPiece) -g else cols - pw2
                var x = xMin
                while (x <= xMax) {
                    var y = 0
                    var maxBot = 0
                    var valid = true
                    for (c2 in 0 until pw2) {
                        if (top3[c2] == NONE) continue
                        val idx = x + c2
                        if (idx < 0) continue
                        if (idx >= cols) {
                            valid = false
                            break
                        }
                        val need = skyline[idx] - top3[c2]
                        if (need > y) y = need
                        if (bot3[c2] > maxBot) maxBot = bot3[c2]
                    }
                    if (valid) {
                        val score = (y + maxBot).toLong() * 100000L + (x + g + 1000).toLong()
                        if (score < bestScore) {
                            bestScore = score
                            bestX = x
                            bestY = y
                            bestRot = rot
                            bestProfBot = bot3
                            bestProfTop = top3
                        }
                    }
                    x += 1
                }
            }
            val pb = bestProfBot
            val pt = bestProfTop
            if (bestRot < 0 || pb == null || pt == null) {
                unplaced += 1
                continue
            }
            for (c2 in pb.indices) {
                if (pt[c2] == NONE) continue
                val idx = bestX + c2
                if (idx < 0 || idx >= cols) continue
                val nv = bestY + pb[c2] + 1
                if (nv > skyline[idx]) skyline[idx] = nv
            }
            val xr = leftMargin + (bestX + g) * CELL
            val yr = cfg.margin + (bestY + g) * CELL
            out.add(Placement(uid, u.piece, bestRot, xr, yr))
            uid += 1
        }
        return Pair(out, unplaced)
    }
}
