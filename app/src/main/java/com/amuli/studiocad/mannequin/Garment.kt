package com.amuli.studiocad.mannequin

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.model.Fabric
import com.amuli.studiocad.model.FabricCategory
import com.amuli.studiocad.parametric.Built
import com.amuli.studiocad.parametric.CollarStyle
import com.amuli.studiocad.parametric.GarmentConfig
import com.amuli.studiocad.parametric.HoodStyle
import com.amuli.studiocad.parametric.LegStyle
import com.amuli.studiocad.parametric.PlacketStyle
import com.amuli.studiocad.parametric.PocketStyle
import com.amuli.studiocad.parametric.WaistStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class GarmentStyle(
    val fabric: Fabric,
    val cfg: GarmentConfig,
    val built: Built,
    val machine: (Op) -> Machine,
    val dark: Boolean
)

private const val PROJ = 0.713

private fun projX(x: Double, y: Double, drop: Double, armH: Double): Double {
    val t = ((y - drop) / max(armH - drop, 1.0)).coerceIn(0.0, 1.0)
    return x * (1.0 + (PROJ - 1.0) * t)
}

private fun openPath(pts: List<Offset>): Path {
    val p = Path()
    if (pts.isEmpty()) return p
    p.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) p.lineTo(pts[i].x, pts[i].y)
    return p
}

private fun DrawScope.drawTexture(b: Rect, fabric: Fabric, rib: Boolean, u: Float) {
    // Textura a escala de pantalla: hilos y bucles sutiles, sin convertir la prenda en un patrón ruidoso.
    val step = (u * if (rib) 1.45f else 2.65f).coerceIn(2.4f, 8f)
    val darkInk = Color.Black.copy(alpha = if (rib) 0.18f else 0.075f)
    val lightInk = Color.White.copy(alpha = if (rib) 0.13f else 0.10f)
    if (rib) {
        var x = b.left - b.height * 0.15f
        while (x < b.right) {
            drawLine(darkInk, Offset(x, b.top), Offset(x, b.bottom), strokeWidth = max(0.65f, u * 0.55f))
            drawLine(lightInk, Offset(x + step * 0.32f, b.top), Offset(x + step * 0.32f, b.bottom), strokeWidth = max(0.45f, u * 0.24f))
            x += step
        }
        return
    }
    when {
        fabric.category == FabricCategory.KNIT && fabric.id == "pique" -> {
            var y = b.top + step * 0.5f
            var row = 0
            while (y < b.bottom) {
                var x = b.left + if (row % 2 == 0) 0f else step * 0.5f
                while (x < b.right) {
                    drawOval(darkInk, Offset(x, y), Size(max(1f, step * 0.48f), max(1f, step * 0.34f)))
                    drawArc(lightInk, 205f, 130f, false, Offset(x, y), Size(max(1f, step * 0.48f), max(1f, step * 0.34f)), style = Stroke(width = max(0.45f, u * 0.24f)))
                    x += step
                }
                y += step
                row++
            }
        }
        fabric.category == FabricCategory.KNIT -> {
            var x = b.left
            while (x < b.right) {
                drawLine(darkInk, Offset(x, b.top), Offset(x, b.bottom), strokeWidth = max(0.55f, u * 0.42f))
                drawLine(lightInk, Offset(x + step * 0.28f, b.top), Offset(x + step * 0.28f, b.bottom), strokeWidth = max(0.45f, u * 0.22f))
                x += step
            }
            // Pequeños arcos alternos: apariencia de punto de jersey.
            var y = b.top + step * 0.5f
            while (y < b.bottom) {
                var x2 = b.left + step * 0.5f
                while (x2 < b.right) {
                    drawArc(darkInk, 190f, 160f, false, Offset(x2, y), Size(step * 0.62f, step * 0.42f), style = Stroke(width = max(0.45f, u * 0.22f)))
                    x2 += step * 1.25f
                }
                y += step * 1.15f
            }
        }
        fabric.id == "denim" -> {
            var x = b.left - b.height
            while (x < b.right) {
                drawLine(darkInk, Offset(x, b.bottom), Offset(x + b.height, b.top), strokeWidth = max(0.6f, u * 0.48f))
                drawLine(lightInk, Offset(x + step * 0.4f, b.bottom), Offset(x + b.height + step * 0.4f, b.top), strokeWidth = max(0.4f, u * 0.2f))
                x += step * 1.7f
            }
        }
        else -> {
            var x = b.left
            while (x < b.right) {
                drawLine(darkInk, Offset(x, b.top), Offset(x, b.bottom), strokeWidth = max(0.45f, u * 0.30f))
                x += step
            }
            var y = b.top
            while (y < b.bottom) {
                drawLine(lightInk.copy(alpha = 0.65f), Offset(b.left, y), Offset(b.right, y), strokeWidth = max(0.4f, u * 0.24f))
                y += step
            }
        }
    }
}

private fun DrawScope.fillGarment(path: Path, c: Color, fabric: Fabric, rib: Boolean, u: Float) {
    val b = path.getBounds()
    drawPath(path, Brush.horizontalGradient(listOf(shade(c, 0.80f), c, shade(c, 0.86f)), b.left, b.right))
    clipPath(path) {
        drawTexture(b, fabric, rib, u)
    }
    drawPath(path, shade(c, 0.55f), style = Stroke(width = u * 0.8f, join = StrokeJoin.Round))
}

