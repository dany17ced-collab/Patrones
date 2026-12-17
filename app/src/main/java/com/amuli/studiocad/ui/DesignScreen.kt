package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.Grading
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.cad.PieceOps
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.export.SizePalette
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.model.MeasureKey
import com.amuli.studiocad.parametric.B
import com.amuli.studiocad.parametric.CollarStyle
import com.amuli.studiocad.parametric.CuffStyle
import com.amuli.studiocad.parametric.GarmentConfig
import com.amuli.studiocad.parametric.GarmentGroup
import com.amuli.studiocad.parametric.HemStyle
import com.amuli.studiocad.parametric.HoodStyle
import com.amuli.studiocad.parametric.LegStyle
import com.amuli.studiocad.parametric.PlacketStyle
import com.amuli.studiocad.parametric.PocketStyle
import com.amuli.studiocad.parametric.Presets
import com.amuli.studiocad.parametric.Season
import com.amuli.studiocad.parametric.SleeveStyle
import com.amuli.studiocad.parametric.WaistStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun PiecePreview(piece: PatternPiece, color: Color, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = modifier) {
        try {
            drawPiecePreview(piece, color, line)
        } catch (e: Throwable) {
            // una pieza defectuosa no debe cerrar la app
        }
    }
}

private fun DrawScope.drawPiecePreview(piece: PatternPiece, color: Color, line: Color) {
    val cut = piece.cutPolygon(true, 14)
    val sew = piece.sewPolygon(true, 14)
    if (cut.size < 3 || sew.size < 3) return
    val b = Geo.bounds(cut)
    val w = size.width.toDouble(); val h = size.height.toDouble()
    val s = min((w - 26.0) / max1(b.w), (h - 28.0) / max1(b.h))
    val ox = (w - b.w * s) / 2.0 - b.minX * s
    val oy = (h - b.h * s) / 2.0 - b.minY * s
    fun map(q: Pt) = Offset((q.x * s + ox).toFloat(), (q.y * s + oy).toFloat())
    val cp = Path()
    cut.forEachIndexed { i, q -> val o = map(q); if (i == 0) cp.moveTo(o.x, o.y) else cp.lineTo(o.x, o.y) }
    cp.close()
    val bounds = cp.getBounds()
    drawPath(cp, Brush.verticalGradient(listOf(Color(0xFFF1E7D5), color.copy(alpha = 0.72f), color.copy(alpha = 0.88f)), bounds.top, bounds.bottom))
    clipPath(cp) {
        var x = bounds.left
        while (x < bounds.right) {
            drawLine(Color.Black.copy(alpha = 0.055f), Offset(x, bounds.top), Offset(x, bounds.bottom), strokeWidth = 0.55f)
            x += 5f
        }
        var y = bounds.top
        while (y < bounds.bottom) {
            drawLine(Color.White.copy(alpha = 0.10f), Offset(bounds.left, y), Offset(bounds.right, y), strokeWidth = 0.45f)
            y += 5f
        }
    }
    drawPath(cp, Color(0xFF5C7484), style = Stroke(width = 1.35f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 3.5f), 0f)))
    val sp = Path()
    sew.forEachIndexed { i, q -> val o = map(q); if (i == 0) sp.moveTo(o.x, o.y) else sp.lineTo(o.x, o.y) }
    sp.close()
    drawPath(sp, Color(0xFFB66A32), style = Stroke(width = 1.45f))
    // Piquetes y marcas de montaje.
    for (nt in piece.notches) {
        val q = map(piece.notchPoint(nt))
        drawCircle(Color(0xFFE05C4B), 2.2f, q)
        drawLine(Color(0xFFE05C4B), Offset(q.x - 3f, q.y - 4f), Offset(q.x + 3f, q.y + 4f), strokeWidth = 1.25f)
    }
    for (mark in piece.marks) drawCircle(Color(0xFFCE8C42), 2.5f, map(Pt(mark.x, mark.y)))
    val g = piece.grain
    val ga = map(Pt(g.x1, g.y1)); val gb = map(Pt(g.x2, g.y2))
    drawLine(Color(0xFF397FB5), ga, gb, strokeWidth = 1.5f)
    val dx = gb.x - ga.x; val dy = gb.y - ga.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val ux = dx / len; val uy = dy / len; val nx = -uy; val ny = ux
    drawLine(Color(0xFF397FB5), gb, Offset(gb.x - ux * 6f + nx * 3f, gb.y - uy * 6f + ny * 3f), strokeWidth = 1.4f)
    drawLine(Color(0xFF397FB5), gb, Offset(gb.x - ux * 6f - nx * 3f, gb.y - uy * 6f - ny * 3f), strokeWidth = 1.4f)
}

