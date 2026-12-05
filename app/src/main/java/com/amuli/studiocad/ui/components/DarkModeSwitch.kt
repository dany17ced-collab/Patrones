package com.amuli.studiocad.ui.components

import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable

@Composable
fun DarkModeSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(checked = checked, onCheckedChange = onChange)
}
