package com.amuli.studiocad.nesting

import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.PieceOps
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.model.SizeCatalog
import kotlin.math.max
import kotlin.math.min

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
    val grain: GrainMode = GrainMode.ALONG,
    /** Cuerpo único (delantera + espalda en una sola pieza) y tallas juntas (16-14) en doble capa. */
    val smart: Boolean = true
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
    val flip: Boolean = false,
    /** true = se cortó como mitad pegada a un doblez. */
    val half: Boolean = false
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

    fun isBodyFront(p: PatternPiece): Boolean = p.onFold && p.name == "Delantero"

    fun isBodyBack(p: PatternPiece): Boolean = p.onFold && p.name == "Espalda"

    /** Rótulo corto como en los cuadros: talla + letra (8D delantera, 8E espalda, 8B bolsillo, 8T tapa, 16-14Pr dos tallas). */
    fun shortName(p: PatternPiece): String {
        val partner = if (p.name.contains("|")) p.name.substringAfter("|") else ""
        val n = p.name.substringBefore("|").lowercase()
        val code = if (n.contains("delantero") && n.contains("espalda")) "DE"
        else if (n.contains("delantero")) "D"
        else if (n.contains("espalda")) "E"
        else if (n.contains("bolsillo") || n.contains("parche") || n.contains("canguro")) "B"
        else if (n.startsWith("tapa ") || n.contains(" tapa") || n.startsWith("tapa")) "T"
        else if (n.contains("manga")) "M"
        else if (n.contains("cuello")) "C"
        else if (n.contains("puño") || n.contains("puno")) "Pu"
        else if (n.contains("pretina") || n.contains("cintura")) "Pr"
        else p.name.substringBefore("|")
        val sizePart = if (partner.isNotEmpty()) p.sizeLabel + "-" + partner else p.sizeLabel
        return sizePart + code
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
        val rots: IntArray,
        val half: Boolean
    ) {
        var group: List<NestUnit>? = null
    }

    /** La pieza se corta como mitad pegada a un doblez (en vez de entera). */
    fun halfFold(p: PatternPiece, cfg: NestConfig): Boolean {
        if (!p.onFold) return false
        if (cfg.grain == GrainMode.ACROSS) return false
        return cfg.folded || (cfg.mode == FabricMode.TUBULAR && cfg.tubeFold)
    }

    private fun flipX(pts: List<Pt>): List<Pt> = pts.map { Pt(-it.x, it.y) }

    /** Identifica una pieza colocada para la guía aprendida. */
    fun unitKey(piece: PatternPiece, half: Boolean): String = piece.id + "|" + piece.name + "|" + half

    /** Orden (de arriba hacia abajo) de las piezas del tendido actual, para guardarlo como guía. */
    fun hintFrom(gs: List<PlacedGeom>): List<String> {
        val rows = ArrayList<Triple<String, Double, Double>>()
        for (g in gs) {
            val b = Geo.bounds(g.cut)
            rows.add(Triple(unitKey(g.pl.piece, g.pl.half), b.minY, b.minX))
        }
        rows.sortWith(compareBy<Triple<String, Double, Double>>({ it.second }, { it.third }))
        return rows.map { it.first }
    }

    fun geom(pl: Placement, cfg: NestConfig): PlacedGeom {
        val p = pl.piece
        var cutBase = p.cutPolygon(!pl.half, STEPS)
        var sewBase = p.sewPolygon(!pl.half, STEPS)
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

    /** Piezas que sobran por cortar en doble capa (cantidades impares que no se pudieron emparejar). */
    fun extraPieces(items: List<CutItem>, cfg: NestConfig): Int {
        if (cfg.layers <= 1) return 0
        var extra = 0
        if (cfg.smart) {
            val singles = HashMap<String, Int>()
            for (item in items) {
                val p = item.piece
                if (p.onFold) {
                    if (NestRules.isBodyFront(p) || NestRules.isBodyBack(p)) continue
                    if (halfFold(p, cfg)) continue
                    val cnt = (item.qty + cfg.layers - 1) / cfg.layers
                    extra += cnt * cfg.layers - item.qty
                } else if (item.qty % 2 == 1) {
                    singles[p.name] = (singles[p.name] ?: 0) + 1
                }
            }
            for (v in singles.values) if (v % 2 == 1) extra += 1
            return extra
        }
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

    private fun toItem(u: NestUnit): NestCore.Item {
        val c = NestCore.Item()
        c.x = u.xs
        c.y = u.ys
        c.rots = u.rots
        c.anchor = u.anchor
        val g = u.group
        if (g != null) {
            c.group = Array(g.size) { toItem(g[it]) }
        }
        return c
    }

    private fun runOnce(
        order: List<NestUnit>,
        cfg: NestConfig,
        layoutW: Double,
        leftMargin: Double,
        cell: Double
    ): Pair<List<Placement>, Int> {
        val cu = ArrayList<NestCore.Item>()
        for (u in order) cu.add(toItem(u))
        val rightMargin = if (cfg.mode == FabricMode.TUBULAR) 0.0 else cfg.margin
        val res = NestCore.run(cu, layoutW, leftMargin, rightMargin, cfg.margin, cfg.gap, cell)
        val out = ArrayList<Placement>()
        for (i in 0 until res.count) {
            val u = order[res.src[i]]
            val sub = res.sub[i]
            val g = u.group
            val unit = if (sub >= 0 && g != null) g[sub] else u
            out.add(Placement(i + 1, unit.piece, res.rot[i], res.px[i], res.py[i], res.flip[i], unit.half))
        }
        return Pair(out, res.unplaced)
    }

    private fun makeUnit(piece: PatternPiece, half: Boolean, cfg: NestConfig): NestUnit? {
        val poly = piece.cutPolygon(!half, STEPS)
        if (poly.size < 3) return null
        val xs = DoubleArray(poly.size)
        val ys = DoubleArray(poly.size)
        for (i in poly.indices) {
            xs[i] = poly[i].x
            ys[i] = poly[i].y
        }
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
        return NestUnit(piece, xs, ys, Geo.area(poly), max(b.w, b.h), anchor, rots, half)
    }

    /** Devuelve (placements, cantidad sin ubicar). */
    fun nest(items: List<CutItem>, cfg: NestConfig, budgetMs: Long = 4000L, hint: List<String>? = null): Pair<List<Placement>, Int> {
        val deadline = System.currentTimeMillis() + budgetMs
        val layoutW = layoutWidth(cfg)
        val tube = cfg.mode == FabricMode.TUBULAR
        val leftMargin = if (cfg.folded || tube) 0.0 else cfg.margin
        val units = ArrayList<NestUnit>()
        val rest = ArrayList<CutItem>()
        val foldOk = (cfg.folded || tube) && cfg.grain != GrainMode.ACROSS

        if (cfg.smart && cfg.layers > 1) {
            val used = BooleanArray(items.size)
            // 1) cuerpo único: delantera + espalda de una talla salen de una sola pieza en las 2 capas
            for (i in items.indices) {
                if (used[i]) continue
                val f = items[i]
                if (!NestRules.isBodyFront(f.piece)) continue
                var j = -1
                for (k in items.indices) {
                    if (k != i && !used[k] && NestRules.isBodyBack(items[k].piece) &&
                        items[k].piece.sizeLabel == f.piece.sizeLabel
                    ) {
                        j = k
                        break
                    }
                }
                if (j < 0) continue
                val b = items[j]
                val pairs = min(f.qty, b.qty)
                val areaF = Geo.area(f.piece.cutPolygon(true, STEPS))
                val areaB = Geo.area(b.piece.cutPolygon(true, STEPS))
                val base = if (areaF > areaB) f.piece else b.piece
                val whole = makeUnit(base.copy(name = "Delantero + Espalda", cutQty = 1), false, cfg) ?: continue
                if (cfg.tubeFold && foldOk) {
                    val hb = makeUnit(b.piece, true, cfg)
                    val hf = makeUnit(f.piece, true, cfg)
                    if (hb != null && hf != null) whole.group = listOf(hb, hf)
                }
                for (k in 0 until pairs) units.add(whole)
                used[i] = true
                used[j] = true
                if (f.qty > pairs) rest.add(CutItem(f.piece, f.qty - pairs))
                if (b.qty > pairs) rest.add(CutItem(b.piece, b.qty - pairs))
            }
            // 2) piezas sueltas (pretinas, tiras): se juntan de a dos tallas (16-14) o van dobladas a un borde
            val byName = LinkedHashMap<String, ArrayList<Int>>()
            for (i in items.indices) {
                if (used[i]) continue
                if (items[i].piece.onFold) continue
                val list = byName.getOrPut(items[i].piece.name) { ArrayList() }
                list.add(i)
            }
            for (entry in byName.entries) {
                val sorted = entry.value.sortedByDescending { NestRules.sizeRank(items[it].piece.sizeLabel) }
                val singles = ArrayList<Int>()
                for (i in sorted) {
                    val q = items[i].qty
                    if (q >= 2) rest.add(CutItem(items[i].piece, q - (q % 2)))
                    if (q % 2 == 1) singles.add(i)
                    used[i] = true
                }
                var s = 0
                while (s + 1 < singles.size) {
                    val a = items[singles[s]].piece
                    val b = items[singles[s + 1]].piece
                    val unit = makeUnit(a.copy(name = a.name + "|" + b.sizeLabel), false, cfg)
                    if (unit != null) {
                        if (foldOk) {
                            val ha = PieceOps.halfRect(a)
                            val hb = PieceOps.halfRect(b)
                            if (ha != null && hb != null) {
                                val ua = makeUnit(ha, true, cfg)
                                val ub = makeUnit(hb, true, cfg)
                                if (ua != null && ub != null) unit.group = listOf(ua, ub)
                            }
                        }
                        units.add(unit)
                    }
                    s += 2
                }
                if (s < singles.size) rest.add(CutItem(items[singles[s]].piece, 1))
            }
            for (i in items.indices) {
                if (!used[i]) rest.add(items[i])
            }
        } else {
            rest.addAll(items)
        }

        for (item in rest) {
            val piece = item.piece
            val half = halfFold(piece, cfg)
            // media pieza al doblez cortada en 2 capas = 1 pieza entera; pieza entera en 2 capas = 2 piezas
            val count = if (half) item.qty else if (cfg.layers > 1) (item.qty + cfg.layers - 1) / cfg.layers else item.qty
            if (count <= 0) continue
            val unit = makeUnit(piece, half, cfg) ?: continue
            for (k in 0 until count) units.add(unit)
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

        // guía aprendida de tus ediciones: se prueba primero ese orden
        if (hint != null && hint.isNotEmpty()) {
            val pool = HashMap<String, ArrayList<NestUnit>>()
            for (u in units) {
                val list = pool.getOrPut(unitKey(u.piece, u.half)) { ArrayList() }
                list.add(u)
            }
            val ho = ArrayList<NestUnit>()
            for (k in hint) {
                val list = pool[k]
                if (list != null && list.isNotEmpty()) ho.add(list.removeAt(list.size - 1))
            }
            val left = ArrayList<NestUnit>()
            for (list in pool.values) left.addAll(list)
            left.sortByDescending { it.area }
            if (ho.isNotEmpty()) orders.add(0, ho + left)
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
     * Prueba varias formas de tender y devuelve la que menos tela gasta. El hilo se respeta siempre.
     */
    fun nestBest(items: List<CutItem>, cfg: NestConfig, tryAll: Boolean, hint: List<String>? = null): NestOutcome {
        val variants = ArrayList<NestConfig>()
        variants.add(cfg)
        if (tryAll) {
            if (cfg.mode == FabricMode.OPEN) {
                variants.add(cfg.copy(mode = FabricMode.FOLDED))
            } else if (cfg.mode == FabricMode.FOLDED) {
                variants.add(cfg.copy(mode = FabricMode.OPEN))
                variants.add(cfg.copy(smart = !cfg.smart))
            } else {
                variants.add(cfg.copy(smart = !cfg.smart))
                variants.add(cfg.copy(tubeFold = !cfg.tubeFold))
                variants.add(cfg.copy(smart = !cfg.smart, tubeFold = !cfg.tubeFold))
            }
        }
        val perBudget: Long = if (cfg.effort >= 2) 9000L / variants.size else 3000L / variants.size
        var bestOut: NestOutcome? = null
        var bestScore = Double.MAX_VALUE
        for (v in variants) {
            val r = nest(items, v, perBudget, hint)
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
        val smart = if (cfg.smart && cfg.layers > 1) " · cuerpo único y tallas juntas" else ""
        return if (cfg.mode == FabricMode.TUBULAR) {
            "Tubular" + smart + (if (cfg.tubeFold) " · cuerpos también doblados" else " · cuerpos enteros")
        } else if (cfg.mode == FabricMode.FOLDED) {
            "Tela doblada al lomo" + smart
        } else {
            "Tela abierta"
        }
    }
}
