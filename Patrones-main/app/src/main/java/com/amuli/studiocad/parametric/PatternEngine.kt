package com.amuli.studiocad.parametric

import com.amuli.studiocad.cad.BezierNode
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.GrainLine
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.model.Fabric
import com.amuli.studiocad.model.FabricCategory
import com.amuli.studiocad.model.MeasureKey
import com.amuli.studiocad.model.SizeTable

/** Contexto de medidas (mm) para un tamaño y tela. */
class Ctx(val table: SizeTable, val size: String, val fabric: Fabric) {
    fun m(k: MeasureKey): Double = table.get(size, k)
    fun ease(base: Double): Double = fabric.ease(base)
    val knit: Boolean get() = fabric.category == FabricCategory.KNIT
}

class PocketSpot(
    val style: PocketStyle,
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double
)

/** Datos de la prenda ensamblada, usados por el maniquí. */
class BuildInfo(
    val isTop: Boolean,
    val front: PatternPiece? = null,
    val back: PatternPiece? = null,
    val hasSleeve: Boolean = false,
    val raglan: Boolean = false,
    val sleeveLen: Double = 0.0,
    val bicepCirc: Double = 0.0,
    val sleeveHemCirc: Double = 0.0,
    val shoulderX: Double = 0.0,
    val drop: Double = 0.0,
    val neckW: Double = 0.0,
    val frontDepth: Double = 0.0,
    val bodyLenF: Double = 0.0,
    val bandH: Double = 0.0,
    val cuffH: Double = 0.0,
    val placketLen: Double = 0.0,
    val buttonYs: List<Double> = emptyList(),
    val pockets: List<PocketSpot> = emptyList(),
    val hoodH: Double = 0.0,
    val easeBody: Double = 0.0,
    // pantalones
    val legLen: Double = 0.0,
    val rise: Double = 0.0,
    val waistbandH: Double = 0.0,
    val hemCirc: Double = 0.0,
    val cuffed: Boolean = false
)

class Built(val pieces: List<PatternPiece>, val info: BuildInfo)

/** Constructores de piezas simples. */
object B {
    private fun uniformSeam(n: Int, v: Double): List<Double> {
        val l = ArrayList<Double>()
        for (i in 0 until n) l.add(v)
        return l
    }

    fun rect(id: String, name: String, w: Double, h: Double, seam: Double, qty: Int, group: String): PatternPiece {
        val nodes = listOf(
            BezierNode(0.0, 0.0), BezierNode(w, 0.0), BezierNode(w, h), BezierNode(0.0, h)
        )
        val g = GrainLine(w / 2.0, h * 0.15, w / 2.0, h * 0.85, true)
        return PatternPiece(id, name, nodes, uniformSeam(4, seam), g, cutQty = qty, group = group)
    }

    fun poly(id: String, name: String, pts: List<Pt>, seam: Double, qty: Int, group: String): PatternPiece {
        val nodes = pts.map { BezierNode(it.x, it.y) }
        val b = Geo.bounds(pts)
        val cx = (b.minX + b.maxX) / 2.0
        val g = GrainLine(cx, b.minY + b.h * 0.15, cx, b.minY + b.h * 0.85, true)
        return PatternPiece(id, name, nodes, uniformSeam(pts.size, seam), g, cutQty = qty, group = group)
    }

    /** Rectángulo con esquinas inferiores redondeadas. */
    fun roundedBottomRect(
        id: String,
        name: String,
        w: Double,
        h: Double,
        r: Double,
        topSeam: Double,
        seam: Double,
        qty: Int,
        group: String
    ): PatternPiece {
        val k = 0.55 * r
        val nodes = listOf(
            BezierNode(0.0, 0.0),
            BezierNode(w, 0.0),
            BezierNode(w, h - r, outX = 0.0, outY = k),
            BezierNode(w - r, h, inX = k, inY = 0.0),
            BezierNode(r, h, outX = -k, outY = 0.0),
            BezierNode(0.0, h - r, inX = 0.0, inY = k)
        )
        val seams = listOf(topSeam, seam, seam, seam, seam, seam)
        val g = GrainLine(w / 2.0, h * 0.15, w / 2.0, h * 0.85, true)
        return PatternPiece(id, name, nodes, seams, g, cutQty = qty, group = group)
    }
}

