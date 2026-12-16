package com.amuli.studiocad.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.amuli.studiocad.cad.Grading
import com.amuli.studiocad.cad.GrainLine
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.PhotoTrace
import com.amuli.studiocad.cad.PieceOps
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.mannequin.label
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.model.MeasureKey
import kotlin.math.min

private fun loadBitmap(ctx: Context, uri: Uri, maxDim: Int): Bitmap? {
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
        if (bmp == null) return null
        var deg = 0
        try {
            val s3 = ctx.contentResolver.openInputStream(uri)
            if (s3 != null) {
                val ex = ExifInterface(s3)
                val o = ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                deg = if (o == ExifInterface.ORIENTATION_ROTATE_90) 90
                else if (o == ExifInterface.ORIENTATION_ROTATE_180) 180
                else if (o == ExifInterface.ORIENTATION_ROTATE_270) 270
                else 0
                s3.close()
            }
        } catch (e: Exception) {
            deg = 0
        }
        if (deg != 0) {
            val m = Matrix()
            m.postRotate(deg.toFloat())
            return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        return bmp
    } catch (e: Throwable) {
        return null
    }
}

/** (escala, desplazamiento x, desplazamiento y) para dibujar la imagen centrada en el lienzo. */
private fun fitOf(w: Float, h: Float, iw: Int, ih: Int): FloatArray {
    val s = min(w / iw.toFloat(), h / ih.toFloat())
    return floatArrayOf(s, (w - iw * s) / 2f, (h - ih * s) / 2f)
}

/** Recorta el contorno dejando solo el lado derecho de la vertical x = cx (Sutherland-Hodgman). */
private fun clipRight(pts: List<Pt>, cx: Double): List<Pt> {
    val out = ArrayList<Pt>()
    val n = pts.size
    for (i in 0 until n) {
        val a = pts[i]
        val b = pts[(i + 1) % n]
        val ain = a.x >= cx
        val bin = b.x >= cx
        if (ain) out.add(a)
        if (ain != bin) {
            val t = (cx - a.x) / (b.x - a.x)
            out.add(Pt(cx, a.y + (b.y - a.y) * t))
        }
    }
    return out
}

private val guidedNames = listOf(
    "1 · Centro del cuello", "2 · Cuello-hombro", "3 · Punta de hombro",
    "4 · Axila (fondo de sisa)", "5 · Costado en la basta", "6 · Centro en la basta"
)

