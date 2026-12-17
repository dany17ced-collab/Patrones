package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.mannequin.label
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.parametric.CollarStyle
import com.amuli.studiocad.parametric.CuffStyle
import com.amuli.studiocad.parametric.PlacketStyle
import com.amuli.studiocad.parametric.PocketStyle
import com.amuli.studiocad.parametric.SleeveStyle
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Datos de la prenda en mm, tomados de los moldes reales de la talla. */
private class ProductData(
    val back: Boolean,
    val bodyPolys: List<List<Pt>>,
    val neckW: Double,
    val depth: Double,
    val hw: Double,
    val lenF: Double,
    val ay: Double,
    val sleeve: SleeveStyle,
    val cuff: CuffStyle,
    val collar: CollarStyle,
    val collarH: Double,
    val placket: PlacketStyle,
    val placketLen: Double,
    val placketW: Double,
    val pocket: PocketStyle?,
    val hemBandH: Double,
    val color: Color,
    val fabricId: String
)

private fun pvShade(c: Color, f: Float): Color =
    Color(min(1f, c.red * f), min(1f, c.green * f), min(1f, c.blue * f), c.alpha)

private fun pvLight(c: Color, t: Float): Color =
    Color(c.red + (1f - c.red) * t, c.green + (1f - c.green) * t, c.blue + (1f - c.blue) * t, c.alpha)

/** Trama textil diferenciada por familia de tejido, recortada al contorno de la pieza. */
private fun DrawScope.drawTextileTexture(bounds: androidx.compose.ui.geometry.Rect, fabricId: String) {
    val left = bounds.left; val right = bounds.right
    val top = bounds.top; val bottom = bounds.bottom
    val darkFiber = Color.Black.copy(alpha = 0.060f)
    val lightFiber = Color.White.copy(alpha = 0.085f)
    when {
        fabricId.contains("denim", true) || fabricId.contains("jean", true) ||
            fabricId.contains("drill", true) || fabricId.contains("gabardina", true) -> {
            var x = left - (bottom - top)
            while (x < right) {
                drawLine(darkFiber, Offset(x, bottom), Offset(x + bottom - top, top), strokeWidth = 0.8f)
                drawLine(lightFiber, Offset(x + 2.0f, bottom), Offset(x + bottom - top + 2.0f, top), strokeWidth = 0.35f)
                x += 7.5f
            }
        }
        fabricId.contains("rib", true) -> {
            var x = left
            while (x < right) {
                drawLine(darkFiber, Offset(x, top), Offset(x, bottom), strokeWidth = 1.0f)
                drawLine(lightFiber, Offset(x + 1.6f, top), Offset(x + 1.6f, bottom), strokeWidth = 0.75f)
                x += 4.2f
            }
        }
        fabricId.contains("pique", true) -> {
            var y = top - 5f
            var row = 0
            while (y < bottom + 5f) {
                var x = left - 5f + if (row % 2 == 0) 0f else 4f
                while (x < right + 5f) {
                    drawLine(darkFiber, Offset(x, y + 2f), Offset(x + 3f, y + 5f), strokeWidth = 0.8f)
                    drawLine(lightFiber, Offset(x + 3f, y + 5f), Offset(x + 6f, y + 2f), strokeWidth = 0.7f)
                    x += 8f
                }
                y += 7f; row++
            }
        }
        fabricId.contains("fran", true) || fabricId.contains("polar", true) || fabricId.contains("gamuza", true) -> {
            var y = top + 2f
            var row = 0
            while (y < bottom) {
                var x = left + if (row % 2 == 0) 1f else 3.5f
                while (x < right) {
                    drawCircle(darkFiber, radius = 0.75f, center = Offset(x, y))
                    drawCircle(lightFiber, radius = 0.45f, center = Offset(x - 0.45f, y - 0.45f))
                    x += 5.5f
                }
                y += 5.5f; row++
            }
        }
        fabricId.contains("lino", true) || fabricId.contains("popelina", true) ||
            fabricId.contains("oxford", true) || fabricId.contains("taslan", true) -> {
            var x = left
            while (x < right) { drawLine(darkFiber, Offset(x, top), Offset(x, bottom), strokeWidth = 0.55f); x += 5.2f }
            var y = top
            while (y < bottom) { drawLine(lightFiber, Offset(left, y), Offset(right, y), strokeWidth = 0.55f); y += 5.2f }
        }
        else -> {
            // Jersey, interlock y French Terry: micro-malla de punto con relieve suave.
            var x = left
            while (x < right) {
                drawLine(darkFiber, Offset(x, top), Offset(x, bottom), strokeWidth = 0.42f)
                x += 5.8f
            }
            var y = top
            while (y < bottom) {
                drawLine(lightFiber, Offset(left, y), Offset(right, y), strokeWidth = 0.42f)
                y += 5.8f
            }
            if (fabricId.startsWith("ft", true) || fabricId.contains("terry", true)) {
                var yy = top + 3f
                while (yy < bottom) {
                    var xx = left + 3f
                    while (xx < right) {
                        drawCircle(darkFiber.copy(alpha = 0.045f), radius = 0.7f, center = Offset(xx, yy))
                        xx += 7f
                    }
                    yy += 7f
                }
            }
        }
    }
}

