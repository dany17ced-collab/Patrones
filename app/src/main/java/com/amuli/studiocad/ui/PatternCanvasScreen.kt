package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun PatternCanvasScreen() {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "✏️ Dibujo del Patrón")
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(color = Color.Black, start = androidx.compose.ui.geometry.Offset(50f,50f), end = androidx.compose.ui.geometry.Offset(200f,50f), strokeWidth = 2f)
        }
    }
}
