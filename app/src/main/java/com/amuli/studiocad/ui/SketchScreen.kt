package com.amuli.studiocad.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.cad.BezierNode
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.GrainLine
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.PieceOps
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.mannequin.label
import com.amuli.studiocad.model.AppStore
import kotlin.math.min

private fun loadBitmap(ctx: Context, uri: Uri, maxDim: Int): ImageBitmap? {
    try {
        val bounds = BitmapFactory.Options()
        bounds.inJustDecodeBounds = true
        val s1 = ctx.contentResolver.openInputStream(uri)
        if (s1 != null) {
            BitmapFactory.decodeStream(s1, null, bounds)
            s1.close()
        }
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) sample *= 2
        val opts = BitmapFactory.Options()
        opts.inSampleSize = sample
        val s2 = ctx.contentResolver.openInputStream(uri) ?: return null
        val bmp = BitmapFactory.decodeStream(s2, null, opts)
        s2.close()
        return bmp?.asImageBitmap()
    } catch (e: Exception) {
        return null
    }
}

private val guidedNames = listOf(
    "1 · Centro del cuello", "2 · Cuello-hombro", "3 · Punta de hombro",
    "4 · Axila (fondo de sisa)", "5 · Costado en la basta", "6 · Centro en la basta"
)

@Composable
fun SketchScreen(store: AppStore, onCancel: () -> Unit, onCreated: (PatternPiece) -> Unit) {
    val ctx = LocalContext.current
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    var guided by remember { mutableStateOf(true) }
    val stroke = remember { mutableStateListOf<Offset>() }
    val taps = remember { mutableStateListOf<Offset>() }
    var realCm by remember { mutableStateOf(45.0) }
    var name by remember { mutableStateOf("Molde de boceto") }
    var msg by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            image = loadBitmap(ctx, uri, 1400)
            if (image == null) msg = "No se pudo abrir la imagen."
        }
    }
    val pointColor = MaterialTheme.colorScheme.primary
    val inkColor = MaterialTheme.colorScheme.onSurface
    val bg = MaterialTheme.colorScheme.surface

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(guided) {
                    if (guided) {
                        detectTapGestures { off ->
                            if (taps.size < 6) taps.add(off)
                        }
                    } else {
                        detectDragGestures(
                            onDragStart = { off -> stroke.add(off) },
                            onDrag = { change, _ ->
                                change.consume()
                                stroke.add(change.position)
                            }
                        )
                    }
                }
        ) {
            drawRect(bg)
            val img = image
            if (img != null) {
                val s = min(size.width / img.width.toFloat(), size.height / img.height.toFloat())
                val w = (img.width * s).toInt()
                val h = (img.height * s).toInt()
                val x = ((size.width - w) / 2f).toInt()
                val y = ((size.height - h) / 2f).toInt()
                drawImage(img, dstOffset = IntOffset(x, y), dstSize = IntSize(w, h), alpha = 0.75f)
            } else {
                label("Importa una foto o dibuja sobre el lienzo", size.width / 2f, size.height / 2f, inkColor.copy(alpha = 0.5f), 30f, true)
            }
            if (!guided && stroke.size > 1) {
                val p = Path()
                p.moveTo(stroke[0].x, stroke[0].y)
                for (i in 1 until stroke.size) p.lineTo(stroke[i].x, stroke[i].y)
                drawPath(p, pointColor, style = Stroke(width = 5f))
            }
            if (guided) {
                for (i in 1 until taps.size) {
                    drawLine(pointColor.copy(alpha = 0.6f), taps[i - 1], taps[i], strokeWidth = 3f)
                }
                for (i in taps.indices) {
                    drawCircle(pointColor, radius = 14f, center = taps[i])
                    label((i + 1).toString(), taps[i].x + 18f, taps[i].y - 14f, inkColor, 30f, false)
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            ChipRow {
                Chip("Prenda guiada (6 puntos)", guided) { guided = true }
                Chip("Contorno libre", !guided) { guided = false }
            }
            if (guided) {
                val next = if (taps.size < 6) "Toca: " + guidedNames[taps.size] else "Listo: 6 puntos marcados"
                Text(next, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Text(
                    "Calca el delantero de una prenda de frente (mitad derecha o izquierda).",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Dibuja con el dedo el contorno cerrado de la pieza sobre la foto.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                GhostButton("📷 Importar foto", { picker.launch("image/*") })
                SpacerW(8)
                GhostButton("Borrar", {
                    stroke.clear()
                    taps.clear()
                    msg = ""
                })
                SpacerW(8)
                GhostButton("Quitar último", {
                    if (guided) {
                        if (taps.isNotEmpty()) taps.removeAt(taps.size - 1)
                    } else {
                        stroke.clear()
                    }
                })
            }
            Row {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("Nombre", fontSize = 11.sp) }, modifier = Modifier.weight(1f)
                )
                SpacerW(8)
                NumField(
                    realCm, guided, if (guided) "Alto real cuello→basta (cm)" else "Ancho real (cm)",
                    { realCm = it }, Modifier.weight(1f)
                )
            }
            if (msg.isNotEmpty()) Text(msg, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            SpacerH(6)
            Row {
                PrimaryButton("Generar molde editable", {
                    val res = if (guided) buildGuided(taps.toList(), realCm * 10.0, name) else buildFree(stroke.toList(), realCm * 10.0, name)
                    if (res.first != null) {
                        val piece = res.first
                        if (piece != null) {
                            store.addCustom(piece)
                            onCreated(piece)
                        }
                    } else {
                        msg = res.second
                    }
                })
                SpacerW(8)
                GhostButton("Cancelar", { onCancel() })
            }
        }
    }
}

private fun buildFree(points: List<Offset>, realMm: Double, name: String): Pair<PatternPiece?, String> {
    if (points.size < 12) return Pair(null, "Dibuja un contorno más largo.")
    var pts: List<Pt> = points.map { Pt(it.x.toDouble(), it.y.toDouble()) }
    var eps = 4.0
    pts = Geo.simplify(pts, eps)
    while (pts.size > 60) {
        eps *= 1.5
        pts = Geo.simplify(pts, eps)
    }
    if (pts.size < 3) return Pair(null, "El contorno es demasiado simple.")
    val b = Geo.bounds(pts)
    if (b.w < 5.0) return Pair(null, "El contorno es demasiado angosto.")
    val s = realMm / b.w
    val mm = pts.map { Pt((it.x - b.minX) * s, (it.y - b.minY) * s) }
    val p = PieceOps.fromPoints("custom_" + System.currentTimeMillis(), name, mm, true)
    return Pair(p.copy(sizeLabel = "Propio", group = "Propios"), "")
}

private fun buildGuided(points: List<Offset>, realMm: Double, name: String): Pair<PatternPiece?, String> {
    if (points.size < 6) return Pair(null, "Marca los 6 puntos indicados.")
    val p1 = points[0]
    val p2 = points[1]
    val p3 = points[2]
    val p4 = points[3]
    val p5 = points[4]
    val p6 = points[5]
    val hPx = (p5.y - p2.y).toDouble()
    if (hPx < 5.0) return Pair(null, "El punto 5 debe estar más abajo que el punto 2.")
    val s = realMm / hPx
    val sign = if (p3.x >= p1.x) 1.0 else -1.0
    fun gx(o: Offset): Double = sign * (o.x - p1.x).toDouble() * s
    fun gy(o: Offset): Double = (o.y - p2.y).toDouble() * s
    val neckW = Math.max(gx(p2), 20.0)
    val y1 = Math.max(gy(p1), 5.0)
    val dy = Math.max(gy(p4) - gy(p3), 20.0)
    val nodes = listOf(
        BezierNode(0.0, y1, outX = neckW * 0.55, outY = 0.0),
        BezierNode(neckW, 0.0, inX = 0.0, inY = y1 * 0.6),
        BezierNode(Math.max(gx(p3), neckW + 20.0), gy(p3), outX = -10.0, outY = 0.45 * dy),
        BezierNode(Math.max(gx(p4), neckW + 30.0), gy(p4), inX = -25.0, inY = -0.22 * dy),
        BezierNode(Math.max(gx(p5), neckW + 30.0), gy(p5)),
        BezierNode(0.0, gy(p6))
    )
    val hw = nodes[3].x
    val len = nodes[5].y
    val piece = PatternPiece(
        id = "custom_" + System.currentTimeMillis(),
        name = name,
        nodes = nodes,
        seam = listOf(8.0, 10.0, 10.0, 10.0, 25.0, 0.0),
        grain = GrainLine(hw * 0.5, nodes[3].y, hw * 0.5, len - 30.0, true),
        cutQty = 1,
        onFold = true,
        foldEdge = 5,
        sizeLabel = "Propio",
        group = "Propios"
    )
    return Pair(piece, "")
}