private fun DrawScope.ribStroke(pts: List<Offset>, c: Color, wpx: Float, u: Float) {
    drawPath(openPath(pts), shade(c, 0.55f), style = Stroke(width = wpx + u * 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(openPath(pts), c, style = Stroke(width = wpx, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Dibuja la prenda terminada sobre el maniquí. */
fun DrawScope.drawGarment(bm: BodyModel, view: BodyView, sc: Scene, gs: GarmentStyle) {
    if (gs.built.info.isTop) {
        if (view == BodyView.FRONT || view == BodyView.BACK) drawTopFB(bm, view, sc, gs)
        else drawTopSide(bm, view, sc, gs)
    } else {
        if (view == BodyView.FRONT || view == BodyView.BACK) drawBottomFB(bm, view, sc, gs)
        else drawBottomSide(bm, view, sc, gs)
    }
}

private fun DrawScope.drawTopFB(bm: BodyModel, view: BodyView, sc: Scene, gs: GarmentStyle) {
    val info = gs.built.info
    val cfg = gs.cfg.top
    val isFront = view == BodyView.FRONT
    val piece = (if (isFront) info.front else info.back) ?: return
    val base = Color(gs.fabric.color)
    val ribC = shade(base, 0.92f)
    val thread = if (gs.dark) Color(0xFFFFF3C4) else Color(0xFF3A2A1A)
    val u = max(1.2f, sc.len(4.0))
    val armH = piece.nodes[if (info.raglan) 2 else 3].y
    val drop = info.drop

    fun pr(x: Double, y: Double): Offset = Offset(sc.x(projX(x, y, drop, armH)), sc.y(bm.shY + y))
    fun pl(x: Double, y: Double): Offset = Offset(sc.x(-projX(x, y, drop, armH)), sc.y(bm.shY + y))
    fun mm(p: Pt): Offset = Offset(sc.x(p.x), sc.y(bm.shY + p.y))

    val flat = Geo.flatten(piece.nodes, true, 12).pts
    val rPath = polyPath(flat.map { pr(it.x, it.y) })
    val lPath = polyPath(flat.map { pl(it.x, it.y) })
    val hemY = piece.nodes[piece.nodes.size - 1].y
    val hemX = piece.nodes[piece.nodes.size - 2].x

    // capucha (parte trasera visible por detrás del cuello)
    if (cfg.hood != HoodStyle.NONE) {
        val hp = Path()
        val cy = if (isFront) -20.0 else -info.hoodH * 0.25
        val hh = if (isFront) info.hoodH * 0.45 else info.hoodH * 0.8
        hp.addOval(
            Rect(
                sc.x(-info.neckW * 1.7), sc.y(bm.shY + cy - hh * 0.5),
                sc.x(info.neckW * 1.7), sc.y(bm.shY + cy + hh * 0.5)
            )
        )
        if (isFront) fillGarment(hp, shade(base, 0.9f), gs.fabric, false, u)
    }

    // mangas
    val sleeveEnds = ArrayList<List<Offset>>()
    if (info.hasSleeve) {
        for (side in listOf(-1.0, 1.0)) {
            val ang = Math.toRadians(11.0)
            val dir = Pt(side * sin(ang), cos(ang))
            val perp = Pt(dir.y, -dir.x)
            val bD = info.bicepCirc / PI
            val hD = info.sleeveHemCirc / PI
            val sx = if (info.raglan) side * (info.neckW + 28.0) else side * (info.shoulderX - bD * 0.30)
            val sy = if (info.raglan) 6.0 else info.drop + bD * 0.30
            val a = Pt(sx, sy)
            val b = a + dir * (info.sleeveLen - bD * 0.2)
            val r = bD / 2.0
            val hr = hD / 2.0
            val pts = listOf(
                a + perp * r,
                b + perp * hr,
                b - perp * hr,
                a - perp * r,
                a - perp * (r * 0.7) - dir * (r * 0.35),
                a - dir * (r * 0.5),
                a + perp * (r * 0.7) - dir * (r * 0.35)
            )
            fillGarment(polyPath(pts.map { mm(it) }), base, gs.fabric, false, u)
            val inner = b - dir * 14.0
            sleeveEnds.add(listOf(mm(inner + perp * hr), mm(inner - perp * hr)))
            // puño
            if (info.cuffH > 0.0) {
                val cb = b + dir * info.cuffH
                val cp = listOf(
                    b + perp * hr, cb + perp * (hr * 0.96), cb - perp * (hr * 0.96), b - perp * hr
                )
                fillGarment(polyPath(cp.map { mm(it) }), ribC, gs.fabric, true, u)
            }
        }
    }

    // cuerpo
    fillGarment(rPath, base, gs.fabric, false, u)
    fillGarment(lPath, base, gs.fabric, false, u)

    // línea de sisa
    val armEdge = if (info.raglan) 1 else 2
    val armPts = ArrayList<Pt>()
    for (k in 0..12) armPts.add(Geo.edgePoint(piece.nodes[armEdge], piece.nodes[armEdge + 1], k / 12.0))
    drawPath(openPath(armPts.map { pr(it.x, it.y) }), shade(base, 0.5f).copy(alpha = 0.6f), style = Stroke(width = u * 0.9f))
    drawPath(openPath(armPts.map { pl(it.x, it.y) }), shade(base, 0.5f).copy(alpha = 0.6f), style = Stroke(width = u * 0.9f))

    // puño en basta
    if (info.bandH > 0.0) {
        val bp = listOf(
            pl(hemX * 0.94, hemY), pr(hemX * 0.94, hemY),
            pr(hemX * 0.94, hemY + info.bandH), pl(hemX * 0.94, hemY + info.bandH)
        )
        fillGarment(polyPath(bp), ribC, gs.fabric, true, u)
    }

    // cuello
    val nw = info.neckW
    val fd = info.frontDepth
    val neckPts = ArrayList<Pt>()
    for (k in 0..12) neckPts.add(Geo.edgePoint(piece.nodes[0], piece.nodes[1], k / 12.0))
    when (cfg.collar) {
        CollarStyle.ROUND_RIB, CollarStyle.V_POINT, CollarStyle.V_CROSS -> {
            ribStroke(neckPts.map { pr(it.x, it.y) }, ribC, sc.len(20.0), u)
            ribStroke(neckPts.map { pl(it.x, it.y) }, ribC, sc.len(20.0), u)
        }
        CollarStyle.TURTLE -> {
            val tp = listOf(pl(nw * 1.05, -110.0), pr(nw * 1.05, -110.0), pr(nw * 1.1, 6.0), pl(nw * 1.1, 6.0))
            fillGarment(polyPath(tp), ribC, gs.fabric, true, u)
            drawLine(shade(ribC, 0.6f), pl(nw * 1.05, -55.0), pr(nw * 1.05, -55.0), strokeWidth = u)
        }
        CollarStyle.MANDARIN -> {
            if (isFront) {
                val rp = listOf(pr(3.0, -34.0), pr(nw + 6.0, -36.0), pr(nw + 6.0, 4.0), pr(3.0, fd * 0.8))
                val lp = listOf(pl(3.0, -34.0), pl(nw + 6.0, -36.0), pl(nw + 6.0, 4.0), pl(3.0, fd * 0.8))
                fillGarment(polyPath(rp), base, gs.fabric, false, u)
                fillGarment(polyPath(lp), base, gs.fabric, false, u)
            } else {
                val bp = listOf(pl(nw + 4.0, -30.0), pr(nw + 4.0, -30.0), pr(nw + 6.0, 6.0), pl(nw + 6.0, 6.0))
                fillGarment(polyPath(bp), base, gs.fabric, false, u)
            }
        }
        CollarStyle.BOX, CollarStyle.SHIRT -> {
            if (isFront) {
                val tip = if (cfg.collar == CollarStyle.BOX) nw + 46.0 else nw + 44.0
                val tipY = if (cfg.collar == CollarStyle.BOX) 38.0 else 60.0
                val rp = listOf(pr(4.0, -28.0), pr(nw + 8.0, -34.0), pr(tip, tipY), pr(6.0, fd + 14.0))
                val lp = listOf(pl(4.0, -28.0), pl(nw + 8.0, -34.0), pl(tip, tipY), pl(6.0, fd + 14.0))
                fillGarment(polyPath(rp), lighten(base, 0.06f), gs.fabric, false, u)
                fillGarment(polyPath(lp), lighten(base, 0.06f), gs.fabric, false, u)
            } else {
                val bp = listOf(pl(nw + 6.0, -30.0), pr(nw + 6.0, -30.0), pr(nw + 8.0, 8.0), pl(nw + 8.0, 8.0))
                fillGarment(polyPath(bp), lighten(base, 0.06f), gs.fabric, false, u)
            }
        }
        CollarStyle.NONE -> {
        }
    }

    // capucha por delante en vista de espalda
    if (cfg.hood != HoodStyle.NONE && !isFront) {
        val hp = Path()
        hp.addOval(
            Rect(
                sc.x(-info.neckW * 1.9), sc.y(bm.shY - info.hoodH * 0.65),
                sc.x(info.neckW * 1.9), sc.y(bm.shY + info.hoodH * 0.18)
            )
        )
        fillGarment(hp, shade(base, 0.9f), gs.fabric, false, u)
        if (cfg.hood == HoodStyle.THREE_PIECE) {
            drawLine(
                shade(base, 0.5f), sc.pt(0.0, bm.shY - info.hoodH * 0.65), sc.pt(0.0, bm.shY + info.hoodH * 0.1),
                strokeWidth = u
            )
        }
    }

    // pechera / abertura (frente)
    if (isFront) {
        when (cfg.placket) {
            PlacketStyle.POLO, PlacketStyle.SHIRT -> {
                val hw = if (cfg.placket == PlacketStyle.POLO) 20.0 else 25.0
                val y0 = fd * 0.3
                val y1 = fd + info.placketLen
                val pp = listOf(pl(hw, y0), pr(hw, y0), pr(hw, y1), pl(hw, y1))
                fillGarment(polyPath(pp), lighten(base, 0.05f), gs.fabric, false, u)
                for (by in info.buttonYs) {
                    val c = pr(0.0, by)
                    drawCircle(lighten(base, 0.55f), radius = sc.len(6.5), center = c)
                    drawCircle(shade(base, 0.45f), radius = sc.len(6.5), center = c, style = Stroke(width = u * 0.7f))
                    drawCircle(shade(base, 0.35f), radius = u * 0.5f, center = Offset(c.x - u * 0.9f, c.y))
                    drawCircle(shade(base, 0.35f), radius = u * 0.5f, center = Offset(c.x + u * 0.9f, c.y))
                }
            }
            PlacketStyle.HIDDEN -> {
                drawLine(shade(base, 0.6f), pr(0.0, fd), pr(0.0, hemY), strokeWidth = u * 0.8f)
            }
            PlacketStyle.ZIP_FULL, PlacketStyle.ZIP_HALF -> {
                val y1 = if (cfg.placket == PlacketStyle.ZIP_FULL) hemY else fd + info.placketLen
                val zip = Color(0xFF8A8F98)
                drawLine(zip, pr(0.0, -2.0), pr(0.0, y1), strokeWidth = u * 2.2f)
                drawLine(
                    Color(0xFF30343A), pr(0.0, -2.0), pr(0.0, y1), strokeWidth = u * 1.0f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(u, u), 0f)
                )
                drawCircle(Color(0xFFC9CED6), radius = u * 2.2f, center = pr(0.0, 4.0))
            }
            PlacketStyle.NONE -> {
            }
        }
        // bolsillos
        for (sp in info.pockets) {
            val col = lighten(base, 0.04f)
            when (sp.style) {
                PocketStyle.PATCH_ROUND, PocketStyle.PATCH_FLAP, PocketStyle.CARGO -> {
                    val tl = pr(sp.x - sp.w / 2.0, sp.y)
                    val br = pr(sp.x + sp.w / 2.0, sp.y + sp.h)
                    val rp = Path()
                    rp.addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            Rect(tl, br), CornerRadius(u * 4f, u * 4f)
                        )
                    )
                    fillGarment(rp, col, gs.fabric, false, u)
                    if (sp.style == PocketStyle.PATCH_FLAP || sp.style == PocketStyle.CARGO) {
                        val fp = listOf(
                            pr(sp.x - sp.w / 2.0 - 4.0, sp.y - 6.0), pr(sp.x + sp.w / 2.0 + 4.0, sp.y - 6.0),
                            pr(sp.x + sp.w / 2.0 + 4.0, sp.y + 34.0), pr(sp.x, sp.y + 48.0),
                            pr(sp.x - sp.w / 2.0 - 4.0, sp.y + 34.0)
                        )
                        fillGarment(polyPath(fp), shade(col, 0.95f), gs.fabric, false, u)
                    }
                    if (sp.style == PocketStyle.CARGO) {
                        drawLine(shade(col, 0.6f), Offset(tl.x, tl.y + 2f), Offset(tl.x, br.y), strokeWidth = u * 1.5f)
                        drawLine(shade(col, 0.6f), Offset(br.x, tl.y + 2f), Offset(br.x, br.y), strokeWidth = u * 1.5f)
                    }
                }
                PocketStyle.PATCH_POINT -> {
                    val pp = listOf(
                        pr(sp.x - sp.w / 2.0, sp.y), pr(sp.x + sp.w / 2.0, sp.y),
                        pr(sp.x + sp.w / 2.0, sp.y + sp.h * 0.8), pr(sp.x, sp.y + sp.h),
                        pr(sp.x - sp.w / 2.0, sp.y + sp.h * 0.8)
                    )
                    fillGarment(polyPath(pp), col, gs.fabric, false, u)
                }
                PocketStyle.KANGAROO -> {
                    val kp = listOf(
                        pr(-sp.w / 2.0, sp.y + sp.h * 0.5), pr(-sp.w * 0.3, sp.y), pr(sp.w * 0.3, sp.y),
                        pr(sp.w / 2.0, sp.y + sp.h * 0.5), pr(sp.w / 2.0, sp.y + sp.h), pr(-sp.w / 2.0, sp.y + sp.h)
                    )
                    fillGarment(polyPath(kp), shade(base, 0.96f), gs.fabric, false, u)
                }
                PocketStyle.WELT -> {
                    drawLine(
                        shade(base, 0.35f), pr(sp.x - sp.w / 2.0, sp.y), pr(sp.x + sp.w / 2.0, sp.y + 18.0),
                        strokeWidth = u * 1.8f, cap = StrokeCap.Round
                    )
                }
                PocketStyle.SIDE_DIAGONAL -> {
                }
            }
        }
    }

    // puntadas
    val m = gs.machine
    if (info.bandH > 0.0) {
        drawStitch(m(Op.HEM), listOf(pl(hemX * 0.94, hemY + info.bandH - 6.0), pr(hemX * 0.94, hemY + info.bandH - 6.0)), thread, u)
    } else {
        drawStitch(m(Op.HEM), listOf(pl(hemX, hemY - 10.0), pr(hemX, hemY - 10.0)), thread, u)
    }
    val neckLine = ArrayList<Offset>()
    for (p in neckPts.reversed()) neckLine.add(pl(p.x, p.y + 7.0))
    for (p in neckPts) neckLine.add(pr(p.x, p.y + 7.0))
    drawStitch(m(Op.NECK), neckLine, thread, u)
    for (se in sleeveEnds) drawStitch(m(Op.SLEEVE), se, thread, u)
    drawStitch(m(Op.SIDE), listOf(pr(hemX - 8.0, armH), pr(hemX - 8.0, hemY - 14.0)), thread, u)
    drawStitch(m(Op.SIDE), listOf(pl(hemX - 8.0, armH), pl(hemX - 8.0, hemY - 14.0)), thread, u)
    if (isFront && (cfg.placket == PlacketStyle.POLO || cfg.placket == PlacketStyle.SHIRT)) {
        val hw = if (cfg.placket == PlacketStyle.POLO) 17.0 else 22.0
        val y1 = fd + info.placketLen - 4.0
        drawStitch(m(Op.PLACKET), listOf(pr(hw, fd * 0.3 + 3.0), pr(hw, y1)), thread, u)
        drawStitch(m(Op.PLACKET), listOf(pl(hw, fd * 0.3 + 3.0), pl(hw, y1)), thread, u)
    }
    if (isFront) {
        for (sp in info.pockets) {
            if (sp.style == PocketStyle.PATCH_ROUND || sp.style == PocketStyle.PATCH_POINT ||
                sp.style == PocketStyle.PATCH_FLAP || sp.style == PocketStyle.CARGO
            ) {
                val o = listOf(
                    pr(sp.x - sp.w / 2.0 + 5.0, sp.y + 8.0), pr(sp.x - sp.w / 2.0 + 5.0, sp.y + sp.h - 6.0),
                    pr(sp.x + sp.w / 2.0 - 5.0, sp.y + sp.h - 6.0), pr(sp.x + sp.w / 2.0 - 5.0, sp.y + 8.0)
                )
                drawStitch(m(Op.POCKET), o, thread, u)
            }
        }
    }
}

private data class SideSt(val y: Double, val cx: Double, val half: Double)

private fun DrawScope.drawTopSide(bm: BodyModel, view: BodyView, sc: Scene, gs: GarmentStyle) {
    val info = gs.built.info
    val cfg = gs.cfg.top
    val fx = if (view == BodyView.LEFT) -1.0 else 1.0
    val base = Color(gs.fabric.color)
    val ribC = shade(base, 0.92f)
    val thread = if (gs.dark) Color(0xFFFFF3C4) else Color(0xFF3A2A1A)
    val u = max(1.2f, sc.len(4.0))
    val e = info.easeBody / (2.0 * PI) * 0.5 + 8.0
    val hemY = bm.shY + info.bodyLenF + info.bandH
    val all = listOf(
        SideSt(bm.shY - 4.0, 0.0, bm.neckHalf * 1.4),
        SideSt(bm.armpitY - 40.0, fx * 0.03 * bm.chestD, bm.chestD * 0.92 + e),
        SideSt(bm.armpitY, fx * 0.04 * bm.chestD, bm.chestD + e),
        SideSt(bm.armpitY + (bm.waistY - bm.armpitY) * 0.5, 0.0, (bm.chestD + bm.waistD) / 2.0 + e),
        SideSt(bm.waistY, 0.0, bm.waistD + e * 1.2),
        SideSt(bm.hipY, -fx * 0.08 * bm.hipD, bm.hipD + e),
        SideSt(bm.crotchY, -fx * 0.06 * bm.hipD, bm.hipD + e)
    )
    val st = ArrayList<SideSt>()
    for (s in all) if (s.y < hemY - 20.0) st.add(s)
    val last = if (st.isEmpty()) all[0] else st[st.size - 1]
    st.add(SideSt(hemY, last.cx, last.half))

    // manga
    if (info.hasSleeve) {
        val a0y = bm.shY + bm.drop + bm.armHalf * 0.6
        val f = min(info.sleeveLen / bm.armLen, 0.97)
        val cs = listOf(
            sc.pt(0.0, a0y), sc.pt(fx * bm.armLen * 0.0725 * f / 2.0, a0y + bm.armLen * f / 2.0),
            sc.pt(fx * bm.armLen * 0.0725 * f, a0y + bm.armLen * f)
        )
        val bH = info.bicepCirc / (2.0 * PI)
        val hH = info.sleeveHemCirc / (2.0 * PI)
        val ws = listOf(sc.len(bH), sc.len((bH + hH) / 2.0), sc.len(hH))
        fillGarment(ribbonPath(cs, ws), base, gs.fabric, false, u)
        if (info.cuffH > 0.0) {
            val cs2 = listOf(cs[2], sc.pt(fx * bm.armLen * 0.0725 * f, a0y + bm.armLen * f + info.cuffH))
            fillGarment(ribbonPath(cs2, listOf(sc.len(hH), sc.len(hH * 0.95))), ribC, gs.fabric, true, u)
        }
    }
    // capucha trasera
    if (cfg.hood != HoodStyle.NONE) {
        val hp = Path()
        hp.addOval(
            Rect(
                sc.x(-fx * info.neckW * 1.9 - info.hoodH * 0.28), sc.y(bm.shY - info.hoodH * 0.7),
                sc.x(-fx * info.neckW * 1.9 + info.hoodH * 0.28), sc.y(bm.shY + info.hoodH * 0.2)
            )
        )
        fillGarment(hp, shade(base, 0.9f), gs.fabric, false, u)
    }
    // cuerpo
    val cs = st.map { sc.pt(it.cx, it.y) }
    val ws = st.map { sc.len(it.half) }
    fillGarment(ribbonPath(cs, ws), base, gs.fabric, false, u)
    if (info.bandH > 0.0) {
        val b0 = st[st.size - 1]
        val bcs = listOf(sc.pt(b0.cx, hemY - info.bandH), sc.pt(b0.cx, hemY))
        fillGarment(ribbonPath(bcs, listOf(sc.len(b0.half), sc.len(b0.half))), ribC, gs.fabric, true, u)
    }
    // cuello alto
    val nh = bm.neckHalf
    when (cfg.collar) {
        CollarStyle.TURTLE -> {
            val tc = listOf(sc.pt(0.0, bm.shY - 110.0), sc.pt(0.0, bm.shY + 6.0))
            fillGarment(ribbonPath(tc, listOf(sc.len(nh * 1.1 + 6.0), sc.len(nh * 1.2 + 6.0))), ribC, gs.fabric, true, u)
        }
        CollarStyle.MANDARIN, CollarStyle.BOX, CollarStyle.SHIRT -> {
            val tc = listOf(sc.pt(0.0, bm.shY - 34.0), sc.pt(0.0, bm.shY + 6.0))
            fillGarment(ribbonPath(tc, listOf(sc.len(nh * 1.1 + 6.0), sc.len(nh * 1.2 + 6.0))), base, gs.fabric, false, u)
        }
        CollarStyle.ROUND_RIB, CollarStyle.V_POINT, CollarStyle.V_CROSS -> {
            val tc = listOf(sc.pt(0.0, bm.shY - 14.0), sc.pt(0.0, bm.shY + 8.0))
            fillGarment(ribbonPath(tc, listOf(sc.len(nh * 1.1 + 4.0), sc.len(nh * 1.2 + 4.0))), ribC, gs.fabric, true, u)
        }
        CollarStyle.NONE -> {
        }
    }
    // puntadas
    val mid = st[min(4, st.size - 1)]
    drawStitch(gs.machine(Op.SIDE), listOf(sc.pt(st[2].cx, bm.armpitY), sc.pt(mid.cx, mid.y), sc.pt(last.cx, hemY - 12.0)), thread, u)
    val hs = st[st.size - 1]
    drawStitch(
        gs.machine(Op.HEM),
        listOf(sc.pt(hs.cx - hs.half, hemY - 8.0), sc.pt(hs.cx + hs.half, hemY - 8.0)), thread, u
    )
}

private fun DrawScope.drawBottomFB(bm: BodyModel, view: BodyView, sc: Scene, gs: GarmentStyle) {
    val info = gs.built.info
    val cfg = gs.cfg.bottom
    val isFront = view == BodyView.FRONT
    val piece = (if (isFront) info.front else info.back) ?: return
    val base = Color(gs.fabric.color)
    val ribC = shade(base, 0.92f)
    val thread = if (gs.dark) Color(0xFFFFF3C4) else Color(0xFF3A2A1A)
    val u = max(1.2f, sc.len(4.0))
    val yBase = bm.waistY + 20.0
    val hw2 = piece.nodes[2].x
    fun rp(x: Double, y: Double): Offset = Offset(sc.x(PROJ * (hw2 - x)), sc.y(yBase + y))
    fun lp(x: Double, y: Double): Offset = Offset(sc.x(-PROJ * (hw2 - x)), sc.y(yBase + y))
    val flat = Geo.flatten(piece.nodes, true, 10).pts
    val hasKnee = cfg.leg == LegStyle.STRAIGHT || cfg.leg == LegStyle.JOGGER || cfg.leg == LegStyle.CARGO
    val n = piece.nodes.size
    val hemIn = piece.nodes[if (hasKnee) 5 else 4]
    val hemOut = piece.nodes[if (hasKnee) 6 else 5]
    val L = hemIn.y

    fillGarment(polyPath(flat.map { rp(it.x, it.y) }), base, gs.fabric, false, u)
    fillGarment(polyPath(flat.map { lp(it.x, it.y) }), base, gs.fabric, false, u)

    // puños de tobillo
    if (info.cuffed) {
        val ch = 50.0
        for (side in 0..1) {
            val cp = if (side == 0) {
                listOf(rp(hemOut.x, L), rp(hemIn.x, L), rp(hemIn.x - 12.0, L + ch), rp(hemOut.x + 12.0, L + ch))
            } else {
                listOf(lp(hemOut.x, L), lp(hemIn.x, L), lp(hemIn.x - 12.0, L + ch), lp(hemOut.x + 12.0, L + ch))
            }
            fillGarment(polyPath(cp), ribC, gs.fabric, true, u)
        }
    }
    // pretina
    val wb = listOf(
        Offset(sc.x(-PROJ * hw2), sc.y(yBase - info.waistbandH)), Offset(sc.x(PROJ * hw2), sc.y(yBase - info.waistbandH)),
        Offset(sc.x(PROJ * hw2), sc.y(yBase + 2.0)), Offset(sc.x(-PROJ * hw2), sc.y(yBase + 2.0))
    )
    fillGarment(polyPath(wb), if (cfg.waist == WaistStyle.ELASTIC) ribC else base, gs.fabric, cfg.waist == WaistStyle.ELASTIC, u)
    if (cfg.waist == WaistStyle.ELASTIC) {
        val cord = Color(0xFFE8E4D8)
        drawLine(cord, Offset(sc.x(-PROJ * 28.0), sc.y(yBase + 14.0)), Offset(sc.x(-PROJ * 28.0), sc.y(yBase + 90.0)), strokeWidth = u)
        drawLine(cord, Offset(sc.x(PROJ * 28.0), sc.y(yBase + 14.0)), Offset(sc.x(PROJ * 28.0), sc.y(yBase + 90.0)), strokeWidth = u)
    } else {
        drawCircle(lighten(base, 0.5f), radius = sc.len(7.0), center = Offset(sc.x(0.0), sc.y(yBase - info.waistbandH / 2.0)))
    }
    // bolsillos
    if (isFront) {
        for (mk in piece.marks) {
            if (mk.label == "Bolsillo cargo") {
                for (side in 0..1) {
                    val c = if (side == 0) rp(mk.x, mk.y) else lp(mk.x, mk.y)
                    val w = sc.len(120.0)
                    val h = sc.len(150.0)
                    val path = Path()
                    path.addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            Rect(Offset(c.x - w / 2f, c.y), Size(w, h)), CornerRadius(u * 3f, u * 3f)
                        )
                    )
                    fillGarment(path, lighten(base, 0.05f), gs.fabric, false, u)
                    drawStitch(gs.machine(Op.POCKET), listOf(Offset(c.x - w / 2f + 4f, c.y + 6f), Offset(c.x - w / 2f + 4f, c.y + h - 5f), Offset(c.x + w / 2f - 4f, c.y + h - 5f), Offset(c.x + w / 2f - 4f, c.y + 6f)), thread, u)
                }
            }
        }
        val pm = piece.marks.filter { it.label == "Entrada bolsillo" }
        if (pm.size >= 2) {
            val a1 = rp(pm[0].x, pm[0].y)
            val b1 = rp(pm[1].x, pm[1].y)
            val a2 = lp(pm[0].x, pm[0].y)
            val b2 = lp(pm[1].x, pm[1].y)
            drawLine(shade(base, 0.5f), a1, b1, strokeWidth = u * 1.2f)
            drawLine(shade(base, 0.5f), a2, b2, strokeWidth = u * 1.2f)
            drawStitch(gs.machine(Op.POCKET), listOf(a1, b1), thread, u)
            drawStitch(gs.machine(Op.POCKET), listOf(a2, b2), thread, u)
        }
    }
    // puntadas
    val yHem = L - 10.0
    drawStitch(gs.machine(Op.HEM), listOf(rp(hemOut.x, yHem), rp(hemIn.x, yHem)), thread, u)
    drawStitch(gs.machine(Op.HEM), listOf(lp(hemOut.x, yHem), lp(hemIn.x, yHem)), thread, u)
    val out1 = ArrayList<Offset>()
    val out2 = ArrayList<Offset>()
    out1.add(rp(piece.nodes[n - 1].x + 6.0, piece.nodes[n - 1].y))
    out2.add(lp(piece.nodes[n - 1].x + 6.0, piece.nodes[n - 1].y))
    if (hasKnee) {
        out1.add(rp(piece.nodes[7].x + 6.0, piece.nodes[7].y))
        out2.add(lp(piece.nodes[7].x + 6.0, piece.nodes[7].y))
    }
    out1.add(rp(hemOut.x + 6.0, hemOut.y - 12.0))
    out2.add(lp(hemOut.x + 6.0, hemOut.y - 12.0))
    drawStitch(gs.machine(Op.SIDE), out1, thread, u)
    drawStitch(gs.machine(Op.SIDE), out2, thread, u)
    if (isFront) {
        val rise = listOf(rp(piece.nodes[1].x - 6.0, piece.nodes[1].y + 4.0), rp(piece.nodes[2].x - 6.0, piece.nodes[2].y), rp(piece.nodes[3].x - 6.0, piece.nodes[3].y - 4.0))
        drawStitch(gs.machine(Op.RISE), rise, thread, u)
    }
}

