package com.amuli.studiocad.ui.components

import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable

@Composable
fun InputField(value: String, onChange: (String) -> Unit) {
    TextField(value = value, onValueChange = onChange)
}
