package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.cad.BezierNode
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.GrainLine
import com.amuli.studiocad.cad.Mark
import com.amuli.studiocad.cad.MarkKind
import com.amuli.studiocad.cad.Notch
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.PieceOps
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.mannequin.label
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.parametric.FitCheck
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

enum class EdMode(val label: String) {
    MOVE("Mover"),
    ADD("+ Nodo"),
    DEL("− Nodo"),
    NOTCH("Piquete"),
    MARK("Marca"),
    SEAM("Margen"),
    GRAIN("Hilo"),
    MEASURE("Medir"),
    COMPARE("Comparar")
}

/** Si la arista cruza el eje vertical x = ax: (largo a la izquierda, largo a la derecha, punto de cruce). */
private fun edgeSplit(a: BezierNode, b: BezierNode, ax: Double): Triple<Double, Double, Pt>? {
    if ((a.x - ax) * (b.x - ax) >= 0.0) return null
    val steps = 60
    var prev = Geo.edgePoint(a, b, 0.0)
    var left = 0.0
    var right = 0.0
    var cross: Pt? = null
    for (k in 1..steps) {
        val cur = Geo.edgePoint(a, b, k.toDouble() / steps)
        val dx = cur.x - prev.x
        val dy = cur.y - prev.y
        val seg = sqrt(dx * dx + dy * dy)
        if ((prev.x - ax) * (cur.x - ax) < 0.0) {
            val t = (ax - prev.x) / (cur.x - prev.x)
            cross = Pt(ax, prev.y + (cur.y - prev.y) * t)
            if (prev.x < ax) {
                left += seg * t
                right += seg * (1.0 - t)
            } else {
                right += seg * t
                left += seg * (1.0 - t)
            }
        } else if (cur.x + prev.x < 2.0 * ax) {
            left += seg
        } else {
            right += seg
        }
        prev = cur
    }
    val c = cross ?: return null
    return Triple(left, right, c)
}

class EditorState(initial: PatternPiece) {
    var piece by mutableStateOf(initial)
    private val undo = ArrayList<PatternPiece>()
    private val redo = ArrayList<PatternPiece>()
    var mode by mutableStateOf(EdMode.MOVE)
    var selNode by mutableStateOf(-1)
    var selEdge by mutableStateOf(-1)
    var markKind by mutableStateOf(MarkKind.BUTTON)
    var scale by mutableStateOf(0f)
    var ox by mutableStateOf(0f)
    var oy by mutableStateOf(0f)
    var cw = 0f
    var ch = 0f
    var drag = 0
    var msg by mutableStateOf("")
    var axisOn by mutableStateOf(true)
    var axisX by mutableStateOf(Double.NaN)
    var pendNode by mutableStateOf(-1)
    val measures = mutableStateListOf<Pair<Int, Int>>()
    val cmpEdges = mutableStateListOf<Int>()

    /** Posición x del eje central: el doblez, el punto medio de la pieza o el que elija la usuaria. */
    fun axisValue(): Double {
        if (!axisX.isNaN()) return axisX
        val p = piece
        if (p.onFold && p.foldEdge >= 0 && p.foldEdge < p.nodes.size) return p.nodes[p.foldEdge].x
        val b = p.bounds()
        return (b.minX + b.maxX) / 2.0
    }

    fun toScreen(p: Pt): Offset = Offset(ox + p.x.toFloat() * scale, oy + p.y.toFloat() * scale)
    fun toScreenXY(x: Double, y: Double): Offset = Offset(ox + x.toFloat() * scale, oy + y.toFloat() * scale)
    fun toWorld(o: Offset): Pt = Pt(((o.x - ox) / scale).toDouble(), ((o.y - oy) / scale).toDouble())

    fun fit() {
        val poly = piece.cutPolygon(true, 10)
        if (poly.size < 3 || cw <= 0f || ch <= 0f) return
        val b = Geo.bounds(poly)
        val w = if (b.w < 1.0) 1.0 else b.w
        val h = if (b.h < 1.0) 1.0 else b.h
        val s = min((cw - 48f) / w.toFloat(), (ch - 48f) / h.toFloat())
        scale = s
        ox = (cw - w.toFloat() * s) / 2f - b.minX.toFloat() * s
        oy = (ch - h.toFloat() * s) / 2f - b.minY.toFloat() * s
    }

    fun zoom(f: Float) {
        val cx = cw / 2f
        val cy = ch / 2f
        ox = cx - (cx - ox) * f
        oy = cy - (cy - oy) * f
        scale *= f
    }

    fun commit(np: PatternPiece) {
        undo.add(piece)
        if (undo.size > 60) undo.removeAt(0)
        redo.clear()
        piece = np
    }

    fun push() {
        undo.add(piece)
        if (undo.size > 60) undo.removeAt(0)
        redo.clear()
    }

    fun doUndo() {
        if (undo.isEmpty()) return
        redo.add(piece)
        piece = undo.removeAt(undo.size - 1)
        selNode = -1
    }

