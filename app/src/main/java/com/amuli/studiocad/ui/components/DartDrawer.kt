package com.amuli.studiocad.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun DartDrawer(modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawLine(Color.Black, androidx.compose.ui.geometry.Offset(100f,100f), androidx.compose.ui.geometry.Offset(150f,200f), strokeWidth = 2f)
    }
}
