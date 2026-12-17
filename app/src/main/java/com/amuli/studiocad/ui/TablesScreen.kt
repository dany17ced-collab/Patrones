package com.amuli.studiocad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.model.Defaults
import com.amuli.studiocad.model.MeasureKey

@Composable
fun TablesScreen(store: AppStore) {
    val t = store.table()
    val cm = store.unitCm
    var dialog by remember { mutableStateOf("") }
    var incKey by remember { mutableStateOf(MeasureKey.CHEST) }
    var rev by remember { mutableStateOf(0) }
    var selKey by remember { mutableStateOf(MeasureKey.CHEST) }
    var showFig by remember { mutableStateOf(true) }

    Column(modifier = Modifier.fillMaxSize()) {
    if (showFig) {
        val mmSel = t.get(store.size, selKey)
        Mannequin3DPanel(store)
        MeasureFigure(
            row = t.row(store.size),
            sel = selKey,
            valueText = fmtLen(mmSel, cm) + " " + unitName(cm),
            dark = store.dark,
            modifier = Modifier.fillMaxWidth().height(250.dp)
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        SectionCard("Tabla de medidas (perfil del taller)") {
            ChipRow {
                for (tb in store.tables) Chip(tb.name, tb.id == store.tableId) { store.setTable(tb.id) }
            }
            ChipRow {
                GhostButton("Duplicar", { dialog = "dup" })
                SpacerW(6)
                GhostButton("Renombrar", { dialog = "rename" })
                SpacerW(6)
                GhostButton("Nueva niños", { dialog = "newkids" })
                SpacerW(6)
                GhostButton("Nueva adultos", { dialog = "newadults" })
                SpacerW(6)
                GhostButton("Eliminar", { store.deleteTable(t.id) })
            }
            SpacerH(6)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Unidad:", fontSize = 13.sp)
                SpacerW(8)
                Chip("cm", cm) { store.setUnit(true) }
                Chip("mm", !cm) { store.setUnit(false) }
            }
        }
        SectionCard("Talla") {
            ChipRow {
                for (s in t.sizes) Chip(s, s == store.size) { store.updateSize(s) }
            }
            ChipRow {
                GhostButton("+ Talla (copia de " + store.size + ")", { dialog = "newsize" })
                SpacerW(6)
                GhostButton("Quitar talla " + store.size, {
                    store.updateTable(t.withoutSize(store.size))
                    store.updateSize(store.table().sizes[0])
                })
            }
        }
        SectionCard("Medidas de la talla " + store.size + " (" + unitName(cm) + ")") {
            GhostButton(if (showFig) "Ocultar maniquí" else "Mostrar maniquí", { showFig = !showFig })
            Text(
                "Toca una medida o escribe en ella: el maniquí de arriba muestra en qué parte del cuerpo se toma.",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            for (k in MeasureKey.values()) {
                val mm = t.get(store.size, k)
                val shown = if (cm) mm / 10.0 else mm
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (k == selKey) MaterialTheme.colorScheme.surfaceVariant else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable { selKey = k },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(k.label, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    NumField(
                        value = shown,
                        resetKey = listOf(t.id, store.size, k.name, cm, rev),
                        label = unitName(cm),
                        onValue = { d ->
                            val newMm = if (cm) d * 10.0 else d
                            store.updateTable(t.withValue(store.size, k, newMm))
                        },
                        modifier = Modifier.width(110.dp).onFocusChanged { if (it.hasFocus) selKey = k }
                    )
                    GhostButton("Δ", {
                        incKey = k
                        dialog = "inc"
                    }, Modifier.padding(start = 6.dp))
                }
            }
            Text(
                "Δ aplica un incremento por talla desde la talla actual hacia las siguientes (progresión de escalado).",
                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    }

    when (dialog) {
        "rename" -> TextInputDialog("Nombre de la tabla", t.name, {
            store.updateTable(t.copy(name = it))
            dialog = ""
        }, { dialog = "" })
        "dup" -> TextInputDialog("Nombre de la copia", t.name + " (copia)", {
            store.addTable(t.copy(id = "t_" + System.currentTimeMillis(), name = it))
            dialog = ""
        }, { dialog = "" })
        "newkids" -> TextInputDialog("Nombre del perfil", "Perfil niños", {
            store.addTable(Defaults.kidsTable().copy(id = "t_" + System.currentTimeMillis(), name = it))
            dialog = ""
        }, { dialog = "" })
        "newadults" -> TextInputDialog("Nombre del perfil", "Perfil adultos", {
            store.addTable(Defaults.adultsTable().copy(id = "t_" + System.currentTimeMillis(), name = it))
            dialog = ""
        }, { dialog = "" })
        "newsize" -> TextInputDialog("Etiqueta de la nueva talla", "", {
            val label = it.trim()
            if (label.isNotEmpty()) {
                store.updateTable(t.withNewSize(label, store.size))
                store.updateSize(label)
            }
            dialog = ""
        }, { dialog = "" })
        "inc" -> TextInputDialog(
            "Incremento por talla de «" + incKey.label + "» (" + unitName(cm) + ")", "0",
            {
                val d = it.replace(',', '.').toDoubleOrNull()
                if (d != null) {
                    val mm = if (cm) d * 10.0 else d
                    store.updateTable(t.withProgression(store.size, incKey, mm))
                    rev += 1
                }
                dialog = ""
            }, { dialog = "" }, numeric = true
        )
        else -> {
        }
    }
}