    fun doRedo() {
        if (redo.isEmpty()) return
        undo.add(piece)
        piece = redo.removeAt(redo.size - 1)
        selNode = -1
    }

    private fun dist(a: Offset, b: Offset): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }

    private fun nearestNode(o: Offset, maxPx: Float): Int {
        var best = -1
        var bd = maxPx
        for (i in piece.nodes.indices) {
            val d = dist(o, toScreen(piece.nodes[i].pt()))
            if (d < bd) {
                bd = d
                best = i
            }
        }
        return best
    }

    /** (arista, t) más cercana al punto de pantalla. */
    private fun nearestEdge(o: Offset, maxPx: Float): Pair<Int, Double>? {
        var bestE = -1
        var bestT = 0.0
        var bd = maxPx
        val n = piece.nodes.size
        for (e in 0 until n) {
            val a = piece.nodes[e]
            val b = piece.nodes[(e + 1) % n]
            val steps = 28
            for (k in 0..steps) {
                val t = k.toDouble() / steps
                val d = dist(o, toScreen(Geo.edgePoint(a, b, t)))
                if (d < bd) {
                    bd = d
                    bestE = e
                    bestT = t
                }
            }
        }
        if (bestE < 0) return null
        return Pair(bestE, bestT.coerceIn(0.02, 0.98))
    }

    fun tap(o: Offset) {
        msg = ""
        if (scale <= 0f) return
        when (mode) {
            EdMode.MOVE -> {
                selNode = nearestNode(o, 30f)
                selEdge = -1
            }
            EdMode.ADD -> {
                val h = nearestEdge(o, 34f)
                if (h != null) commit(PieceOps.insertNode(piece, h.first, h.second))
            }
            EdMode.DEL -> {
                val n = nearestNode(o, 32f)
                if (n >= 0) {
                    val np = PieceOps.deleteNode(piece, n)
                    if (np == piece) msg = "No se puede eliminar ese nodo (mínimo 3 o junto al doblez)." else commit(np)
                    selNode = -1
                }
            }
            EdMode.NOTCH -> {
                var removed = false
                for (i in piece.notches.indices) {
                    val p = toScreen(piece.notchPoint(piece.notches[i]))
                    if (dist(o, p) < 24f) {
                        commit(piece.copy(notches = piece.notches.filterIndexed { idx, _ -> idx != i }))
                        removed = true
                        break
                    }
                }
                if (!removed) {
                    val h = nearestEdge(o, 34f)
                    if (h != null) commit(piece.copy(notches = piece.notches + Notch(h.first, h.second)))
                }
            }
            EdMode.MARK -> {
                var removed = false
                for (i in piece.marks.indices) {
                    val m = piece.marks[i]
                    if (dist(o, toScreenXY(m.x, m.y)) < 26f) {
                        commit(piece.copy(marks = piece.marks.filterIndexed { idx, _ -> idx != i }))
                        removed = true
                        break
                    }
                }
                if (!removed) {
                    val w = toWorld(o)
                    commit(piece.copy(marks = piece.marks + Mark(markKind, w.x, w.y, markKind.label)))
                }
            }
            EdMode.SEAM -> {
                val h = nearestEdge(o, 36f)
                selEdge = if (h != null) h.first else -1
            }
            EdMode.GRAIN -> {
            }
            EdMode.MEASURE -> {
                val n = nearestNode(o, 38f)
                if (n >= 0) {
                    if (pendNode < 0) {
                        pendNode = n
                    } else if (pendNode == n) {
                        pendNode = -1
                    } else {
                        measures.add(Pair(pendNode, n))
                        pendNode = -1
                    }
                }
            }
            EdMode.COMPARE -> {
                val h = nearestEdge(o, 38f)
                if (h != null) {
                    if (cmpEdges.size >= 2) cmpEdges.clear()
                    if (!cmpEdges.contains(h.first)) cmpEdges.add(h.first)
                }
            }
        }
    }

    fun dragStart(o: Offset) {
        drag = 0
        if (scale <= 0f) return
        if (mode == EdMode.MOVE) {
            val s = selNode
            if (s >= 0 && s < piece.nodes.size) {
                val nd = piece.nodes[s]
                if (nd.hasOut() && dist(o, toScreen(nd.ctrlOut())) < 30f) {
                    push()
                    drag = 3
                    return
                }
                if (nd.hasIn() && dist(o, toScreen(nd.ctrlIn())) < 30f) {
                    push()
                    drag = 2
                    return
                }
            }
            val n = nearestNode(o, 34f)
            if (n >= 0) {
                selNode = n
                push()
                drag = 1
                return
            }
            drag = 4
        } else if (mode == EdMode.GRAIN) {
            val g = piece.grain
            if (dist(o, toScreenXY(g.x1, g.y1)) < 36f) {
                push()
                drag = 5
            } else if (dist(o, toScreenXY(g.x2, g.y2)) < 36f) {
                push()
                drag = 6
            } else {
                drag = 4
            }
        } else {
            drag = 4
        }
    }

    fun dragMove(delta: Offset) {
        if (scale <= 0f) return
        val dx = (delta.x / scale).toDouble()
        val dy = (delta.y / scale).toDouble()
        val n = piece.nodes.size
        when (drag) {
            1 -> {
                if (selNode in 0 until n) {
                    val nd = piece.nodes[selNode]
                    var nx = nd.x + dx
                    val ny = nd.y + dy
                    val fe = piece.foldEdge
                    if (piece.onFold && fe >= 0 && (selNode == fe || selNode == (fe + 1) % n)) nx = nd.x
                    piece = PieceOps.setNode(piece, selNode, nd.copy(x = nx, y = ny))
                }
            }
            2, 3 -> {
                if (selNode in 0 until n) {
                    val nd = piece.nodes[selNode]
                    var nn = nd
                    if (drag == 3) {
                        val ox2 = nd.outX + dx
                        val oy2 = nd.outY + dy
                        nn = nd.copy(outX = ox2, outY = oy2)
                        if (nd.smooth) {
                            val newLen = sqrt(ox2 * ox2 + oy2 * oy2)
                            val inLen = sqrt(nd.inX * nd.inX + nd.inY * nd.inY)
                            if (newLen > 1e-6) nn = nn.copy(inX = -ox2 / newLen * inLen, inY = -oy2 / newLen * inLen)
                        }
                    } else {
                        val ix2 = nd.inX + dx
                        val iy2 = nd.inY + dy
                        nn = nd.copy(inX = ix2, inY = iy2)
                        if (nd.smooth) {
                            val newLen = sqrt(ix2 * ix2 + iy2 * iy2)
                            val outLen = sqrt(nd.outX * nd.outX + nd.outY * nd.outY)
                            if (newLen > 1e-6) nn = nn.copy(outX = -ix2 / newLen * outLen, outY = -iy2 / newLen * outLen)
                        }
                    }
                    piece = PieceOps.setNode(piece, selNode, nn)
                }
            }
            4 -> {
                ox += delta.x
                oy += delta.y
            }
            5 -> {
                val g = piece.grain
                piece = piece.copy(grain = GrainLine(g.x1 + dx, g.y1 + dy, g.x2, g.y2, g.locked))
            }
            6 -> {
                val g = piece.grain
                piece = piece.copy(grain = GrainLine(g.x1, g.y1, g.x2 + dx, g.y2 + dy, g.locked))
            }
            else -> {
            }
        }
    }

    fun setSeam(edge: Int, v: Double) {
        piece = PieceOps.setSeam(piece, edge, v)
    }
}

