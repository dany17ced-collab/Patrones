package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.clipToBounds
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
import com.amuli.studiocad.nesting.FabricMode
import com.amuli.studiocad.nesting.GrainMode
import com.amuli.studiocad.nesting.NestRules
import com.amuli.studiocad.nesting.NestStrategy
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
    var cfg: NestConfig = NestConfig(1500.0, 10.0, 6.0, FabricMode.OPEN)

    fun fit() {
        val gs = Nester.geoms(placements, cfg)
        val m = Nester.metrics(gs, cfg, unplaced)
        val w = Nester.layoutWidth(cfg)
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
    val nvMain = remember { NestView() }
    val nvRib = remember { NestView() }
    var usedMain by remember { mutableStateOf<NestConfig?>(null) }
    var usedRib by remember { mutableStateOf<NestConfig?>(null) }
    var tab by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var extraMain by remember { mutableStateOf(0) }
    var extraRib by remember { mutableStateOf(0) }
    var exported by remember { mutableStateOf<File?>(null) }
    var paper by remember { mutableStateOf(Paper.A4) }
    var showSettings by remember { mutableStateOf(true) }

    val cfgMain = NestConfig(store.fabricW, store.margin, store.gap, store.fabricMode, store.strategy, store.effort, store.oneWay, store.tubeFold, store.grainMode, store.smart)
    val ribMode = if (store.ribTubular) FabricMode.TUBULAR else FabricMode.OPEN
    val cfgRib = NestConfig(store.ribW, store.margin, store.gap, ribMode, NestStrategy.AUTO, store.effort, false)
    nvMain.cfg = usedMain ?: cfgMain
    nvRib.cfg = usedRib ?: cfgRib
    val ribActive = !store.ribSame
    val curTab = if (ribActive) tab else 0
    val nv = if (curTab == 0) nvMain else nvRib
    val cfg: NestConfig = nv.cfg
    val extra = if (curTab == 0) extraMain else extraRib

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

    fun buildItems(rib: Boolean): List<CutItem> {
        val items = ArrayList<CutItem>()
        for (s in store.table().sizes) {
            val q = store.qty(s)
            if (q > 0) {
                for (p in store.piecesFor(s)) {
                    val isRib = NestRules.isRib(p) && !store.ribSame
                    if (isRib == rib) items.add(CutItem(p, p.cutQty * q))
                }
            }
        }
        if (store.includeCustom) {
            val sizes = store.table().sizes
            for (p in store.customPieces) {
                val isRib = NestRules.isRib(p) && !store.ribSame
                if (isRib != rib) continue
                if (sizes.contains(p.sizeLabel)) {
                    val q = store.qty(p.sizeLabel)
                    if (q > 0) items.add(CutItem(p, p.cutQty * q))
                } else {
                    items.add(CutItem(p.copy(sizeLabel = "Propio"), p.cutQty))
                }
            }
        }
        return items
    }

    fun runNest() {
        if (busy) return
        val mainItems = buildItems(false)
        val ribItems = buildItems(true)
        if (mainItems.isEmpty() && ribItems.isEmpty()) {
            status = "Define la curva de corte (cantidades por talla)."
            return
        }
        busy = true
        status = "Calculando el mejor acomodo…"
        val cm = cfgMain
        val cr = cfgRib
        Thread {
            try {
                val rm = Nester.nestBest(mainItems, cm, store.tryAll)
                val rr = Nester.nestBest(ribItems, cr, false)
                usedMain = rm.cfg
                usedRib = rr.cfg
                nvMain.cfg = rm.cfg
                nvRib.cfg = rr.cfg
                nvMain.placements = rm.placements
                nvMain.unplaced = rm.unplaced
                nvMain.overlaps = emptySet()
                nvMain.selected = -1
                nvRib.placements = rr.placements
                nvRib.unplaced = rr.unplaced
                nvRib.overlaps = emptySet()
                nvRib.selected = -1
                extraMain = Nester.extraPieces(mainItems, rm.cfg)
                extraRib = Nester.extraPieces(ribItems, rr.cfg)
                nvMain.fit()
                nvRib.fit()
                status = "Acomodo listo (" + Nester.describe(rm.cfg) + "): " + rm.placements.size + " piezas en tela principal" +
                    (if (ribItems.isNotEmpty()) " y " + rr.placements.size + " en rib." else ".")
            } catch (e: Throwable) {
                status = "Error al acomodar: " + (e.message ?: e.toString())
            }
            busy = false
        }.start()
    }

    fun runExport(kind: String) {
        if (nv.placements.isEmpty()) {
            status = "Primero acomoda las piezas."
            return
        }
        val gs = Nester.geoms(nv.placements, cfg)
        val m = Nester.metrics(gs, cfg, nv.unplaced)
        val suffix = if (curTab == 1) "_rib_" else "_"
        val title = store.garment.id + suffix + String.format(Locale.US, "%.2fm", m.lengthMm / 1000.0)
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

    fun setMode(m: FabricMode) {
        store.fabricMode = m
        if (m == FabricMode.TUBULAR && store.fabricW > 1200.0) store.fabricW = 800.0
        if (m != FabricMode.TUBULAR && store.fabricW < 1200.0) store.fabricW = 1500.0
        store.save()
    }

    var garments = 0
    for (s in table.sizes) garments += store.qty(s)
    val widthOptions: List<Double> = if (store.fabricMode == FabricMode.TUBULAR) {
        listOf(600.0, 700.0, 800.0, 900.0, 1000.0)
    } else {
        listOf(1500.0, 1600.0, 1800.0)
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
                Text("Cómo se tiende la tela", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow {
                    for (m in FabricMode.values()) {
                        Chip(m.label, store.fabricMode == m) { setMode(m) }
                    }
                }
                Text(
                    if (store.fabricMode == FabricMode.OPEN) {
                        "Una capa: cada pieza se corta una vez y las piezas con doblez se tienden completas."
                    } else if (store.fabricMode == FabricMode.FOLDED) {
                        "Tela abierta doblada: se usa la mitad del ancho, las piezas con doblez se pegan al pliegue y todo se corta en 2 capas."
                    } else {
                        "Tubo cerrado: el ancho es el ancho plano del tubo (ej. 80 cm). Se cortan 2 capas a la vez con piezas completas, por eso las cantidades se reparten de a pares."
                    },
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (store.fabricMode != FabricMode.OPEN) {
                    Text("Aprovechar al máximo (doble capa)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = store.smart, onCheckedChange = {
                            store.smart = it
                            store.save()
                        })
                        Text("  Cuerpo único y tallas juntas", fontSize = 12.sp)
                    }
                    Text(
                        "Cuerpo único: un cuerpo entero cortado en las 2 capas da la espalda y la delantera (la delantera se separa después del corte). Tallas juntas: las piezas de 1 por prenda (pretinas) se tienden de a dos tallas, ej. 16-14, o van dobladas contra un borde.",
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Cuerpos al borde del tubo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    ChipRow {
                        Chip("Solo enteros (polo)", !store.tubeFold) {
                            store.tubeFold = false
                            store.save()
                        }
                        Chip("También doblados al borde (casaca)", store.tubeFold) {
                            store.tubeFold = true
                            store.save()
                        }
                    }
                    Text(
                        if (store.tubeFold) {
                            "Un cuerpo puede ir como mitad pegada a un borde del tubo (se abre y sale entero); la app elige para cada prenda si conviene entero o doblado."
                        } else {
                            "Los cuerpos van siempre enteros y abiertos. Las pretinas y tiras sí pueden ir dobladas contra un borde."
                        },
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    if (store.fabricMode == FabricMode.TUBULAR) "Ancho plano del tubo" else "Ancho útil de tela",
                    fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                ChipRow {
                    for (w in widthOptions) {
                        Chip(fmtNum(w / 1000.0) + " m", store.fabricW == w) {
                            store.fabricW = w
                            store.save()
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumField(store.fabricW / 10.0, store.fabricMode, "Ancho (cm)", {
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
                Text("Hilo de la tela", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow {
                    for (gm in GrainMode.values()) {
                        Chip(gm.label, store.grainMode == gm) {
                            store.grainMode = gm
                            store.save()
                        }
                    }
                }
                Text(
                    if (store.grainMode == GrainMode.ALONG) {
                        "La línea de hilo de cada pieza queda en el sentido del largo del tendido (lo normal)."
                    } else {
                        "La línea de hilo queda cruzada al largo del tendido: las piezas se acuestan (giradas 90°), como en tus cuadros. Las piezas al doblez se tienden enteras."
                    },
                    fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text("Orden del tendido", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow {
                    for (s in NestStrategy.values()) {
                        Chip(s.label, store.strategy == s) {
                            store.strategy = s
                            store.save()
                        }
                    }
                }
                Text("Calidad del cálculo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow {
                    Chip("Rápido", store.effort == 0) {
                        store.effort = 0
                        store.save()
                    }
                    Chip("Normal", store.effort == 1) {
                        store.effort = 1
                        store.save()
                    }
                    Chip("Máximo ahorro", store.effort == 2) {
                        store.effort = 2
                        store.save()
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = store.oneWay, onCheckedChange = {
                        store.oneWay = it
                        store.save()
                    })
                    Text("  Tela con dirección (un solo sentido, sin girar 180°)", fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = store.tryAll, onCheckedChange = {
                        store.tryAll = it
                        store.save()
                    })
                    Text("  Probar también la otra forma de tender (doblada / doblez al borde) y quedarme con la que gaste menos tela", fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = store.ribSame, onCheckedChange = {
                        store.ribSame = it
                        store.save()
                    })
                    Text("  Cuello y puños en la misma tela (sin tendido aparte)", fontSize = 12.sp)
                }
                if (!store.ribSame) {
                    Text("Tela del rib (cuello, puños, basta)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NumField(store.ribW / 10.0, "rib", "Ancho rib (cm)", {
                            if (it > 5.0) {
                                store.ribW = it * 10.0
                                store.save()
                            }
                        }, Modifier.weight(1f))
                        SpacerW(6)
                        Chip("Tubular", store.ribTubular) {
                            store.ribTubular = true
                            store.save()
                        }
                        Chip("Abierto", !store.ribTubular) {
                            store.ribTubular = false
                            store.save()
                        }
                    }
                }
                Text("Curva de corte (prendas por talla)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                ChipRow {
                    GhostButton("Todas ×1", { for (s in table.sizes) store.setQty(s, 1) })
                    SpacerW(6)
                    GhostButton("Todas ×2", { for (s in table.sizes) store.setQty(s, 2) })
                    SpacerW(6)
                    GhostButton("Borrar", { for (s in table.sizes) store.setQty(s, 0) })
                }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumField(store.gsm, "gsm", "Gramaje de la tela (g/m²)", {
                        if (it > 20.0) {
                            store.gsm = it
                            store.save()
                        }
                    }, Modifier.weight(1f))
                }
            }
            SpacerH(6)
            PrimaryButton(if (busy) "Calculando…" else "🧩 Acomodar automáticamente", { runNest() })
        }

        SectionCard("Resultado en vivo") {
            if (ribActive) {
                ChipRow {
                    Chip("Tela principal", curTab == 0) {
                        tab = 0
                        if (nvMain.scale == 0f) nvMain.fit()
                    }
                    Chip("Tendido del rib", curTab == 1) {
                        tab = 1
                        if (nvRib.scale == 0f) nvRib.fit()
                    }
                }
            }
            val lenM = metrics.lengthMm / 1000.0
            if (nv.placements.isNotEmpty()) {
                Text("Forma de tender usada: " + Nester.describe(cfg), fontSize = 12.sp)
            }
            Text(
                "Largo de tendido: " + String.format(Locale.US, "%.2f", lenM) + " m",
                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Eficiencia: " + String.format(Locale.US, "%.1f", metrics.efficiency) + " %  ·  Merma: " +
                    String.format(Locale.US, "%.1f", metrics.wastePct) + " %",
                fontSize = 14.sp
            )
            if (metrics.lengthMm > 0.0) {
                val kg = Nester.fabricAreaMm2(cfg, metrics.lengthMm) / 1.0e6 * store.gsm / 1000.0
                var line = "Tela necesaria: " + String.format(Locale.US, "%.2f", kg) + " kg (" +
                    String.format(Locale.US, "%.0f", store.gsm) + " g/m²)"
                if (garments > 0 && curTab == 0) {
                    line += "  ·  " + String.format(Locale.US, "%.2f", lenM / garments) + " m por prenda"
                }
                Text(line, fontSize = 12.sp)
            }
            if (metrics.unplaced > 0) {
                Text(
                    "⚠ " + metrics.unplaced + " piezas no caben en el ancho de tela.",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.error
                )
            }
            if (extra > 0) {
                Text(
                    "⚠ Al cortar en doble capa sobran " + extra + " piezas por cantidades impares. Usa pares de prendas por talla para no desperdiciar tela.",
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
                    .clipToBounds()
                    .onSizeChanged { sz ->
                        nvMain.cw = sz.width.toFloat()
                        nvMain.ch = sz.height.toFloat()
                        nvRib.cw = sz.width.toFloat()
                        nvRib.ch = sz.height.toFloat()
                        if (nvMain.scale == 0f) nvMain.fit()
                        if (nvRib.scale == 0f) nvRib.fit()
                    }
                    .pointerInput(curTab) {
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
                    val w = Nester.layoutWidth(cfg)
                    val l = if (metrics.lengthMm < 500.0) 500.0 else metrics.lengthMm
                    val tl = Offset(nv.ox, nv.oy)
                    drawRect(fabricBg, topLeft = tl, size = Size((w * sc).toFloat(), (l * sc).toFloat()))
                    drawRect(inkColor.copy(alpha = 0.5f), topLeft = tl, size = Size((w * sc).toFloat(), (l * sc).toFloat()), style = Stroke(width = 2f))
                    if (cfg.folded || cfg.mode == FabricMode.TUBULAR) {
                        drawLine(Color(0xFFE0B64A), tl, Offset(tl.x, tl.y + (l * sc).toFloat()), strokeWidth = 5f)
                    }
                    if (cfg.mode == FabricMode.TUBULAR) {
                        val rx = tl.x + (w * sc).toFloat()
                        drawLine(Color(0xFFE0B64A), Offset(rx, tl.y), Offset(rx, tl.y + (l * sc).toFloat()), strokeWidth = 5f)
                    }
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
                        label(NestRules.shortName(g.pl.piece), cx, cy, Color.Black, 22f, true)
                    }
                    val mg = cfg.margin.toFloat() * sc
                    val sideM = if (cfg.mode == FabricMode.TUBULAR) 0f else mg
                    val leftM = if (cfg.folded) 0f else sideM
                    val rightM = sideM
                    drawRect(
                        inkColor.copy(alpha = 0.25f), topLeft = Offset(tl.x + leftM, tl.y + mg),
                        size = Size((w * sc).toFloat() - leftM - rightM, (l * sc).toFloat() - 2f * mg),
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
                "Se exporta el tendido que estás viendo (tela principal o rib). El rollo incluye cuadro de calibración 10×10 cm y etiquetas de pieza/talla/hilo. El mosaico trae marcas de cruce, bordes de pegado y numeración de fila/columna.",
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
