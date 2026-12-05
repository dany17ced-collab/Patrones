package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun DrawingCanvasInteractive(modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawLine(Color.Black, androidx.compose.ui.geometry.Offset(50f,50f), androidx.compose.ui.geometry.Offset(250f,50f), strokeWidth = 2f)
    }
}
