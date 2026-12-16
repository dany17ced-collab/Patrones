package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.mannequin.Body3D
import com.amuli.studiocad.mannequin.BodyModel
import com.amuli.studiocad.mannequin.Scene
import com.amuli.studiocad.mannequin.drawOverlay3D
import com.amuli.studiocad.mannequin.figShoulderHalf
import com.amuli.studiocad.mannequin.label
import com.amuli.studiocad.mannequin.polyPath
import com.amuli.studiocad.model.MeasureKey

/**
 * Maniquí 3D liso que se gira con el dedo y muestra dónde se toma la medida que se está
 * editando (anillo o línea que giran junto con el cuerpo). Doble toque: vuelve al frente.
 */
@Composable
fun MeasureFigure(
    row: Map<MeasureKey, Double>,
    sel: MeasureKey,
    valueText: String,
    dark: Boolean,
    modifier: Modifier,
    cm: Boolean = true
) {
    val bm = remember(row) { BodyModel(row) }
    val body = remember(row) { Body3D(bm) }
    val accent = MaterialTheme.colorScheme.primary
    var yaw by remember { mutableStateOf(0f) }
    var pitch by remember { mutableStateOf(0.1f) }
    val hint = if (dark) Color(0xFF8E98A3) else Color(0xFF7A6E60)

    // las medidas de la espalda se ven mejor de espaldas
    LaunchedEffect(sel) {
        val back = sel == MeasureKey.BACK_WIDTH || sel == MeasureKey.BACK_LENGTH || sel == MeasureKey.RISE_BACK
        yaw = if (back) Math.PI.toFloat() else 0f
        pitch = 0.1f
    }

    Column(modifier = modifier) {
        Text(
            sel.label + ": " + valueText,
            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = accent,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        yaw += dragAmount.x * 0.012f
                        pitch = (pitch + dragAmount.y * 0.008f).coerceIn(-0.1f, 0.6f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        yaw = 0f
                        pitch = 0.1f
                    })
                }
        ) {
            val sc = Scene.fit(bm, size.width, size.height)
            body.draw(this, sc, yaw, pitch, dark)
            if (sel != MeasureKey.HEIGHT) {
                drawHeightArrow(bm, sc, fmtLen(bm.H, cm) + " " + unitName(cm), dark)
            }
            drawOverlay3D(body, sel, row, sc, yaw, pitch, accent)
            label("Arrastra para girar", 10f, size.height - 8f, hint, 22f, false)
        }
    }
}

/** Flecha fija de estatura a la izquierda, como en las fichas de maniquíes de tienda. */
private fun DrawScope.drawHeightArrow(bm: BodyModel, sc: Scene, text: String, dark: Boolean) {
    val col = if (dark) Color(0xFFB9C2CB) else Color(0xFF5E5040)
    val sh = figShoulderHalf(bm)
    val x = sc.x(-(sh + bm.armHalf * 2.0 + bm.armLen * 0.2 + 30.0))
    val y0 = sc.y(0.0)
    val y1 = sc.y(bm.H)
    drawLine(col, Offset(x, y0), Offset(x, y1), strokeWidth = 2.5f)
    drawLine(col, Offset(x - 22f, y0), Offset(x + 22f, y0), strokeWidth = 1.5f)
    drawLine(col, Offset(x - 22f, y1), Offset(x + 22f, y1), strokeWidth = 1.5f)
    drawPath(polyPath(listOf(Offset(x, y0), Offset(x - 7f, y0 + 20f), Offset(x + 7f, y0 + 20f))), col)
    drawPath(polyPath(listOf(Offset(x, y1), Offset(x - 7f, y1 - 20f), Offset(x + 7f, y1 - 20f))), col)
    label(text, x + 12f, (y0 + y1) / 2f, col, 26f, false)
}
