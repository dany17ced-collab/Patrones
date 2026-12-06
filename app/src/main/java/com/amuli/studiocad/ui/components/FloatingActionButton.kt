package com.amuli.studiocad.ui.components


import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun FloatingActionButton(text: String, onClick: () -> Unit) {
    androidx.compose.material3.FloatingActionButton(onClick = onClick) {
        Text(text)
    }
}
