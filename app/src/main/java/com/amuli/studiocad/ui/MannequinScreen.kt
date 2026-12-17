package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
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
private fun MannequinWorkspaceScreen(store: AppStore, gender: String, onBack: () -> Unit) {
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
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            GhostButton("‹ Todos los maniquíes", onBack)
            Text("  ${if (gender == "nino") "NIÑO" else "NIÑA"} · DISEÑO INDIVIDUAL", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
        }
        // Visor anatómico 3D de la selección individual.
        Mannequin3DPanel(store, initialGender = gender, showGenderSelector = false)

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


/** Pantalla de entrada del estudio: ambos avatares y acceso a la vista individual. */
@Composable
fun MannequinScreen(store: AppStore, go: (Screen) -> Unit = {}) {
    var selectedGender by remember { mutableStateOf<String?>(null) }
    var previewSize by remember { mutableStateOf(if (store.size in listOf("2", "4", "6", "8", "10", "12", "14", "16")) store.size else "8") }
    if (selectedGender != null) {
        MannequinWorkspaceScreen(store, selectedGender!!) { selectedGender = null }
        return
    }

    val childSizes = listOf("2", "4", "6", "8", "10", "12", "14", "16")
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        SectionCard("AMULÍ STUDIO CAD  ·  DISEÑO INFANTIL") {
            Text("Diseña · Patrona · Visualiza · Confecciona", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SpacerH(6)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                PrimaryButton("♟ Vista conjunta", { previewSize = if (store.size in childSizes) store.size else "8" }, Modifier.weight(1f))
                GhostButton("Moldes", { go(Screen.DESIGN) }, Modifier.weight(1f))
                GhostButton("Diseño", { go(Screen.DESIGN) }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                GhostButton("Telas", { go(Screen.FABRICS) }, Modifier.weight(1f))
                GhostButton("Puntadas", { go(Screen.STITCHES) }, Modifier.weight(1f))
                GhostButton("Prenda final", { go(Screen.FINISHED) }, Modifier.weight(1f))
            }
        }

        SectionCard("Maniquíes infantiles · vista conjunta") {
            Text("Selecciona un maniquí para abrir su espacio de trabajo individual.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.Card(
                    modifier = Modifier.weight(1f).clickable { selectedGender = "nino" },
                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(7.dp)) {
                        Text("NIÑO", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp)
                        Mannequin3DPreview(store, "nino", previewSize, Modifier.fillMaxWidth().height(225.dp))
                        PrimaryButton("Abrir niño  →", { selectedGender = "nino" }, Modifier.fillMaxWidth())
                    }
                }
                androidx.compose.material3.Card(
                    modifier = Modifier.weight(1f).clickable { selectedGender = "nina" },
                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(7.dp)) {
                        Text("NIÑA", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp)
                        Mannequin3DPreview(store, "nina", previewSize, Modifier.fillMaxWidth().height(225.dp))
                        PrimaryButton("Abrir niña  →", { selectedGender = "nina" }, Modifier.fillMaxWidth())
                    }
                }
            }
            SpacerH(8)
            Text("Talla de visualización", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, fontSize = 12.sp)
            ChipRow {
                childSizes.forEach { size ->
                    Chip("$size", previewSize == size) {
                        previewSize = size
                        store.updateSize(size)
                    }
                }
            }
            Text("Arrastra cada modelo para girarlo y pellizca para acercar o alejar.", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard("Herramientas del estudio") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModuleShortcut("✂", "Moldes", "Patronaje y escalado", Modifier.weight(1f)) { go(Screen.DESIGN) }
                ModuleShortcut("🧵", "Telas", "Materiales y encogimiento", Modifier.weight(1f)) { go(Screen.FABRICS) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ModuleShortcut("📐", "Medidas", "Tablas infantiles", Modifier.weight(1f)) { go(Screen.TABLES) }
                ModuleShortcut("🧩", "Anidado", "Acomodo de piezas", Modifier.weight(1f)) { go(Screen.NESTING) }
            }
            Text("Las fichas de máquinas, puntadas, vista de producto y moldes técnicos siguen disponibles en el espacio individual y en sus módulos actuales.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ModuleShortcut(icon: String, title: String, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    androidx.compose.material3.Card(
        modifier = modifier.clickable { onClick() },
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(icon, fontSize = 20.sp)
            Text(title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 13.sp)
            Text(description, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