private fun DrawScope.drawBottomSide(bm: BodyModel, view: BodyView, sc: Scene, gs: GarmentStyle) {
    val info = gs.built.info
    val cfg = gs.cfg.bottom
    val fx = if (view == BodyView.LEFT) -1.0 else 1.0
    val base = Color(gs.fabric.color)
    val ribC = shade(base, 0.92f)
    val thread = if (gs.dark) Color(0xFFFFF3C4) else Color(0xFF3A2A1A)
    val u = max(1.2f, sc.len(4.0))
    val e = info.easeBody / (2.0 * PI) * 0.5 + 8.0
    val yBase = bm.waistY + 20.0
    val hemY = min(yBase + info.legLen, bm.H * 0.975)
    val lx = -fx * bm.hipD * 0.02
    val hemHalf = info.hemCirc / (2.0 * PI) * 0.62 + e * 0.5
    val st = listOf(
        SideSt(yBase - info.waistbandH, -fx * 0.02 * bm.waistD, bm.waistD + e),
        SideSt(bm.hipY, -fx * 0.08 * bm.hipD, bm.hipD + e),
        SideSt(bm.crotchY, lx, bm.thighHalf * 1.1 + e),
        SideSt(bm.kneeY, lx, max(bm.kneeHalf, hemHalf) + e * 0.8),
        SideSt(hemY, lx, hemHalf + e * 0.4)
    )
    val cs = st.map { sc.pt(it.cx, it.y) }
    val ws = st.map { sc.len(it.half) }
    fillGarment(ribbonPath(cs, ws), base, gs.fabric, false, u)
    val wbCs = listOf(sc.pt(st[0].cx, yBase - info.waistbandH), sc.pt(st[0].cx, yBase))
    fillGarment(ribbonPath(wbCs, listOf(sc.len(st[0].half), sc.len(st[0].half))), if (cfg.waist == WaistStyle.ELASTIC) ribC else base, gs.fabric, cfg.waist == WaistStyle.ELASTIC, u)
    if (info.cuffed) {
        val cc = listOf(sc.pt(lx, hemY), sc.pt(lx, hemY + 50.0))
        fillGarment(ribbonPath(cc, listOf(sc.len(st[4].half), sc.len(st[4].half * 0.85))), ribC, gs.fabric, true, u)
    }
    drawStitch(gs.machine(Op.SIDE), listOf(sc.pt(st[1].cx, bm.hipY), sc.pt(st[2].cx, bm.crotchY), sc.pt(st[4].cx, hemY - 12.0)), thread, u)
    drawStitch(gs.machine(Op.HEM), listOf(sc.pt(lx - st[4].half, hemY - 8.0), sc.pt(lx + st[4].half, hemY - 8.0)), thread, u)
}

