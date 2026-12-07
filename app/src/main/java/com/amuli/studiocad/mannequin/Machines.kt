package com.amuli.studiocad.mannequin

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.max
import kotlin.math.sqrt

enum class Op(val label: String) {
    HEM("Basta"),
    SLEEVE("Manga"),
    NECK("Cuello"),
    PLACKET("Pechera"),
    SIDE("Costado"),
    RISE("Tiro"),
    POCKET("Bolsillo")
}

enum class Machine(val label: String, val short: String) {
    STRAIGHT_1("Recta industrial · pespunte simple", "Recta 1 aguja"),
    STRAIGHT_2("Recta industrial · pespunte doble", "Recta doble pespunte"),
    OVER_3("Overlock · 3 hilos", "Overlock 3h"),
    OVER_4("Overlock · 4 hilos", "Overlock 4h"),
    OVER_5("Overlock · 5 hilos", "Overlock 5h"),
    COVER_2("Recubridora · 2 agujas", "Recubridora 2 ag."),
    COVER_3("Recubridora · 3 agujas", "Recubridora 3 ag."),
    COVER_4("Recubridora · 4 agujas", "Recubridora 4 ag."),
    COVER_2_TOP("Recubridora 2 agujas + recubierto superior", "Recub. 2 ag. + superior"),
    COVER_3_TOP("Recubridora 3 agujas + recubierto superior", "Recub. 3 ag. + superior"),
    BUTTONHOLE("Ojaladora", "Ojaladora"),
    BUTTON("Botonera", "Botonera")
}

object MachineRules {
    /** Asignación automática según prenda y tela. */
    fun auto(op: Op, knit: Boolean, isTop: Boolean): Machine {
        return when (op) {
            Op.HEM -> if (knit) Machine.COVER_2 else Machine.STRAIGHT_1
            Op.SLEEVE -> if (knit) Machine.COVER_2 else Machine.STRAIGHT_1
            Op.NECK -> if (knit) Machine.COVER_2_TOP else Machine.STRAIGHT_1
            Op.PLACKET -> if (knit) Machine.STRAIGHT_1 else Machine.STRAIGHT_2
            Op.SIDE -> if (knit) Machine.OVER_4 else if (isTop) Machine.OVER_3 else Machine.OVER_5
            Op.RISE -> if (knit) Machine.OVER_4 else Machine.OVER_5
            Op.POCKET -> Machine.STRAIGHT_1
        }
    }

    fun machineOf(name: String?): Machine? {
        if (name == null) return null
        for (m in Machine.values()) if (m.name == name) return m
        return null
    }

    fun resolve(op: Op, auto: Boolean, manual: Map<String, String>, knit: Boolean, isTop: Boolean): Machine {
        if (!auto) {
            val m = machineOf(manual[op.name])
            if (m != null) return m
        }
        return auto(op, knit, isTop)
    }

    /** Operaciones que aplican a la prenda. */
    fun opsFor(isTop: Boolean, hasSleeve: Boolean, hasPlacket: Boolean, hasPockets: Boolean): List<Op> {
        val l = ArrayList<Op>()
        l.add(Op.HEM)
        if (isTop) {
            if (hasSleeve) l.add(Op.SLEEVE)
            l.add(Op.NECK)
            if (hasPlacket) l.add(Op.PLACKET)
            l.add(Op.SIDE)
        } else {
            l.add(Op.SIDE)
            l.add(Op.RISE)
        }
        if (hasPockets) l.add(Op.POCKET)
        return l
    }
}

// ------------------------------------------------------------------
// Dibujo de puntadas
// ------------------------------------------------------------------

private fun offsetLine(pts: List<Offset>, d: Float): List<Offset> {
    val n = pts.size
    val out = ArrayList<Offset>()
    for (i in 0 until n) {
        val a = pts[if (i > 0) i - 1 else 0]
        val b = pts[if (i < n - 1) i + 1 else n - 1]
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
        out.add(Offset(pts[i].x - ty * d, pts[i].y + tx * d))
    }
    return out
}

private fun zigzag(pts: List<Offset>, amp: Float, step: Float): List<Offset> {
    val out = ArrayList<Offset>()
    var sign = 1f
    for (i in 0 until pts.size - 1) {
        val a = pts[i]
        val b = pts[i + 1]
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = sqrt(dx * dx + dy * dy)
        if (len < 1e-4f) continue
        val ux = dx / len
        val uy = dy / len
        val nx = -uy
        val ny = ux
        val cnt = max(1, (len / step).toInt())
        for (k in 0 until cnt) {
            val t = k * step
            out.add(Offset(a.x + ux * t + nx * amp * sign, a.y + uy * t + ny * amp * sign))
            sign = -sign
        }
    }
    if (pts.isNotEmpty()) out.add(pts[pts.size - 1])
    return out
}

