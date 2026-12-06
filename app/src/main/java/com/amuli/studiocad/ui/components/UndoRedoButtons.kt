package com.amuli.studiocad.ui.components

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun UndoRedoButtons(onUndo: () -> Unit, onRedo: () -> Unit) {
    Button(onClick = onUndo) { Text("↩️ Deshacer") }
    Button(onClick = onRedo) { Text("↪️ Rehacer") }
}