@Composable
fun SketchScreen(store: AppStore, onCancel: () -> Unit, onCreated: (PatternPiece) -> Unit) {
    val ctx = LocalContext.current
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    val image: ImageBitmap? = remember(bitmap) { bitmap?.asImageBitmap() }
    var mode by remember { mutableStateOf(0) }
    val stroke = remember { mutableStateListOf<Offset>() }
    val taps = remember { mutableStateListOf<Offset>() }
    val refPts = remember { mutableStateListOf<Offset>() }
    var contour by remember { mutableStateOf<List<Pt>>(emptyList()) }
    var crop by remember { mutableStateOf<FloatArray?>(null) }
    var cropMode by remember { mutableStateOf(false) }
    var threshold by remember { mutableStateOf(40) }
    var detail by remember { mutableStateOf(2.0) }
    var half by remember { mutableStateOf(0) }
    var calMode by remember { mutableStateOf(0) }
    var gradeOn by remember { mutableStateOf(false) }
    var baseSize by remember { mutableStateOf(store.size) }
    var wKey by remember { mutableStateOf(MeasureKey.CHEST) }
    var lKey by remember { mutableStateOf(MeasureKey.FRONT_LENGTH) }
    var busy by remember { mutableStateOf(false) }
    var realCm by remember { mutableStateOf(45.0) }
    var name by remember { mutableStateOf("Molde de foto") }
    var msg by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val bm = loadBitmap(ctx, uri, 1400)
            if (bm == null) {
                msg = "No se pudo abrir la imagen."
            } else {
                bitmap = bm
                contour = emptyList()
                refPts.clear()
                msg = "Foto cargada. Toca “Detectar contorno”."
            }
        }
    }
    val pointColor = MaterialTheme.colorScheme.primary
    val inkColor = MaterialTheme.colorScheme.onSurface
    val bg = MaterialTheme.colorScheme.surface

    fun runTrace(resetThr: Boolean) {
        val bmp = bitmap
        if (bmp == null) {
            msg = "Primero importa una foto."
            return
        }
        if (busy) return
        busy = true
        msg = "Detectando contorno…"
        val thrIn = if (resetThr) -1 else threshold
        val epsIn = detail
        val cr = crop
        Thread {
            try {
                var src: Bitmap = bmp
                var offX = 0.0
                var offY = 0.0
                if (cr != null) {
                    val cx0 = Math.max(0, Math.min(cr[0], cr[2]).toInt())
                    val cy0 = Math.max(0, Math.min(cr[1], cr[3]).toInt())
                    val cx1 = Math.min(bmp.width, Math.max(cr[0], cr[2]).toInt())
                    val cy1 = Math.min(bmp.height, Math.max(cr[1], cr[3]).toInt())
                    if (cx1 - cx0 >= 32 && cy1 - cy0 >= 32) {
                        src = Bitmap.createBitmap(bmp, cx0, cy0, cx1 - cx0, cy1 - cy0)
                        offX = cx0.toDouble()
                        offY = cy0.toDouble()
                    }
                }
                val maxD = 640.0
                val sc = Math.min(1.0, maxD / Math.max(src.width, src.height).toDouble())
                val ww = Math.max(16, (src.width * sc).toInt())
                val wh = Math.max(16, (src.height * sc).toInt())
                val small = Bitmap.createScaledBitmap(src, ww, wh, true)
                val px = IntArray(ww * wh)
                small.getPixels(px, 0, ww, 0, 0, ww, wh)
                val thr = if (thrIn < 0) PhotoTrace.suggestThreshold(px, ww, wh) else thrIn
                val r = PhotoTrace.trace(px, ww, wh, thr, epsIn, 90)
                if (r.error.isNotEmpty()) {
                    msg = r.error
                    contour = emptyList()
                } else {
                    val kx = src.width.toDouble() / ww.toDouble()
                    val ky = src.height.toDouble() / wh.toDouble()
                    val out = ArrayList<Pt>()
                    for (i in r.x.indices) out.add(Pt(r.x[i] * kx + offX, r.y[i] * ky + offY))
                    contour = out
                    threshold = thr
                    msg = "Contorno detectado: " + out.size + " puntos. Ajusta la sensibilidad si no coincide."
                }
            } catch (e: Throwable) {
                msg = "Error al detectar: " + (e.message ?: e.toString())
            }
            busy = false
        }.start()
    }

    fun buildAuto(): Pair<PatternPiece?, String> {
        val c = contour
        if (c.size < 3) return Pair(null, "Primero detecta el contorno.")
        val b = Geo.bounds(c)
        var mmPerPx = 0.0
        if (calMode == 0) {
            mmPerPx = realCm * 10.0 / (b.w + 1.0)
        } else if (calMode == 1) {
            mmPerPx = realCm * 10.0 / (b.h + 1.0)
        } else {
            if (refPts.size < 2) return Pair(null, "Toca 2 puntos de referencia en la foto (ej. los extremos de una regla).")
            val dx = (refPts[0].x - refPts[1].x).toDouble()
            val dy = (refPts[0].y - refPts[1].y).toDouble()
            val d = Math.sqrt(dx * dx + dy * dy)
            if (d < 5.0) return Pair(null, "Los 2 puntos de referencia están muy juntos.")
            mmPerPx = realCm * 10.0 / d
        }
        val cx = (b.minX + b.maxX) / 2.0
        var pts: List<Pt> = c
        var foldX = Double.NaN
        if (half != 0) {
            val src: List<Pt> = if (half == 2) c.map { Pt(2.0 * cx - it.x, it.y) } else c
            pts = clipRight(src, cx)
            if (pts.size < 3) return Pair(null, "No se pudo partir el contorno por la mitad.")
            foldX = cx
        }
        val bb = Geo.bounds(pts)
        val mm = pts.map { Pt((it.x - bb.minX) * mmPerPx, (it.y - bb.minY) * mmPerPx) }
        val fx = if (foldX.isNaN()) Double.NaN else (foldX - bb.minX) * mmPerPx
        val p = PieceOps.fromContour("custom_" + System.currentTimeMillis(), name, mm, 40.0, fx)
        return Pair(p.copy(sizeLabel = "Propio", group = "Propios"), "")
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .pointerInput(mode, bitmap, cropMode) {
                    if (mode == 1) {
                        detectTapGestures { off ->
                            if (taps.size < 6) taps.add(off)
                        }
                    } else if (mode == 2) {
                        detectDragGestures(
                            onDragStart = { off -> stroke.add(off) },
                            onDrag = { change, _ ->
                                change.consume()
                                stroke.add(change.position)
                            }
                        )
                    } else if (cropMode) {
                        var start = Offset.Zero
                        detectDragGestures(
                            onDragStart = { off ->
                                val bm = bitmap
                                if (bm != null) {
                                    val f0 = fitOf(size.width.toFloat(), size.height.toFloat(), bm.width, bm.height)
                                    start = Offset((off.x - f0[1]) / f0[0], (off.y - f0[2]) / f0[0])
                                    crop = floatArrayOf(start.x, start.y, start.x, start.y)
                                    contour = emptyList()
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val bm = bitmap
                                if (bm != null) {
                                    val f0 = fitOf(size.width.toFloat(), size.height.toFloat(), bm.width, bm.height)
                                    crop = floatArrayOf(
                                        start.x, start.y,
                                        (change.position.x - f0[1]) / f0[0], (change.position.y - f0[2]) / f0[0]
                                    )
                                }
                            }
                        )
                    } else {
                        detectTapGestures { off ->
                            val bm = bitmap
                            if (bm != null && calMode == 2 && refPts.size < 2) {
                                val f = fitOf(size.width.toFloat(), size.height.toFloat(), bm.width, bm.height)
                                refPts.add(Offset((off.x - f[1]) / f[0], (off.y - f[2]) / f[0]))
                            }
                        }
                    }
                }
        ) {
            drawRect(bg)
            val img = image
            var f = floatArrayOf(1f, 0f, 0f)
            if (img != null) {
                f = fitOf(size.width, size.height, img.width, img.height)
                val w = (img.width * f[0]).toInt()
                val h = (img.height * f[0]).toInt()
                drawImage(img, dstOffset = IntOffset(f[1].toInt(), f[2].toInt()), dstSize = IntSize(w, h), alpha = 0.8f)
            } else {
                label("Importa una foto de la prenda o del molde", size.width / 2f, size.height / 2f, inkColor.copy(alpha = 0.5f), 30f, true)
            }
            if (mode == 0 && img != null) {
                val crr = crop
                if (crr != null) {
                    val rx0 = f[1] + Math.min(crr[0], crr[2]) * f[0]
                    val ry0 = f[2] + Math.min(crr[1], crr[3]) * f[0]
                    val rx1 = f[1] + Math.max(crr[0], crr[2]) * f[0]
                    val ry1 = f[2] + Math.max(crr[1], crr[3]) * f[0]
                    drawRect(
                        Color(0xFFFACC15), topLeft = Offset(rx0, ry0), size = Size(rx1 - rx0, ry1 - ry0),
                        style = Stroke(width = 4f)
                    )
                }
                val c = contour
                if (c.size > 2) {
                    val path = Path()
                    for (i in c.indices) {
                        val o = Offset(f[1] + c[i].x.toFloat() * f[0], f[2] + c[i].y.toFloat() * f[0])
                        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                    }
                    path.close()
                    drawPath(path, Color(0xFF22C55E).copy(alpha = 0.18f))
                    drawPath(path, Color(0xFF22C55E), style = Stroke(width = 4f))
                    if (half != 0) {
                        val b = Geo.bounds(c)
                        val cxs = f[1] + ((b.minX + b.maxX) / 2.0).toFloat() * f[0]
                        drawLine(Color(0xFFE0B64A), Offset(cxs, f[2] + b.minY.toFloat() * f[0]), Offset(cxs, f[2] + b.maxY.toFloat() * f[0]), strokeWidth = 4f)
                    }
                }
                for (i in refPts.indices) {
                    val o = Offset(f[1] + refPts[i].x * f[0], f[2] + refPts[i].y * f[0])
                    drawCircle(Color(0xFFE53935), radius = 12f, center = o)
                    label("R" + (i + 1), o.x + 16f, o.y - 12f, inkColor, 28f, false)
                }
                if (refPts.size == 2) {
                    val o1 = Offset(f[1] + refPts[0].x * f[0], f[2] + refPts[0].y * f[0])
                    val o2 = Offset(f[1] + refPts[1].x * f[0], f[2] + refPts[1].y * f[0])
                    drawLine(Color(0xFFE53935), o1, o2, strokeWidth = 3f)
                }
            }
            if (mode == 2 && stroke.size > 1) {
                val p = Path()
                p.moveTo(stroke[0].x, stroke[0].y)
                for (i in 1 until stroke.size) p.lineTo(stroke[i].x, stroke[i].y)
                drawPath(p, pointColor, style = Stroke(width = 5f))
            }
            if (mode == 1) {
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
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState())
                .padding(10.dp)
        ) {
            ChipRow {
                Chip("Auto: detectar contorno", mode == 0) { mode = 0 }
                Chip("Prenda guiada (6 puntos)", mode == 1) { mode = 1 }
                Chip("Contorno libre", mode == 2) { mode = 2 }
            }
            if (mode == 0) {
                Text(
                    "Foto de la prenda (o del molde) sobre un fondo liso. La app detecta el borde, tú indicas una medida real y se escala a tamaño natural.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ChipRow {
                    GhostButton("📷 Importar foto", { picker.launch("image/*") })
                    SpacerW(8)
                    PrimaryButton(if (busy) "Detectando…" else "🔍 Detectar contorno", {
                        cropMode = false
                        runTrace(true)
                    })
                }
                ChipRow {
                    GhostButton(if (cropMode) "✔ Listo (recorte marcado)" else "✂ Recortar: arrastra un cuadro sobre la prenda", {
                        cropMode = !cropMode
                        if (cropMode) msg = "Arrastra el dedo sobre la foto para encerrar solo la prenda."
                    })
                    SpacerW(8)
                    GhostButton("Quitar recorte", {
                        crop = null
                        cropMode = false
                    })
                }
                Text(
                    "Consejo: si la foto es una captura de pantalla (con barras negras, letras o botones) o tiene mucho fondo, recorta solo la prenda antes de detectar. Funciona mejor con fondo liso o con degradado suave.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Sensibilidad del borde: " + threshold, fontSize = 12.sp)
                Slider(
                    value = threshold.toFloat(),
                    onValueChange = { threshold = it.toInt() },
                    onValueChangeFinished = { runTrace(false) },
                    valueRange = 10f..200f
                )
                Text("Detalle del contorno: " + fmtNum(detail), fontSize = 12.sp)
                Slider(
                    value = detail.toFloat(),
                    onValueChange = { detail = it.toDouble() },
                    onValueChangeFinished = { runTrace(false) },
                    valueRange = 0.8f..8f
                )
                Text("Qué se ve en la foto", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                ChipRow {
                    Chip("Pieza completa", half == 0) { half = 0 }
                    Chip("Mitad derecha (al doblez)", half == 1) { half = 1 }
                    Chip("Mitad izquierda (al doblez)", half == 2) { half = 2 }
                }
                Text("Cómo escalar", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                ChipRow {
                    Chip("Conozco el ancho", calMode == 0) { calMode = 0 }
                    Chip("Conozco el alto", calMode == 1) { calMode = 1 }
                    Chip("Regla en la foto", calMode == 2) {
                        calMode = 2
                        refPts.clear()
                    }
                }
                if (calMode == 2) {
                    Text(
                        "Toca 2 puntos sobre la foto (extremos de una regla o de una hoja A4) e indica su distancia real. Puntos marcados: " + refPts.size + "/2",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text("Nombre", fontSize = 11.sp) }, modifier = Modifier.weight(1f)
                    )
                    SpacerW(8)
                    NumField(
                        realCm, "auto" + calMode,
                        if (calMode == 0) "Ancho real total (cm)" else if (calMode == 1) "Alto real total (cm)" else "Distancia real (cm)",
                        { if (it > 0.5) realCm = it }, Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = gradeOn, onCheckedChange = { gradeOn = it })
                    Text("  Generar también las demás tallas", fontSize = 12.sp)
                }
                if (gradeOn) {
                    Text("Esta foto es de la talla:", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    ChipRow { for (sz in store.table().sizes) Chip(sz, baseSize == sz) { baseSize = sz } }
                    Text("El ancho crece según:", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    ChipRow { for (k in Grading.widthKeys) Chip(k.label, wKey == k) { wKey = k } }
                    Text("El largo crece según:", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    ChipRow { for (k in Grading.lengthKeys) Chip(k.label, lKey == k) { lKey = k } }
                }
            } else if (mode == 1) {
                val next = if (taps.size < 6) "Toca: " + guidedNames[taps.size] else "Listo: 6 puntos marcados"
                Text(next, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Text(
                    "Calca el delantero de una prenda de frente (mitad derecha o izquierda).",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ChipRow {
                    GhostButton("📷 Importar foto", { picker.launch("image/*") })
                    SpacerW(8)
                    GhostButton("Borrar", {
                        taps.clear()
                        msg = ""
                    })
                    SpacerW(8)
                    GhostButton("Quitar último", { if (taps.isNotEmpty()) taps.removeAt(taps.size - 1) })
                }
                Row {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text("Nombre", fontSize = 11.sp) }, modifier = Modifier.weight(1f)
                    )
                    SpacerW(8)
                    NumField(realCm, "g1", "Alto real cuello→basta (cm)", { realCm = it }, Modifier.weight(1f))
                }
            } else {
                Text(
                    "Dibuja con el dedo el contorno cerrado de la pieza sobre la foto.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ChipRow {
                    GhostButton("📷 Importar foto", { picker.launch("image/*") })
                    SpacerW(8)
                    GhostButton("Borrar", {
                        stroke.clear()
                        msg = ""
                    })
                }
                Row {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, singleLine = true,
                        label = { Text("Nombre", fontSize = 11.sp) }, modifier = Modifier.weight(1f)
                    )
                    SpacerW(8)
                    NumField(realCm, "g2", "Ancho real (cm)", { realCm = it }, Modifier.weight(1f))
                }
            }
            if (msg.isNotEmpty()) Text(msg, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            SpacerH(6)
            Row {
                PrimaryButton("Generar molde editable", {
                    val res = if (mode == 0) buildAuto()
                    else if (mode == 1) buildGuided(taps.toList(), realCm * 10.0, name)
                    else buildFree(stroke.toList(), realCm * 10.0, name)
                    val piece = res.first
                    if (piece == null) {
                        msg = res.second
                    } else if (mode == 0 && gradeOn) {
                        val list = Grading.gradeAll(store.table(), piece, baseSize, wKey, lKey, System.currentTimeMillis())
                        for (q in list) store.addCustom(q)
                        store.includeCustom = true
                        store.save()
                        val open = list.firstOrNull { it.sizeLabel == baseSize } ?: piece
                        onCreated(open)
                    } else {
                        store.addCustom(piece)
                        onCreated(piece)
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
