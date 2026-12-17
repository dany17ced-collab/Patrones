package com.amuli.studiocad.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.ui.theme.AppTheme

/** Destinos reales de los accesos principales del estudio. */
enum class Screen { HOME, TABLES, FABRICS, DESIGN, EDITOR, SKETCH, MANNEQUIN, NESTING, STITCHES, FINISHED, WORKSHOP }

@Composable
fun AmuliApp(store: AppStore, crash: String? = null, onCrashShown: () -> Unit = {}) {
    AppTheme(dark = store.dark) {
        var crashText by remember { mutableStateOf(crash) }
        val clip = LocalClipboardManager.current
        val context = LocalContext.current
        var screen by remember { mutableStateOf(Screen.MANNEQUIN) }
        var editing by remember { mutableStateOf<PatternPiece?>(null) }
        var projects by remember { mutableStateOf(false) }
        var help by remember { mutableStateOf(false) }
        val go: (Screen) -> Unit = { screen = it }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding().padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("◬", fontWeight = FontWeight.Bold, fontSize = 36.sp, color = Oro)
                    Column(modifier = Modifier.weight(1f).padding(start = 9.dp)) {
                        Text("AMULÍ", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface, letterSpacing = 2.sp)
                        Text("STUDIO CAD  ·  Diseño • Patronaje • Confección", fontSize = 9.sp, color = MaterialTheme.colorScheme.secondary)
                    }
                    HeaderAction("⌂", "Inicio") { go(Screen.MANNEQUIN) }
                    HeaderAction("▣", "Guardar") { store.save() }
                    HeaderAction("↗", "Compartir") {
                        val summary = "AMULÍ Studio CAD\nPrenda: ${store.garment.name}\nTalla: ${store.size}\nTela: ${store.fabric().name}"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Proyecto AMULÍ Studio CAD")
                            putExtra(Intent.EXTRA_TEXT, summary)
                        }
                        context.startActivity(Intent.createChooser(intent, "Compartir proyecto"))
                    }
                    HeaderAction(if (store.dark) "☼" else "◐", "Tema") { store.updateDark(!store.dark) }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                        .horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    MainTab("♟  Maniquí 3D", screen == Screen.MANNEQUIN) { go(Screen.MANNEQUIN) }
                    MainTab("♧  Moldes", screen == Screen.DESIGN || screen == Screen.EDITOR || screen == Screen.SKETCH) { go(Screen.DESIGN) }
                    MainTab("✎  Diseño", screen == Screen.HOME) { go(Screen.HOME) }
                    MainTab("▤  Medidas", screen == Screen.TABLES) { go(Screen.TABLES) }
                    MainTab("▧  Telas", screen == Screen.FABRICS) { go(Screen.FABRICS) }
                    MainTab("⌁  Puntadas", screen == Screen.STITCHES) { go(Screen.STITCHES) }
                    MainTab("♧  Prenda final", screen == Screen.FINISHED) { go(Screen.FINISHED) }
                    MainTab("▦  Acomodo", screen == Screen.NESTING) { go(Screen.NESTING) }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (screen) {
                        Screen.HOME -> HomeScreen(store, go)
                        Screen.TABLES -> TablesScreen(store)
                        Screen.FABRICS -> FabricsScreen(store)
                        Screen.DESIGN -> DesignScreen(store, openEditor = { p -> editing = p; screen = Screen.EDITOR }, openSketch = { screen = Screen.SKETCH }, openMeasures = { screen = Screen.TABLES })
                        Screen.EDITOR -> {
                            val p = editing
                            if (p != null) EditorScreen(store, p, onClose = { screen = Screen.DESIGN }, onSwitch = { editing = it })
                            else screen = Screen.DESIGN
                        }
                        Screen.SKETCH -> SketchScreen(store, onCancel = { screen = Screen.DESIGN }, onCreated = { p -> editing = p; screen = Screen.EDITOR })
                        Screen.MANNEQUIN -> StudioScreen(store, go)
                        Screen.WORKSHOP -> MannequinScreen(store, go)
                        Screen.NESTING -> NestingScreen(store)
                        Screen.STITCHES -> StitchCatalogScreen(store)
                        Screen.FINISHED -> FinishedGarmentScreen(store)
                    }
                }

                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf("⌂" to "Inicio", "🗀" to "Proyectos", "⤓" to "Exportar", "📖" to "Ayuda").forEach { (icon, label) ->
                        val sel = (label == "Inicio" && screen == Screen.MANNEQUIN) || (label == "Exportar" && screen == Screen.NESTING)
                        NavigationBarItem(selected = sel, onClick = {
                            when (label) {
                                "Inicio" -> go(Screen.MANNEQUIN)
                                "Proyectos" -> projects = true
                                "Exportar" -> go(Screen.NESTING)
                                else -> help = true
                            }
                        }, icon = { Text(icon, fontSize = 20.sp) }, label = { Text(label, fontSize = 10.sp) })
                    }
                }
            }
        }
        if (projects) ProjectsDialog(store) { projects = false }
        if (help) AlertDialog(onDismissRequest = { help = false }, confirmButton = { TextButton({ help = false }) { Text("Entendido") } },
            title = { Text("Ayuda") }, text = { Text("1. Elige género, talla, prenda, tela y color en Inicio.\n2. Toca Molde, Puntada o Prenda para abrir cada pantalla.\n3. Exporta desde Acomodo.\n4. Guarda tus diseños en Proyectos.") })

        val ct = crashText
        if (ct != null) {
            AlertDialog(
                onDismissRequest = { crashText = null; onCrashShown() },
                title = { Text("La app se cerró la última vez") },
                text = { Column(modifier = Modifier.padding(4.dp)) {
                    Text("Copia este texto y envíalo para corregir el error:", fontSize = 12.sp)
                    Text(ct, fontSize = 10.sp)
                } },
                confirmButton = { TextButton(onClick = { clip.setText(AnnotatedString(ct)) }) { Text("Copiar") } },
                dismissButton = { TextButton(onClick = { crashText = null; onCrashShown() }) { Text("Cerrar") } }
            )
        }
    }
}

@Composable
private fun HeaderAction(symbol: String, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }.padding(horizontal = 5.dp, vertical = 2.dp)) {
        Text(symbol, fontSize = 21.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(label, fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MainTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.clickable { onClick() }.background(bg, androidx.compose.foundation.shape.RoundedCornerShape(11.dp))
            .padding(horizontal = 13.dp, vertical = 11.dp), contentAlignment = Alignment.Center
    ) { Text(label, color = fg, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
}