private fun nodesPath(p: PatternPiece, st: EditorState): Path {
    val path = Path()
    val n = p.nodes.size
    if (n == 0) return path
    val s0 = st.toScreen(p.nodes[0].pt())
    path.moveTo(s0.x, s0.y)
    for (i in 0 until n) {
        val a = p.nodes[i]
        val b = p.nodes[(i + 1) % n]
        val pb = st.toScreen(b.pt())
        if (Geo.edgeIsCurved(a, b)) {
            val c1 = st.toScreen(a.ctrlOut())
            val c2 = st.toScreen(b.ctrlIn())
            path.cubicTo(c1.x, c1.y, c2.x, c2.y, pb.x, pb.y)
        } else {
            path.lineTo(pb.x, pb.y)
        }
    }
    path.close()
    return path
}

@Composable
fun EditorScreen(store: AppStore, initial: PatternPiece, onClose: () -> Unit, onSwitch: (PatternPiece) -> Unit = {}) {
    val st = remember(initial.id) { EditorState(initial) }
    val cm = store.unitCm
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val lineColor = MaterialTheme.colorScheme.primary
    val txtColor = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.tertiary
    val gold = MaterialTheme.colorScheme.secondary
    val p = st.piece
    var showScale by remember { mutableStateOf(false) }
    var showDims by remember { mutableStateOf(true) }
    val isCatalog = initial.id.contains("|")
    val sizeKey = initial.id.substringBefore("|")
    val siblings: List<PatternPiece> = remember(store.garment, store.table(), store.fabric(), store.overrides.toMap(), initial.id) {
        if (!isCatalog) {
            emptyList()
        } else {
            try {
                store.piecesFor(sizeKey)
            } catch (e: Throwable) {
                emptyList()
            }
        }
    }
    val live: List<PatternPiece> = siblings.map { if (it.id == st.piece.id) st.piece else it }
    val fits = FitCheck.check(live)

    Column(modifier = Modifier.fillMaxWidth()) {
        if (siblings.isNotEmpty()) {
            ChipRow {
                for (sp in siblings) {
                    Chip(sp.name, sp.id == st.piece.id) {
                        if (sp.id != st.piece.id) {
                            val cur = st.piece
                            if (cur != initial) store.setOverride(cur)
                            onSwitch(sp)
                        }
                    }
                }
            }
        }
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { sz ->
                    st.cw = sz.width.toFloat()
                    st.ch = sz.height.toFloat()
                    if (st.scale == 0f) st.fit()
                }
                .pointerInput(Unit) { detectTapGestures { off -> st.tap(off) } }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { off -> st.dragStart(off) },
                        onDrag = { change, amt ->
                            change.consume()
                            st.dragMove(amt)
                        },
                        onDragEnd = { st.drag = 0 },
                        onDragCancel = { st.drag = 0 }
                    )
                }
        ) {
            val sc = st.scale
            if (sc > 0f) {
                // cuadrícula cada 100 mm
                val wMin = st.toWorld(Offset(0f, 0f))
                val wMax = st.toWorld(Offset(size.width, size.height))
                var gx = floor(wMin.x / 100.0) * 100.0
                while (gx <= wMax.x) {
                    drawLine(gridColor, st.toScreenXY(gx, wMin.y), st.toScreenXY(gx, wMax.y), strokeWidth = 1f)
                    gx += 100.0
                }
                var gy = floor(wMin.y / 100.0) * 100.0
                while (gy <= wMax.y) {
                    drawLine(gridColor, st.toScreenXY(wMin.x, gy), st.toScreenXY(wMax.x, gy), strokeWidth = 1f)
                    gy += 100.0
                }
                // fantasma espejo (pieza al doblez)
                if (p.onFold) {
                    val full = p.sewPolygon(true, 12)
                    val gp = Path()
                    for (i in full.indices) {
                        val o = st.toScreen(full[i])
                        if (i == 0) gp.moveTo(o.x, o.y) else gp.lineTo(o.x, o.y)
                    }
                    gp.close()
                    drawPath(gp, txtColor.copy(alpha = 0.08f))
                    drawPath(gp, txtColor.copy(alpha = 0.25f), style = Stroke(width = 1f))
                }
                // contorno de corte
                val cut = p.cutPolygon(false, 12)
                val cp = Path()
                for (i in cut.indices) {
                    val o = st.toScreen(cut[i])
                    if (i == 0) cp.moveTo(o.x, o.y) else cp.lineTo(o.x, o.y)
                }
                cp.close()
                drawPath(cp, txtColor.copy(alpha = 0.6f), style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)))
                // línea de costura
                val sp = nodesPath(p, st)
                drawPath(sp, lineColor.copy(alpha = 0.12f))
                drawPath(sp, lineColor, style = Stroke(width = 3f))
                // arista de doblez
                if (p.onFold && p.foldEdge >= 0 && p.foldEdge < p.nodes.size) {
                    val a = p.nodes[p.foldEdge].pt()
                    val b = p.nodes[(p.foldEdge + 1) % p.nodes.size].pt()
                    drawLine(gold, st.toScreen(a), st.toScreen(b), strokeWidth = 4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f))
                }
                // arista seleccionada
                if (st.selEdge >= 0 && st.selEdge < p.nodes.size) {
                    val a = p.nodes[st.selEdge]
                    val b = p.nodes[(st.selEdge + 1) % p.nodes.size]
                    val pts = ArrayList<Offset>()
                    for (k in 0..24) pts.add(st.toScreen(Geo.edgePoint(a, b, k / 24.0)))
                    val ep = Path()
                    ep.moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) ep.lineTo(pts[i].x, pts[i].y)
                    drawPath(ep, accent, style = Stroke(width = 6f))
                }
                // piquetes
                for (nt in p.notches) {
                    val o = st.toScreen(p.notchPoint(nt))
                    drawCircle(Color(0xFFE53935), radius = 6f, center = o)
                }
                // marcas
                for (m in p.marks) {
                    val o = st.toScreenXY(m.x, m.y)
                    drawCircle(gold, radius = 8f, center = o, style = Stroke(width = 2.5f))
                    drawLine(gold, Offset(o.x - 6f, o.y), Offset(o.x + 6f, o.y), strokeWidth = 2f)
                    drawLine(gold, Offset(o.x, o.y - 6f), Offset(o.x, o.y + 6f), strokeWidth = 2f)
                    label(m.label, o.x + 11f, o.y - 9f, txtColor, 22f, false)
                }
                // hilo
                val ga = st.toScreenXY(p.grain.x1, p.grain.y1)
                val gb = st.toScreenXY(p.grain.x2, p.grain.y2)
                drawLine(Color(0xFF3B82F6), ga, gb, strokeWidth = 3f)
                val ang = Math.atan2((gb.y - ga.y).toDouble(), (gb.x - ga.x).toDouble())
                for (sgn in listOf(-0.45, 0.45)) {
                    val hx = gb.x - (22.0 * Math.cos(ang + sgn)).toFloat()
                    val hy = gb.y - (22.0 * Math.sin(ang + sgn)).toFloat()
                    drawLine(Color(0xFF3B82F6), gb, Offset(hx, hy), strokeWidth = 3f)
                }
                if (st.mode == EdMode.GRAIN) {
                    drawCircle(Color(0xFF3B82F6), radius = 12f, center = ga, style = Stroke(width = 3f))
                    drawCircle(Color(0xFF3B82F6), radius = 12f, center = gb, style = Stroke(width = 3f))
                }
                // nodos y manejadores
                for (i in p.nodes.indices) {
                    val nd = p.nodes[i]
                    val o = st.toScreen(nd.pt())
                    val sel = i == st.selNode
                    if (sel) {
                        if (nd.hasOut()) {
                            val h = st.toScreen(nd.ctrlOut())
                            drawLine(accent, o, h, strokeWidth = 2f)
                            drawCircle(accent, radius = 9f, center = h)
                        }
                        if (nd.hasIn()) {
                            val h = st.toScreen(nd.ctrlIn())
                            drawLine(accent, o, h, strokeWidth = 2f)
                            drawCircle(accent, radius = 9f, center = h)
                        }
                    }
                    drawCircle(if (sel) lineColor else Color.White, radius = if (sel) 11f else 8f, center = o)
                    drawCircle(lineColor, radius = if (sel) 11f else 8f, center = o, style = Stroke(width = 2.5f))
                    label(i.toString(), o.x + 10f, o.y - 10f, txtColor, 20f, false)
                }
                if (showDims) {
                    val nn = p.nodes.size
                    for (i in 0 until nn) {
                        val na = p.nodes[i]
                        val nb = p.nodes[(i + 1) % nn]
                        val mid = st.toScreen(Geo.edgePoint(na, nb, 0.5))
                        val sa = st.toScreen(na.pt())
                        val sb = st.toScreen(nb.pt())
                        val ddx = sb.x - sa.x
                        val ddy = sb.y - sa.y
                        if (ddx * ddx + ddy * ddy > 3600f) {
                            label(fmtLen(p.edgeLen(i), cm), mid.x, mid.y - 8f, accent, 22f, true)
                        }
                    }
                    val bb = p.bounds()
                    val tlp = st.toScreenXY(bb.minX, bb.minY)
                    val brp = st.toScreenXY(bb.maxX, bb.maxY)
                    drawLine(gold, Offset(tlp.x, brp.y + 26f), Offset(brp.x, brp.y + 26f), strokeWidth = 2f)
                    val wTxt = if (p.onFold) fmtLen(bb.w, cm) + " (entera " + fmtLen(bb.w * 2.0, cm) + ")" else fmtLen(bb.w, cm)
                    label(wTxt + " " + unitName(cm), (tlp.x + brp.x) / 2f, brp.y + 52f, gold, 26f, true)
                    drawLine(gold, Offset(brp.x + 26f, tlp.y), Offset(brp.x + 26f, brp.y), strokeWidth = 2f)
                    label(fmtLen(bb.h, cm) + " " + unitName(cm), brp.x + 34f, (tlp.y + brp.y) / 2f, gold, 26f, false)
                }
                if (st.axisOn) {
                    val bbx = p.bounds()
                    val ax = st.axisValue()
                    val pink = Color(0xFFE91E63)
                    drawLine(
                        pink, st.toScreenXY(ax, bbx.minY - 15.0), st.toScreenXY(ax, bbx.maxY + 15.0),
                        strokeWidth = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                    for (i in p.nodes.indices) {
                        val nd = p.nodes[i]
                        val o = st.toScreen(nd.pt())
                        val dxn = nd.x - ax
                        if (Math.abs(dxn) > 0.5) {
                            val txt = if (dxn < 0.0) "<" + fmtLen(-dxn, cm) else fmtLen(dxn, cm) + ">"
                            label(txt, o.x, o.y + 28f, pink, 20f, true)
                        }
                    }
                    for (i in p.nodes.indices) {
                        val sp = edgeSplit(p.nodes[i], p.nodes[(i + 1) % p.nodes.size], ax)
                        if (sp != null) {
                            val c = st.toScreen(sp.third)
                            drawCircle(pink, radius = 6f, center = c)
                            label("I " + fmtLen(sp.first, cm) + " | D " + fmtLen(sp.second, cm), c.x, c.y - 14f, pink, 22f, true)
                        }
                    }
                    val bl = ax - bbx.minX
                    val br = bbx.maxX - ax
                    val bp = st.toScreenXY(ax, bbx.maxY)
                    label(
                        "Izq " + fmtLen(bl, cm) + " | Der " + fmtLen(br, cm) + " | dif " + fmtLen(Math.abs(bl - br), cm),
                        bp.x, bp.y + 84f, pink, 24f, true
                    )
                }
                if (p.name.lowercase().contains("manga") && p.nodes.size >= 5) {
                    val kc = Color(0xFFFACC15)
                    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    val m0 = p.nodes[0]
                    val m1 = p.nodes[1]
                    val m2 = p.nodes[2]
                    val m3 = p.nodes[3]
                    val m4 = p.nodes[4]
                    val sA = st.toScreen(m0.pt())
                    val sB = st.toScreen(m2.pt())
                    drawLine(kc, sA, sB, strokeWidth = 3f, pathEffect = dash)
                    val dAB = sqrt((m2.x - m0.x) * (m2.x - m0.x) + (m2.y - m0.y) * (m2.y - m0.y))
                    label("Axila a axila " + fmtLen(dAB, cm), (sA.x + sB.x) / 2f, (sA.y + sB.y) / 2f + 28f, kc, 22f, true)
                    val hm = Pt((m3.x + m4.x) / 2.0, (m3.y + m4.y) / 2.0)
                    val sT = st.toScreen(m1.pt())
                    val sH = st.toScreen(hm)
                    drawLine(kc, sT, sH, strokeWidth = 3f, pathEffect = dash)
                    val dTH = sqrt((hm.x - m1.x) * (hm.x - m1.x) + (hm.y - m1.y) * (hm.y - m1.y))
                    label("Copa a medio puño " + fmtLen(dTH, cm), (sT.x + sH.x) / 2f + 12f, (sT.y + sH.y) / 2f, kc, 22f, false)
                    val s3 = st.toScreen(m3.pt())
                    val s4 = st.toScreen(m4.pt())
                    val dPu = sqrt((m4.x - m3.x) * (m4.x - m3.x) + (m4.y - m3.y) * (m4.y - m3.y))
                    label("Puño " + fmtLen(dPu, cm), (s3.x + s4.x) / 2f, (s3.y + s4.y) / 2f + 36f, kc, 22f, true)
                }
                val cyan = Color(0xFF22D3EE)
                for (pr in st.measures) {
                    if (pr.first < p.nodes.size && pr.second < p.nodes.size) {
                        val na = p.nodes[pr.first]
                        val nb = p.nodes[pr.second]
                        val sa = st.toScreen(na.pt())
                        val sb = st.toScreen(nb.pt())
                        drawLine(cyan, sa, sb, strokeWidth = 3f)
                        val mdx = nb.x - na.x
                        val mdy = nb.y - na.y
                        val md = sqrt(mdx * mdx + mdy * mdy)
                        label(
                            fmtLen(md, cm) + "  (H " + fmtLen(Math.abs(mdx), cm) + " · V " + fmtLen(Math.abs(mdy), cm) + ")",
                            (sa.x + sb.x) / 2f, (sa.y + sb.y) / 2f - 12f, cyan, 24f, true
                        )
                    }
                }
                if (st.pendNode >= 0 && st.pendNode < p.nodes.size) {
                    drawCircle(cyan, radius = 18f, center = st.toScreen(p.nodes[st.pendNode].pt()), style = Stroke(width = 4f))
                }
                for (ei in st.cmpEdges) {
                    if (ei < p.nodes.size) {
                        val ca = p.nodes[ei]
                        val cb = p.nodes[(ei + 1) % p.nodes.size]
                        val cpts = ArrayList<Offset>()
                        for (k in 0..24) cpts.add(st.toScreen(Geo.edgePoint(ca, cb, k / 24.0)))
                        val cpath = Path()
                        cpath.moveTo(cpts[0].x, cpts[0].y)
                        for (i in 1 until cpts.size) cpath.lineTo(cpts[i].x, cpts[i].y)
                        drawPath(cpath, Color(0xFF84CC16), style = Stroke(width = 7f))
                        val cm0 = cpts[12]
                        label(fmtLen(p.edgeLen(ei), cm), cm0.x, cm0.y - 14f, Color(0xFF84CC16), 24f, true)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 250.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            ChipRow {
                for (m in EdMode.values()) Chip(m.label, st.mode == m) {
                    st.mode = m
                    st.msg = ""
                }
                Chip("📐 Medidas", showDims) { showDims = !showDims }
                Chip("Eje central", st.axisOn) { st.axisOn = !st.axisOn }
            }
            ChipRow {
                GhostButton("↶ Deshacer", { st.doUndo() })
                SpacerW(6)
                GhostButton("↷ Rehacer", { st.doRedo() })
                SpacerW(6)
                GhostButton("⤢ Ajustar", { st.fit() })
                SpacerW(6)
                GhostButton("＋", { st.zoom(1.25f) })
                SpacerW(6)
                GhostButton("－", { st.zoom(0.8f) })
                SpacerW(6)
                GhostButton("Esquina", {
                    if (st.selNode >= 0) st.commit(PieceOps.makeCorner(st.piece, st.selNode))
                })
                SpacerW(6)
                GhostButton("Suave", {
                    if (st.selNode >= 0) st.commit(PieceOps.makeSmooth(st.piece, st.selNode))
                })
            }
            ChipRow {
                GhostButton("⇋ Espejo", {
                    st.commit(PieceOps.flipH(st.piece))
                    st.fit()
                })
                SpacerW(6)
                GhostButton("⟳ Girar 90°", {
                    if (st.piece.onFold) {
                        st.msg = "Una pieza al doblez no se puede girar: quita el doblez primero."
                    } else {
                        st.commit(PieceOps.rotate90(st.piece))
                        st.fit()
                    }
                })
                SpacerW(6)
                GhostButton("＋5 %", {
                    val bb = st.piece.bounds()
                    st.commit(PieceOps.scaleTo(st.piece, bb.w * 1.05, bb.h * 1.05))
                    st.fit()
                })
                SpacerW(6)
                GhostButton("－5 %", {
                    val bb = st.piece.bounds()
                    st.commit(PieceOps.scaleTo(st.piece, bb.w * 0.95, bb.h * 0.95))
                    st.fit()
                })
                SpacerW(6)
                GhostButton("📏 Medida exacta", { showScale = true })
                SpacerW(6)
                GhostButton(if (p.onFold) "Quitar doblez" else "Doblez en arista", {
                    if (st.piece.onFold) {
                        st.commit(PieceOps.unfold(st.piece))
                        st.msg = ""
                    } else {
                        val e = st.selEdge
                        if (e < 0) {
                            st.msg = "En modo Margen toca la arista que será el doblez (recta y vertical)."
                        } else if (!PieceOps.canFold(st.piece, e)) {
                            st.msg = "Esa arista no es recta y vertical."
                        } else {
                            st.commit(PieceOps.setFold(st.piece, e))
                            st.msg = ""
                        }
                    }
                })
            }
            if (st.axisOn) {
                ChipRow {
                    GhostButton("Eje en el medio", { st.axisX = Double.NaN })
                    SpacerW(6)
                    GhostButton("Eje en el nodo elegido", {
                        val sn0 = st.selNode
                        if (sn0 >= 0 && sn0 < st.piece.nodes.size) {
                            st.axisX = st.piece.nodes[sn0].x
                        } else {
                            st.msg = "Primero toca un nodo en modo Mover."
                        }
                    })
                }
                Text(
                    "El eje (línea rosa) parte la pieza: cada nodo muestra cuánto está a la izquierda (<) o derecha (>) del eje. Si una arista cruza el eje se muestra I (izquierda) y D (derecha). Sirve para ver si la manga o el cuerpo quedó chueco.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (st.msg.isNotEmpty()) Text(st.msg, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            val sn = st.selNode
            if (sn >= 0 && sn < p.nodes.size) {
                val cnt = p.nodes.size
                val nd = p.nodes[sn]
                val bb0 = p.bounds()
                var line = "Nodo " + sn + " · x " + fmtLen(nd.x - bb0.minX, cm) + " · y " + fmtLen(nd.y - bb0.minY, cm) + " " + unitName(cm) +
                    " · arista anterior " + fmtLen(p.edgeLen((sn + cnt - 1) % cnt), cm) + " · siguiente " + fmtLen(p.edgeLen(sn), cm)
                val axv = st.axisValue()
                line += if (nd.x < axv) " · al eje: " + fmtLen(axv - nd.x, cm) + " a la izquierda" else " · al eje: " + fmtLen(nd.x - axv, cm) + " a la derecha"
                if (initial.nodes.size == cnt) {
                    val o0 = initial.nodes[sn]
                    val mvx = nd.x - o0.x
                    val mvy = nd.y - o0.y
                    line += " · movido " + (if (mvx >= 0.0) fmtLen(mvx, cm) + " a la derecha" else fmtLen(-mvx, cm) + " a la izquierda") +
                        " y " + (if (mvy >= 0.0) fmtLen(mvy, cm) + " abajo" else fmtLen(-mvy, cm) + " arriba")
                }
                Text(line, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            when (st.mode) {
                EdMode.MOVE -> Text(
                    "Toca un nodo para seleccionarlo y arrástralo. Con un nodo seleccionado arrastra sus manejadores para curvar. Arrastra el fondo para mover el lienzo.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                EdMode.ADD -> Text("Toca sobre una arista para insertar un nodo.", fontSize = 11.sp)
                EdMode.DEL -> Text("Toca un nodo para eliminarlo.", fontSize = 11.sp)
                EdMode.NOTCH -> Text("Toca una arista para poner un piquete; toca un piquete para quitarlo.", fontSize = 11.sp)
                EdMode.MARK -> {
                    Text("Toca para poner una marca interna; toca una marca para quitarla.", fontSize = 11.sp)
                    ChipRow { for (k in MarkKind.values()) Chip(k.label, st.markKind == k) { st.markKind = k } }
                }
                EdMode.SEAM -> {
                    val e = st.selEdge
                    if (e >= 0 && e < p.nodes.size) {
                        Text(
                            "Arista " + e + " · largo " + fmtLen(p.edgeLen(e), cm) + " " + unitName(cm) +
                                " · margen " + fmtNum(p.seamAt(e)) + " mm",
                            fontSize = 12.sp
                        )
                        Slider(
                            value = p.seamAt(e).toFloat(),
                            onValueChange = { st.setSeam(e, Math.round(it).toDouble()) },
                            valueRange = 0f..40f
                        )
                    } else {
                        Text("Toca una arista para ajustar su margen de costura (independiente por borde).", fontSize = 11.sp)
                    }
                    GhostButton("Margen 10 mm en todas", { st.commit(PieceOps.setAllSeams(st.piece, 10.0)) })
                }
                EdMode.MEASURE -> {
                    Text(
                        "Toca un nodo y luego otro: mide la distancia en línea recta y sus partes horizontal (H) y vertical (V). Puedes poner varias medidas.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ChipRow {
                        GhostButton("Borrar medidas", {
                            st.measures.clear()
                            st.pendNode = -1
                        })
                        SpacerW(6)
                        GhostButton("Eje en el medio de la última", {
                            val last = st.measures.lastOrNull()
                            if (last != null && last.first < st.piece.nodes.size && last.second < st.piece.nodes.size) {
                                st.axisX = (st.piece.nodes[last.first].x + st.piece.nodes[last.second].x) / 2.0
                                st.axisOn = true
                            }
                        })
                    }
                }
                EdMode.COMPARE -> {
                    val es = st.cmpEdges.toList()
                    if (es.size == 2 && es[0] < p.nodes.size && es[1] < p.nodes.size) {
                        val l1 = p.edgeLen(es[0])
                        val l2 = p.edgeLen(es[1])
                        Text(
                            "Arista " + es[0] + ": " + fmtLen(l1, cm) + " · Arista " + es[1] + ": " + fmtLen(l2, cm) + " " + unitName(cm) +
                                " · diferencia " + fmtLen(Math.abs(l1 - l2), cm),
                            fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            "Toca dos aristas para compararlas (ej. la sisa izquierda con la derecha, o los dos lados del puño).",
                            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GhostButton("Quitar selección", { st.cmpEdges.clear() })
                }
                EdMode.GRAIN -> {
                    Text("Arrastra los extremos de la línea de hilo.", fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = p.grain.locked,
                            onCheckedChange = {
                                val g = st.piece.grain
                                st.commit(st.piece.copy(grain = GrainLine(g.x1, g.y1, g.x2, g.y2, it)))
                            }
                        )
                        Text(
                            if (p.grain.locked) "  Hilo bloqueado a 0° / 180°" else "  Rotación libre (piezas pequeñas)",
                            fontSize = 12.sp
                        )
                    }
                }
            }
            if (fits.isNotEmpty()) {
                for (f in fits) {
                    Text(
                        (if (f.level == 1) "✔ " else "⚠ ") + f.title,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        color = if (f.level == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Text(
                        f.aLabel + ": " + fmtLen(f.a, cm) + " " + unitName(cm) + " · " + f.bLabel + ": " + fmtLen(f.b, cm) + " " + unitName(cm) +
                            " · diferencia " + (if (f.b - f.a >= 0.0) "+" else "") + fmtLen(f.b - f.a, cm),
                        fontSize = 12.sp
                    )
                    Text(f.verdict, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = p.name,
                    onValueChange = { st.piece = st.piece.copy(name = it) },
                    singleLine = true,
                    label = { Text("Nombre de la pieza", fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
                SpacerW(8)
                NumField(p.cutQty.toDouble(), p.id, "Cant.", {
                    st.piece = st.piece.copy(cutQty = it.toInt().coerceIn(1, 20))
                }, Modifier.weight(0.4f))
            }
            SpacerH(6)
            ChipRow {
                PrimaryButton("Guardar cambios", {
                    val q = st.piece
                    if (q.id.contains("|")) store.setOverride(q) else store.addCustom(q)
                    onClose()
                })
                SpacerW(8)
                GhostButton("Guardar como molde propio", {
                    val q = st.piece.copy(
                        id = "custom_" + System.currentTimeMillis(),
                        sizeLabel = "Propio", group = "Propios"
                    )
                    store.addCustom(q)
                    onClose()
                })
                SpacerW(8)
                GhostButton("Cerrar sin guardar", { onClose() })
            }
            Text(
                p.name + " · " + p.nodes.size + " nodos · " + p.notches.size + " piquetes · " + p.marks.size + " marcas",
                fontSize = 11.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showScale) {
        ScaleDialog(
            p = st.piece,
            cm = cm,
            onApply = { wMm, hMm ->
                st.commit(PieceOps.scaleTo(st.piece, wMm, hMm))
                st.fit()
                showScale = false
            },
            onDismiss = { showScale = false }
        )
    }
}

@Composable
private fun ScaleDialog(p: PatternPiece, cm: Boolean, onApply: (Double, Double) -> Unit, onDismiss: () -> Unit) {
    val b = p.bounds()
    var wMm by remember { mutableStateOf(b.w) }
    var hMm by remember { mutableStateOf(b.h) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Medida exacta de la pieza") },
        text = {
            Column {
                Text(
                    "Medidas actuales (contorno de costura): " + fmtLen(b.w, cm) + " × " + fmtLen(b.h, cm) + " " + unitName(cm),
                    fontSize = 12.sp
                )
                Row {
                    NumField(
                        if (cm) wMm / 10.0 else wMm, "sw", "Ancho (" + unitName(cm) + ")",
                        { if (it > 0.5) wMm = if (cm) it * 10.0 else it }, Modifier.weight(1f)
                    )
                    SpacerW(6)
                    NumField(
                        if (cm) hMm / 10.0 else hMm, "sh", "Alto (" + unitName(cm) + ")",
                        { if (it > 0.5) hMm = if (cm) it * 10.0 else it }, Modifier.weight(1f)
                    )
                }
                if (p.onFold) Text("Esta pieza va al doblez: el ancho es el de la mitad.", fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = { onApply(wMm, hMm) }) { Text("Aplicar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
