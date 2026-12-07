package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.export.Exporter
import com.amuli.studiocad.export.Paper
import com.amuli.studiocad.export.SizePalette
import com.amuli.studiocad.mannequin.label
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.nesting.CutItem
import com.amuli.studiocad.nesting.NestConfig
import com.amuli.studiocad.nesting.Nester
import com.amuli.studiocad.nesting.Placement
import java.io.File
import java.util.Locale
import kotlin.math.min

class NestView {
    var placements by mutableStateOf<List<Placement>>(emptyList())
    var unplaced by mutableStateOf(0)
    var overlaps by mutableStateOf<Set<Int>>(emptySet())
    var selected by mutableStateOf(-1)
    var scale by mutableStateOf(0f)
    var ox by mutableStateOf(0f)
    var oy by mutableStateOf(0f)
    var cw = 0f
    var ch = 0f
    var dragMode = 0
    var cfg: NestConfig = NestConfig(1500.0, 10.0, 6.0, false)

    fun fit() {
        val gs = Nester.geoms(placements, cfg)
        val m = Nester.metrics(gs, cfg, unplaced)
        val w = if (cfg.folded) cfg.fabricW / 2.0 else cfg.fabricW
        val l = if (m.lengthMm < 500.0) 500.0 else m.lengthMm
        if (cw <= 0f || ch <= 0f) return
        val s = min(cw / (w.toFloat() + 40f), ch / (l.toFloat() + 40f))
        scale = s
        ox = (cw - w.toFloat() * s) / 2f
        oy = 10f
    }

    fun refreshOverlaps() {
        overlaps = Nester.overlapping(Nester.geoms(placements, cfg))
    }
}

