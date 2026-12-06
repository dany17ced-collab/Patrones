package com.amuli.studiocad.ui.components

import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun BottomNavBar() {
    BottomAppBar {
        Text("🏠 Inicio")
        Text("📏 Medidas")
        Text("✂️ Patrones")
    }
}
