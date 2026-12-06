package com.amuli.studiocad.ui.components

import androidx.compose.material3.Button
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun DrawingToolBar() {
    Row {
        Button(onClick = {}) { Text("Línea") }
        Button(onClick = {}) { Text("Curva") }
        Button(onClick = {}) { Text("Borrar") }
    }
}
