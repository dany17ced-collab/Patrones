package com.amuli.studiocad.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.model.AppStore

@Composable
private fun StudioModuleCard(icon: String, title: String, detail: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(13.dp)) {
            Text(icon, fontSize = 23.sp, color = MaterialTheme.colorScheme.primary)
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 14.sp)
        }
    }
}

@Composable
fun HomeScreen(store: AppStore, go: (Screen) -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
        SectionCard("ESTUDIO DE DISEÑO · PROYECTO ACTUAL") {
            Text(store.garment.name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text("Talla ${store.size}  ·  ${store.table().name}", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
            val f = store.fabric()
            Text("${f.name} · ${f.category.label} · encogimiento ${fmtNum(f.shrinkW)}% ancho / ${fmtNum(f.shrinkL)}% largo", fontSize = 11.sp)
            Text("Los cambios de talla, tela y configuración alimentan el motor paramétrico de moldes y la visualización de confección.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 7.dp)) {
                PrimaryButton("Abrir maniquíes 3D", { go(Screen.MANNEQUIN) }, Modifier.weight(1f))
                GhostButton("Continuar diseño", { go(Screen.DESIGN) }, Modifier.weight(1f))
            }
        }
        Text("HERRAMIENTAS DEL ESTUDIO", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StudioModuleCard("✂", "Moldes CAD", "Piezas, curvas, márgenes, piquetes y edición", { go(Screen.DESIGN) }, Modifier.weight(1f))
            StudioModuleCard("📐", "Medidas y escalas", "Tablas editables y gradación infantil 2–16", { go(Screen.TABLES) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            StudioModuleCard("🧵", "Telas", "Materiales, elasticidad y encogimiento", { go(Screen.FABRICS) }, Modifier.weight(1f))
            StudioModuleCard("⌁", "Puntadas", "Máquinas y operaciones por prenda", { go(Screen.STITCHES) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            StudioModuleCard("♧", "Prenda terminada", "Vista de confección según talla y tela", { go(Screen.FINISHED) }, Modifier.weight(1f))
            StudioModuleCard("▦", "Acomodo", "Anidado de piezas y consumo de material", { go(Screen.NESTING) }, Modifier.weight(1f))
        }
        SectionCard("FLUJO PROFESIONAL DE TRABAJO") {
            listOf(
                "01  Define tabla, talla y medidas del cliente.",
                "02  Selecciona tejido y parámetros de encogimiento.",
                "03  Configura la prenda y genera sus moldes paramétricos.",
                "04  Revisa gradación, piquetes, hilo y márgenes de costura.",
                "05  Comprueba la prenda, asigna máquinas y revisa puntadas.",
                "06  Acomoda las piezas y exporta los archivos de producción."
            ).forEach { Text(it, fontSize = 12.sp, modifier = Modifier.padding(vertical = 3.dp)) }
        }
    }
}
