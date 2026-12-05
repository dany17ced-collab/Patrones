package com.amuli.studiocad.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

@Composable
fun AlertDialogExample(show: Boolean, onDismiss: () -> Unit, title: String, text: String) {
    if (show) {
        AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(text) }, confirmButton = {})
    }
}
