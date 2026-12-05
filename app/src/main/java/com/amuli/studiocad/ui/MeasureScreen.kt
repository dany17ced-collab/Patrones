package com.amuli.studiocad.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun MeasureScreen() {
    var chest by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    var hip by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "📏 Ingresar Medidas")

        OutlinedTextField(
            value = chest,
            onValueChange = { chest = it },
            label = { Text("Contorno de pecho") }
        )

        OutlinedTextField(
            value = waist,
            onValueChange = { waist = it },
            label = { Text("Cintura") }
        )

        OutlinedTextField(
            value = hip,
            onValueChange = { hip = it },
            label = { Text("Cadera") }
        )

        Button(onClick = {}) {
            Text("Guardar Medidas")
        }
    }
}