private fun makeBasic(kind: Int, w: Double, h: Double): PatternPiece {
    val stamp = System.currentTimeMillis()
    val id = "custom_" + stamp
    val name = if (kind == 0) "Rectángulo" else if (kind == 1) "Trapecio" else "Óvalo"
    val piece: PatternPiece = if (kind == 0) {
        B.rect(id, name, w, h, 10.0, 1, "Propios")
    } else if (kind == 1) {
        PieceOps.fromPoints(id, name, listOf(Pt(w * 0.15, 0.0), Pt(w * 0.85, 0.0), Pt(w, h), Pt(0.0, h)), false)
    } else {
        val pts = ArrayList<Pt>()
        for (i in 0 until 24) {
            val a = 2.0 * PI * i / 24.0
            pts.add(Pt(w / 2.0 + w / 2.0 * cos(a), h / 2.0 + h / 2.0 * sin(a)))
        }
        PieceOps.fromPoints(id, name, pts, true)
    }
    return piece.copy(sizeLabel = "Propio", group = "Propios")
}

@Composable
private fun BasicPieceDialog(onCreate: (PatternPiece) -> Unit, onDismiss: () -> Unit) {
    var kind by remember { mutableStateOf(0) }
    var w by remember { mutableStateOf(200.0) }
    var h by remember { mutableStateOf(150.0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva pieza básica") },
        text = {
            Column {
                ChipRow {
                    Chip("Rectángulo", kind == 0) { kind = 0 }
                    Chip("Trapecio", kind == 1) { kind = 1 }
                    Chip("Óvalo", kind == 2) { kind = 2 }
                }
                Row {
                    NumField(w / 10.0, "bw", "Ancho (cm)", { if (it > 0.5) w = it * 10.0 }, Modifier.weight(1f))
                    SpacerW(6)
                    NumField(h / 10.0, "bh", "Alto (cm)", { if (it > 0.5) h = it * 10.0 }, Modifier.weight(1f))
                }
                Text(
                    "Sirve para bolsillos, puños, cinturas, forros, tiras o cualquier pieza simple. Luego puedes editar sus nodos.",
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(makeBasic(kind, w, h)) }) { Text("Crear") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun GradeDialog(store: AppStore, piece: PatternPiece, onDismiss: () -> Unit) {
    val table = store.table()
    var baseSize by remember { mutableStateOf(if (table.sizes.contains(piece.sizeLabel)) piece.sizeLabel else store.size) }
    var wKey by remember { mutableStateOf(MeasureKey.CHEST) }
    var lKey by remember { mutableStateOf(MeasureKey.FRONT_LENGTH) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escalar a todas las tallas") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()).heightIn(max = 400.dp)) {
                Text("Este molde corresponde a la talla:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (sz in table.sizes) Chip(sz, baseSize == sz) { baseSize = sz } }
                Text("El ANCHO de la pieza crece según:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (k in Grading.widthKeys) Chip(k.label, wKey == k) { wKey = k } }
                Text("El LARGO de la pieza crece según:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (k in Grading.lengthKeys) Chip(k.label, lKey == k) { lKey = k } }
                Text(
                    "Ejemplo: cuerpo de polo = pecho y largo de talle; manga = brazo y largo de manga; pantalón = cadera y largo de pantalón. Se crea una copia por talla y la mesa de acomodo usa la cantidad de cada talla.",
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val list = Grading.gradeAll(table, piece, baseSize, wKey, lKey, System.currentTimeMillis())
                store.removeCustom(piece.id)
                for (q in list) store.addCustom(q)
                store.includeCustom = true
                store.save()
                onDismiss()
            }) { Text("Generar tallas") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun max1(v: Double): Double = if (v < 1.0) 1.0 else v

@Composable
fun DesignScreen(store: AppStore, openEditor: (PatternPiece) -> Unit, openSketch: () -> Unit, openMeasures: () -> Unit = {}) {
    var season by remember { mutableStateOf<Season?>(null) }
    var group by remember { mutableStateOf<GarmentGroup?>(null) }
    val g = store.garment
    val cm = store.unitCm
    var showBasic by remember { mutableStateOf(false) }
    var gradePiece by remember { mutableStateOf<PatternPiece?>(null) }
    var gradeKey by remember { mutableStateOf("") }
    val built = remember(store.garment, store.table(), store.size, store.fabric(), store.overrides.toMap()) {
        try {
            Pair(store.piecesFor(store.size), "")
        } catch (e: Throwable) {
            Pair(emptyList<PatternPiece>(), e.toString())
        }
    }
    val pieces: List<PatternPiece> = built.first
    val gk = if (gradeKey.isEmpty() && pieces.isNotEmpty()) pieces[0].id.substringAfter("|") else gradeKey
    val gradeRows = remember(store.garment, store.table(), store.fabric(), gk, cm) {
        val out = ArrayList<String>()
        try {
            for (sz in store.table().sizes) {
                for (q in store.piecesFor(sz)) {
                    if (q.id.substringAfter("|") == gk) {
                        val bb = q.bounds()
                        out.add("Talla " + sz + ": " + fmtLen(if (q.onFold) bb.w * 2.0 else bb.w, cm) + " × " + fmtLen(bb.h, cm) + " " + unitName(cm))
                    }
                }
            }
        } catch (e: Throwable) {
            out.add("No se pudo calcular: " + e.toString())
        }
        out
    }

    fun upd(n: GarmentConfig) {
        store.updateGarment(n)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        SectionCard("Catálogo de prendas · diseño y patronaje") {
            Text("Selecciona una base de prenda. Las medidas, el tejido y la talla seleccionada alimentan la generación paramétrica de sus piezas.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChipRow {
                PrimaryButton("📐 Medidas y escalas", { openMeasures() })
                SpacerW(6)
                GhostButton("Guardar proyecto", { store.save() })
            }
            ChipRow {
                Chip("Todas", season == null) { season = null }
                for (s in Season.values()) Chip(s.label, season == s) { season = s }
            }
            ChipRow {
                Chip("Todos", group == null) { group = null }
                for (gr in GarmentGroup.values()) Chip(gr.label, group == gr) { group = gr }
            }
            val seasonF = season
            val groupF = group
            val shown = Presets.all.filter {
                (seasonF == null || it.seasons.contains(seasonF)) && (groupF == null || it.group == groupF)
            }
            for (p in shown) {
                val sel = p.id == g.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
                        .clickable { store.updateGarment(p) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        p.name, fontSize = 14.sp, modifier = Modifier.weight(1f),
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                    )
                    Text(p.group.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        SectionCard("Combinación modular · " + g.name) {
            if (g.isTop) {
                val t = g.top
                Text("Cuerpo y mangas", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (s in SleeveStyle.values()) Chip(s.label, t.sleeve == s) { upd(g.copy(top = t.copy(sleeve = s))) } }
                Text("Puño de manga", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (s in CuffStyle.values()) Chip(s.label, t.cuff == s) { upd(g.copy(top = t.copy(cuff = s))) } }
                Text("Cuello", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (s in CollarStyle.values()) Chip(s.label, t.collar == s) { upd(g.copy(top = t.copy(collar = s))) } }
                Text("Pechera y cierres", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (s in PlacketStyle.values()) Chip(s.label, t.placket == s) { upd(g.copy(top = t.copy(placket = s))) } }
                Text("Basta", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (s in HemStyle.values()) Chip(s.label, t.hem == s) { upd(g.copy(top = t.copy(hem = s))) } }
                Text("Capucha", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (s in HoodStyle.values()) Chip(s.label, t.hood == s) { upd(g.copy(top = t.copy(hood = s))) } }
                Text("Bolsillos (puedes activar varios)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow {
                    for (s in PocketStyle.values().filter { it != PocketStyle.SIDE_DIAGONAL }) {
                        val on = t.pockets.contains(s)
                        Chip(s.label, on) {
                            val np = if (on) t.pockets.filter { it != s } else t.pockets + s
                            upd(g.copy(top = t.copy(pockets = np)))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumField(
                        t.easeBase / 10.0, g.id + "e", "Holgura pecho (cm)",
                        { upd(g.copy(top = t.copy(easeBase = it * 10.0))) }, Modifier.weight(1f)
                    )
                    SpacerW(8)
                    NumField(
                        t.lengthFactor, g.id + "l", "Factor de largo",
                        { upd(g.copy(top = t.copy(lengthFactor = it))) }, Modifier.weight(1f)
                    )
                }
            } else {
                val b = g.bottom
                Text("Tipo de pierna", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (s in LegStyle.values()) Chip(s.label, b.leg == s) { upd(g.copy(bottom = b.copy(leg = s))) } }
                Text("Pretina", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow { for (s in WaistStyle.values()) Chip(s.label, b.waist == s) { upd(g.copy(bottom = b.copy(waist = s))) } }
                Text("Bolsillos", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow {
                    for (s in PocketStyle.values()) {
                        val on = b.pockets.contains(s)
                        Chip(s.label, on) {
                            val np = if (on) b.pockets.filter { it != s } else b.pockets + s
                            upd(g.copy(bottom = b.copy(pockets = np)))
                        }
                    }
                }
                NumField(
                    b.easeHip / 10.0, g.id + "h", "Holgura cadera (cm)",
                    { upd(g.copy(bottom = b.copy(easeHip = it * 10.0))) }, Modifier.fillMaxWidth()
                )
            }
            Text(
                "Cada módulo genera sus piezas (cuello, pechera, puños, bolsillos, capucha...) y se combinan libremente.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Piezas de la talla " + store.size + " · " + store.fabric().name) {
            ChipRow { for (s in store.table().sizes) Chip(s, s == store.size) { store.updateSize(s) } }
            Text(
                "Toca una pieza para editar nodos, curvas, piquetes, hilo, marcas y márgenes. ✎ = pieza editada.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SpacerH(6)
            if (built.second.isNotEmpty()) {
                Text(
                    "No se pudieron generar las piezas: " + built.second,
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.error
                )
            }
            val col = Color(SizePalette.argb(store.size).toLong() and 0xFFFFFFFFL)
            for (row in pieces.chunked(2)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (p in row) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { openEditor(p) }
                                .padding(6.dp)
                        ) {
                            PiecePreview(p, col, Modifier.fillMaxWidth().height(120.dp))
                            val bb = p.bounds()
                            val wTxt = fmtLen(if (p.onFold) bb.w * 2.0 else bb.w, cm)
                            val hTxt = fmtLen(bb.h, cm)
                            val edited = if (store.overrides.containsKey(p.id)) " ✎" else ""
                            Text(p.name + edited, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "x" + p.cutQty + " · " + wTxt + "×" + hTxt + " " + unitName(cm) + (if (p.onFold) " · al doblez" else ""),
                                fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (row.size == 1) Column(modifier = Modifier.weight(1f)) { }
                }
            }
            SpacerH(8)
            ChipRow {
                PrimaryButton("📷 Crear desde foto / boceto", { openSketch() })
                SpacerW(8)
                GhostButton("＋ Pieza básica", { showBasic = true })
                SpacerW(8)
                GhostButton("Restablecer ediciones", { store.clearOverrides() })
            }
        }

        SectionCard("Gradación: medidas de una pieza en todas las tallas") {
            ChipRow {
                for (p in pieces) {
                    val key = p.id.substringAfter("|")
                    Chip(p.name, gk == key) { gradeKey = key }
                }
            }
            for (line in gradeRows) Text(line, fontSize = 12.sp)
            Text(
                "Medidas del contorno de costura (sin margen). Las piezas con doblez se muestran enteras.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (store.customPieces.isNotEmpty()) {
            SectionCard("Mis moldes propios (foto / boceto / guardados)") {
                for (p in store.customPieces.toList()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PiecePreview(p, MaterialTheme.colorScheme.tertiary, Modifier.height(60.dp).weight(0.5f))
                        val tag = if (p.sizeLabel.isNotEmpty()) " · T" + p.sizeLabel else ""
                        Text(p.name + tag + " x" + p.cutQty, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                    }
                    ChipRow {
                        GhostButton("Editar", { openEditor(p) })
                        SpacerW(4)
                        GhostButton("📐 Escalar a tallas", { gradePiece = p })
                        SpacerW(4)
                        GhostButton("Duplicar", {
                            store.addCustom(p.copy(id = "custom_" + System.currentTimeMillis(), name = p.name + " (copia)"))
                        })
                        SpacerW(4)
                        GhostButton("Borrar", { store.removeCustom(p.id) })
                    }
                }
            }
        }
    }

    if (showBasic) {
        BasicPieceDialog(
            onCreate = { np ->
                showBasic = false
                store.addCustom(np)
                openEditor(np)
            },
            onDismiss = { showBasic = false }
        )
    }
    val gp = gradePiece
    if (gp != null) {
        GradeDialog(store, gp) { gradePiece = null }
    }
}
