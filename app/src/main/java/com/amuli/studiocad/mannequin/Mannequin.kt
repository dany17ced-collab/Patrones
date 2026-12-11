package com.amuli.studiocad.mannequin

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.amuli.studiocad.model.MeasureKey
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class BodyView(val label: String) {
    FRONT("Frente"),
    BACK("Espalda"),
    LEFT("Costado izq."),
    RIGHT("Costado der.")
}

/** Qué parte del maniquí se muestra. */
enum class BodyPart(val label: String) {
    FULL("Cuerpo completo"),
    UPPER("Solo superior"),
    LOWER("Solo inferior")
}

/** Medidas anatómicas derivadas de la tabla (mm). */
class BodyModel(private val row: Map<MeasureKey, Double>) {
    fun v(k: MeasureKey): Double = row[k] ?: 0.0

    private val twoPi = 2.0 * PI
    val H: Double = max(v(MeasureKey.HEIGHT), 700.0)
    val headH: Double = H * (0.205 - 0.075 * ((H - 900.0) / 800.0).coerceIn(0.0, 1.0))
    val shY: Double = headH + 0.035 * H
    val drop: Double = v(MeasureKey.SHOULDER_DROP)
    val armpitY: Double = shY + v(MeasureKey.CHEST) / 6.0 + 30.0
    val waistY: Double = shY + 0.88 * v(MeasureKey.FRONT_LENGTH)
    val hipY: Double = waistY + 0.40 * v(MeasureKey.FRONT_LENGTH)
    val crotchY: Double = waistY + 0.92 * (v(MeasureKey.RISE_FRONT) + v(MeasureKey.RISE_BACK)) / 2.0
    val ankleY: Double = H * 0.955
    val kneeY: Double = crotchY + (ankleY - crotchY) * 0.5
    val neckHalf: Double = v(MeasureKey.NECK) / twoPi
    val shoulderHalf: Double = v(MeasureKey.BACK_WIDTH) / 2.0 + 18.0
    val chestHalf: Double = v(MeasureKey.CHEST) / twoPi * 1.12
    val waistHalf: Double = v(MeasureKey.WAIST) / twoPi * 1.08
    val hipHalf: Double = v(MeasureKey.HIP) / twoPi * 1.10
    val chestD: Double = v(MeasureKey.CHEST) / twoPi * 0.92
    val waistD: Double = v(MeasureKey.WAIST) / twoPi * 0.88
    val hipD: Double = v(MeasureKey.HIP) / twoPi * 0.98
    val thighHalf: Double = v(MeasureKey.THIGH) / twoPi
    val kneeHalf: Double = v(MeasureKey.KNEE) / twoPi
    val ankleHalf: Double = max(v(MeasureKey.HEM) * 0.62 / twoPi, 20.0)
    val armHalf: Double = v(MeasureKey.ARM) / twoPi
    val wristHalf: Double = max(v(MeasureKey.CUFF) * 0.9 / twoPi, 15.0)
    val armLen: Double = v(MeasureKey.SLEEVE_LONG) + 10.0
}

/** Transformación mm -> píxeles. */
class Scene(val cx: Float, val top: Float, val s: Float) {
    fun x(mm: Double): Float = cx + (mm * s).toFloat()
    fun y(mm: Double): Float = top + (mm * s).toFloat()
    fun len(mm: Double): Float = (mm * s).toFloat()
    fun pt(xmm: Double, ymm: Double): Offset = Offset(x(xmm), y(ymm))

    companion object {
        fun fit(bm: BodyModel, w: Float, h: Float): Scene {
            val sH = (h * 0.94f) / bm.H.toFloat()
            val widest = 2.0 * (bm.shoulderHalf + bm.armHalf * 2.0 + bm.armLen * 0.2)
            val sW = (w * 0.94f) / widest.toFloat()
            return Scene(w / 2f, h * 0.03f, min(sH, sW))
        }

        /** Encuadra solo la parte pedida (superior o inferior) para verla más grande. */
        fun fitPart(bm: BodyModel, w: Float, h: Float, part: BodyPart, hemMm: Double, bust: Boolean = false): Scene {
            if (part == BodyPart.FULL) return fit(bm, w, h)
            val y0: Double
            val y1: Double
            val half: Double
            if (part == BodyPart.UPPER) {
                y0 = if (bust) bm.shY - 110.0 else 0.0
                y1 = max(bm.crotchY, hemMm) + 60.0
                half = if (bust) bm.shoulderHalf * 1.9 else bm.shoulderHalf + bm.armHalf * 2.0 + bm.armLen * 0.22
            } else {
                y0 = bm.waistY - 130.0
                y1 = bm.H * 1.01
                half = bm.hipHalf * 1.5 + 40.0
            }
            val sH = (h * 0.94f) / (y1 - y0).toFloat()
            val sW = (w * 0.94f) / (2.0 * half).toFloat()
            val s = min(sH, sW)
            return Scene(w / 2f, h * 0.03f - (y0 * s).toFloat(), s)
        }
    }
}

