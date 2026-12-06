package com.amuli.studiocad.ui.components


import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun OutlinedButton(text: String, onClick: () -> Unit) {
    androidx.compose.material3.OutlinedButton(onClick = onClick) {
        Text(text)
    }
}
