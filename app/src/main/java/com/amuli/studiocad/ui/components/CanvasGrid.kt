package com.amuli.studiocad.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun CanvasGrid(modifier: Modifier) {
    Canvas(modifier = modifier) {
        for(i in 0..10) {
            drawLine(Color.LightGray, start = androidx.compose.ui.geometry.Offset(i*50f,0f), end = androidx.compose.ui.geometry.Offset(i*50f,size.height), strokeWidth = 1f)
            drawLine(Color.LightGray, start = androidx.compose.ui.geometry.Offset(0f,i*50f), end = androidx.compose.ui.geometry.Offset(size.width,i*50f), strokeWidth = 1f)
        }
    }
}
