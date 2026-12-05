package com.amuli.studiocad.ui.components

import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable

@Composable
fun StrokeWidthSelector(value: Float, onChange: (Float) -> Unit) {
    Slider(value = value, onValueChange = onChange)
}
