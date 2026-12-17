package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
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
fun StitchCatalogScreen(store: AppStore) {
    val built = remember(store.garment, store.table(), store.size, store.fabric()) { store.built(store.size, false) }
    val info = built.info
    val knit = store.fabric().category == FabricCategory.KNIT
    val hasPlacket = info.isTop && store.garment.top.placket != PlacketStyle.NONE
    val ops = MachineRules.opsFor(info.isTop, info.hasSleeve, hasPlacket, info.pockets.isNotEmpty())
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
        SectionCard("Puntadas y maquinaria · ficha de producción") {
            Text("Prenda: ${store.garment.name} · Talla ${store.size} · Tela: ${store.fabric().name}", fontSize = 12.sp)
            SpacerH(4)
            ChipRow {
                Chip("Asignación automática", store.machineAuto) { store.machineAuto = true; store.save() }
                Chip("Asignar manualmente", !store.machineAuto) { store.machineAuto = false; store.save() }
            }
            Text(if (store.machineAuto) "La selección de máquina se calcula según el tipo de tejido y la operación." else "Selecciona una máquina distinta para cada operación.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ops.forEach { op ->
            val machine = MachineRules.resolve(op, store.machineAuto, store.machines, knit, info.isTop)
            SectionCard(op.label) {
                Canvas(Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF243653))) {
                    drawStitchSample(machine, Color(0xFFFFD98A))
                }
                SpacerH(5)
                Text(machine.label, fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
                Text(stitchDescription(machine), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                var expanded by remember(op, machine) { mutableStateOf(false) }
                Box {
                    GhostButton("Máquina: ${machine.short}  ▾", { if (!store.machineAuto) expanded = true })
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        Machine.values().forEach { option ->
                            DropdownMenuItem(text = { Text(option.label, fontSize = 12.sp) }, onClick = {
                                store.machines[op.name] = option.name
                                store.machineAuto = false
                                store.save()
                                expanded = false
                            })
                        }
                    }
                }
            }
        }
        SectionCard("Control de calidad") {
            Text("Verifica tensión de hilo, diferencial, largo de puntada, ancho de sobrehilado y prueba de costura sobre retazo del mismo tejido antes de producir.", fontSize = 12.sp)
        }
    }
}

private fun stitchDescription(machine: Machine): String = when (machine) {
    Machine.STRAIGHT_1 -> "Pespunte recto de una aguja: unión, fijación y costura visible."
    Machine.STRAIGHT_2 -> "Doble pespunte paralelo para refuerzo o acabado decorativo."
    Machine.OVER_3 -> "Sobrehilado de tres hilos para limpieza de bordes en tejidos adecuados."
    Machine.OVER_4 -> "Overlock de cuatro hilos: unión y sobrehilado resistente."
    Machine.OVER_5 -> "Overlock de cinco hilos: unión de seguridad para costuras de carga."
    Machine.COVER_2 -> "Recubierto de dos agujas para dobladillos elásticos."
    Machine.COVER_3 -> "Recubierto de tres agujas para acabado ancho y estable."
    Machine.COVER_4 -> "Recubierto de cuatro agujas para cobertura reforzada."
    Machine.COVER_2_TOP -> "Recubierto inferior con acabado superior decorativo."
    Machine.COVER_3_TOP -> "Recubierto ancho con líneas superiores visibles."
    Machine.BUTTONHOLE -> "Ojal reforzado; ajustar densidad y longitud al botón."
    Machine.BUTTON -> "Fijación de botón; comprobar distancia entre agujeros."
}

@Composable
fun FinishedGarmentScreen(store: AppStore) {
    var view by remember { mutableStateOf(BodyView.FRONT) }
    var showPattern by remember { mutableStateOf(false) }
    val table = store.table()
    val fabric = store.fabric()
    val garment = store.garment
    val built = remember(garment, table, store.size, fabric) { store.built(store.size, false) }
    val body = remember(table, store.size) { BodyModel(table.row(store.size)) }
    val background = if (store.dark) Color(0xFF101827) else Color(0xFFF2EEE6)
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Mannequin3DPanel(store)
        SectionCard("Prenda terminada · visualización de confección") {
            Text("${garment.name} · talla ${store.size} · ${fabric.name}", fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary)
            ChipRow { for (s in table.sizes) Chip("T$s", s == store.size) { store.updateSize(s) } }
            ChipRow { BodyView.values().forEach { v -> Chip(v.label, view == v) { view = v } } }
            ChipRow {
                Chip("Prenda cosida", !showPattern) { showPattern = false }
                Chip("Vista de moldes", showPattern) { showPattern = true }
            }
            Canvas(Modifier.fillMaxWidth().height(440.dp).clip(RoundedCornerShape(14.dp))) {
                drawRect(background)
                if (showPattern) {
                    val pieces = store.piecesFor(store.size)
                    drawMolds(pieces, fabric, store.dark)
                } else {
                    val scene = Scene.fitPart(body, size.width, size.height, BodyPart.FULL, body.H, false)
                    drawBody(body, view, scene, store.dark, BodyPart.FULL, false)
                    val machineFor: (Op) -> Machine = { op ->
                        MachineRules.resolve(op, store.machineAuto, store.machines, fabric.category == FabricCategory.KNIT, built.info.isTop)
                    }
                    drawGarment(body, view, scene, GarmentStyle(fabric, garment, built, machineFor, store.dark))
                    label(view.label, 14f, 28f, if (store.dark) Color.White else Color.Black, 25f, false)
                }
            }
            Text("Representación técnica generada desde el patrón paramétrico. La vista cambia con la talla, la prenda, el tejido y las configuraciones de confección.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard("Medidas aplicadas a esta talla") {
            val row = table.row(store.size)
            val measures = listOf(MeasureKey.HEIGHT, MeasureKey.CHEST, MeasureKey.WAIST, MeasureKey.HIP, MeasureKey.SLEEVE_LONG, MeasureKey.PANTS_LENGTH)
            measures.forEach { key ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(key.label, modifier = Modifier.weight(1f), fontSize = 12.sp)
                    Text("${fmtLen(row[key] ?: 0.0, store.unitCm)} ${unitName(store.unitCm)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                }
            }
            GhostButton(if (store.unitCm) "Cambiar a milímetros" else "Cambiar a centímetros", { store.unitCm = !store.unitCm; store.save() })
        }
    }
}
