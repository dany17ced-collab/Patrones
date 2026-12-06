package com.amuli.studiocad.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SearchBar
import androidx.compose.runtime.Composable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchBarComponent() {
    SearchBar(query = "", onQueryChange = {}, onSearch = {}, active = false, onActiveChange = {}) {}
}