fun shade(c: Color, f: Float): Color =
    Color((c.red * f).coerceIn(0f, 1f), (c.green * f).coerceIn(0f, 1f), (c.blue * f).coerceIn(0f, 1f), c.alpha)

fun lighten(c: Color, f: Float): Color =
    Color(
        (c.red + (1f - c.red) * f).coerceIn(0f, 1f),
        (c.green + (1f - c.green) * f).coerceIn(0f, 1f),
        (c.blue + (1f - c.blue) * f).coerceIn(0f, 1f),
        c.alpha
    )

fun polyPath(pts: List<Offset>): Path {
    val p = Path()
    if (pts.isEmpty()) return p
    p.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) p.lineTo(pts[i].x, pts[i].y)
    p.close()
    return p
}

private fun addSmooth(path: Path, pts: List<Offset>) {
    val n = pts.size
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
}

/** Cinta suave alrededor de una línea central con semi-anchos por punto. */
fun ribbonPath(cs: List<Offset>, ws: List<Float>): Path {
    val n = cs.size
    val left = ArrayList<Offset>()
    val right = ArrayList<Offset>()
    for (i in 0 until n) {
        val a = cs[if (i > 0) i - 1 else 0]
        val b = cs[if (i < n - 1) i + 1 else n - 1]
        var tx = b.x - a.x
        var ty = b.y - a.y
        val l = sqrt(tx * tx + ty * ty)
        if (l < 1e-4f) {
            tx = 0f
            ty = 1f
        } else {
            tx /= l
            ty /= l
        }
        val nx = -ty
        val ny = tx
        left.add(Offset(cs[i].x + nx * ws[i], cs[i].y + ny * ws[i]))
        right.add(Offset(cs[i].x - nx * ws[i], cs[i].y - ny * ws[i]))
    }
    val path = Path()
    path.moveTo(left[0].x, left[0].y)
    addSmooth(path, left)
    path.lineTo(right[n - 1].x, right[n - 1].y)
    addSmooth(path, right.reversed())
    path.close()
    return path
}

fun DrawScope.label(text: String, x: Float, y: Float, color: Color, size: Float, center: Boolean) {
    val paint = Paint()
    paint.isAntiAlias = true
    paint.color = color.toArgb()
    paint.textSize = size
    paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}

fun DrawScope.fillShaded(path: Path, base: Color, edge: Color, outline: Boolean = true) {
    val b = path.getBounds()
    if (b.right - b.left < 1f) return
    drawPath(
        path,
        Brush.horizontalGradient(
            listOf(shade(base, 0.74f), shade(base, 0.92f), lighten(base, 0.12f), base, shade(base, 0.86f), shade(base, 0.70f)),
            b.left, b.right
        )
    )
    if (outline) drawPath(path, edge.copy(alpha = 0.55f), style = Stroke(width = 1.1f))
}

/**
 * Contorno simétrico a partir de curvas cúbicas del lado derecho (x, y en mm).
 * Cada tramo: x0,y0,x1,y1,x2,y2,x3,y3. Se recorre bajando por la derecha y subiendo por la izquierda.
 */
private fun symPath(sc: Scene, segs: List<DoubleArray>): Path {
    val path = Path()
    val f = segs[0]
    path.moveTo(sc.x(f[0]), sc.y(f[1]))
    for (g in segs) {
        path.cubicTo(sc.x(g[2]), sc.y(g[3]), sc.x(g[4]), sc.y(g[5]), sc.x(g[6]), sc.y(g[7]))
    }
    val l = segs[segs.size - 1]
    path.lineTo(sc.x(-l[6]), sc.y(l[7]))
    for (k in segs.indices.reversed()) {
        val g = segs[k]
        path.cubicTo(sc.x(-g[4]), sc.y(g[5]), sc.x(-g[2]), sc.y(g[3]), sc.x(-g[0]), sc.y(g[1]))
    }
    path.close()
    return path
}

