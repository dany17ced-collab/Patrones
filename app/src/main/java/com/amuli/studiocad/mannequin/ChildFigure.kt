package com.amuli.studiocad.mannequin

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Maniquí infantil de frente, liso y mate (gris claro, sin cara ni pelo), con formas orgánicas:
 * cabeza ovalada, cuello, hombros redondeados, brazos con codo, manos y piernas con rodilla y
 * pantorrilla, de pie sobre una base plana como los maniquíes de tienda.
 * Usa los mismos puntos de anclaje de BodyModel (hombro, axila, cintura, cadera, entrepierna,
 * rodilla, tobillo), así que las marcas de medida de la pantalla Medidas caen en el lugar correcto.
 */

/** Semi-ancho de hombros que usa la figura (más natural que el ancho de espalda de la tabla). */
fun figShoulderHalf(bm: BodyModel): Double {
    val t = ((bm.H - 900.0) / 800.0).coerceIn(0.0, 1.0)
    val k = ((1500.0 - bm.H) / 700.0).coerceIn(0.0, 1.0)
    return min(bm.shoulderHalf, bm.chestHalf * (1.12 - 0.06 * k + 0.15 * t))
}

private fun fd(x: Double, y: Double): DoubleArray = doubleArrayOf(x, y)

/** Curva suave cerrada que pasa por todos los puntos (Catmull-Rom). */
private fun figClosed(pts: List<Offset>): Path {
    val n = pts.size
    val path = Path()
    path.moveTo(pts[0].x, pts[0].y)
    for (i in 0 until n) {
        val p0 = pts[(i + n - 1) % n]
        val p1 = pts[i]
        val p2 = pts[(i + 1) % n]
        val p3 = pts[(i + 2) % n]
        path.cubicTo(
            p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
            p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
            p2.x, p2.y
        )
    }
    path.close()
    return path
}

/** Curva suave abierta que pasa por todos los puntos (para dibujar solo parte del borde). */
private fun figOpen(pts: List<Offset>): Path {
    val n = pts.size
    val path = Path()
    path.moveTo(pts[0].x, pts[0].y)
    for (i in 0 until n - 1) {
        val p0 = pts[if (i > 0) i - 1 else 0]
        val p1 = pts[i]
        val p2 = pts[i + 1]
        val p3 = pts[if (i + 2 < n) i + 2 else n - 1]
        path.cubicTo(
            p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
            p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
            p2.x, p2.y
        )
    }
    return path
}

/** Contorno simétrico: puntos del lado derecho de arriba abajo (x >= 0); los de x = 0 van sobre el eje. */
private fun figSym(sc: Scene, right: List<DoubleArray>): Path {
    val pts = ArrayList<Offset>()
    for (p in right) pts.add(sc.pt(p[0], p[1]))
    for (k in right.indices.reversed()) {
        val p = right[k]
        if (p[0] == 0.0) continue
        pts.add(sc.pt(-p[0], p[1]))
    }
    return figClosed(pts)
}

fun DrawScope.drawChildFront(bm: BodyModel, sc: Scene, dark: Boolean) {
    val skin = if (dark) Color(0xFFC9CED6) else Color(0xFFD6D8DD)
    val edge = shade(skin, 0.55f)
    val t = ((bm.H - 900.0) / 800.0).coerceIn(0.0, 1.0)
    val sh = figShoulderHalf(bm)
    val hh = bm.headH
    val hw = hh * (0.375 - 0.03 * t)

    // base plana de metal
    val bw = bm.hipHalf * 1.9
    val yTop = bm.H * 0.992
    val yBot = bm.H * 1.004
    val plateTop = polyPath(
        listOf(
            sc.pt(-bw * 0.92, yTop - 6.0), sc.pt(bw * 0.92, yTop - 6.0),
            sc.pt(bw, yTop + 4.0), sc.pt(-bw, yTop + 4.0)
        )
    )
    val plateEdge = polyPath(
        listOf(sc.pt(-bw, yTop + 4.0), sc.pt(bw, yTop + 4.0), sc.pt(bw, yBot), sc.pt(-bw, yBot))
    )
    drawPath(plateEdge, Color(0xFF5E646D))
    drawPath(plateTop, Color(0xFF8E959F))
    drawPath(plateTop, Color(0xFF4A4F57), style = Stroke(width = 1f))

    figLegs(bm, sc, skin, edge)
    figArms(bm, sc, sh, skin, edge)

    // cuello (queda detrás del torso, que lo tapa en la base)
    val neck = ribbonPath(
        listOf(sc.pt(0.0, hh * 0.80), sc.pt(0.0, bm.shY + 10.0)),
        listOf(sc.len(bm.neckHalf * 0.95), sc.len(bm.neckHalf * 1.12))
    )
    fillShaded(neck, skin, edge)

    figTorso(bm, sc, sh, skin, edge)

    // cabeza lisa, ovalada
    val headRight = listOf(
        fd(0.0, 0.0), fd(hw * 0.52, hh * 0.012), fd(hw * 0.88, hh * 0.10), fd(hw * 1.0, hh * 0.28),
        fd(hw * 0.99, hh * 0.46), fd(hw * 0.93, hh * 0.62), fd(hw * 0.78, hh * 0.78),
        fd(hw * 0.52, hh * 0.91), fd(hw * 0.22, hh * 0.985), fd(0.0, hh)
    )
    fillShaded(figSym(sc, headRight), skin, edge)
}

