package com.amuli.studiocad.parametric

import com.amuli.studiocad.cad.BezierNode
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.GrainLine
import com.amuli.studiocad.cad.Mark
import com.amuli.studiocad.cad.MarkKind
import com.amuli.studiocad.cad.Notch
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.model.MeasureKey
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal object TopGen {

    private fun capLength(w: Double, capH: Double): Double {
        val a = BezierNode(0.0, capH, outX = w * 0.10, outY = -capH * 0.34)
        val b = BezierNode(w * 0.47, 0.0, inX = -w * 0.20, outX = w * 0.24)
        val c = BezierNode(w, capH, inX = -w * 0.10, inY = -capH * 0.58)
        return Geo.edgeLength(a, b) + Geo.edgeLength(b, c)
    }

    fun build(cfg: TopConfig, c: Ctx): Built {
        val pieces = ArrayList<PatternPiece>()
        val chest = c.m(MeasureKey.CHEST)
        val easeBody = c.ease(cfg.easeBase)
        val hw = (chest + easeBody) / 4.0
        val neck = c.m(MeasureKey.NECK)
        val neckW0 = max(neck / 5.2, 40.0)
        val raglan = cfg.sleeve == SleeveStyle.RAGLAN_SHORT || cfg.sleeve == SleeveStyle.RAGLAN_LONG
        val noSleeve = cfg.sleeve == SleeveStyle.NONE
        val longSleeve = cfg.sleeve == SleeveStyle.LONG || cfg.sleeve == SleeveStyle.RAGLAN_LONG

        var shoulderX = min(hw - 15.0, c.m(MeasureKey.BACK_WIDTH) / 2.0 + 6.0)
        if (noSleeve) shoulderX -= 28.0
        shoulderX = max(shoulderX, neckW0 + 25.0)
        val drop = c.m(MeasureKey.SHOULDER_DROP)
        var armH = chest / 6.0 + 30.0
        if (raglan) armH += 12.0
        if (noSleeve) armH += 8.0
        val bandH = if (cfg.hem == HemStyle.RIB_BAND) 50.0 else 0.0
        val lenF = max(c.m(MeasureKey.FRONT_LENGTH) * cfg.lengthFactor - bandH, armH + 60.0)
        val lenB = max(c.m(MeasureKey.BACK_LENGTH) * cfg.lengthFactor - bandH, armH + 60.0)

        val shirtLike = cfg.collar == CollarStyle.SHIRT || cfg.collar == CollarStyle.BOX ||
            cfg.collar == CollarStyle.MANDARIN
        val vNeck = cfg.collar == CollarStyle.V_POINT || cfg.collar == CollarStyle.V_CROSS
        val frontDepth: Double = when (cfg.collar) {
            CollarStyle.ROUND_RIB -> neckW0 + 12.0
            CollarStyle.V_POINT, CollarStyle.V_CROSS -> neckW0 * 2.3
            CollarStyle.SHIRT, CollarStyle.BOX, CollarStyle.MANDARIN -> 48.0
            CollarStyle.TURTLE -> neckW0 + 15.0
            CollarStyle.NONE -> if (cfg.hood != HoodStyle.NONE) neckW0 * 0.8 + 10.0 else neckW0 + 12.0
        }
        val backDepth = if (shirtLike) 14.0 else 22.0
        val hasOpening = cfg.placket != PlacketStyle.NONE || cfg.collar == CollarStyle.V_CROSS
        // polo con tapeta: el delantero se corta entero (al doblez) y la abertura se abre después del corte
        val splitFront = hasOpening && cfg.placket != PlacketStyle.POLO
        val ext: Double = when {
            cfg.collar == CollarStyle.V_CROSS -> 40.0
            cfg.placket == PlacketStyle.HIDDEN -> 45.0
            cfg.placket == PlacketStyle.ZIP_FULL || cfg.placket == PlacketStyle.ZIP_HALF -> 18.0
            else -> 0.0
        }
        val neckSeam = if (cfg.collar == CollarStyle.ROUND_RIB || vNeck || cfg.collar == CollarStyle.TURTLE) 6.0 else 8.0
        val centerSeam = 10.0
        val hemSeam = if (bandH > 0.0) 10.0 else 25.0

        val neckW = if (raglan) neckW0 + 8.0 else neckW0

        fun body(front: Boolean): PatternPiece {
            val depth = if (front) frontDepth else backDepth
            val len = if (front) lenF else lenB
            val x0 = if (front && splitFront) -ext else 0.0
            val isV = front && vNeck
            val nodes = ArrayList<BezierNode>()
            val seams = ArrayList<Double>()
            val notches = ArrayList<Notch>()
            // nodo 0: centro de cuello
            if (isV) {
                val d0 = depth * (neckW - x0) / neckW
                nodes.add(BezierNode(x0, d0))
            } else {
                nodes.add(BezierNode(x0, depth, outX = (neckW - x0) * 0.55, outY = 0.0))
            }
            // nodo 1: cuello-hombro
            if (isV) {
                nodes.add(BezierNode(neckW, 0.0))
            } else {
                nodes.add(BezierNode(neckW, 0.0, inX = 0.0, inY = depth * 0.6))
            }
            seams.add(neckSeam)
            if (raglan) {
                val dxR = hw - neckW
                val dyR = armH
                nodes[1] = nodes[1].copy(outX = dxR * 0.08, outY = dyR * 0.45)
                nodes.add(BezierNode(hw, armH, inX = -dxR * 0.30, inY = -dyR * 0.30))
                seams.add(10.0)
                if (front) notches.add(Notch(1, 0.5)) else {
                    notches.add(Notch(1, 0.45))
                    notches.add(Notch(1, 0.55))
                }
            } else {
                val dy = armH - drop
                val dx = hw - shoulderX
                val bT = if (front) 14.0 else 8.0
                var bB = if (front) max(30.0, 0.6 * dx + 10.0) else max(22.0, 0.5 * dx + 8.0)
                if (noSleeve) bB += 8.0
                nodes.add(BezierNode(shoulderX, drop, outX = -bT, outY = 0.45 * dy))
                nodes.add(BezierNode(hw, armH, inX = -bB, inY = -0.22 * dy))
                seams.add(10.0)
                seams.add(if (noSleeve) 8.0 else 10.0)
                notches.add(Notch(1, 0.5))
                if (front) notches.add(Notch(2, 0.5)) else {
                    notches.add(Notch(2, 0.45))
                    notches.add(Notch(2, 0.55))
                }
            }
            val sideIdx = nodes.size - 1
            if (bandH == 0.0) {
                // costado con ligero vuelo y bajo curvo (más alto en los costados), como un polo real
                val span = hw - x0
                nodes.add(BezierNode(hw + 7.0, len - 12.0, outX = -span * 0.45, outY = 0.0))
                seams.add(10.0)
                nodes.add(BezierNode(x0, len, inX = span * 0.45, inY = 0.0))
            } else {
                nodes.add(BezierNode(hw, len))
                seams.add(10.0)
                nodes.add(BezierNode(x0, len))
            }
            seams.add(hemSeam)
            val onFold = !(front && splitFront)
            seams.add(if (onFold) 0.0 else centerSeam)
            val g = GrainLine(hw * 0.5, armH, hw * 0.5, len - 30.0, true)
            val id = if (front) "front" else "back"
            val name = if (front) "Delantero" else "Espalda"
            val qty = if (onFold) 1 else 2
            notches.add(Notch(sideIdx, 0.5))
            return PatternPiece(
                id, name, nodes, seams, g,
                notches = notches, cutQty = qty, onFold = onFold,
                foldEdge = if (onFold) nodes.size - 1 else -1, group = "Cuerpo"
            )
        }

        var front = body(true)
        val backP = body(false)
        val raglanEdge = 1
        val armEdge = if (raglan) raglanEdge else 2
        val armTotal = Geo.edgeLength(front.nodes[armEdge], front.nodes[armEdge + 1]) +
            Geo.edgeLength(backP.nodes[armEdge], backP.nodes[armEdge + 1])
        var neckOpen = 2.0 * (Geo.edgeLength(front.nodes[0], front.nodes[1]) +
            Geo.edgeLength(backP.nodes[0], backP.nodes[1]))
        if (hasOpening) neckOpen -= 2.0 * ext * 1.1
        neckOpen = max(neckOpen, 150.0)

        // ---- Cuello ----
        when (cfg.collar) {
            CollarStyle.ROUND_RIB ->
                pieces.add(B.rect("collar", "Cuello rib", neckOpen * 0.85, 44.0, 6.0, 1, "Cuello"))
            CollarStyle.V_POINT, CollarStyle.V_CROSS ->
                pieces.add(B.rect("collar", "Cuello en V (rib)", neckOpen * 0.88, 44.0, 6.0, 1, "Cuello"))
            CollarStyle.TURTLE ->
                pieces.add(B.rect("collar", "Cuello tortuga (rib)", neckOpen * 0.95, 170.0, 8.0, 1, "Cuello"))
            CollarStyle.MANDARIN -> {
                val l = neckOpen + 10.0
                pieces.add(
                    B.poly(
                        "collar", "Cuello chino / mao",
                        listOf(Pt(0.0, 0.0), Pt(l, 0.0), Pt(l - 8.0, 38.0), Pt(8.0, 38.0)),
                        8.0, 2, "Cuello"
                    )
                )
            }
            CollarStyle.BOX -> {
                val l = neckOpen + 30.0
                pieces.add(
                    B.poly(
                        "collar", "Cuello camisero box",
                        listOf(Pt(0.0, 0.0), Pt(l, 0.0), Pt(l - 20.0, 88.0), Pt(20.0, 88.0)),
                        8.0, 2, "Cuello"
                    )
                )
            }
            CollarStyle.SHIRT -> {
                pieces.add(B.rect("stand", "Pie de cuello", neckOpen + 20.0, 36.0, 8.0, 2, "Cuello"))
                val hl = neckOpen / 2.0
                val nodes = listOf(
                    BezierNode(0.0, 0.0), BezierNode(hl + 20.0, 0.0), BezierNode(hl + 45.0, 65.0),
                    BezierNode(hl, 52.0), BezierNode(0.0, 45.0)
                )
                pieces.add(
                    PatternPiece(
                        "collar", "Cuello camisero (hoja)", nodes,
                        listOf(8.0, 8.0, 8.0, 8.0, 0.0),
                        GrainLine(hl * 0.5, 10.0, hl * 0.5, 40.0, true),
                        cutQty = 2, onFold = true, foldEdge = 4, group = "Cuello"
                    )
                )
            }
            CollarStyle.NONE -> {
            }
        }

        // ---- Pechera / abertura ----
        val placketLen: Double = when (cfg.placket) {
            PlacketStyle.POLO -> lenF * 0.30
            PlacketStyle.SHIRT, PlacketStyle.HIDDEN -> lenF * 0.95
            PlacketStyle.ZIP_FULL -> lenF
            PlacketStyle.ZIP_HALF -> lenF * 0.45
            PlacketStyle.NONE -> 0.0
        }
        when (cfg.placket) {
            PlacketStyle.POLO ->
                pieces.add(B.rect("placket", "Tapeta de polo", 50.0, placketLen + 30.0, 8.0, 2, "Abertura"))
            PlacketStyle.SHIRT ->
                pieces.add(B.rect("placket", "Pechera camisera (tapeta)", 50.0, placketLen + 20.0, 8.0, 2, "Abertura"))
            PlacketStyle.HIDDEN ->
                pieces.add(B.rect("placket", "Vista de pechera oculta", 70.0, placketLen, 8.0, 1, "Abertura"))
            PlacketStyle.ZIP_FULL, PlacketStyle.ZIP_HALF ->
                pieces.add(B.rect("placket", "Vista de cierre", 40.0, placketLen, 8.0, 2, "Abertura"))
            PlacketStyle.NONE -> {
            }
        }
        val buttonYs = ArrayList<Double>()
        val marks = ArrayList<Mark>()
        if (cfg.placket == PlacketStyle.POLO) {
            val step = max((placketLen - 40.0) / 2.0, 35.0)
            for (i in 0 until 3) buttonYs.add(frontDepth + 22.0 + i * step)
        } else if (cfg.placket == PlacketStyle.SHIRT || cfg.placket == PlacketStyle.HIDDEN) {
            val n = (placketLen / 95.0).roundToInt().coerceIn(4, 9)
            val step = (placketLen - 70.0) / (n - 1).toDouble()
            for (i in 0 until n) buttonYs.add(frontDepth + 35.0 + i * step)
        }
        for (y in buttonYs) marks.add(Mark(MarkKind.BUTTON, 0.0, y, "Botón"))

        // ---- Mangas ----
        val bicep = c.m(MeasureKey.ARM) + c.ease(40.0)
        val cuffCirc = c.m(MeasureKey.CUFF)
        val sLen = if (longSleeve) c.m(MeasureKey.SLEEVE_LONG) else c.m(MeasureKey.SLEEVE_SHORT)
        var hemCirc: Double = when {
            cfg.cuff == CuffStyle.RIB -> cuffCirc * 1.2
            cfg.cuff == CuffStyle.SHIRT -> cuffCirc * 1.35
            longSleeve -> bicep * 0.80
            else -> bicep - 30.0
        }
        hemCirc = min(hemCirc, bicep)
        val sleeveHemSeam = if (cfg.cuff != CuffStyle.NONE) 10.0 else 20.0
        val w = bicep
        val t = (w - hemCirc) / 2.0
        var finalSleeveLen = sLen
        if (noSleeve) {
            pieces.add(B.rect("armbind", "Ribete de sisa", armTotal * 0.92, 30.0, 6.0, 2, "Manga"))
        } else if (!raglan) {
            val target = armTotal + 14.0
            var lo = 0.15 * w
            var hi = 1.0 * w
            for (i in 0 until 30) {
                val mid = (lo + hi) / 2.0
                if (capLength(w, mid) < target) lo = mid else hi = mid
            }
            val capH = min((lo + hi) / 2.0, sLen * 0.55)
            val l = max(sLen, capH + 40.0)
            finalSleeveLen = l
            val nodes = listOf(
                BezierNode(0.0, capH, outX = w * 0.10, outY = -capH * 0.34),
                BezierNode(w * 0.47, 0.0, inX = -w * 0.20, outX = w * 0.24),
                BezierNode(w, capH, inX = -w * 0.10, inY = -capH * 0.58),
                BezierNode(w - t, l, outX = -(w - 2.0 * t) * 0.3, outY = 5.0),
                BezierNode(t, l, inX = (w - 2.0 * t) * 0.3, inY = 5.0)
            )
            pieces.add(
                PatternPiece(
                    "sleeve", "Manga", nodes,
                    listOf(10.0, 10.0, 10.0, sleeveHemSeam, 10.0),
                    GrainLine(w / 2.0, capH * 0.8, w / 2.0, l - 25.0, true),
                    notches = listOf(Notch(0, 0.6), Notch(0, 1.0), Notch(1, 0.4), Notch(1, 0.5)),
                    cutQty = 2, group = "Manga"
                )
            )
        } else {
            val tw = 50.0
            val a = (w - tw) / 2.0
            val rF = Geo.edgeLength(front.nodes[1], front.nodes[2])
            val rB = Geo.edgeLength(backP.nodes[1], backP.nodes[2])
            val yA = sqrt(max(rF * rF - a * a, 100.0))
            val yC = sqrt(max(rB * rB - a * a, 100.0))
            val l = max(sLen + 20.0, max(yA, yC) + 40.0)
            finalSleeveLen = l
            val nodes = listOf(
                BezierNode(a, 0.0), BezierNode(a + tw, 0.0), BezierNode(w, yC),
                BezierNode(w - t, l), BezierNode(t, l), BezierNode(0.0, yA)
            )
            pieces.add(
                PatternPiece(
                    "sleeve", "Manga ranglán", nodes,
                    listOf(8.0, 10.0, 10.0, sleeveHemSeam, 10.0, 10.0),
                    GrainLine(w / 2.0, max(yA, yC), w / 2.0, l - 25.0, true),
                    notches = listOf(Notch(1, 0.5), Notch(5, 0.5), Notch(5, 0.6)),
                    cutQty = 2, group = "Manga"
                )
            )
        }
        var cuffH = 0.0
        if (!noSleeve) {
            if (cfg.cuff == CuffStyle.RIB) {
                pieces.add(B.rect("cuff", "Puño en rib", cuffCirc * 0.85, 80.0, 6.0, 2, "Manga"))
                cuffH = 40.0
            } else if (cfg.cuff == CuffStyle.SHIRT) {
                pieces.add(B.rect("cuff", "Puño camisero", cuffCirc + 25.0, 130.0, 8.0, 2, "Manga"))
                cuffH = 60.0
            }
        }
        if (bandH > 0.0) {
            pieces.add(B.rect("hemband", "Puño de basta (rib)", 4.0 * hw * 0.85, 100.0, 6.0, 1, "Cuerpo"))
        }

        // ---- Bolsillos ----
        val spots = ArrayList<PocketSpot>()
        val pw = (chest * 0.125 + 10.0).coerceIn(70.0, 150.0)
        val ph = pw * 1.15
        var pi = 0
        for (st in cfg.pockets) {
            when (st) {
                PocketStyle.PATCH_ROUND, PocketStyle.PATCH_POINT, PocketStyle.PATCH_FLAP, PocketStyle.CARGO -> {
                    val px = hw * 0.55
                    val py = armH + 45.0
                    pieces.addAll(PocketGen.pieces(st, pi, pw, ph, 1))
                    spots.add(PocketSpot(st, px, py, pw, ph))
                    marks.add(Mark(MarkKind.POCKET, px, py, "Bolsillo"))
                }
                PocketStyle.KANGAROO -> {
                    val kw = hw * 1.5
                    val kh = lenF * 0.32
                    val px = hw * 0.25
                    val py = lenF * 0.60
                    pieces.addAll(PocketGen.pieces(st, pi, kw, kh, 1))
                    spots.add(PocketSpot(st, px, py, kw, kh))
                    marks.add(Mark(MarkKind.POCKET, px, py, "Canguro"))
                }
                PocketStyle.WELT -> {
                    val px = hw * 0.45
                    val py = lenF * 0.58
                    pieces.addAll(PocketGen.pieces(st, pi, 140.0, 180.0, 1))
                    spots.add(PocketSpot(st, px, py, 140.0, 24.0))
                    marks.add(Mark(MarkKind.POCKET, px, py, "Ojal"))
                }
                PocketStyle.SIDE_DIAGONAL -> {
                }
            }
            pi += 1
        }
        front = front.copy(marks = front.marks + marks)

        // ---- Capucha ----
        var hoodH = 0.0
        if (cfg.hood != HoodStyle.NONE) {
            hoodH = 150.0 + 0.1 * c.m(MeasureKey.HEIGHT)
            val hh = hoodH
            val ww = neckOpen / 2.0
            val three = cfg.hood == HoodStyle.THREE_PIECE
            val topX = if (three) ww * 0.40 else ww * 0.52
            val nodes = listOf(
                BezierNode(0.0, hh, inX = -ww * 0.10, inY = -hh * 0.30),
                BezierNode(ww, hh),
                BezierNode(ww * 1.04, hh * 0.42, inX = 0.0, inY = hh * 0.18, outX = 0.0, outY = -hh * 0.20, smooth = true),
                BezierNode(topX, 0.0, inX = ww * 0.28, inY = 0.0, outX = -ww * 0.24, outY = 0.0, smooth = true),
                BezierNode(0.0, hh * 0.28, inX = ww * 0.05, inY = -hh * 0.10, outX = -ww * 0.10, outY = hh * 0.30)
            )
            pieces.add(
                PatternPiece(
                    "hood", if (three) "Capucha lateral" else "Capucha (lado)", nodes,
                    listOf(8.0, 10.0, 10.0, 10.0, 20.0),
                    GrainLine(ww * 0.5, hh * 0.3, ww * 0.5, hh * 0.85, true),
                    cutQty = 2, group = "Capucha"
                )
            )
            if (three) {
                var stripLen = 0.0
                for (e in 1..3) stripLen += Geo.edgeLength(nodes[e], nodes[(e + 1) % nodes.size])
                pieces.add(B.rect("hoodc", "Capucha centro", 70.0, stripLen, 10.0, 1, "Capucha"))
            }
        }

        val all = ArrayList<PatternPiece>()
        all.add(front)
        all.add(backP)
        all.addAll(pieces)
        val info = BuildInfo(
            isTop = true, front = front, back = backP,
            hasSleeve = !noSleeve, raglan = raglan, sleeveLen = finalSleeveLen,
            bicepCirc = bicep, sleeveHemCirc = hemCirc, shoulderX = shoulderX, drop = drop,
            neckW = neckW, frontDepth = frontDepth, bodyLenF = lenF, bandH = bandH, cuffH = cuffH,
            placketLen = placketLen, buttonYs = buttonYs, pockets = spots, hoodH = hoodH,
            easeBody = easeBody
        )
        return Built(all, info)
    }
}
