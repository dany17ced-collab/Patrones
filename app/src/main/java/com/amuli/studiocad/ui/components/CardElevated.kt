package com.amuli.studiocad.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun CardElevated(text: String) {
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
        Text(text = text, modifier = Modifier.padding(16.dp))
    }
}
