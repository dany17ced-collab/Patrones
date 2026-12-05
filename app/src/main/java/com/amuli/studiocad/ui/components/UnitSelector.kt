package com.amuli.studiocad.ui.components

import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun UnitSelector(selected: Boolean, onClick: () -> Unit, label: String) {
    RadioButton(selected = selected, onClick = onClick)
    Text(label)
}