private fun linePath(pts: List<Offset>): Path {
    val p = Path()
    if (pts.isEmpty()) return p
    p.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) p.lineTo(pts[i].x, pts[i].y)
    return p
}

/** Dibuja la puntada de una máquina a lo largo de una polilínea en pantalla. */
fun DrawScope.drawStitch(m: Machine, pts: List<Offset>, color: Color, u: Float) {
    if (pts.size < 2) return
    val w = u * 0.9f
    val dash = PathEffect.dashPathEffect(floatArrayOf(u * 3f, u * 2f), 0f)
    val thread = color.copy(alpha = 0.9f)
    when (m) {
        Machine.STRAIGHT_1 -> {
            drawPath(linePath(pts), thread, style = Stroke(width = w, pathEffect = dash, cap = StrokeCap.Round))
        }
        Machine.STRAIGHT_2 -> {
            drawPath(linePath(offsetLine(pts, -u * 1.5f)), thread, style = Stroke(width = w, pathEffect = dash))
            drawPath(linePath(offsetLine(pts, u * 1.5f)), thread, style = Stroke(width = w, pathEffect = dash))
        }
        Machine.OVER_3 -> {
            drawPath(linePath(zigzag(pts, u * 2.2f, u * 2.5f)), thread, style = Stroke(width = w))
        }
        Machine.OVER_4 -> {
            drawPath(linePath(zigzag(pts, u * 2.2f, u * 2.5f)), thread, style = Stroke(width = w))
            drawPath(linePath(offsetLine(pts, -u * 1.2f)), thread, style = Stroke(width = w))
        }
        Machine.OVER_5 -> {
            drawPath(linePath(zigzag(pts, u * 2.2f, u * 2.5f)), thread, style = Stroke(width = w))
            drawPath(linePath(offsetLine(pts, -u * 1.2f)), thread, style = Stroke(width = w))
            drawPath(linePath(offsetLine(pts, -u * 3.0f)), thread, style = Stroke(width = w, pathEffect = dash))
        }
        Machine.COVER_2, Machine.COVER_2_TOP -> {
            drawPath(linePath(offsetLine(pts, -u * 1.3f)), thread, style = Stroke(width = w))
            drawPath(linePath(offsetLine(pts, u * 1.3f)), thread, style = Stroke(width = w))
            if (m == Machine.COVER_2_TOP) {
                drawPath(
                    linePath(zigzag(pts, u * 1.1f, u * 2.2f)),
                    thread.copy(alpha = 0.55f), style = Stroke(width = w * 0.8f)
                )
            }
        }
        Machine.COVER_3, Machine.COVER_3_TOP -> {
            drawPath(linePath(offsetLine(pts, -u * 2.4f)), thread, style = Stroke(width = w))
            drawPath(linePath(pts), thread, style = Stroke(width = w))
            drawPath(linePath(offsetLine(pts, u * 2.4f)), thread, style = Stroke(width = w))
            if (m == Machine.COVER_3_TOP) {
                drawPath(
                    linePath(zigzag(pts, u * 2.0f, u * 2.2f)),
                    thread.copy(alpha = 0.55f), style = Stroke(width = w * 0.8f)
                )
            }
        }
        Machine.COVER_4 -> {
            drawPath(linePath(offsetLine(pts, -u * 3.6f)), thread, style = Stroke(width = w))
            drawPath(linePath(offsetLine(pts, -u * 1.2f)), thread, style = Stroke(width = w))
            drawPath(linePath(offsetLine(pts, u * 1.2f)), thread, style = Stroke(width = w))
            drawPath(linePath(offsetLine(pts, u * 3.6f)), thread, style = Stroke(width = w))
        }
        Machine.BUTTONHOLE, Machine.BUTTON -> {
            // se dibujan sobre las marcas, no sobre una línea
        }
    }
}

/** Icono pequeño de la puntada (ficha técnica). */
fun DrawScope.drawStitchSample(m: Machine, color: Color) {
    val y = size.height / 2f
    val pts = listOf(Offset(4f, y), Offset(size.width - 4f, y))
    when (m) {
        Machine.BUTTONHOLE -> {
            drawOval(
                color, topLeft = Offset(size.width * 0.15f, y - 5f),
                size = androidx.compose.ui.geometry.Size(size.width * 0.7f, 10f),
                style = Stroke(width = 2f)
            )
        }
        Machine.BUTTON -> {
            val c = Offset(size.width / 2f, y)
            drawCircle(color, radius = 9f, center = c, style = Stroke(width = 2f))
            drawCircle(color, radius = 1.6f, center = Offset(c.x - 3f, c.y - 3f))
            drawCircle(color, radius = 1.6f, center = Offset(c.x + 3f, c.y - 3f))
            drawCircle(color, radius = 1.6f, center = Offset(c.x - 3f, c.y + 3f))
            drawCircle(color, radius = 1.6f, center = Offset(c.x + 3f, c.y + 3f))
        }
        else -> drawStitch(m, pts, color, 2.2f)
    }
}
