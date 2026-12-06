package com.amuli.studiocad.ui.components

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun DeleteButton(onClick: () -> Unit) {
    Button(onClick = onClick, colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.Red)) {
        Text("🗑️ Eliminar")
    }
}
