package com.amuli.studiocad.nesting

import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.model.SizeCatalog
import kotlin.math.max

/** Forma de tender la tela. layers = capas que se cortan a la vez. */
enum class FabricMode(val label: String, val layers: Int) {
    OPEN("Tela abierta (1 capa)", 1),
    FOLDED("Doblada al lomo (2 capas)", 2),
    TUBULAR("Tubular (2 capas)", 2)
}

enum class NestStrategy(val label: String) {
    AUTO("Automático (menor consumo)"),
    BY_PART("Por partes: espaldas, delanteras, mangas"),
    BY_SIZE("Por talla (grandes primero)")
}

/**
 * fabricW en mm. Abierta: ancho útil. Doblada: ancho abierto (se usa la mitad).
 * Tubular: ancho plano del tubo (se cortan las dos capas a la vez).
 */
data class NestConfig(
    val fabricW: Double,
    val margin: Double,
    val gap: Double,
    val mode: FabricMode,
    val strategy: NestStrategy = NestStrategy.AUTO,
    val effort: Int = 1,
    val oneWay: Boolean = false
) {
    val folded: Boolean get() = mode == FabricMode.FOLDED
    val layers: Int get() = mode.layers
}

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
    val unplaced: Int,
    val pieces: Int = 0
)

object NestRules {
    /** Piezas de rib (cuello, puños, puño de basta). Van en otra tela salvo que se indique lo contrario. */
    fun isRib(p: PatternPiece): Boolean {
        val n = p.name.lowercase()
        return n.contains("rib") && !n.contains("ribete")
    }

    fun partRank(p: PatternPiece): Int {
        val n = p.name.lowercase()
        if (n.contains("espalda")) return 0
        if (n.contains("delantero")) return 1
        if (p.group == "Cuerpo") return 2
        if (p.group == "Manga") return 3
        if (p.group == "Cuello") return 4
        return 5
    }

    fun sizeRank(label: String): Int {
        val k = SizeCatalog.kids.indexOf(label)
        if (k >= 0) return k
        val a = SizeCatalog.adults.indexOf(label)
        if (a >= 0) return 20 + a
        return 50
    }
}

object Nester {
    private const val STEPS = 10

    private class NestUnit(
        val piece: PatternPiece,
        val xs: DoubleArray,
        val ys: DoubleArray,
        val area: Double,
        val extent: Double,
        val anchor: Boolean,
        val rots: IntArray
    )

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

    fun layoutWidth(cfg: NestConfig): Double = if (cfg.folded) cfg.fabricW / 2.0 else cfg.fabricW

    fun metrics(gs: List<PlacedGeom>, cfg: NestConfig, unplaced: Int): NestMetrics {
        var maxY = 0.0
        var used = 0.0
        for (g in gs) {
            val b = Geo.bounds(g.cut)
            maxY = max(maxY, b.maxY)
            used += Geo.area(g.cut)
        }
        if (gs.isEmpty()) return NestMetrics(0.0, 0.0, 0.0, unplaced, 0)
        val length = maxY + cfg.margin
        val eff = (used / (layoutWidth(cfg) * length) * 100.0).coerceIn(0.0, 100.0)
        return NestMetrics(length, eff, 100.0 - eff, unplaced, gs.size)
    }

    /** Área de tela consumida (mm²) según el modo: el tubular gasta el doble del ancho plano. */
    fun fabricAreaMm2(cfg: NestConfig, lengthMm: Double): Double {
        val widthTotal = if (cfg.mode == FabricMode.TUBULAR) cfg.fabricW * 2.0 else cfg.fabricW
        return widthTotal * lengthMm
    }

