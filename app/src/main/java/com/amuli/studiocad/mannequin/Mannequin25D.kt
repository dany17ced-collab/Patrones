package com.amuli.studiocad.mannequin

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

@Composable
fun Mannequin25DView(
    viewAngle: MannequinViewAngle,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        drawCircle(color = Color(0xFFD9C8B4), radius = 180f, center = center)
    }
}

enum class MannequinViewAngle {
    FRONT, BACK, LEFT_SIDE, RIGHT_SIDE
}
