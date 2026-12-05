package com.amuli.studiocad.ui.components

import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable

@Composable
fun SwitchComponent(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(checked = checked, onCheckedChange = onCheckedChange)
}