    /** Piezas que sobran por cortar en doble capa (cantidades impares). */
    fun extraPieces(items: List<CutItem>, cfg: NestConfig): Int {
        if (cfg.layers <= 1) return 0
        var extra = 0
        for (item in items) {
            val cnt = (item.qty + cfg.layers - 1) / cfg.layers
            extra += cnt * cfg.layers - item.qty
        }
        return extra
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

    private fun runOnce(
        order: List<NestUnit>,
        cfg: NestConfig,
        layoutW: Double,
        leftMargin: Double,
        cell: Double
    ): Pair<List<Placement>, Int> {
        val cu = ArrayList<NestCore.Item>()
        for (u in order) {
            val c = NestCore.Item()
            c.x = u.xs
            c.y = u.ys
            c.rots = u.rots
            c.anchorLeft = u.anchor
            cu.add(c)
        }
        val res = NestCore.run(cu, layoutW, leftMargin, cfg.margin, cfg.margin, cfg.gap, cell)
        val out = ArrayList<Placement>()
        var uid = 1
        for (i in order.indices) {
            if (res.rot[i] < 0) continue
            out.add(Placement(uid, order[i].piece, res.rot[i], res.px[i], res.py[i]))
            uid += 1
        }
        return Pair(out, res.unplaced)
    }

    /** Devuelve (placements, cantidad sin ubicar). */
    fun nest(items: List<CutItem>, cfg: NestConfig): Pair<List<Placement>, Int> {
        val layoutW = layoutWidth(cfg)
        val leftMargin = if (cfg.folded) 0.0 else cfg.margin
        val units = ArrayList<NestUnit>()
        for (item in items) {
            val piece = item.piece
            val count = if (cfg.layers > 1) (item.qty + cfg.layers - 1) / cfg.layers else item.qty
            if (count <= 0) continue
            val poly = piece.cutPolygon(!cfg.folded, STEPS)
            if (poly.size < 3) continue
            val xs = DoubleArray(poly.size)
            val ys = DoubleArray(poly.size)
            for (i in poly.indices) {
                xs[i] = poly[i].x
                ys[i] = poly[i].y
            }
            val area = Geo.area(poly)
            val b = Geo.bounds(poly)
            val anchor = cfg.folded && piece.onFold
            val rots: IntArray = if (anchor) {
                intArrayOf(0)
            } else if (piece.rotationFree) {
                intArrayOf(0, 90, 180, 270)
            } else if (cfg.oneWay) {
                intArrayOf(0)
            } else {
                intArrayOf(0, 180)
            }
            for (k in 0 until count) {
                units.add(NestUnit(piece, xs, ys, area, max(b.w, b.h), anchor, rots))
            }
        }
        if (units.isEmpty()) return Pair(emptyList(), 0)

        val cell = if (cfg.effort <= 0) 8.0 else if (cfg.effort >= 2) 4.0 else 5.0
        val orders = ArrayList<List<NestUnit>>()
        if (cfg.strategy == NestStrategy.BY_PART) {
            orders.add(units.sortedWith(compareBy<NestUnit>({ NestRules.partRank(it.piece) }, { -it.area })))
        } else if (cfg.strategy == NestStrategy.BY_SIZE) {
            orders.add(units.sortedWith(compareBy<NestUnit>({ -NestRules.sizeRank(it.piece.sizeLabel) }, { -it.area })))
        } else {
            orders.add(units.sortedByDescending { it.area })
            if (cfg.effort >= 1) orders.add(units.sortedByDescending { it.extent })
            if (cfg.effort >= 2) {
                orders.add(units.sortedWith(compareBy<NestUnit>({ -NestRules.sizeRank(it.piece.sizeLabel) }, { -it.area })))
            }
        }

        var best: Pair<List<Placement>, Int>? = null
        var bestScore = Double.MAX_VALUE
        for (order in orders) {
            val r = runOnce(order, cfg, layoutW, leftMargin, cell)
            val len = metrics(geoms(r.first, cfg), cfg, 0).lengthMm
            val score = r.second * 1.0e9 + len
            if (score < bestScore) {
                bestScore = score
                best = r
            }
        }
        return best ?: Pair(emptyList(), 0)
    }
}
