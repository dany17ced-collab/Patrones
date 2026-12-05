package com.amuli.studiocad.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun PocketDrawer(modifier: Modifier) {
    Canvas(modifier = modifier) {
        drawRect(Color.Black, androidx.compose.ui.geometry.Offset(200f,200f), androidx.compose.ui.geometry.Size(80f,100f), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
    }
}
