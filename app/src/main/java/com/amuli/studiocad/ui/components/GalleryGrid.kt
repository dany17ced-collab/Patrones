package com.amuli.studiocad.ui.components

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable

@Composable
fun GalleryGrid() {
    LazyVerticalGrid(columns = GridCells.Fixed(2)) {
        items(6) {
            // Elementos de galería
        }
    }
}