/** Vista de patronaje: corte, costura, piquetes, hilo y marcas con jerarquía técnica clara. */
fun DrawScope.drawMolds(pieces: List<PatternPiece>, fabric: Fabric, dark: Boolean) {
    class Item(val p: PatternPiece, val cut: List<Pt>, val sew: List<Pt>, val w: Double, val h: Double)
    val items = ArrayList<Item>()
    var totalArea = 0.0
    var maxW = 0.0
    for (p in pieces) {
        val cut = p.cutPolygon(false, 14)
        val sew = p.sewPolygon(false, 14)
        if (cut.size < 3 || sew.size < 3) continue
        val b = Geo.bounds(cut)
        items.add(Item(p, cut, sew, b.w, b.h))
        totalArea += b.w * b.h
        maxW = max(maxW, b.w)
    }
    if (items.isEmpty()) return
    items.sortByDescending { it.h }
    val gap = 46.0
    val rowW = max(maxW, sqrt(totalArea * 2.2))
    val px = ArrayList<Double>()
    val py = ArrayList<Double>()
    var x = 0.0
    var y = 0.0
    var rowH = 0.0
    var usedW = 0.0
    for (item in items) {
        if (x > 0.0 && x + item.w > rowW) {
            x = 0.0
            y += rowH + gap
            rowH = 0.0
        }
        px.add(x); py.add(y)
        x += item.w + gap
        usedW = max(usedW, x - gap)
        rowH = max(rowH, item.h)
    }
    val totalH = y + rowH
    val s = min(size.width * 0.91f / usedW.toFloat(), size.height * 0.86f / totalH.toFloat())
    val ox = (size.width - (usedW * s).toFloat()) / 2f
    val oy = (size.height - (totalH * s).toFloat()) / 2f + 10f
    val base = Color(fabric.color)
    val ink = if (dark) Color(0xFFE9E4DA) else Color(0xFF292D34)
    val seamInk = if (dark) Color(0xFFFFC66D) else Color(0xFFB66A32)
    val cutInk = if (dark) Color(0xFFB5C8D5) else Color(0xFF607B8B)
    val dash = PathEffect.dashPathEffect(floatArrayOf(7f, 4f), 0f)
    for (i in items.indices) {
        val item = items[i]
        val b = Geo.bounds(item.cut)
        fun m(p: Pt): Offset = Offset(ox + ((p.x - b.minX + px[i]) * s).toFloat(), oy + ((p.y - b.minY + py[i]) * s).toFloat())
        val cutPath = polyPath(item.cut.map { m(it) })
        val sewPath = polyPath(item.sew.map { m(it) })
        drawPath(cutPath, Brush.verticalGradient(listOf(lighten(base, 0.20f), shade(base, 0.88f)), cutPath.getBounds().top, cutPath.getBounds().bottom))
        // Textura muy tenue de papel/tela dentro de cada pieza.
        clipPath(cutPath) {
            val bounds = cutPath.getBounds()
            var gy = bounds.top + 8f
            while (gy < bounds.bottom) {
                drawLine(ink.copy(alpha = 0.045f), Offset(bounds.left, gy), Offset(bounds.right, gy), strokeWidth = 0.55f)
                gy += 8f
            }
        }
        drawPath(cutPath, cutInk, style = Stroke(width = 1.65f, pathEffect = dash))
        drawPath(sewPath, seamInk, style = Stroke(width = 1.45f))
        // Piquetes de montaje, visibles en el borde de corte.
        for (nt in item.p.notches) {
            val q = m(item.p.notchPoint(nt))
            drawCircle(Color(0xFFE05C4B), radius = 2.5f, center = q)
            drawLine(Color(0xFFE05C4B), Offset(q.x - 4f, q.y - 5f), Offset(q.x + 4f, q.y + 5f), strokeWidth = 1.5f)
        }
        // Línea de hilo con doble punta.
        val g = item.p.grain
        val ga = m(Pt(g.x1, g.y1)); val gb = m(Pt(g.x2, g.y2))
        drawLine(Color(0xFF397FB5), ga, gb, strokeWidth = 2f)
        val dx = gb.x - ga.x; val dy = gb.y - ga.y
        val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val ux = dx / len; val uy = dy / len; val nx = -uy; val ny = ux
        drawLine(Color(0xFF397FB5), gb, Offset(gb.x - ux * 8f + nx * 4f, gb.y - uy * 8f + ny * 4f), strokeWidth = 1.8f)
        drawLine(Color(0xFF397FB5), gb, Offset(gb.x - ux * 8f - nx * 4f, gb.y - uy * 8f - ny * 4f), strokeWidth = 1.8f)
        for (mark in item.p.marks) {
            val q = m(Pt(mark.x, mark.y))
            drawCircle(Color(0xFFCE8C42), radius = 3.2f, center = q)
            if (mark.label.isNotBlank()) label(mark.label, q.x + 6f, q.y - 5f, ink, 8f, false)
        }
        val cx = ox + ((b.w / 2.0 + px[i]) * s).toFloat()
        val cy = oy + ((b.h / 2.0 + py[i]) * s).toFloat()
        val fold = if (item.p.onFold) " · DOBLEZ" else ""
        label(item.p.name.uppercase(), cx, cy, ink, 10.5f, true)
        label("CORTAR ${item.p.cutQty}$fold", cx, cy + 13f, ink.copy(alpha = 0.78f), 8f, true)
    }
    // Leyenda técnica compacta.
    val ly = size.height - 12f
    drawLine(cutInk, Offset(12f, ly - 4f), Offset(38f, ly - 4f), strokeWidth = 1.5f, pathEffect = dash)
    label("CORTE", 43f, ly, ink, 8f, false)
    drawLine(seamInk, Offset(94f, ly - 4f), Offset(120f, ly - 4f), strokeWidth = 1.5f)
    label("COSTURA", 125f, ly, ink, 8f, false)
    drawLine(Color(0xFF397FB5), Offset(194f, ly - 4f), Offset(220f, ly - 4f), strokeWidth = 1.7f)
    label("HILO", 225f, ly, ink, 8f, false)
    drawCircle(Color(0xFFE05C4B), 2.5f, Offset(278f, ly - 4f))
    label("PIQUETE", 285f, ly, ink, 8f, false)
}
