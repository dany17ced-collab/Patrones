package com.amuli.studiocad.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun VirtualRuler(modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawLine(Color.Black, androidx.compose.ui.geometry.Offset(0f,0f), androidx.compose.ui.geometry.Offset(size.width,0f), strokeWidth = 2f)
    }
}