private fun DrawScope.figLegs(bm: BodyModel, sc: Scene, skin: Color, edge: Color) {
    for (side in listOf(-1.0, 1.0)) {
        val xt = side * bm.hipHalf * 0.50
        val xm = side * bm.hipHalf * 0.48
        val xk = side * bm.hipHalf * 0.45
        val xa = side * bm.hipHalf * 0.42
        val yMid = bm.crotchY + (bm.kneeY - bm.crotchY) * 0.5
        val yCalf = bm.kneeY + (bm.ankleY - bm.kneeY) * 0.30
        val yEnd = bm.H * 0.975
        val cs = listOf(
            sc.pt(xt, bm.hipY + (bm.crotchY - bm.hipY) * 0.30), sc.pt(xt, bm.crotchY), sc.pt(xm, yMid), sc.pt(xk, bm.kneeY),
            sc.pt(xk * 0.98 + xa * 0.02, yCalf), sc.pt(xa, bm.ankleY), sc.pt(xa, yEnd)
        )
        val ws = listOf(
            sc.len(bm.thighHalf * 0.95), sc.len(bm.thighHalf), sc.len(bm.thighHalf * 0.88),
            sc.len(bm.kneeHalf), sc.len(bm.kneeHalf * 0.98), sc.len(bm.ankleHalf * 1.05),
            sc.len(bm.ankleHalf * 0.95)
        )
        fillShaded(ribbonPath(cs, ws), skin, edge)

        // rótula suave
        val kp = Path()
        kp.moveTo(sc.x(xk - side * bm.kneeHalf * 0.45), sc.y(bm.kneeY + 6.0))
        kp.cubicTo(
            sc.x(xk - side * bm.kneeHalf * 0.2), sc.y(bm.kneeY + 16.0),
            sc.x(xk + side * bm.kneeHalf * 0.2), sc.y(bm.kneeY + 16.0),
            sc.x(xk + side * bm.kneeHalf * 0.45), sc.y(bm.kneeY + 6.0)
        )
        drawPath(kp, edge.copy(alpha = 0.22f), style = Stroke(width = 1.2f))

        // pie descalzo, apoyado en la base
        val a = bm.ankleHalf
        val fc = xa + side * a * 0.30
        val y1 = bm.ankleY + 4.0
        val y2 = bm.H * 0.992
        val ym = y1 + (y2 - y1) * 0.45
        val footPts = listOf(
            sc.pt(fc - a * 1.05, y1), sc.pt(fc + a * 1.05, y1),
            sc.pt(fc + a * 1.40, ym), sc.pt(fc + a * 1.45, y2 - 5.0),
            sc.pt(fc + a * 0.80, y2), sc.pt(fc - a * 0.80, y2),
            sc.pt(fc - a * 1.45, y2 - 5.0), sc.pt(fc - a * 1.40, ym)
        )
        fillShaded(figClosed(footPts), skin, edge)
    }
}

