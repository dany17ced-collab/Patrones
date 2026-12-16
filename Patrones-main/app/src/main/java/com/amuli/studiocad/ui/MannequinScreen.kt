package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.mannequin.BodyModel
import com.amuli.studiocad.mannequin.BodyPart
import com.amuli.studiocad.mannequin.BodyView
import com.amuli.studiocad.mannequin.GarmentStyle
import com.amuli.studiocad.mannequin.Machine
import com.amuli.studiocad.mannequin.MachineRules
import com.amuli.studiocad.mannequin.Op
import com.amuli.studiocad.mannequin.Scene
import com.amuli.studiocad.mannequin.drawBody
import com.amuli.studiocad.mannequin.drawGarment
import com.amuli.studiocad.mannequin.drawMolds
import com.amuli.studiocad.mannequin.drawStitchSample
import com.amuli.studiocad.mannequin.label
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.model.FabricCategory
import com.amuli.studiocad.model.MeasureKey
import com.amuli.studiocad.parametric.PlacketStyle

@Composable
private fun MachinePicker(current: Machine, enabled: Boolean, onPick: (Machine) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        GhostButton(current.short + (if (enabled) " ▾" else ""), { if (enabled) open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (m in Machine.values()) {
                DropdownMenuItem(
                    text = { Text(m.label, fontSize = 12.sp) },
                    onClick = {
                        onPick(m)
                        open = false
                    }
                )
            }
        }
    }
}

@Composable
fun MannequinScreen(store: AppStore) {
    var view by remember { mutableStateOf(BodyView.FRONT) }
    var finished by remember { mutableStateOf(true) }
    var partSel by remember { mutableStateOf(0) }
    var styleSel by remember { mutableStateOf(0) }
    val table = store.table()
    val g = store.garment
    val fabric = store.fabric()
    val curSize = store.size
    val dark = store.dark
    val bm = remember(table, curSize) { BodyModel(table.row(curSize)) }
    val built = remember(g, table, curSize, fabric) { store.built(curSize, false) }
    val moldPieces = remember(g, table, curSize, fabric, store.overrides.toMap()) { store.piecesFor(curSize) }
    val info = built.info
    val knit = fabric.category == FabricCategory.KNIT
    val auto = store.machineAuto
    val machineFor: (Op) -> Machine = { op -> MachineRules.resolve(op, auto, store.machines, knit, info.isTop) }
    val hasPlacket = info.isTop && g.top.placket != PlacketStyle.NONE
    val hasPockets = info.pockets.isNotEmpty()
    val ops = MachineRules.opsFor(info.isTop, info.hasSleeve, hasPlacket, hasPockets)
    val part: BodyPart = if (partSel == 1) BodyPart.UPPER
    else if (partSel == 2) BodyPart.LOWER
    else if (partSel == 3) BodyPart.FULL
    else if (info.isTop) BodyPart.UPPER
    else BodyPart.LOWER
    val bust = styleSel == 1 && part == BodyPart.UPPER
    val bg = if (dark) Color(0xFF1D2329) else Color(0xFFF6EEE2)
    val floor = if (dark) Color(0xFF3A444E) else Color(0xFFD8C9B0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        // Visor anatómico 3D real (malla OBJ independiente por sexo y talla).
        Mannequin3DPanel(store)

        SectionCard("Vista de confección · " + g.name) {
            ChipRow { for (v in BodyView.values()) Chip(v.label, view == v) { view = v } }
            ChipRow {
                Chip("Prenda terminada (ya cosida)", finished) { finished = true }
                Chip("Al corte (molde)", !finished) { finished = false }
            }
            ChipRow {
                Chip("Automático (" + (if (info.isTop) "superior" else "inferior") + ")", partSel == 0) { partSel = 0 }
                Chip("Solo superior", partSel == 1) { partSel = 1 }
                Chip("Solo inferior", partSel == 2) { partSel = 2 }
                Chip("Cuerpo completo", partSel == 3) { partSel = 3 }
            }
            ChipRow {
                Chip("Vista de producto", styleSel == 0) { styleSel = 0 }
                Chip("Busto de costura", styleSel == 1) { styleSel = 1 }
                Chip("Maniquí con cuerpo", styleSel == 2) { styleSel = 2 }
            }
            ChipRow { for (s in table.sizes) Chip(s, s == curSize) { store.updateSize(s) } }
            if (styleSel == 0 && info.isTop && finished && (view == BodyView.FRONT || view == BodyView.BACK)) {
                ProductView(store, view == BodyView.BACK, 470.dp)
            } else Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(470.dp)
                    .clipToBounds()
            ) {
                drawRect(bg)
                if (!finished) {
                    drawMolds(moldPieces, fabric, dark)
                } else {
                    val hem = if (info.isTop) bm.shY + info.bodyLenF + info.bandH else bm.H
                    val sc = Scene.fitPart(bm, size.width, size.height, part, hem, bust)
                    if (part != BodyPart.UPPER) {
                        drawLine(floor, Offset(0f, sc.y(bm.H)), Offset(size.width, sc.y(bm.H)), strokeWidth = 3f)
                    }
                    drawBody(bm, view, sc, dark, part, bust)
                    drawGarment(bm, view, sc, GarmentStyle(fabric, g, built, machineFor, dark))
                    label(view.label, 12f, 28f, if (dark) Color.White else Color.Black, 26f, false)
                }
            }
            Text(
                "Talla " + curSize + " · estatura " + fmtLen(bm.v(MeasureKey.HEIGHT), true) + " cm · " + fabric.name +
                    (if (finished) " · márgenes de costura descontados" else " · con márgenes de costura y encogimiento"),
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Máquinas de confección") {
            ChipRow {
                Chip("Automático", auto) { store.machineAuto = true; store.save() }
                Chip("Manual por operación", !auto) { store.machineAuto = false; store.save() }
            }
            Text(
                if (auto) "La app asigna la maquinaria estándar según prenda y tela."
                else "Elige la máquina para cada operación / zona.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SpacerH(4)
            for (op in ops) {
                val m = machineFor(op)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(op.label, fontSize = 13.sp, modifier = Modifier.width(80.dp))
                    MachinePicker(m, !auto) { picked ->
                        store.machines[op.name] = picked.name
                        store.save()
                    }
                }
            }
        }

        SectionCard("Ficha técnica de puntadas") {
            val ink = MaterialTheme.colorScheme.onSurface
            for (op in ops) {
                val m = machineFor(op)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(modifier = Modifier.width(80.dp).height(26.dp)) {
                        drawStitchSample(m, ink)
                    }
                    Column(modifier = Modifier.padding(start = 8.dp)) {
                        Text(op.label + ": " + m.short, fontSize = 13.sp)
                        Text(m.label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (hasPlacket && info.buttonYs.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    Canvas(modifier = Modifier.width(80.dp).height(26.dp)) { drawStitchSample(Machine.BUTTONHOLE, ink) }
                    Text("  Ojaladora: " + info.buttonYs.size + " ojales", fontSize = 13.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    Canvas(modifier = Modifier.width(80.dp).height(26.dp)) { drawStitchSample(Machine.BUTTON, ink) }
                    Text("  Botonera: " + info.buttonYs.size + " botones", fontSize = 13.sp)
                }
            }
        }
    }
}
