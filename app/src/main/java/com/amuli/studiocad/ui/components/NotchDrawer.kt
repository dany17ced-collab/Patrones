package com.amuli.studiocad.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun NotchDrawer(modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawLine(Color.Black, androidx.compose.ui.geometry.Offset(50f,50f), androidx.compose.ui.geometry.Offset(70f,70f), strokeWidth = 2f)
    }
}
