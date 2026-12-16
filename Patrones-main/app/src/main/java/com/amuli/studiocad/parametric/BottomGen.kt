package com.amuli.studiocad.parametric

import com.amuli.studiocad.cad.BezierNode
import com.amuli.studiocad.cad.GrainLine
import com.amuli.studiocad.cad.Mark
import com.amuli.studiocad.cad.MarkKind
import com.amuli.studiocad.cad.Notch
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.model.MeasureKey
import kotlin.math.max
import kotlin.math.min

internal object BottomGen {

    fun build(cfg: BottomConfig, c: Ctx): Built {
        val pieces = ArrayList<PatternPiece>()
        val hip = c.m(MeasureKey.HIP)
        val waist = c.m(MeasureKey.WAIST)
        val hipEase = c.ease(cfg.easeHip)
        val waistEase = c.ease(20.0)
        val hipW = (hip + hipEase) / 4.0
        var waistW = (waist + waistEase) / 4.0
        if (waistW > hipW) waistW = hipW
        val shortLeg = cfg.leg == LegStyle.SHORT || cfg.leg == LegStyle.SHORT_CUFF || cfg.leg == LegStyle.BERMUDA
        val cuffed = cfg.leg == LegStyle.JOGGER || cfg.leg == LegStyle.SHORT_CUFF
        val bandH = 40.0
        val totalLen: Double = when (cfg.leg) {
            LegStyle.SHORT, LegStyle.SHORT_CUFF -> c.m(MeasureKey.SHORT_LENGTH)
            LegStyle.BERMUDA -> c.m(MeasureKey.SHORT_LENGTH) * 1.28
            else -> c.m(MeasureKey.PANTS_LENGTH)
        }
        val riseF = max(c.m(MeasureKey.RISE_FRONT) - 30.0, 120.0)
        val riseB = max(c.m(MeasureKey.RISE_BACK) - 30.0, 130.0)
        val legLen = max(totalLen - bandH, riseB + 50.0)

        val hemCircRaw: Double = when (cfg.leg) {
            LegStyle.STRAIGHT -> c.m(MeasureKey.HEM) + 10.0
            LegStyle.JOGGER -> c.m(MeasureKey.HEM) * 0.95 + 10.0
            LegStyle.CARGO -> c.m(MeasureKey.HEM) + 50.0
            LegStyle.SHORT, LegStyle.SHORT_CUFF -> c.m(MeasureKey.THIGH) * 0.95 + 20.0
            LegStyle.BERMUDA -> c.m(MeasureKey.KNEE) + 40.0
        }
        val kneeCirc: Double = when (cfg.leg) {
            LegStyle.STRAIGHT, LegStyle.JOGGER -> c.m(MeasureKey.KNEE) + 25.0
            LegStyle.CARGO -> c.m(MeasureKey.KNEE) + 55.0
            else -> 0.0
        }
        val hasKnee = !shortLeg

        fun leg(front: Boolean): PatternPiece {
            val rise = if (front) riseF else riseB
            val ext = if (front) hip / 20.0 else hip / 10.0
            val hw2 = if (front) hipW else hipW + hip / 40.0
            val wW = if (front) waistW else waistW + 8.0
            val wx = max(hw2 - wW, 0.0)
            val cbX = if (front) hw2 else hw2 + 20.0
            val cbY = if (front) 0.0 else -22.0
            val crotchX = hw2 + ext
            val axis = crotchX / 2.0
            val hemW = hemCircRaw / 2.0 + (if (front) -5.0 else 5.0)
            val kneeW = kneeCirc / 2.0
            val hipY = min(rise * 0.7, 200.0)
            val kneeY = rise + (legLen - rise) * 0.5
            val crotchStartY = rise * 0.6

            val nodes = ArrayList<BezierNode>()
            val seams = ArrayList<Double>()
            val hemSeam = if (cuffed) 10.0 else 30.0
            nodes.add(BezierNode(wx, 0.0, inX = -wx * 0.25, inY = hipY * 0.30))   // 0 cintura lado
            seams.add(10.0)                                                         // arista 0: cintura
            nodes.add(BezierNode(cbX, cbY))                                         // 1 cintura centro
            seams.add(10.0)                                                         // arista 1: centro
            nodes.add(BezierNode(hw2, crotchStartY, outX = 0.0, outY = (rise - crotchStartY) * 0.45)) // 2
            seams.add(10.0)                                                         // arista 2: curva de tiro
            nodes.add(BezierNode(crotchX, rise, inX = -ext * 0.7, inY = 0.0))       // 3 punto de tiro
            seams.add(10.0)                                                         // arista 3: entrepierna
            if (hasKnee) {
                nodes.add(BezierNode(axis + kneeW / 2.0, kneeY))                    // rodilla interna
                seams.add(10.0)
            }
            nodes.add(BezierNode(axis + hemW / 2.0, legLen))                        // basta interna
            seams.add(hemSeam)                                                      // basta
            nodes.add(BezierNode(axis - hemW / 2.0, legLen))                        // basta externa
            seams.add(10.0)
            if (hasKnee) {
                nodes.add(BezierNode(axis - kneeW / 2.0, kneeY))                    // rodilla externa
                seams.add(10.0)
            }
            nodes.add(BezierNode(0.0, hipY, outX = 0.0, outY = -hipY * 0.5))        // cadera lado
            seams.add(10.0)                                                         // curva de cadera
            val g = GrainLine(axis, rise, axis, legLen - 40.0, true)
            val marks = ArrayList<Mark>()
            if (front) {
                if (cfg.pockets.contains(PocketStyle.SIDE_DIAGONAL)) {
                    marks.add(Mark(MarkKind.POCKET, wx + 70.0, 0.0, "Entrada bolsillo"))
                    marks.add(Mark(MarkKind.POCKET, 0.0, 190.0, "Entrada bolsillo"))
                }
                if (cfg.pockets.contains(PocketStyle.CARGO)) {
                    marks.add(Mark(MarkKind.POCKET, axis - 60.0, rise + 120.0, "Bolsillo cargo"))
                }
            }
            return PatternPiece(
                if (front) "legf" else "legb",
                if (front) "Delantero de pantalón" else "Trasero de pantalón",
                nodes, seams, g,
                notches = listOf(Notch(2, 0.5)),
                marks = marks, cutQty = 2, group = "Piernas"
            )
        }

        val front = leg(true)
        val back = leg(false)
        pieces.add(front)
        pieces.add(back)

        // pretina
        val waistLen = (waist + waistEase) * (if (cfg.waist == WaistStyle.ELASTIC) 0.92 else 1.0) + 30.0
        when (cfg.waist) {
            WaistStyle.ELASTIC ->
                pieces.add(B.rect("waistband", "Pretina elástica", waistLen, 80.0, 6.0, 1, "Pretina"))
            WaistStyle.STRAIGHT ->
                pieces.add(B.rect("waistband", "Pretina recta", waistLen + 10.0, 80.0, 8.0, 1, "Pretina"))
            WaistStyle.ANATOMIC -> {
                val l = waistLen
                pieces.add(
                    B.poly(
                        "waistband", "Pretina anatómica",
                        listOf(Pt(0.0, 0.0), Pt(l, 0.0), Pt(l + 40.0, 80.0), Pt(-40.0, 80.0)),
                        8.0, 1, "Pretina"
                    )
                )
            }
        }
        if (cuffed) {
            val h = if (cfg.leg == LegStyle.JOGGER) 100.0 else 80.0
            val nm = if (cfg.leg == LegStyle.JOGGER) "Puño de tobillo (rib)" else "Puño de short (rib)"
            pieces.add(B.rect("cuff", nm, hemCircRaw * 0.80, h, 6.0, 2, "Piernas"))
        }

        // bolsillos
        val spots = ArrayList<PocketSpot>()
        var pi = 0
        for (st in cfg.pockets) {
            when (st) {
                PocketStyle.SIDE_DIAGONAL -> {
                    val bw = hip * 0.14 + 30.0
                    val bh = bw * 1.2
                    pieces.addAll(PocketGen.pieces(st, pi, bw, bh, 2))
                    spots.add(PocketSpot(st, 0.0, 0.0, bw, bh))
                }
                PocketStyle.CARGO -> {
                    val bw = hip * 0.14 + 30.0
                    val bh = bw * 1.0
                    pieces.addAll(PocketGen.pieces(st, pi, bw, bh, 2))
                    spots.add(PocketSpot(st, 0.0, 0.0, bw * 1.25, bh * 1.3))
                }
                PocketStyle.PATCH_ROUND, PocketStyle.PATCH_POINT, PocketStyle.PATCH_FLAP,
                PocketStyle.KANGAROO, PocketStyle.WELT -> {
                    val bw = hip * 0.12 + 20.0
                    pieces.addAll(PocketGen.pieces(st, pi, bw, bw * 1.2, 2))
                    spots.add(PocketSpot(st, 0.0, 0.0, bw, bw * 1.2))
                }
            }
            pi += 1
        }

        val info = BuildInfo(
            isTop = false, front = front, back = back,
            legLen = legLen, rise = riseF, waistbandH = bandH, hemCirc = hemCircRaw,
            cuffed = cuffed, pockets = spots, easeBody = hipEase
        )
        return Built(pieces, info)
    }
}
