package com.amuli.studiocad.ui.components

import androidx.compose.material3.SearchBar
import androidx.compose.runtime.Composable

@Composable
fun SearchBarComponent() {
    SearchBar(query = "", onQueryChange = {}, onSearch = {}, active = false, onActiveChange = {}) {}
}
