package com.amuli.studiocad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.ui.theme.Dorado
import com.amuli.studiocad.ui.theme.Petroleo
import com.amuli.studiocad.ui.theme.Terracota

@Composable
private fun ModuleCard(
    emoji: String,
    title: String,
    desc: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(color)
            .clickable { onClick() }
            .padding(14.dp)
    ) {
        Text(emoji, fontSize = 28.sp)
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
        Text(desc, fontSize = 12.sp, color = Color.White.copy(alpha = 0.92f))
    }
}

@Composable
fun HomeScreen(store: AppStore, go: (Screen) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        SectionCard("Proyecto actual") {
            Text("Prenda: " + store.garment.name, fontSize = 14.sp)
            Text("Tabla: " + store.table().name + " · talla " + store.size, fontSize = 14.sp)
            val f = store.fabric()
            Text(
                "Tela: " + f.name + " (" + f.category.label + ") · encogimiento " +
                    fmtNum(f.shrinkW) + "% / " + fmtNum(f.shrinkL) + "%",
                fontSize = 14.sp
            )
            Text(
                "Los moldes se generan con la compensación de la tela y todas las medidas son editables.",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            ModuleCard("📏", "Medidas", "Tablas de tallas 2–16 y XS–XXL, editables", Terracota,
                { go(Screen.TABLES) }, Modifier.weight(1f).padding(end = 5.dp, bottom = 10.dp))
            ModuleCard("🧵", "Telas", "Punto y plano con encogimiento", Petroleo,
                { go(Screen.FABRICS) }, Modifier.weight(1f).padding(start = 5.dp, bottom = 10.dp))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            ModuleCard("✂️", "Moldes", "Catálogo modular, editor de nodos y boceto", Dorado,
                { go(Screen.DESIGN) }, Modifier.weight(1f).padding(end = 5.dp, bottom = 10.dp))
            ModuleCard("👕", "Maniquí", "Vista 2.5D, prenda cosida y máquinas", Terracota,
                { go(Screen.MANNEQUIN) }, Modifier.weight(1f).padding(start = 5.dp, bottom = 10.dp))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            ModuleCard("🧩", "Mesa de acomodo", "Auto-nesting, metros y exportación 1:1", Petroleo,
                { go(Screen.NESTING) }, Modifier.weight(1f).padding(bottom = 10.dp))
        }
        SectionCard("Flujo recomendado") {
            Text("1. Revisa o edita la tabla de medidas.", fontSize = 13.sp)
            Text("2. Elige la tela (se aplica el encogimiento).", fontSize = 13.sp)
            Text("3. Elige la prenda y combina cuellos, mangas, bolsillos.", fontSize = 13.sp)
            Text("4. Revisa en el maniquí y la ficha de máquinas.", fontSize = 13.sp)
            Text("5. Acomoda en la mesa y exporta PDF / SVG / DXF.", fontSize = 13.sp)
        }
    }
}
