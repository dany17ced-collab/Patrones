package com.amuli.studiocad.ui.components

import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable

@Composable
fun SliderComponent(value: Float, onValueChange: (Float) -> Unit) {
    Slider(value = value, onValueChange = onValueChange)
}
