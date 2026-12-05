package com.amuli.studiocad.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun LayoutCanvas(modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawRect(Color.LightGray, androidx.compose.ui.geometry.Offset(0f,0f), size)
    }
}