private fun cubicPts(
    x0: Double, y0: Double, x1: Double, y1: Double, x2: Double, y2: Double, x3: Double, y3: Double, n: Int
): List<Pt> {
    val out = ArrayList<Pt>()
    for (i in 0..n) {
        val t = i.toDouble() / n
        val u = 1.0 - t
        out.add(
            Pt(
                u * u * u * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x3,
                u * u * u * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y3
            )
        )
    }
    return out
}

private fun mirrorPts(p: List<Pt>): List<Pt> = p.map { Pt(-it.x, it.y) }

private fun rotatePt(x: Double, y: Double, thetaDeg: Double): Pt {
    val a = Math.toRadians(thetaDeg)
    return Pt(x * cos(a) + y * sin(a), -x * sin(a) + y * cos(a))
}

private fun buildProduct(store: AppStore, back: Boolean): ProductData? {
    val g = store.garment
    if (!g.isTop) return null
    val t = g.top
    val pieces: List<PatternPiece> = store.piecesFor(store.size)
    val body = pieces.firstOrNull { it.name == (if (back) "Espalda" else "Delantero") } ?: return null
    if (body.nodes.size < 5) return null
    val bodyPolys = ArrayList<List<Pt>>()
    val full = body.sewPolygon(true, 14)
    bodyPolys.add(full)
    if (!body.onFold) bodyPolys.add(mirrorPts(full))
    var hw = 0.0
    var lenF = 0.0
    for (p in full) {
        hw = max(hw, Math.abs(p.x))
        lenF = max(lenF, p.y)
    }
    val n0 = body.nodes[0]
    val n1 = body.nodes[1]
    val neckW = Math.abs(n1.x)
    val depth = max(8.0, n0.y - n1.y)

    val ay = if (body.nodes.size >= 6) body.nodes[3].y else body.nodes[2].y

    val collarPiece = pieces.firstOrNull { it.group == "Cuello" }
    val collarH = if (collarPiece != null) collarPiece.bounds().h else 40.0
    val tap = pieces.firstOrNull { it.name.lowercase().contains("tapeta") || it.name.lowercase().contains("pechera") }
    val placketLen = if (tap != null) max(60.0, tap.bounds().h) else 150.0
    val placketW = if (tap != null) max(16.0, tap.bounds().w / 2.0) else 26.0
    val pocket: PocketStyle? = if (back) null else t.pockets.firstOrNull()
    val bandPiece = pieces.firstOrNull { it.name.lowercase().contains("basta") }
    val hemBand = if (t.hem == com.amuli.studiocad.parametric.HemStyle.RIB_BAND) (if (bandPiece != null) bandPiece.bounds().h else 60.0) else 0.0
    val col = Color(store.fabric().color and 0xFFFFFFFFL)
    return ProductData(
        back, bodyPolys, neckW, depth, hw, lenF, ay, t.sleeve, t.cuff, t.collar, collarH,
        t.placket, placketLen, placketW, pocket, hemBand, col, store.fabric().id
    )
}

