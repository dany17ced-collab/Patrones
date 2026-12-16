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

/** Interpola una polilínea por distancia para que la puntada conserve su paso en curvas. */
private fun sampleLine(pts: List<Offset>, step: Float): List<Offset> {
    if (pts.size < 2) return pts
    val out = ArrayList<Offset>()
    out.add(pts.first())
    for (i in 0 until pts.lastIndex) {
        val a = pts[i]
        val b = pts[i + 1]
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = sqrt(dx * dx + dy * dy)
        val count = max(1, (len / step.coerceAtLeast(1f)).toInt())
        for (k in 1..count) {
            val t = k.toFloat() / count.toFloat()
            out.add(Offset(a.x + dx * t, a.y + dy * t))
        }
    }
    return out
}

private fun DrawScope.threadLine(pts: List<Offset>, color: Color, width: Float) {
    if (pts.size < 2) return
    val path = linePath(pts)
    // Sombra microscópica + hilo con reflejo: evita el aspecto de línea discontinua plana.
    drawPath(path, Color.Black.copy(alpha = 0.22f), style = Stroke(width = width * 1.9f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    drawPath(path, Color.White.copy(alpha = 0.34f), style = Stroke(width = max(0.55f, width * 0.28f), cap = StrokeCap.Round))
}

/** Representación ampliada de puntadas reales: penetraciones, hilo superior y líneas de looper. */
fun DrawScope.drawStitch(m: Machine, pts: List<Offset>, color: Color, u: Float) {
    if (pts.size < 2) return
    val pitch = (u * 4.1f).coerceIn(4.5f, 15f)
    val width = (u * 0.72f).coerceIn(0.85f, 2.2f)
    val sampled = sampleLine(pts, pitch * 0.5f)
    val darkThread = Color(color.red * 0.64f, color.green * 0.64f, color.blue * 0.64f, 0.88f)
    val lightThread = Color(
        (color.red + 1f) * 0.5f,
        (color.green + 1f) * 0.5f,
        (color.blue + 1f) * 0.5f,
        0.92f
    )
    fun parallel(d: Float): List<Offset> = offsetLine(sampled, d)
    when (m) {
        Machine.STRAIGHT_1 -> {
            val center = sampleLine(pts, pitch)
            threadLine(center, darkThread, width * 1.65f)
            for (i in center.indices step 2) {
                val q = center[i]
                drawCircle(Color.Black.copy(alpha = 0.28f), radius = width * 1.25f, center = q)
                drawCircle(lightThread, radius = width * 0.62f, center = Offset(q.x - width * 0.22f, q.y - width * 0.22f))
            }
        }
        Machine.STRAIGHT_2 -> {
            threadLine(parallel(-u * 1.55f), darkThread, width * 1.45f)
            threadLine(parallel(u * 1.55f), darkThread, width * 1.45f)
            for (i in sampled.indices step 4) drawCircle(Color.Black.copy(alpha = 0.20f), width * 0.75f, sampled[i])
        }
        Machine.OVER_3, Machine.OVER_4, Machine.OVER_5 -> {
            val zig = zigzag(sampled, u * 2.55f, pitch * 0.72f)
            threadLine(zig, darkThread, width * 1.5f)
            threadLine(parallel(-u * 1.25f), lightThread, width * 0.95f)
            if (m == Machine.OVER_4 || m == Machine.OVER_5) {
                threadLine(parallel(u * 1.25f), darkThread, width * 0.9f)
            }
            if (m == Machine.OVER_5) {
                threadLine(parallel(-u * 3.0f), lightThread, width * 0.78f)
            }
            // Bucles cortos que representan el envolvimiento del borde por los loopers.
            for (i in 0 until zig.lastIndex step 2) {
                val a = zig[i]
                val b = zig[i + 1]
                drawLine(lightThread.copy(alpha = 0.65f), a, b, strokeWidth = width * 0.55f, cap = StrokeCap.Round)
            }
        }
        Machine.COVER_2, Machine.COVER_2_TOP -> {
            threadLine(parallel(-u * 1.55f), darkThread, width * 1.35f)
            threadLine(parallel(u * 1.55f), darkThread, width * 1.35f)
            if (m == Machine.COVER_2_TOP) threadLine(zigzag(sampled, u * 1.0f, pitch * 0.75f), lightThread, width * 0.9f)
            for (i in sampled.indices step 3) drawCircle(Color.Black.copy(alpha = 0.16f), width * 0.55f, sampled[i])
        }
        Machine.COVER_3, Machine.COVER_3_TOP, Machine.COVER_4 -> {
            val offsets = if (m == Machine.COVER_4) listOf(-u * 3.5f, -u * 1.15f, u * 1.15f, u * 3.5f) else listOf(-u * 2.3f, 0f, u * 2.3f)
            offsets.forEachIndexed { index, d -> threadLine(parallel(d), if (index % 2 == 0) darkThread else lightThread, width * 1.25f) }
            if (m == Machine.COVER_3_TOP) threadLine(zigzag(sampled, u * 1.8f, pitch * 0.8f), lightThread, width * 0.8f)
        }
        Machine.BUTTONHOLE, Machine.BUTTON -> Unit
    }
}

/** Muestra de puntada con escala aumentada para la ficha técnica. */
fun DrawScope.drawStitchSample(m: Machine, color: Color) {
    val y = size.height / 2f
    val pts = listOf(Offset(5f, y), Offset(size.width - 5f, y))
    when (m) {
        Machine.BUTTONHOLE -> {
            val left = size.width * 0.18f
            val right = size.width * 0.82f
            drawRoundRect(color.copy(alpha = 0.18f), Offset(left, y - 6f), androidx.compose.ui.geometry.Size(right - left, 12f), androidx.compose.ui.geometry.CornerRadius(6f))
            drawRoundRect(color, Offset(left, y - 6f), androidx.compose.ui.geometry.Size(right - left, 12f), androidx.compose.ui.geometry.CornerRadius(6f), style = Stroke(width = 2f))
            for (x in left.toInt()..right.toInt() step 5) drawLine(color, Offset(x.toFloat(), y - 4f), Offset(x.toFloat(), y + 4f), strokeWidth = 1f)
        }
        Machine.BUTTON -> {
            val c = Offset(size.width / 2f, y)
            drawCircle(Color(0xFFB7B7B7), 9f, c)
            drawCircle(color, 9f, c, style = Stroke(width = 1.7f))
            for (dx in listOf(-3f, 3f)) for (dy in listOf(-3f, 3f)) drawCircle(Color.DarkGray, 1.5f, Offset(c.x + dx, c.y + dy))
            drawLine(color, Offset(c.x - 3f, c.y - 3f), Offset(c.x + 3f, c.y + 3f), strokeWidth = 0.9f)
            drawLine(color, Offset(c.x + 3f, c.y - 3f), Offset(c.x - 3f, c.y + 3f), strokeWidth = 0.9f)
        }
        else -> drawStitch(m, pts, color, 2.8f)
    }
}
