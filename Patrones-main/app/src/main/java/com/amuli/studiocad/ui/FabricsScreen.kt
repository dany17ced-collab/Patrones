package com.amuli.studiocad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.model.Fabric
import com.amuli.studiocad.model.FabricCategory

@Composable
private fun FabricDialog(
    initial: Fabric,
    isNew: Boolean,
    onSave: (Fabric) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var cat by remember { mutableStateOf(initial.category) }
    var sw by remember { mutableStateOf(initial.shrinkW) }
    var sl by remember { mutableStateOf(initial.shrinkL) }
    var st by remember { mutableStateOf(initial.stretch) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Nueva tela" else "Editar tela") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, label = { Text("Nombre") })
                Row {
                    Chip("Punto", cat == FabricCategory.KNIT) { cat = FabricCategory.KNIT }
                    Chip("Plano", cat == FabricCategory.WOVEN) { cat = FabricCategory.WOVEN }
                }
                NumField(sw, "sw", "Encogimiento ancho %", { sw = it }, Modifier.fillMaxWidth())
                NumField(sl, "sl", "Encogimiento largo %", { sl = it }, Modifier.fillMaxWidth())
                NumField(st, "st", "Elasticidad / rebote %", { st = it }, Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(initial.copy(name = name.ifBlank { "Tela" }, category = cat, shrinkW = sw, shrinkL = sl, stretch = st))
            }) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text("Eliminar") }
                TextButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    )
}

@Composable
fun FabricsScreen(store: AppStore) {
    var editing by remember { mutableStateOf<Fabric?>(null) }
    var creating by remember { mutableStateOf(false) }
    val active = store.fabric()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        SectionCard("Tela activa del proyecto") {
            Text(active.name + " · " + active.category.label, fontWeight = FontWeight.Bold)
            Text(
                "Compensación en el molde: +" + fmtNum(active.shrinkW) + "% ancho, +" + fmtNum(active.shrinkL) +
                    "% largo. Elasticidad " + fmtNum(active.stretch) + "% (reduce la holgura automáticamente).",
                fontSize = 13.sp
            )
            SpacerH(6)
            GhostButton("+ Nueva tela", { creating = true })
        }
        for (cat in FabricCategory.values()) {
            SectionCard("Tejido de " + cat.label.lowercase()) {
                for (f in store.fabrics) {
                    if (f.category != cat) continue
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (f.id == store.fabricId) MaterialTheme.colorScheme.surfaceVariant
                                else Color.Transparent
                            )
                            .clickable { store.setFabric(f.id) }
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(f.color))
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(f.name, fontSize = 14.sp, fontWeight = if (f.id == store.fabricId) FontWeight.Bold else FontWeight.Normal)
                            Text(
                                "Encog. " + fmtNum(f.shrinkW) + "% × " + fmtNum(f.shrinkL) + "% · elast. " + fmtNum(f.stretch) + "%",
                                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        GhostButton("Editar", { editing = f })
                    }
                }
            }
        }
    }

    val ed = editing
    if (ed != null) {
        FabricDialog(
            initial = ed, isNew = false,
            onSave = {
                store.updateFabric(it)
                editing = null
            },
            onDelete = {
                store.deleteFabric(ed.id)
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
    if (creating) {
        FabricDialog(
            initial = Fabric("f_" + System.currentTimeMillis(), "Nueva tela", FabricCategory.KNIT, 4.0, 4.0, 20.0, 0xFFB0B7C3),
            isNew = true,
            onSave = {
                store.updateFabric(it)
                creating = false
            },
            onDelete = { creating = false },
            onDismiss = { creating = false }
        )
    }
}
