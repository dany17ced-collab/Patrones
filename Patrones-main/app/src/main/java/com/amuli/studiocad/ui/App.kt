package com.amuli.studiocad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.model.AppStore
import com.amuli.studiocad.ui.theme.AppTheme

enum class Screen {
    HOME, TABLES, FABRICS, DESIGN, EDITOR, SKETCH, MANNEQUIN, NESTING
}

@Composable
fun AmuliApp(store: AppStore, crash: String? = null, onCrashShown: () -> Unit = {}) {
    AppTheme(dark = store.dark) {
        var crashText by remember { mutableStateOf(crash) }
        val clip = LocalClipboardManager.current
        var screen by remember { mutableStateOf(Screen.HOME) }
        var editing by remember { mutableStateOf<PatternPiece?>(null) }
        val go: (Screen) -> Unit = { screen = it }

        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Amulí Studio CAD",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clickable { store.updateDark(!store.dark) }
                            .padding(6.dp)
                    ) {
                        Text(if (store.dark) "☀️ Claro" else "🌙 Oscuro", fontSize = 14.sp)
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (screen) {
                        Screen.HOME -> HomeScreen(store, go)
                        Screen.TABLES -> TablesScreen(store)
                        Screen.FABRICS -> FabricsScreen(store)
                        Screen.DESIGN -> DesignScreen(
                            store,
                            openEditor = { p ->
                                editing = p
                                screen = Screen.EDITOR
                            },
                            openSketch = { screen = Screen.SKETCH }
                        )
                        Screen.EDITOR -> {
                            val p = editing
                            if (p != null) {
                                EditorScreen(store, p, onClose = { screen = Screen.DESIGN }, onSwitch = { np -> editing = np })
                            } else {
                                screen = Screen.DESIGN
                            }
                        }
                        Screen.SKETCH -> SketchScreen(
                            store,
                            onCancel = { screen = Screen.DESIGN },
                            onCreated = { p ->
                                editing = p
                                screen = Screen.EDITOR
                            }
                        )
                        Screen.MANNEQUIN -> MannequinScreen(store)
                        Screen.NESTING -> NestingScreen(store)
                    }
                }
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    val items = listOf(
                        Triple(Screen.HOME, "🏠", "Inicio"),
                        Triple(Screen.TABLES, "📏", "Medidas"),
                        Triple(Screen.FABRICS, "🧵", "Telas"),
                        Triple(Screen.DESIGN, "✂️", "Moldes"),
                        Triple(Screen.MANNEQUIN, "👕", "Maniquí"),
                        Triple(Screen.NESTING, "🧩", "Mesa")
                    )
                    for (entry in items) {
                        val sel = screen == entry.first ||
                            (entry.first == Screen.DESIGN && (screen == Screen.EDITOR || screen == Screen.SKETCH))
                        NavigationBarItem(
                            selected = sel,
                            onClick = { screen = entry.first },
                            icon = { Text(entry.second, fontSize = 20.sp) },
                            label = { Text(entry.third, fontSize = 10.sp) }
                        )
                    }
                }
            }
        }

        val ct = crashText
        if (ct != null) {
            AlertDialog(
                onDismissRequest = {
                    crashText = null
                    onCrashShown()
                },
                title = { Text("La app se cerró la última vez") },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()).heightIn(max = 360.dp)) {
                        Text("Copia este texto y envíalo para corregir el error:", fontSize = 12.sp)
                        Text(ct, fontSize = 10.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { clip.setText(AnnotatedString(ct)) }) { Text("Copiar") } },
                dismissButton = {
                    TextButton(onClick = {
                        crashText = null
                        onCrashShown()
                    }) { Text("Cerrar") }
                }
            )
        }
    }
}