/** Solo uno de los costados (sign = 1 derecho, -1 izquierdo), sin cerrar, para dibujar el borde sin la base. */
private fun sidePath(sc: Scene, segs: List<DoubleArray>, sign: Double): Path {
    val path = Path()
    val f = segs[0]
    path.moveTo(sc.x(sign * f[0]), sc.y(f[1]))
    for (g in segs) {
        path.cubicTo(
            sc.x(sign * g[2]), sc.y(g[3]), sc.x(sign * g[4]), sc.y(g[5]), sc.x(sign * g[6]), sc.y(g[7])
        )
    }
    return path
}

private fun headPath(bm: BodyModel, sc: Scene, cx: Double): Path {
    val hh = bm.headH
    val hw = hh * 0.36
    val segs = listOf(
        doubleArrayOf(cx, 0.0, cx + hw * 0.85, 0.0, cx + hw, hh * 0.20, cx + hw, hh * 0.44),
        doubleArrayOf(cx + hw, hh * 0.44, cx + hw, hh * 0.76, cx + hw * 0.62, hh, cx, hh)
    )
    if (cx != 0.0) {
        // vista de lado: óvalo ligeramente desplazado
        val p = Path()
        p.addOval(
            androidx.compose.ui.geometry.Rect(sc.x(cx - hw * 1.05), sc.y(0.0), sc.x(cx + hw * 1.05), sc.y(hh))
        )
        return p
    }
    return symPath(sc, segs)
}

/** Cuello y tapa del busto de costura. */
private fun DrawScope.drawNeckStub(bm: BodyModel, sc: Scene, base: Color, edge: Color) {
    val top = bm.shY - 66.0
    val stub = ribbonPath(
        listOf(sc.pt(0.0, bm.shY - 12.0), sc.pt(0.0, top)),
        listOf(sc.len(bm.neckHalf * 0.95), sc.len(bm.neckHalf * 0.80))
    )
    fillShaded(stub, base, edge)
    val cap = Path()
    cap.addOval(
        androidx.compose.ui.geometry.Rect(
            sc.x(-bm.neckHalf * 0.80), sc.y(top - 12.0), sc.x(bm.neckHalf * 0.80), sc.y(top + 12.0)
        )
    )
    fillShaded(cap, lighten(base, 0.18f), edge)
}

