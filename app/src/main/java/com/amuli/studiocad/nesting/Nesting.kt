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

/** Hilo de la tela respecto al largo del tendido. */
enum class GrainMode(val label: String) {
    ALONG("Hilo a lo largo (piezas paradas)"),
    ACROSS("Hilo a lo ancho (piezas echadas)")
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
    val oneWay: Boolean = false,
    /** Tubular: las piezas con doblez van como mitades pegadas a los bordes del tubo (1 pieza por colocación). */
    val tubeFold: Boolean = false,
    val grain: GrainMode = GrainMode.ALONG
) {
    val folded: Boolean get() = mode == FabricMode.FOLDED
    val layers: Int get() = mode.layers
}

/** qty = cantidad total de esa pieza a cortar. */
class CutItem(val piece: PatternPiece, val qty: Int)

/** (x, y) = esquina superior izquierda del contorno de corte ya rotado, en mm de la mesa. */
data class Placement(
    val uid: Int,
    val piece: PatternPiece,
    val rot: Int,
    val x: Double,
    val y: Double,
    /** true = mitad espejada para pegarla al doblez derecho. */
    val flip: Boolean = false
)

class PlacedGeom(
    val pl: Placement,
    val cut: List<Pt>,
    val sew: List<Pt>,
    val grainA: Pt,
    val grainB: Pt,
    val notches: List<Pt>
)