@Composable
fun NestingScreen(store: AppStore) {
    val ctx = LocalContext.current
    val nv = remember { NestView() }
    var status by remember { mutableStateOf("") }
    var exported by remember { mutableStateOf<File?>(null) }
    var paper by remember { mutableStateOf(Paper.A4) }
    var showSettings by remember { mutableStateOf(true) }
    val cfg = NestConfig(store.fabricW, store.margin, store.gap, store.folded)
    nv.cfg = cfg
    val geoms = remember(nv.placements, cfg) { Nester.geoms(nv.placements, cfg) }
    val metrics = remember(geoms, cfg, nv.unplaced) { Nester.metrics(geoms, cfg, nv.unplaced) }
    val table = store.table()
    val inkColor = MaterialTheme.colorScheme.onSurface
    val fabricBg = MaterialTheme.colorScheme.surfaceVariant
    val canvasBg = MaterialTheme.colorScheme.background

    LaunchedEffect(Unit) {
        var any = false
        for (s in table.sizes) if (store.qty(s) > 0) any = true
        if (!any) store.setQty(store.size, 1)
    }

    fun buildItems(): List<CutItem> {
        val items = ArrayList<CutItem>()
        for (s in store.table().sizes) {
            val q = store.qty(s)
            if (q > 0) for (p in store.piecesFor(s)) items.add(CutItem(p, p.cutQty * q))
        }
        if (store.includeCustom) {
            for (p in store.customPieces) items.add(CutItem(p.copy(sizeLabel = "Propio"), p.cutQty))
        }
        return items
    }

    fun runNest() {
        val items = buildItems()
        if (items.isEmpty()) {
            status = "Define la curva de corte (cantidades por talla)."
            return
        }
        val res = Nester.nest(items, cfg)
        nv.placements = res.first
        nv.unplaced = res.second
        nv.overlaps = emptySet()
        nv.selected = -1
        nv.fit()
        status = "Acomodo listo: " + res.first.size + " piezas."
    }

    fun runExport(kind: String) {
        if (nv.placements.isEmpty()) {
            status = "Primero acomoda las piezas."
            return
        }
        val gs = Nester.geoms(nv.placements, cfg)
        val m = Nester.metrics(gs, cfg, nv.unplaced)
        val title = store.garment.id + "_" + String.format(Locale.US, "%.2fm", m.lengthMm / 1000.0)
        status = "Exportando…"
        Thread {
            try {
                val f: File = when (kind) {
                    "roll" -> Exporter.pdfRoll(ctx, gs, cfg, m.lengthMm, title)
                    "mosaic" -> Exporter.pdfMosaic(ctx, gs, cfg, m.lengthMm, title, paper)
                    "svg" -> Exporter.svg(ctx, gs, cfg, m.lengthMm, title)
                    else -> Exporter.dxf(ctx, gs, cfg, m.lengthMm, title)
                }
                status = "Archivo listo: " + f.name
                exported = f
            } catch (e: Exception) {
                status = "Error al exportar: " + e.message
            }
        }.start()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        SectionCard("Mesa de acomodo · " + store.garment.name) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Ajustes de tela y curva de corte", fontSize = 12.sp, modifier = Modifier.weight(1f))
                GhostButton(if (showSettings) "Ocultar" else "Mostrar", { showSettings = !showSettings })
            }
            if (showSettings) {
                Text("Ancho útil de tela", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow {
                    for (w in listOf(1500.0, 1600.0, 1800.0)) {
                        Chip(fmtNum(w / 1000.0) + " m", store.fabricW == w) {
                            store.fabricW = w
                            store.save()
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumField(store.fabricW / 10.0, listOf(1500.0, 1600.0, 1800.0).firstOrNull { it == store.fabricW } ?: -1.0, "Ancho (cm)", {
                        if (it > 20.0) {
                            store.fabricW = it * 10.0
                            store.save()
                        }
                    }, Modifier.weight(1f))
                    SpacerW(6)
                    NumField(store.margin, "m", "Margen (mm)", {
                        store.margin = it.coerceIn(0.0, 100.0)
                        store.save()
                    }, Modifier.weight(1f))
                    SpacerW(6)
                    NumField(store.gap, "g", "Separación (mm)", {
                        store.gap = it.coerceIn(0.0, 100.0)
                        store.save()
                    }, Modifier.weight(1f))
                }
                ChipRow {
                    Chip("Tela abierta", !store.folded) {
                        store.folded = false
                        store.save()
                    }
                    Chip("Doblada / tubular (al lomo)", store.folded) {
                        store.folded = true
                        store.save()
                    }
                }
                Text("Curva de corte (prendas por talla)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                for (s in table.sizes) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Talla " + s, fontSize = 13.sp, modifier = Modifier.width(80.dp))
                        GhostButton("−", { store.setQty(s, store.qty(s) - 1) })
                        Text(" " + store.qty(s) + " ", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        GhostButton("+", { store.setQty(s, store.qty(s) + 1) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = store.includeCustom, onCheckedChange = {
                        store.includeCustom = it
                        store.save()
                    })
                    Text("  Incluir mis moldes propios (" + store.customPieces.size + ")", fontSize = 12.sp)
                }
                Text(
                    if (store.folded) "Al lomo: las piezas con doblez se pegan al pliegue y el resto se corta por pares."
                    else "Hilo bloqueado a 0°/180°; solo giran las piezas con rotación libre.",
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SpacerH(6)
            PrimaryButton("🧩 Acomodar automáticamente", { runNest() })
        }

        SectionCard("Resultado en vivo") {
            val lenM = metrics.lengthMm / 1000.0
            Text(
                "Largo de tendido: " + String.format(Locale.US, "%.2f", lenM) + " m",
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Eficiencia: " + String.format(Locale.US, "%.1f", metrics.efficiency) + " %  ·  Merma: " +
                    String.format(Locale.US, "%.1f", metrics.wastePct) + " %",
                fontSize = 14.sp
            )
            if (metrics.unplaced > 0) {
                Text(
                    "⚠ " + metrics.unplaced + " piezas no caben en el ancho de tela.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.error
                )
            }
            if (nv.overlaps.isNotEmpty()) {
                Text("⚠ Hay piezas encimadas (en rojo).", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
            ChipRow {
                GhostButton("＋", {
                    val f = 1.25f
                    nv.ox = nv.cw / 2f - (nv.cw / 2f - nv.ox) * f
                    nv.oy = nv.ch / 2f - (nv.ch / 2f - nv.oy) * f
                    nv.scale *= f
                })
                SpacerW(6)
                GhostButton("－", {
                    val f = 0.8f
                    nv.ox = nv.cw / 2f - (nv.cw / 2f - nv.ox) * f
                    nv.oy = nv.ch / 2f - (nv.ch / 2f - nv.oy) * f
                    nv.scale *= f
                })
                SpacerW(6)
                GhostButton("⤢ Ajustar", { nv.fit() })
                SpacerW(6)
                GhostButton("⟳ Girar pieza", {
                    val sel = nv.selected
                    nv.placements = nv.placements.map {
                        if (it.uid == sel) {
                            val step = if (it.piece.rotationFree) 90 else 180
                            it.copy(rot = (it.rot + step) % 360)
                        } else it
                    }
                    nv.refreshOverlaps()
                })
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(430.dp)
                    .onSizeChanged { sz ->
                        nv.cw = sz.width.toFloat()
                        nv.ch = sz.height.toFloat()
                        if (nv.scale == 0f) nv.fit()
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { off ->
                                nv.dragMode = 0
                                if (nv.scale > 0f) {
                                    val w = Pt(((off.x - nv.ox) / nv.scale).toDouble(), ((off.y - nv.oy) / nv.scale).toDouble())
                                    val gs = Nester.geoms(nv.placements, nv.cfg)
                                    var hit = -1
                                    for (i in gs.indices.reversed()) {
                                        if (Geo.pointInPolygon(w, gs[i].cut)) {
                                            hit = gs[i].pl.uid
                                            break
                                        }
                                    }
                                    nv.selected = hit
                                    nv.dragMode = if (hit >= 0) 1 else 2
                                }
                            },
                            onDrag = { change, amt ->
                                change.consume()
                                if (nv.scale > 0f) {
                                    if (nv.dragMode == 1) {
                                        val dx = (amt.x / nv.scale).toDouble()
                                        val dy = (amt.y / nv.scale).toDouble()
                                        val sel = nv.selected
                                        nv.placements = nv.placements.map {
                                            if (it.uid == sel) it.copy(x = it.x + dx, y = it.y + dy) else it
                                        }
                                    } else {
                                        nv.ox += amt.x
                                        nv.oy += amt.y
                                    }
                                }
                            },
                            onDragEnd = {
                                if (nv.dragMode == 1) nv.refreshOverlaps()
                                nv.dragMode = 0
                            },
                            onDragCancel = { nv.dragMode = 0 }
                        )
                    }
            ) {
                drawRect(canvasBg)
                val sc = nv.scale
                if (sc > 0f) {
                    val w = if (cfg.folded) cfg.fabricW / 2.0 else cfg.fabricW
                    val l = if (metrics.lengthMm < 500.0) 500.0 else metrics.lengthMm
                    val tl = Offset(nv.ox, nv.oy)
                    drawRect(fabricBg, topLeft = tl, size = Size((w * sc).toFloat(), (l * sc).toFloat()))
                    drawRect(inkColor.copy(alpha = 0.5f), topLeft = tl, size = Size((w * sc).toFloat(), (l * sc).toFloat()), style = Stroke(width = 2f))
                    if (cfg.folded) {
                        drawLine(Color(0xFFE0B64A), tl, Offset(tl.x, tl.y + (l * sc).toFloat()), strokeWidth = 5f)
                    }
                    // regla de metros
                    var y = 0.0
                    while (y <= l) {
                        val yy = nv.oy + (y * sc).toFloat()
                        drawLine(inkColor.copy(alpha = 0.4f), Offset(nv.ox, yy), Offset(nv.ox + 14f, yy), strokeWidth = 2f)
                        label(String.format(Locale.US, "%.1f m", y / 1000.0), nv.ox + 18f, yy + 10f, inkColor.copy(alpha = 0.6f), 22f, false)
                        y += 500.0
                    }
                    for (g in geoms) {
                        val path = Path()
                        for (i in g.cut.indices) {
                            val o = Offset(nv.ox + g.cut[i].x.toFloat() * sc, nv.oy + g.cut[i].y.toFloat() * sc)
                            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                        }
                        path.close()
                        val bad = nv.overlaps.contains(g.pl.uid)
                        val col = if (bad) Color(0xFFE53935) else Color(SizePalette.argb(g.pl.piece.sizeLabel).toLong() and 0xFFFFFFFFL)
                        drawPath(path, col.copy(alpha = 0.55f))
                        val sel = g.pl.uid == nv.selected
                        drawPath(path, if (sel) Color.White else inkColor.copy(alpha = 0.8f), style = Stroke(width = if (sel) 4f else 1.5f))
                        val ga = Offset(nv.ox + g.grainA.x.toFloat() * sc, nv.oy + g.grainA.y.toFloat() * sc)
                        val gb = Offset(nv.ox + g.grainB.x.toFloat() * sc, nv.oy + g.grainB.y.toFloat() * sc)
                        drawLine(Color(0xFF1E3A8A), ga, gb, strokeWidth = 2f)
                        val b = Geo.bounds(g.cut)
                        val cx = nv.ox + ((b.minX + b.maxX) / 2.0).toFloat() * sc
                        val cy = nv.oy + ((b.minY + b.maxY) / 2.0).toFloat() * sc
                        label("T" + g.pl.piece.sizeLabel + " " + g.pl.piece.name, cx, cy, Color.Black, 20f, true)
                    }
                    val mg = cfg.margin.toFloat() * sc
                    drawRect(
                        inkColor.copy(alpha = 0.25f), topLeft = Offset(tl.x + (if (cfg.folded) 0f else mg), tl.y + mg),
                        size = Size((w * sc).toFloat() - (if (cfg.folded) mg else 2f * mg), (l * sc).toFloat() - 2f * mg),
                        style = Stroke(width = 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f))
                    )
                }
            }
            Text(
                "Arrastra una pieza para ajuste fino; arrastra el fondo para mover la vista. Colores por talla.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Exportar a escala real (1:1)") {
            Text("Papel para mosaico", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow { for (p in Paper.values()) Chip(p.label, paper == p) { paper = p } }
            ChipRow {
                PrimaryButton("PDF rollo continuo", { runExport("roll") })
                SpacerW(8)
                PrimaryButton("PDF mosaico " + paper.label, { runExport("mosaic") })
            }
            SpacerH(6)
            ChipRow {
                GhostButton("SVG", { runExport("svg") })
                SpacerW(8)
                GhostButton("DXF", { runExport("dxf") })
            }
            if (status.isNotEmpty()) Text(status, fontSize = 12.sp)
            Text(
                "El rollo incluye cuadro de calibración 10×10 cm y etiquetas de pieza/talla/hilo. El mosaico trae marcas de cruce, bordes de pegado y numeración de fila/columna.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    val ex = exported
    if (ex != null) {
        AlertDialog(
            onDismissRequest = { exported = null },
            title = { Text("Archivo exportado") },
            text = { Text(ex.absolutePath) },
            confirmButton = {
                TextButton(onClick = {
                    Exporter.share(ctx, ex)
                    exported = null
                }) { Text("Compartir / abrir") }
            },
            dismissButton = { TextButton(onClick = { exported = null }) { Text("Cerrar") } }
        )
    }
}