/** Dibuja el maniquí 2.5D en la vista indicada; part permite mostrar solo la mitad superior o inferior. */
fun DrawScope.drawBody(bm: BodyModel, view: BodyView, sc: Scene, dark: Boolean, part: BodyPart = BodyPart.FULL, bust: Boolean = false) {
    val base = if (bust) (if (dark) Color(0xFFC9C0B0) else Color(0xFFDCD0BB)) else if (dark) Color(0xFFC3C9D2) else Color(0xFFDDD6CB)
    val edge = shade(base, 0.62f)
    val front = view == BodyView.FRONT || view == BodyView.BACK
    val fx = if (view == BodyView.LEFT) -1.0 else 1.0
    val showHead = part != BodyPart.LOWER && !bust
    val showArms = part != BodyPart.LOWER && !bust
    val showLegs = part != BodyPart.UPPER && !bust

    if (showLegs) {
        drawOval(
            Color.Black.copy(alpha = 0.16f),
            topLeft = Offset(sc.x(-bm.hipHalf * 1.4), sc.y(bm.H * 0.978)),
            size = Size(sc.len(bm.hipHalf * 2.8), sc.len(bm.H * 0.03))
        )
    }

    val headCx = if (front) 0.0 else fx * bm.headH * 0.04
    val neckPath = ribbonPath(
        listOf(sc.pt(0.0, bm.headH * 0.85), sc.pt(0.0, bm.shY + 8.0)),
        listOf(sc.len(bm.neckHalf), sc.len(bm.neckHalf * 1.1))
    )

    if (front) {
        if (showLegs) {
            for (side in listOf(-1.0, 1.0)) {
                val xt = side * bm.hipHalf * 0.50
                val xk = side * bm.hipHalf * 0.46
                val xa = side * bm.hipHalf * 0.42
                val yc = bm.kneeY + (bm.ankleY - bm.kneeY) * 0.35
                val cs = listOf(
                    sc.pt(xt, bm.hipY), sc.pt(xt, bm.crotchY), sc.pt(xk, bm.kneeY),
                    sc.pt(xk * 0.99 + xa * 0.01, yc), sc.pt(xa, bm.ankleY), sc.pt(xa, bm.H * 0.985)
                )
                val ws = listOf(
                    sc.len(bm.thighHalf * 1.02), sc.len(bm.thighHalf), sc.len(bm.kneeHalf),
                    sc.len(bm.kneeHalf * 0.93), sc.len(bm.ankleHalf), sc.len(bm.ankleHalf * 0.9)
                )
                fillShaded(ribbonPath(cs, ws), base, edge)
                val foot = Path()
                foot.addOval(
                    androidx.compose.ui.geometry.Rect(
                        sc.x(xa - bm.ankleHalf * 1.25 + side * bm.ankleHalf * 0.25), sc.y(bm.H * 0.958),
                        sc.x(xa + bm.ankleHalf * 1.25 + side * bm.ankleHalf * 0.55), sc.y(bm.H * 0.997)
                    )
                )
                fillShaded(foot, base, edge)
            }
        }
        if (showArms) {
            for (side in listOf(-1.0, 1.0)) {
                val a0x = side * (bm.shoulderHalf - bm.armHalf * 0.9)
                val a0y = bm.shY + bm.drop + bm.armHalf * 0.6
                val ang = 0.14
                val len = bm.armLen
                val ts = doubleArrayOf(0.0, 0.28, 0.52, 0.76, 0.98)
                val cs = ArrayList<Offset>()
                for (t in ts) {
                    cs.add(sc.pt(a0x + side * Math.sin(ang) * len * t, a0y + Math.cos(ang) * len * t))
                }
                val wx = a0x + side * Math.sin(ang) * len * 0.98
                val wy = a0y + Math.cos(ang) * len * 0.98
                cs.add(sc.pt(wx + side * 4.0, wy + bm.H * 0.040))
                cs.add(sc.pt(wx + side * 8.0, wy + bm.H * 0.078))
                val ws = listOf(
                    sc.len(bm.armHalf), sc.len(bm.armHalf * 0.92), sc.len(bm.armHalf * 0.80),
                    sc.len(bm.wristHalf * 1.05), sc.len(bm.wristHalf),
                    sc.len(bm.wristHalf * 1.40), sc.len(bm.wristHalf * 0.55)
                )
                fillShaded(ribbonPath(cs, ws), base, edge)
            }
        }
        val nh = bm.neckHalf
        val sh = bm.shoulderHalf
        val shy = bm.shY
        val dr = bm.drop
        val ch = bm.chestHalf
        val ay = bm.armpitY
        val wh = bm.waistHalf
        val wy = bm.waistY
        val hh2 = bm.hipHalf
        val hy = bm.hipY
        val cy = bm.crotchY
        val torsoSegs = listOf(
            doubleArrayOf(nh, shy - 14.0, nh * 1.7, shy - 10.0, sh * 0.70, shy + dr * 0.05, sh * 0.93, shy + dr * 0.55),
            doubleArrayOf(sh * 0.93, shy + dr * 0.55, sh * 1.04, shy + dr * 1.2, sh * 1.0, shy + dr + 30.0, ch, ay - 6.0),
            doubleArrayOf(ch, ay - 6.0, ch * 0.99, ay + (wy - ay) * 0.35, wh * 1.02, wy - (wy - ay) * 0.25, wh, wy),
            doubleArrayOf(wh, wy, wh, wy + (hy - wy) * 0.4, hh2, hy - (hy - wy) * 0.45, hh2, hy),
            doubleArrayOf(hh2, hy, hh2, hy + (cy - hy) * 0.4, hh2 * 0.97, cy - 25.0, hh2 * 0.95, cy - 8.0)
        )
        val torsoFill = symPath(sc, torsoSegs)
        fillShaded(torsoFill, base, edge, false)
        val outlineCol = edge.copy(alpha = 0.55f)
        drawPath(sidePath(sc, torsoSegs, 1.0), outlineCol, style = Stroke(width = 1.1f))
        drawPath(sidePath(sc, torsoSegs, -1.0), outlineCol, style = Stroke(width = 1.1f))
        // sombra suave bajo el pecho y clavículas
        val chestShadow = Path()
        chestShadow.moveTo(sc.x(-ch * 0.8), sc.y(ay + 25.0))
        chestShadow.cubicTo(sc.x(-ch * 0.3), sc.y(ay + 45.0), sc.x(ch * 0.3), sc.y(ay + 45.0), sc.x(ch * 0.8), sc.y(ay + 25.0))
        drawPath(chestShadow, edge.copy(alpha = 0.14f), style = Stroke(width = 3f))
        if (showHead) {
            fillShaded(neckPath, base, edge)
            fillShaded(headPath(bm, sc, headCx), base, edge)
        } else if (bust) {
            drawNeckStub(bm, sc, base, edge)
        }
        // línea de cintura suave
        val waistLine = Path()
        waistLine.moveTo(sc.x(-bm.waistHalf * 0.95), sc.y(bm.waistY))
        waistLine.lineTo(sc.x(bm.waistHalf * 0.95), sc.y(bm.waistY))
        drawPath(waistLine, edge.copy(alpha = 0.22f), style = Stroke(width = 1f))
        if (view == BodyView.BACK) {
            val spine = Path()
            spine.moveTo(sc.x(0.0), sc.y(bm.shY))
            spine.lineTo(sc.x(0.0), sc.y(bm.hipY))
            drawPath(spine, edge.copy(alpha = 0.5f), style = Stroke(width = 1f))
        }
    } else {
        if (showLegs) {
            val lx = -fx * bm.hipD * 0.02
            val legCs = listOf(
                sc.pt(lx, bm.hipY), sc.pt(lx, bm.crotchY), sc.pt(lx + fx * 4.0, bm.kneeY),
                sc.pt(lx, bm.ankleY), sc.pt(lx, bm.H * 0.985)
            )
            val legWs = listOf(
                sc.len(bm.thighHalf * 1.08), sc.len(bm.thighHalf * 1.05), sc.len(bm.kneeHalf * 1.0),
                sc.len(bm.ankleHalf), sc.len(bm.ankleHalf * 0.9)
            )
            fillShaded(ribbonPath(legCs, legWs), base, edge)
            val foot = Path()
            val fl = bm.H * 0.065
            val fa = if (fx > 0) lx - bm.ankleHalf else lx - fl + bm.ankleHalf
            foot.addOval(
                androidx.compose.ui.geometry.Rect(
                    sc.x(fa), sc.y(bm.H * 0.962), sc.x(fa + fl), sc.y(bm.H * 0.995)
                )
            )
            fillShaded(foot, base, edge)
        }
        val st = listOf(
            Triple(bm.shY - 6.0, 0.0, bm.neckHalf * 1.3),
            Triple(bm.armpitY - 40.0, fx * 0.03 * bm.chestD, bm.chestD * 0.92),
            Triple(bm.armpitY, fx * 0.04 * bm.chestD, bm.chestD),
            Triple(bm.armpitY + (bm.waistY - bm.armpitY) * 0.5, 0.0, (bm.chestD + bm.waistD) / 2.0),
            Triple(bm.waistY, 0.0, bm.waistD),
            Triple(bm.hipY, -fx * 0.08 * bm.hipD, bm.hipD),
            Triple(bm.crotchY - 10.0, -fx * 0.06 * bm.hipD, bm.hipD * 0.92)
        )
        val cs = st.map { sc.pt(it.second, it.first) }
        val ws = st.map { sc.len(it.third) }
        fillShaded(ribbonPath(cs, ws), base, edge)
        if (showHead) {
            fillShaded(neckPath, base, edge)
            fillShaded(headPath(bm, sc, headCx), base, edge)
        } else if (bust) {
            drawNeckStub(bm, sc, base, edge)
        }
        if (showArms) {
            val a0y = bm.shY + bm.drop + bm.armHalf * 0.6
            val csA = listOf(
                sc.pt(0.0, a0y), sc.pt(fx * 0.03 * bm.armLen, a0y + bm.armLen * 0.5),
                sc.pt(fx * 0.07 * bm.armLen, a0y + bm.armLen * 0.97), sc.pt(fx * 0.08 * bm.armLen, a0y + bm.armLen * 0.97 + bm.H * 0.07)
            )
            val wsA = listOf(
                sc.len(bm.armHalf), sc.len(bm.armHalf * 0.85), sc.len(bm.wristHalf), sc.len(bm.wristHalf * 1.25)
            )
            fillShaded(ribbonPath(csA, wsA), shade(base, 1.04f), edge)
        }
    }
    if (bust) {
        val bottom = Path()
        bottom.addOval(
            androidx.compose.ui.geometry.Rect(
                sc.x(-bm.hipHalf * 0.95), sc.y(bm.crotchY - 20.0), sc.x(bm.hipHalf * 0.95), sc.y(bm.crotchY + 6.0)
            )
        )
        drawPath(bottom, shade(base, 0.72f))
        drawPath(bottom, edge.copy(alpha = 0.5f), style = Stroke(width = 1.1f))
    }
}