/** Resultado de acomodar: qué configuración terminó usándose (puede cambiar si se probaron varias formas de tender). */
class NestOutcome(val placements: List<Placement>, val unplaced: Int, val cfg: NestConfig)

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

    /** Rótulo corto como en los cuadros: talla + letra (8D delantera, 8E espalda, 8B bolsillo, 8T tapa). */
    fun shortName(p: PatternPiece): String {
        val n = p.name.lowercase()
        val code = if (n.contains("delantero")) "D"
        else if (n.contains("espalda")) "E"
        else if (n.contains("bolsillo") || n.contains("parche") || n.contains("canguro")) "B"
        else if (n.startsWith("tapa ") || n.contains(" tapa") || n.startsWith("tapa")) "T"
        else if (n.contains("manga")) "M"
        else if (n.contains("cuello")) "C"
        else if (n.contains("puño") || n.contains("puno")) "Pu"
        else if (n.contains("pretina") || n.contains("cintura")) "Pr"
        else p.name
        return p.sizeLabel + code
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
        val anchor: Int,
        val rots: IntArray
    )

    /** La pieza se corta como mitad pegada a un doblez (en vez de entera). */
    fun halfFold(p: PatternPiece, cfg: NestConfig): Boolean {
        if (!p.onFold) return false
        if (cfg.grain == GrainMode.ACROSS) return false
        return cfg.folded || (cfg.mode == FabricMode.TUBULAR && cfg.tubeFold)
    }

    private fun flipX(pts: List<Pt>): List<Pt> = pts.map { Pt(-it.x, it.y) }

    fun geom(pl: Placement, cfg: NestConfig): PlacedGeom {
        val p = pl.piece
        val mirror = !halfFold(p, cfg)
        var cutBase = p.cutPolygon(mirror, STEPS)
        var sewBase = p.sewPolygon(mirror, STEPS)
        if (pl.flip) {
            cutBase = flipX(cutBase)
            sewBase = flipX(sewBase)
        }
        val rot = pl.rot.toDouble()
        val cutR = Geo.rotate(cutBase, rot)
        val b = Geo.bounds(cutR)
        val dx = pl.x - b.minX
        val dy = pl.y - b.minY
        val cut = Geo.translate(cutR, dx, dy)
        val sew = Geo.translate(Geo.rotate(sewBase, rot), dx, dy)
        val fs = if (pl.flip) -1.0 else 1.0
        val ga = Geo.rotatePt(Pt(p.grain.x1 * fs, p.grain.y1), rot)
        val gb = Geo.rotatePt(Pt(p.grain.x2 * fs, p.grain.y2), rot)
        val notchPts = ArrayList<Pt>()
        for (n in p.notches) {
            val q = p.notchPoint(n)
            val np = Geo.rotatePt(Pt(q.x * fs, q.y), rot)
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
            if (halfFold(item.piece, cfg)) continue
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
            c.anchor = u.anchor
            cu.add(c)
        }
        val rightMargin = if (cfg.mode == FabricMode.TUBULAR) 0.0 else cfg.margin
        val res = NestCore.run(cu, layoutW, leftMargin, rightMargin, cfg.margin, cfg.gap, cell)
        val out = ArrayList<Placement>()
        var uid = 1
        for (i in order.indices) {
            if (res.rot[i] < 0) continue
            out.add(Placement(uid, order[i].piece, res.rot[i], res.px[i], res.py[i], res.flip[i]))
            uid += 1
        }
        return Pair(out, res.unplaced)
    }

    /** Devuelve (placements, cantidad sin ubicar). */
    fun nest(items: List<CutItem>, cfg: NestConfig, budgetMs: Long = 4000L): Pair<List<Placement>, Int> {
        val deadline = System.currentTimeMillis() + budgetMs
        val layoutW = layoutWidth(cfg)
        val tube = cfg.mode == FabricMode.TUBULAR
        val leftMargin = if (cfg.folded || tube) 0.0 else cfg.margin
        val units = ArrayList<NestUnit>()
        for (item in items) {
            val piece = item.piece
            val half = halfFold(piece, cfg)
            // media pieza al doblez cortada en 2 capas = 1 pieza entera; pieza entera en 2 capas = 2 piezas
            val count = if (half) item.qty else if (cfg.layers > 1) (item.qty + cfg.layers - 1) / cfg.layers else item.qty
            if (count <= 0) continue
            val poly = piece.cutPolygon(!half, STEPS)
            if (poly.size < 3) continue
            val xs = DoubleArray(poly.size)
            val ys = DoubleArray(poly.size)
            for (i in poly.indices) {
                xs[i] = poly[i].x
                ys[i] = poly[i].y
            }
            val area = Geo.area(poly)
            val b = Geo.bounds(poly)
            val anchor = if (!half) 0 else if (cfg.folded) 1 else 3
            val rots: IntArray = if (anchor != 0) {
                intArrayOf(0)
            } else if (piece.rotationFree) {
                intArrayOf(0, 90, 180, 270)
            } else if (cfg.grain == GrainMode.ACROSS) {
                if (cfg.oneWay) intArrayOf(90) else intArrayOf(90, 270)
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
        // búsqueda extra: órdenes con variaciones al azar, mientras haya tiempo
        if (cfg.strategy == NestStrategy.AUTO && cfg.effort >= 1) {
            val rnd = java.util.Random(20240607L)
            val maxTries = if (cfg.effort >= 2) 80 else 8
            var tries = 0
            while (tries < maxTries && System.currentTimeMillis() < deadline) {
                tries += 1
                val useExtent = rnd.nextInt(3) == 0
                val keys = DoubleArray(units.size)
                for (i in units.indices) {
                    val base = if (useExtent) units[i].extent * units[i].extent else units[i].area
                    keys[i] = base * (0.65 + 0.7 * rnd.nextDouble())
                }
                val idx = units.indices.sortedByDescending { keys[it] }
                val order = idx.map { units[it] }
                val r = runOnce(order, cfg, layoutW, leftMargin, cell)
                val len = metrics(geoms(r.first, cfg), cfg, 0).lengthMm
                val score = r.second * 1.0e9 + len
                if (score < bestScore) {
                    bestScore = score
                    best = r
                }
            }
        }
        return best ?: Pair(emptyList(), 0)
    }

    /**
     * Prueba varias formas de tender (abierta / doblada, o en tubular con doblez al borde / enteras)
     * y devuelve la que menos tela gasta. El hilo se respeta siempre.
     */
    fun nestBest(items: List<CutItem>, cfg: NestConfig, tryAll: Boolean): NestOutcome {
        val variants = ArrayList<NestConfig>()
        variants.add(cfg)
        if (tryAll) {
            if (cfg.mode == FabricMode.OPEN) {
                variants.add(cfg.copy(mode = FabricMode.FOLDED))
            } else if (cfg.mode == FabricMode.FOLDED) {
                variants.add(cfg.copy(mode = FabricMode.OPEN))
            } else {
                variants.add(cfg.copy(tubeFold = !cfg.tubeFold))
            }
        }
        val perBudget: Long = if (cfg.effort >= 2) 9000L / variants.size else 3000L / variants.size
        var bestOut: NestOutcome? = null
        var bestScore = Double.MAX_VALUE
        for (v in variants) {
            val r = nest(items, v, perBudget)
            val m = metrics(geoms(r.first, v), v, r.second)
            val score = r.second * 1.0e12 + fabricAreaMm2(v, m.lengthMm)
            if (score < bestScore) {
                bestScore = score
                bestOut = NestOutcome(r.first, r.second, v)
            }
        }
        return bestOut ?: NestOutcome(emptyList(), 0, cfg)
    }

    fun describe(cfg: NestConfig): String {
        return if (cfg.mode == FabricMode.TUBULAR) {
            "Tubular · " + (if (cfg.tubeFold) "doblez al borde" else "piezas enteras")
        } else if (cfg.mode == FabricMode.FOLDED) {
            "Tela doblada al lomo"
        } else {
            "Tela abierta"
        }
    }
}
