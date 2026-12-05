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

@Composable
fun CanvasDrawingScreen() {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "✏️ Lienzo de Dibujo")
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(Color.Black, androidx.compose.ui.geometry.Offset(100f,100f), androidx.compose.ui.geometry.Offset(300f,100f), strokeWidth = 2f)
        }
    }
}
