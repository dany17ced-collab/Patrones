package com.amuli.studiocad.ui.components

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun ZoomControls(onZoomIn: () -> Unit, onZoomOut: () -> Unit) {
    Button(onClick = onZoomIn) {
        Text("➕")
    }
    Button(onClick = onZoomOut) {
        Text("➖")
    }
}
