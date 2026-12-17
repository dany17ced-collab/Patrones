package com.amuli.studiocad.ui

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.amuli.studiocad.mannequin.Machine
import com.amuli.studiocad.mannequin.drawMolds
import com.amuli.studiocad.mannequin.drawStitchSample
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.model.Codec
import com.amuli.studiocad.parametric.Presets
import org.json.JSONArray
import org.json.JSONObject

val Oro = Color(0xFFE7B95E)
private val Panel = Color(0xFF161D2E)
private val Borde = Color(0xFF36415A)

@Composable
fun StBox(modifier: Modifier = Modifier, selected: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    var m = modifier.background(Panel, shape).border(if (selected) 2.dp else 1.dp, if (selected) Oro else Borde, shape)
    if (onClick != null) m = m.clickable { onClick() }
    Column(m.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
}

@Composable
private fun StText(t: String, gold: Boolean = false, size: Int = 11) =
    Text(t, color = if (gold) Oro else Color.White, fontSize = size.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)

@Composable
fun StudioScreen(store: AppStore, go: (Screen) -> Unit) {
    var gender by remember { mutableStateOf("nino") }
    var preset by remember { mutableStateOf(0) }
    var viewer by remember { mutableStateOf<Mannequin3DView?>(null) }
    val sizes = listOf("2", "4", "6", "8", "10", "12", "14", "16")
    val size = if (store.size in sizes) store.size else "8"
    val fabric = store.fabric()
    val built = remember(store.garment, store.table(), size, fabric) { store.built(size, false) }
    val pieces = remember(store.garment, store.table(), size, fabric, store.overrides.toMap()) { store.piecesFor(size) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Género y talla
            StBox(Modifier.width(86.dp)) {
                StText("Género")
                listOf("nino" to "👦 Niño", "nina" to "👧 Niña").forEach { (id, label) ->
                    StBox(Modifier.fillMaxWidth().padding(top = 4.dp), gender == id, { gender = id }) { StText(label, size = 12) }
                }
                Spacer(Modifier.height(8.dp))
                StText("Talla")
                sizes.chunked(2).forEach { pair ->
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        pair.forEach { s -> StBox(Modifier.weight(1f), s == size, { store.updateSize(s) }) { StText(s, s == size) } }
                    }
                }
            }
            // Maniquí 3D
            Box(Modifier.weight(1f).height(370.dp).clipToBounds()) {
                AndroidView(factory = { Mannequin3DView(it).also { v -> viewer = v } },
                    update = { it.setModel("mannequin3d/${gender}_talla_$size.obj") }, modifier = Modifier.fillMaxSize())
                Box(Modifier.align(Alignment.TopEnd).padding(6.dp)) { StText("⟲ 360°", true, 15) }
            }
            // Vistas
            StBox(Modifier.width(62.dp)) {
                StText("Vista")
                listOf("Frente", "Perfil", "Espalda").forEachIndexed { i, label ->
                    StBox(Modifier.fillMaxWidth().padding(top = 6.dp).height(64.dp), preset == i, { preset = i; viewer?.setPreset(i) }) {
                        StText("🧍", size = 22); StText(label, size = 9)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf<Pair<String, () -> Unit>>(
                "↻\nRotar" to { viewer?.rotateBy(45f); Unit },
                "＋\nZoom" to { viewer?.zoomBy(1.15f); Unit },
                "－\nZoom" to { viewer?.zoomBy(0.87f); Unit },
                "⟳\nRestablecer" to { viewer?.resetCamera(); preset = 0 }
            ).forEach { (label, action) -> StBox(Modifier.weight(1f), onClick = action) { StText(label) } }
        }
        StText("Catálogo de prendas", true, 13)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Presets.all.forEach { g ->
                StBox(Modifier.width(92.dp).height(58.dp), g.id == store.garment.id, { store.updateGarment(g) }) {
                    StText(if (g.isTopGarment()) "👕" else "👖", size = 18); StText(g.name, size = 9)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StBox(Modifier.weight(1f), onClick = { go(Screen.DESIGN) }) {
                StText("Molde técnico")
                Canvas(Modifier.fillMaxWidth().height(120.dp).clipToBounds()) { drawMolds(pieces, fabric, true) }
            }
            StBox(Modifier.weight(1f), onClick = { go(Screen.STITCHES) }) {
                StText("Puntada")
                Canvas(Modifier.fillMaxWidth().height(120.dp).background(Color(fabric.color.toInt()))) { drawStitchSample(Machine.values().first(), Color.White) }
            }
            StBox(Modifier.weight(1f), onClick = { go(Screen.FINISHED) }) {
                StText("Prenda terminada")
                Box(Modifier.fillMaxWidth().height(120.dp).clipToBounds(), Alignment.Center) {
                    if (built.info.isTop) ProductView(store, false, 120.dp) else StText("👖 Ver prenda", size = 13)
                }
            }
        }
        StBox(Modifier.fillMaxWidth()) {
            StText("Telas y colores", true, 13)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                store.fabrics.forEach { f -> StBox(selected = f.id == fabric.id, onClick = { store.setFabric(f.id) }) { StText(f.name, size = 10) } }
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(0xFFF4F4F4, 0xFF1C2D5A, 0xFFC62035, 0xFF5B7FD0, 0xFFF08BBB, 0xFF5F7444, 0xFFC9AA80).forEach { c ->
                    Box(Modifier.size(30.dp).background(Color(c), CircleShape).border(1.dp, Borde, CircleShape)
                        .clickable { store.updateFabric(fabric.copy(color = c)) })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StBox(Modifier.weight(1f), onClick = { go(Screen.WORKSHOP) }) { StText("🧵 Confección y máquinas") }
            StBox(Modifier.weight(1f), true, { go(Screen.NESTING) }) { StText("🖨 Exportar PDF", true) }
        }
    }
}

private fun com.amuli.studiocad.parametric.GarmentConfig.isTopGarment() = group != com.amuli.studiocad.parametric.GarmentGroup.BOTTOM

@Composable
fun ProjectsDialog(store: AppStore, onClose: () -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("amuli_projects", Context.MODE_PRIVATE)
    var list by remember { mutableStateOf(JSONArray(prefs.getString("list", "[]"))) }
    var name by remember { mutableStateOf("") }
    fun write(a: JSONArray) { prefs.edit().putString("list", a.toString()).apply(); list = a }
    AlertDialog(onDismissRequest = onClose, confirmButton = { TextButton(onClose) { Text("Cerrar") } }, title = { Text("Proyectos") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            OutlinedTextField(name, { name = it }, label = { Text("Nombre del proyecto") }, singleLine = true)
            TextButton(enabled = name.isNotBlank(), onClick = {
                val a = JSONArray(list.toString())
                a.put(JSONObject().put("n", name.trim()).put("s", store.size).put("f", store.fabricId).put("g", Codec.encodeGarment(store.garment)))
                write(a); name = ""
            }) { Text("Guardar diseño actual") }
            for (i in 0 until list.length()) {
                val p = list.getJSONObject(i)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(modifier = Modifier.weight(1f), onClick = {
                        store.updateGarment(Codec.decodeGarment(p.getJSONObject("g"))); store.updateSize(p.getString("s")); store.setFabric(p.getString("f")); onClose()
                    }) { Text(p.getString("n") + " · talla " + p.getString("s")) }
                    TextButton({ val a = JSONArray(list.toString()); a.remove(i); write(a) }) { Text("Borrar") }
                }
            }
        }
    })
}
