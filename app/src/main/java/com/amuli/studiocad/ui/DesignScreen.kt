package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.export.SizePalette
import com.amuli.studiocad.model.AppStore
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
import kotlin.math.min

@Composable
fun PiecePreview(piece: PatternPiece, color: Color, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.onSurface
    Canvas(modifier = modifier) {
        val cut = piece.cutPolygon(true, 10)
        val sew = piece.sewPolygon(true, 10)
        if (cut.size < 3) return@Canvas
        val b = Geo.bounds(cut)
        val w = size.width.toDouble()
        val h = size.height.toDouble()
        val s = min((w - 16.0) / max1(b.w), (h - 16.0) / max1(b.h))
        val ox = (w - b.w * s) / 2.0 - b.minX * s
        val oy = (h - b.h * s) / 2.0 - b.minY * s
        fun m(x: Double, y: Double): Offset = Offset((x * s + ox).toFloat(), (y * s + oy).toFloat())
        val cp = Path()
        for (i in cut.indices) {
            val o = m(cut[i].x, cut[i].y)
            if (i == 0) cp.moveTo(o.x, o.y) else cp.lineTo(o.x, o.y)
        }
        cp.close()
        drawPath(cp, color.copy(alpha = 0.35f))
        drawPath(cp, line.copy(alpha = 0.5f), style = Stroke(width = 1f))
        val sp = Path()
        for (i in sew.indices) {
            val o = m(sew[i].x, sew[i].y)
            if (i == 0) sp.moveTo(o.x, o.y) else sp.lineTo(o.x, o.y)
        }
        sp.close()
        drawPath(sp, line, style = Stroke(width = 1.6f))
        val g = piece.grain
        val ga = m(g.x1, g.y1)
        val gb = m(g.x2, g.y2)
        drawLine(Color(0xFF3B82F6), ga, gb, strokeWidth = 1.6f)
        drawLine(Color(0xFF3B82F6), gb, Offset(gb.x - 3f, gb.y - 6f), strokeWidth = 1.6f)
        drawLine(Color(0xFF3B82F6), gb, Offset(gb.x + 3f, gb.y - 6f), strokeWidth = 1.6f)
    }
}

private fun max1(v: Double): Double = if (v < 1.0) 1.0 else v

@Composable
fun DesignScreen(store: AppStore, openEditor: (PatternPiece) -> Unit, openSketch: () -> Unit) {
    var season by remember { mutableStateOf<Season?>(null) }
    var group by remember { mutableStateOf<GarmentGroup?>(null) }
    val g = store.garment
    val cm = store.unitCm
    val pieces = remember(store.garment, store.table(), store.size, store.fabric(), store.overrides.toMap()) {
        store.piecesFor(store.size)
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
        SectionCard("Catálogo de prendas") {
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
            for (p in Presets.all) {
                val okSeason = seasonF == null || p.seasons.contains(seasonF)
                val okGroup = groupF == null || p.group == groupF
                if (!okSeason || !okGroup) continue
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
                    for (s in PocketStyle.values()) {
                        if (s == PocketStyle.SIDE_DIAGONAL) continue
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
            Row {
                PrimaryButton("📷 Crear desde foto / boceto", { openSketch() })
                SpacerW(8)
                GhostButton("Restablecer ediciones", { store.clearOverrides() })
            }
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
                        Text(p.name + " x" + p.cutQty, fontSize = 13.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        GhostButton("Editar", { openEditor(p) })
                        SpacerW(4)
                        GhostButton("Borrar", { store.removeCustom(p.id) })
                    }
                }
            }
        }
    }
}
