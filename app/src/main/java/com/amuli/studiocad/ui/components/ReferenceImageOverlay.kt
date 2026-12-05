package com.amuli.studiocad.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

@Composable
fun ReferenceImageOverlay(modifier: Modifier) {
    Image(painter = painterResource(id = android.R.drawable.ic_menu_gallery), contentDescription = null, modifier = modifier)
}
