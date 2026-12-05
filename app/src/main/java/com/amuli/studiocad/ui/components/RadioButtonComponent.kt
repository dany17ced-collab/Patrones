package com.amuli.studiocad.ui.components

import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable

@Composable
fun RadioButtonComponent(selected: Boolean, onClick: () -> Unit) {
    RadioButton(selected = selected, onClick = onClick)
}
