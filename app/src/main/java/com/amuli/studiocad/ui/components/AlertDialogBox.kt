package com.amuli.studiocad.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable

@Composable
fun AlertDialogBox(show: Boolean, onDismiss: () -> Unit) {
    if(show) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Aviso") },
            confirmButton = { Button(onClick = onDismiss) { Text("OK") } }
        )
    }
}