private class PV(val sc: Float, val ox: Float, val oy: Float) {
    fun o(x: Double, y: Double): Offset = Offset(ox + x.toFloat() * sc, oy + y.toFloat() * sc)
}

private fun pathOf(v: PV, pts: List<Pt>): Path {
    val p = Path()
    for (i in pts.indices) {
        val o = v.o(pts[i].x, pts[i].y)
        if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y)
    }
    p.close()
    return p
}

private fun DrawScope.fillFabric(path: Path, base: Color, topLight: Float, botShade: Float, hl: Float, fabricId: String = "cotton") {
    val b = path.getBounds()
    if (b.bottom - b.top < 1f || b.right - b.left < 1f) return
    drawPath(path, Brush.verticalGradient(listOf(pvLight(base, topLight), pvShade(base, botShade)), b.top, b.bottom))
    drawPath(path, Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = hl), Color.Transparent), b.left, b.right))
    clipPath(path) { drawTextileTexture(b, fabricId) }
}

private fun DrawScope.productTopstitch(v: PV, pts: List<Pt>, color: Color, spacing: Float = 5f) {
    if (pts.size < 2) return
    val path = Path()
    var first = true
    for (pt in pts) {
        val o = v.o(pt.x, pt.y)
        if (first) { path.moveTo(o.x, o.y); first = false } else path.lineTo(o.x, o.y)
    }
    drawPath(path, Color.Black.copy(alpha = 0.22f), style = Stroke(width = 2.1f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawPath(path, color, style = Stroke(width = 1.05f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(spacing, spacing * 0.72f), 0f), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    for (pt in pts.filterIndexed { i, _ -> i % 3 == 0 }) {
        val o = v.o(pt.x, pt.y)
        drawCircle(Color.Black.copy(alpha = 0.17f), 1.0f, o)
        drawCircle(Color.White.copy(alpha = 0.42f), 0.45f, Offset(o.x - 0.35f, o.y - 0.35f))
    }
}

private fun DrawScope.line(v: PV, pts: List<Pt>, col: Color, w: Float, dashed: Boolean = false) {
    val p = Path()
    for (i in pts.indices) {
        val o = v.o(pts[i].x, pts[i].y)
        if (i == 0) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y)
    }
    if (dashed) {
        drawPath(p, col, style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 8f), 0f)))
    } else {
        drawPath(p, col, style = Stroke(width = w))
    }
}

private fun DrawScope.drawCollarP(d: ProductData, v: PV, base: Color, trim: Color) {
    val nw = d.neckW
    val dp = d.depth
    val edge = pvShade(base, 0.55f)
    val inner = pvShade(base, 0.50f)
    val vNeck = d.collar == CollarStyle.V_POINT || d.collar == CollarStyle.V_CROSS
    val low: List<Pt> = if (vNeck) {
        listOf(Pt(-nw, 0.0), Pt(0.0, dp * 1.5), Pt(nw, 0.0))
    } else {
        val l = cubicPts(-nw, 0.0, -nw * 0.9, dp * 0.9, -nw * 0.3, dp * 1.05, 0.0, dp + 2.0, 14)
        val r = cubicPts(0.0, dp + 2.0, nw * 0.3, dp * 1.05, nw * 0.9, dp * 0.9, nw, 0.0, 14)
        l + r.drop(1)
    }
    if (d.collar == CollarStyle.SHIRT || d.collar == CollarStyle.BOX) {
        val ch = max(30.0, d.collarH * 0.8)
        val stand = listOf(Pt(-nw * 0.92, -ch * 0.6), Pt(nw * 0.92, -ch * 0.6), Pt(nw, -4.0), Pt(-nw, -4.0))
        drawPath(pathOf(v, stand), inner)
        val leaf = listOf(Pt(-nw * 1.0, -10.0), Pt(-nw * 0.06, dp * 0.9), Pt(-nw * 0.5, dp * 0.9 + ch * 0.8), Pt(-nw * 1.28, ch * 0.15))
        for (side in listOf(1.0, -1.0)) {
            val pts = leaf.map { Pt(it.x * side, it.y) }
            val pa = pathOf(v, pts)
            fillFabric(pa, base, 0.14f, 0.9f, 0.08f)
            drawPath(pa, edge, style = Stroke(width = 1.4f))
        }
        return
    }
    val ch = when (d.collar) {
        CollarStyle.MANDARIN -> max(28.0, d.collarH)
        CollarStyle.TURTLE -> max(60.0, d.collarH * 0.9)
        CollarStyle.NONE -> 0.0
        else -> 22.0
    }
    if (d.collar == CollarStyle.NONE) {
        val open = low + listOf(Pt(nw, -8.0), Pt(-nw, -8.0))
        drawPath(pathOf(v, open), inner)
        return
    }
    val up = low.map { Pt(it.x * 0.94, it.y - ch) }
    val rise = if (d.collar == CollarStyle.MANDARIN || d.collar == CollarStyle.TURTLE) 34.0 else 18.0
    val rim = cubicPts(-nw * 0.94, -ch, -nw * 0.9, -ch - rise, nw * 0.9, -ch - rise, nw * 0.94, -ch, 16)
    val backReg = rim + up.reversed()
    drawPath(pathOf(v, backReg), inner)
    drawPath(pathOf(v, backReg), edge.copy(alpha = 0.6f), style = Stroke(width = 1.2f))
    val front = low + up.reversed()
    val fp = pathOf(v, front)
    fillFabric(fp, base, 0.12f, 0.92f, 0.08f)
    drawPath(fp, edge, style = Stroke(width = 1.4f))
    if (d.collar == CollarStyle.MANDARIN || d.collar == CollarStyle.TURTLE) {
        line(v, up, trim, 3.2f)
    }
}