private fun DrawScope.figArms(bm: BodyModel, sc: Scene, sh: Double, skin: Color, edge: Color) {
    val ang = 0.14
    for (side in listOf(-1.0, 1.0)) {
        val a0x = side * (sh - bm.armHalf * 0.9)
        val a0y = bm.shY + bm.drop + bm.armHalf * 0.6
        val len = bm.armLen
        val ts = doubleArrayOf(0.0, 0.25, 0.50, 0.74, 0.98)
        val wf = doubleArrayOf(1.0, 0.92, 0.80, 0.84, 0.0)
        val cs = ArrayList<Offset>()
        val ws = ArrayList<Float>()
        for (i in ts.indices) {
            cs.add(sc.pt(a0x + side * sin(ang) * len * ts[i], a0y + cos(ang) * len * ts[i]))
            val w = if (i == ts.size - 1) bm.wristHalf * 1.05 else bm.armHalf * wf[i]
            ws.add(sc.len(w))
        }

        // mano: sistema local (lx hacia afuera, ly hacia abajo siguiendo el brazo)
        val wx = a0x + side * sin(ang) * len * 0.98
        val wy = a0y + cos(ang) * len * 0.98
        val dx = side * sin(ang)
        val dy = cos(ang)
        val ox = side * cos(ang)
        val oy = -sin(ang)
        val hl = bm.H * 0.09
        val hw = bm.wristHalf * 1.35
        fun hp(lx: Double, ly: Double): Offset =
            sc.pt(wx + ox * lx + dx * (ly - 10.0), wy + oy * lx + dy * (ly - 10.0))

        // brazo
        fillShaded(ribbonPath(cs, ws), skin, edge)

        // pulgar (va detrás de la palma)
        val thumb = ribbonPath(
            listOf(hp(-0.88 * hw, 0.22 * hl), hp(-1.25 * hw, 0.40 * hl), hp(-1.38 * hw, 0.56 * hl)),
            listOf(sc.len(hw * 0.27), sc.len(hw * 0.23), sc.len(hw * 0.17))
        )
        fillShaded(thumb, skin, edge)

        val hf = listOf(
            fd(-0.95, 0.0), fd(-1.0, 0.20), fd(-0.95, 0.45), fd(-0.72, 0.72), fd(-0.36, 0.94),
            fd(0.0, 1.0), fd(0.36, 0.96), fd(0.72, 0.78), fd(0.98, 0.50), fd(1.0, 0.22), fd(0.95, 0.0)
        )
        val hpts = ArrayList<Offset>()
        for (q in hf) hpts.add(hp(q[0] * hw, q[1] * hl))
        fillShaded(figClosed(hpts), skin, edge, false)
        drawPath(figOpen(hpts), edge.copy(alpha = 0.55f), style = Stroke(width = 1.1f))
    }
}

private fun DrawScope.figTorso(bm: BodyModel, sc: Scene, sh: Double, skin: Color, edge: Color) {
    val nh = bm.neckHalf
    val ay = bm.armpitY
    val wy = bm.waistY
    val hy = bm.hipY
    val cy = bm.crotchY
    val ch = bm.chestHalf
    val wh = bm.waistHalf
    val hh = bm.hipHalf
    val nx0 = nh * 1.1
    val ny0 = bm.shY - 8.0
    val tx = sh * 0.97
    val ty = bm.shY + bm.drop * 0.9 + 4.0
    val right = listOf(
        fd(0.0, bm.shY + 4.0),
        fd(nx0, ny0),
        fd(nx0 + (tx - nx0) * 0.35, ny0 + (ty - ny0) * 0.15),
        fd(nx0 + (tx - nx0) * 0.72, ny0 + (ty - ny0) * 0.55),
        fd(tx, ty),
        fd(sh * 1.01, ty + (ay - ty) * 0.30),
        fd(ch * 1.02, ay - 6.0),
        fd(ch * 0.99, ay + (wy - ay) * 0.30),
        fd(wh * 1.02, wy - (wy - ay) * 0.20),
        fd(wh, wy),
        fd(hh * 0.99, hy),
        fd(hh * 0.98, hy + (cy - hy) * 0.55),
        fd(hh * 0.96, cy - 14.0),
        fd(hh * 0.62, cy + 3.0),
        fd(0.0, cy + 8.0)
    )
    fillShaded(figSym(sc, right), skin, edge, false)
    val last = right.size - 3
    val outline = ArrayList<Offset>()
    for (k in last downTo 1) outline.add(sc.pt(-right[k][0], right[k][1]))
    outline.add(sc.pt(right[0][0], right[0][1]))
    for (k in 1..last) outline.add(sc.pt(right[k][0], right[k][1]))
    drawPath(figOpen(outline), edge.copy(alpha = 0.55f), style = Stroke(width = 1.1f))

    // clavículas suaves
    for (sg in listOf(-1.0, 1.0)) {
        val p = Path()
        p.moveTo(sc.x(sg * nx0 * 1.15), sc.y(bm.shY + 6.0))
        p.cubicTo(
            sc.x(sg * nx0 * 1.9), sc.y(bm.shY + 16.0),
            sc.x(sg * tx * 0.55), sc.y(bm.shY + 12.0),
            sc.x(sg * tx * 0.80), sc.y(ty - 2.0)
        )
        drawPath(p, edge.copy(alpha = 0.22f), style = Stroke(width = 1.2f))
    }
}