object PocketGen {
    /**
     * Genera las piezas de un bolsillo. w/h son dimensiones base del bolsillo (mm).
     * qtyMul = multiplicador de cantidad (por pares).
     */
    fun pieces(style: PocketStyle, idx: Int, w: Double, h: Double, qtyMul: Int): List<PatternPiece> {
        val out = ArrayList<PatternPiece>()
        val grp = "Bolsillos"
        when (style) {
            PocketStyle.PATCH_ROUND -> {
                out.add(B.roundedBottomRect("pocket$idx", "Bolsillo parche redondeado", w, h, 22.0, 25.0, 10.0, qtyMul, grp))
            }
            PocketStyle.PATCH_POINT -> {
                val pts = listOf(
                    Pt(0.0, 0.0), Pt(w, 0.0), Pt(w, h * 0.8), Pt(w / 2.0, h), Pt(0.0, h * 0.8)
                )
                val p = B.poly("pocket$idx", "Bolsillo parche en punta", pts, 10.0, qtyMul, grp)
                out.add(p.copy(seam = listOf(25.0, 10.0, 10.0, 10.0, 10.0)))
            }
            PocketStyle.PATCH_FLAP -> {
                out.add(B.roundedBottomRect("pocket$idx", "Bolsillo parche con tapa", w, h, 22.0, 25.0, 10.0, qtyMul, grp))
                val fw = w + 10.0
                val pts = listOf(
                    Pt(0.0, 0.0), Pt(fw, 0.0), Pt(fw, 40.0), Pt(fw / 2.0, 58.0), Pt(0.0, 40.0)
                )
                out.add(B.poly("flap$idx", "Tapa de bolsillo", pts, 8.0, 2 * qtyMul, grp))
            }
            PocketStyle.CARGO -> {
                val w2 = w * 1.25
                val h2 = h * 1.3
                out.add(B.roundedBottomRect("pocket$idx", "Bolsillo cargo (parche)", w2, h2, 18.0, 25.0, 10.0, qtyMul, grp))
                out.add(B.rect("gusset$idx", "Fuelle de bolsillo cargo", 40.0, w2 + 2.0 * h2, 8.0, qtyMul, grp))
                val fw = w2 + 10.0
                val pts = listOf(
                    Pt(0.0, 0.0), Pt(fw, 0.0), Pt(fw, 50.0), Pt(fw / 2.0, 70.0), Pt(0.0, 50.0)
                )
                out.add(B.poly("flap$idx", "Tapa de bolsillo cargo", pts, 8.0, 2 * qtyMul, grp))
            }
            PocketStyle.KANGAROO -> {
                val kw = w
                val kh = h
                val pts = listOf(
                    Pt(0.0, kh * 0.5), Pt(kw * 0.2, 0.0), Pt(kw * 0.8, 0.0),
                    Pt(kw, kh * 0.5), Pt(kw, kh), Pt(0.0, kh)
                )
                out.add(B.poly("pocket$idx", "Bolsillo canguro", pts, 10.0, qtyMul, grp))
            }
            PocketStyle.SIDE_DIAGONAL -> {
                out.add(B.roundedBottomRect("bag$idx", "Bolsa de bolsillo de costado", w, h, 40.0, 10.0, 10.0, 2 * qtyMul, grp))
            }
            PocketStyle.WELT -> {
                out.add(B.roundedBottomRect("bag$idx", "Bolsa de bolsillo ojal", w, h, 30.0, 10.0, 10.0, 2 * qtyMul, grp))
                out.add(B.rect("welt$idx", "Vivo de bolsillo", w, 40.0, 8.0, qtyMul, grp))
            }
        }
        return out
    }
}

object PatternEngine {

    /**
     * Genera las piezas de una prenda para una talla.
     * compensate = true aplica el encogimiento de la tela (se corta más grande).
     */
    fun build(
        cfg: GarmentConfig,
        table: SizeTable,
        size: String,
        fabric: Fabric,
        compensate: Boolean
    ): Built {
        val usedFabric = if (compensate) fabric else fabric.copy(shrinkW = 0.0, shrinkL = 0.0)
        val c = Ctx(table, size, usedFabric)
        val raw: Built = if (cfg.isTop) TopGen.build(cfg.top, c) else BottomGen.build(cfg.bottom, c)
        val kx = usedFabric.kx()
        val ky = usedFabric.ky()
        val pieces = ArrayList<PatternPiece>()
        for (p in raw.pieces) {
            val sc = if (kx != 1.0 || ky != 1.0) p.scaled(kx, ky) else p
            pieces.add(sc.copy(id = size + "|" + p.id, sizeLabel = size))
        }
        return Built(pieces, raw.info)
    }

    fun pieces(
        cfg: GarmentConfig,
        table: SizeTable,
        size: String,
        fabric: Fabric
    ): List<PatternPiece> = build(cfg, table, size, fabric, true).pieces
}