private fun DrawScope.drawProduct(d: ProductData, dark: Boolean) {
    val w = size.width
    val h = size.height
    drawRect(
        Brush.verticalGradient(
            if (dark) listOf(Color(0xFF3D4047), Color(0xFF282A2F)) else listOf(Color(0xFFDEDEE2), Color(0xFFBDBEC4))
        )
    )
    val base = d.color
    val trim = pvLight(base, 0.62f)
    val cw = d.hw
    val ay = d.ay
    val lenF = d.lenF
    val long = d.sleeve == SleeveStyle.LONG || d.sleeve == SleeveStyle.RAGLAN_LONG
    val raglan = d.sleeve == SleeveStyle.RAGLAN_SHORT || d.sleeve == SleeveStyle.RAGLAN_LONG
    val none = d.sleeve == SleeveStyle.NONE
    val nw = d.neckW
    val shoulder = Pt(if (none) 0.80 * cw else if (long) 1.24 * cw else 1.28 * cw, if (none) 0.10 * cw else 0.22 * cw + 8.0)
    val h1 = if (long) Pt(1.40 * cw, 0.86 * lenF) else Pt(1.50 * cw, ay + 10.0)
    val h2 = if (long) Pt(1.12 * cw, 0.86 * lenF + 8.0) else Pt(1.04 * cw, ay + 52.0)
    val armpit = Pt(cw, ay)
    val ww = 0.97 * cw
    val wy = 0.58 * lenF
    val hwm = max(1.03 * cw, d.hw)
    val right = ArrayList<Pt>()
    right.addAll(cubicPts(nw, 0.0, nw + 60.0, 1.0, shoulder.x - 70.0, shoulder.y - 12.0, shoulder.x, shoulder.y, 18))
    if (none) {
        right.addAll(cubicPts(shoulder.x, shoulder.y, shoulder.x + 14.0, shoulder.y + 0.25 * (ay - shoulder.y), cw * 1.0, ay - 0.35 * (ay - shoulder.y), cw, ay, 18).drop(1))
    } else {
        val dx = h1.x - shoulder.x
        val dy = h1.y - shoulder.y
        right.addAll(
            cubicPts(shoulder.x, shoulder.y, shoulder.x + 0.45 * dx + 8.0, shoulder.y + 0.16 * dy, h1.x - 0.12 * dx, h1.y - 0.38 * dy, h1.x, h1.y, 18).drop(1)
        )
        val hwid = h1.x - h2.x
        right.addAll(cubicPts(h1.x, h1.y, h1.x - 0.3 * hwid, h1.y + 14.0, h2.x + 0.3 * hwid, h2.y - 8.0, h2.x, h2.y, 12).drop(1))
        val iy = h2.y - armpit.y
        right.addAll(cubicPts(h2.x, h2.y, h2.x - 4.0, h2.y - 0.30 * iy, armpit.x + 4.0, armpit.y + 0.30 * iy, armpit.x, armpit.y, 14).drop(1))
    }
    right.addAll(cubicPts(armpit.x, armpit.y, cw * 0.99, ay + 60.0, ww + 2.0, wy - 70.0, ww, wy, 14).drop(1))
    right.addAll(cubicPts(ww, wy, ww + 1.0, wy + 50.0, hwm - 2.0, lenF - 60.0, hwm, lenF, 14).drop(1))
    right.addAll(cubicPts(hwm, lenF, hwm * 0.6, lenF + 8.0, hwm * 0.25, lenF + 14.0, 0.0, lenF + 14.0, 14).drop(1))
    val full = right + mirrorPts(right).reversed()

    // límites en mm
    var xmin = 0.0
    var xmax = 0.0
    for (p in full) {
        xmin = min(xmin, p.x)
        xmax = max(xmax, p.x)
    }
    val ytop = -(max(60.0, d.collarH * 1.4) + 70.0)
    val ybot = lenF + 90.0
    val sc = min(w * 0.92f / (xmax - xmin).toFloat(), h * 0.92f / (ybot - ytop).toFloat())
    val v = PV(sc, w / 2f, h * 0.04f - ytop.toFloat() * sc)

    // sombra en el piso
    for (k in 0 until 4) {
        val ww2 = (cw * 3.0 - k * 60.0).toFloat() * sc
        val hh2 = (44.0 - k * 7.0).toFloat() * sc
        val c = v.o(0.0, lenF + 62.0)
        drawOval(Color.Black.copy(alpha = 0.10f), topLeft = Offset(c.x - ww2 / 2f, c.y - hh2 / 2f), size = Size(ww2, hh2))
    }

    // prenda (cuerpo y mangas en una sola silueta)
    val bp = pathOf(v, full)
    val bb = bp.getBounds()
    drawPath(
        bp,
        Brush.verticalGradient(listOf(pvLight(base, 0.16f), pvShade(base, 0.96f), pvShade(base, 0.76f)), bb.top, bb.bottom)
    )
    // Trama diferenciada: denim/sarga, rib, piqué, franela, tejido plano y punto.
    clipPath(bp) { drawTextileTexture(bb, d.fabricId) }
    drawPath(
        bp,
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.20f), 0.22f to Color.Transparent, 0.45f to Color.White.copy(alpha = 0.10f),
            0.78f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.22f),
            startX = bb.left, endX = bb.right
        )
    )
    drawPath(bp, pvShade(base, 0.55f), style = Stroke(width = 1.8f))
    val seamCol = pvShade(base, 0.52f)
    for (side in listOf(1.0, -1.0)) {
        if (!none) {
            val seam: List<Pt> = if (raglan) {
                cubicPts(nw + 4.0, 2.0, nw + 70.0, 70.0, armpit.x - 50.0, ay - 70.0, armpit.x - 6.0, ay - 2.0, 16)
            } else {
                cubicPts(shoulder.x - 6.0, shoulder.y + 2.0, shoulder.x - 30.0, shoulder.y + 55.0, armpit.x - 26.0, ay - 60.0, armpit.x - 8.0, ay - 2.0, 16)
            }
            val sm = seam.map { Pt(it.x * side, it.y) }
            line(v, sm, seamCol, 1.8f)
            line(v, sm.map { Pt(it.x + side * 3.0, it.y + 3.0) }, Color.White.copy(alpha = 0.14f), 2.2f)
        }
        // borde del puño / bajo de manga
        if (!none) {
            val mid = Pt((h1.x + h2.x) / 2.0, (h1.y + h2.y) / 2.0)
            val ax = mid.x - shoulder.x
            val ay2 = mid.y - shoulder.y
            val ln = Math.sqrt(ax * ax + ay2 * ay2)
            val ux = ax / ln
            val uy = ay2 / ln
            val bandMm = if (d.cuff == CuffStyle.NONE) 12.0 else if (long) 38.0 else 17.0
            val b1 = Pt((h1.x - ux * bandMm) * side, h1.y - uy * bandMm)
            val b2 = Pt((h2.x - ux * bandMm) * side, h2.y - uy * bandMm)
            if (d.cuff == CuffStyle.NONE) {
                line(v, listOf(b1, b2), pvShade(base, 0.62f), 1.6f, true)
            } else {
                val e1 = Pt((h1.x + ux * 3.0) * side, h1.y + uy * 3.0)
                val e2 = Pt((h2.x + ux * 3.0) * side, h2.y + uy * 3.0)
                val cp = pathOf(v, listOf(b1, b2, e2, e1))
                drawPath(cp, trim)
                drawPath(cp, pvShade(base, 0.62f), style = Stroke(width = 1.2f))
            }
        }
    }
    // Pespuntes visibles y paralelos a la costura: hombro, sisa y costados.
    for (side in listOf(1.0, -1.0)) {
        val shoulderSeam = cubicPts(nw * side, 10.0, nw * 1.35 * side, 18.0, shoulder.x * side * 0.72, shoulder.y * 0.68, shoulder.x * side, shoulder.y, 18)
        productTopstitch(v, shoulderSeam, trim, 4.5f)
        val sideSeam = cubicPts(cw * side, ay + 12.0, (cw + 12.0) * side, lenF * 0.48, (d.hw - 8.0) * side, lenF * 0.78, (d.hw - 5.0) * side, lenF - 26.0, 18)
        productTopstitch(v, sideSeam, trim, 4.8f)
    }
    // Arrugas suaves de la tela con luces y sombras opuestas para simular volumen.
    for (k in 0 until 9) {
        val y = d.lenF * 0.48 + k * d.lenF * 0.04
        val pts = ArrayList<Pt>()
        for (i in 0..24) {
            val x = -d.hw * (0.78 - (k % 3) * 0.05) + i * (d.hw * 1.5 / 24.0)
            pts.add(Pt(x, y + Math.sin(x / 55.0 + k) * 5.0))
        }
        line(v, pts, Color.Black.copy(alpha = 0.05f), 4f)
        line(v, pts.map { Pt(it.x, it.y + 5.0) }, Color.White.copy(alpha = 0.07f), 2.5f)
    }
    // pretina del bajo
    if (d.hemBandH > 0.0) {
        val bt = d.lenF - d.hemBandH
        val band = listOf(Pt(-d.hw, bt), Pt(d.hw, bt), Pt(d.hw, d.lenF), Pt(-d.hw, d.lenF))
        val bp = pathOf(v, band)
        fillFabric(bp, pvShade(base, 0.92f), 0.10f, 0.86f, 0.05f)
        drawPath(bp, pvShade(base, 0.55f), style = Stroke(width = 1.4f))
        var x = -d.hw + 12.0
        while (x < d.hw) {
            line(v, listOf(Pt(x, bt + 4.0), Pt(x, d.lenF - 4.0)), Color.Black.copy(alpha = 0.10f), 1.6f)
            x += 14.0
        }
    }

    // cuello
    drawCollarP(d, v, base, trim)

    if (!d.back) {
        val dp = d.depth
        // tapeta / cierre
        if (d.placket == PlacketStyle.ZIP_FULL || d.placket == PlacketStyle.ZIP_HALF) {
            val zl = if (d.placket == PlacketStyle.ZIP_FULL) d.lenF - d.hemBandH - 6.0 else d.placketLen + 40.0
            line(v, listOf(Pt(0.0, dp), Pt(0.0, zl)), pvShade(base, 0.45f), 5f)
            var y = dp + 6.0
            while (y < zl) {
                line(v, listOf(Pt(-3.0, y), Pt(3.0, y)), Color.White.copy(alpha = 0.55f), 2f)
                y += 9.0
            }
            val top = v.o(0.0, dp + 4.0)
            drawCircle(Color(0xFFB8BCC4), radius = 9f, center = top)
        } else if (d.placket != PlacketStyle.NONE) {
            val pw = d.placketW
            val pl = d.placketLen
            val pk = listOf(Pt(-pw / 2.0, dp), Pt(pw / 2.0, dp), Pt(pw / 2.0, pl), Pt(-pw / 2.0, pl))
            val pp = pathOf(v, pk)
            drawPath(pp, pvLight(base, 0.10f))
            drawPath(pp, pvShade(base, 0.55f), style = Stroke(width = 1.2f))
            line(v, listOf(Pt(pw / 2.0, dp), Pt(pw / 2.0, pl)), trim, 3f)
            line(v, listOf(Pt(-pw / 2.0, pl), Pt(pw / 2.0, pl)), trim, 3f)
            if (d.placket != PlacketStyle.HIDDEN) {
                val nb = ((pl - dp) / 34.0).toInt().coerceIn(2, 7)
                for (k in 0 until nb) {
                    val y = dp + 14.0 + k * ((pl - dp - 22.0) / max(1, nb - 1))
                    val c = v.o(0.0, y)
                    drawCircle(Color(0xFFF2F4F2), radius = 8f, center = c)
                    drawCircle(Color(0xFF8E948E), radius = 8f, center = c, style = Stroke(width = 1.3f))
                    drawCircle(Color.White, radius = 2.4f, center = Offset(c.x - 2f, c.y - 2f))
                }
            }
        }
        // bolsillo
        val pk = d.pocket
        if (pk != null) {
            if (pk == PocketStyle.KANGAROO || pk == PocketStyle.CARGO) {
                val y0 = d.lenF * 0.60
                val shape = listOf(
                    Pt(-d.hw * 0.62, y0), Pt(d.hw * 0.62, y0), Pt(d.hw * 0.74, d.lenF * 0.86), Pt(-d.hw * 0.74, d.lenF * 0.86)
                )
                val pa = pathOf(v, shape)
                drawPath(pa, pvShade(base, 0.96f))
                drawPath(pa, pvShade(base, 0.55f), style = Stroke(width = 1.4f))
            } else if (pk != PocketStyle.SIDE_DIAGONAL) {
                val pw = d.hw * 0.40
                val px = d.hw * 0.36
                val py = d.lenF * 0.27
                val ph = pw * 0.8
                val rect = listOf(Pt(px, py), Pt(px + pw, py), Pt(px + pw, py + ph), Pt(px, py + ph))
                val pa = pathOf(v, rect)
                drawPath(pa, pvShade(base, 0.97f))
                drawPath(pa, pvShade(base, 0.55f), style = Stroke(width = 1.4f))
                line(v, listOf(Pt(px, py + 3.0), Pt(px + pw, py + 3.0)), trim, 3f)
            }
        }
    }
    // pespunte del bajo
    val sy = d.lenF - d.hemBandH - 24.0
    productTopstitch(v, listOf(Pt(-d.hw + 8.0, sy), Pt(d.hw + 8.0, sy)), trim, 5f)
    productTopstitch(v, listOf(Pt(-d.hw + 12.0, sy - 7.0), Pt(d.hw - 12.0, sy - 7.0)), pvShade(base, 0.72f), 5f)
    label(if (d.back) "Espalda" else "Frente", 24f, 34f, if (dark) Color(0xFFD0D2D8) else Color(0xFF3B3D44), 24f, false)
}

/** Vista de producto (como foto de catálogo) dibujada con los moldes reales de la prenda. */
@Composable
fun ProductView(store: AppStore, back: Boolean, height: Dp, modifier: Modifier = Modifier) {
    val data = remember(store.garment, store.table(), store.size, store.fabric(), store.overrides.toMap(), back) {
        try {
            buildProduct(store, back)
        } catch (e: Throwable) {
            null
        }
    }
    val dark = store.dark
    Canvas(modifier = modifier.fillMaxWidth().height(height).clipToBounds()) {
        val d = data
        if (d == null) {
            drawRect(if (dark) Color(0xFF282A2F) else Color(0xFFDEDEE2))
            label(
                "Esta vista es para prendas superiores con delantero y espalda.",
                size.width / 2f, size.height / 2f, Color.Gray, 26f, true
            )
        } else {
            drawProduct(d, dark)
        }
    }
}
