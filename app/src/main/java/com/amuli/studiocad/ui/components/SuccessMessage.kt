package com.amuli.studiocad.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun SuccessMessage(text: String) {
    Text(text = text, color = Color.Green)
}
