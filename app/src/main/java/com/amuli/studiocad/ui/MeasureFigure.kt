package com.amuli.studiocad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.amuli.studiocad.mannequin.BodyModel
import com.amuli.studiocad.mannequin.BodyPart
import com.amuli.studiocad.mannequin.BodyView
import com.amuli.studiocad.mannequin.Scene
import com.amuli.studiocad.mannequin.drawBody
import com.amuli.studiocad.model.MeasureKey
import kotlin.math.cos
import kotlin.math.sin

/**
 * Figura del maniquí que muestra dónde se toma la medida que se está editando
 * (anillo para contornos, línea con topes para largos y anchos).
 */
@Composable
fun MeasureFigure(
    row: Map<MeasureKey, Double>,
    sel: MeasureKey,
    valueText: String,
    dark: Boolean,
    modifier: Modifier
) {
    val bm = remember(row) { BodyModel(row) }
    val accent = MaterialTheme.colorScheme.primary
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
        ) {
            val sc = Scene.fit(bm, size.width, size.height)
            drawBody(bm, BodyView.FRONT, sc, dark, BodyPart.FULL, false)
            drawMeasure(bm, sel, row, sc, accent)
        }
    }
}

private fun DrawScope.drawMeasure(bm: BodyModel, key: MeasureKey, row: Map<MeasureKey, Double>, sc: Scene, col: Color) {
    val value = row[key] ?: 0.0
    val sw = 5f

    fun ring(cx: Double, y: Double, half: Double) {
        drawOval(
            col, topLeft = Offset(sc.x(cx - half), sc.y(y) - 11f),
            size = Size(sc.len(2.0 * half), 22f), style = Stroke(width = sw)
        )
    }

    fun vline(x: Double, y0: Double, y1: Double) {
        val a = Offset(sc.x(x), sc.y(y0))
        val b = Offset(sc.x(x), sc.y(y1))
        drawLine(col, a, b, strokeWidth = sw)
        drawLine(col, Offset(a.x - 12f, a.y), Offset(a.x + 12f, a.y), strokeWidth = sw)
        drawLine(col, Offset(b.x - 12f, b.y), Offset(b.x + 12f, b.y), strokeWidth = sw)
    }

    fun hline(y: Double, x0: Double, x1: Double) {
        val a = Offset(sc.x(x0), sc.y(y))
        val b = Offset(sc.x(x1), sc.y(y))
        drawLine(col, a, b, strokeWidth = sw)
        drawLine(col, Offset(a.x, a.y - 12f), Offset(a.x, a.y + 12f), strokeWidth = sw)
        drawLine(col, Offset(b.x, b.y - 12f), Offset(b.x, b.y + 12f), strokeWidth = sw)
    }

    val ang = 0.14
    val armX = bm.shoulderHalf - bm.armHalf * 0.9
    val armY = bm.shY + bm.drop + bm.armHalf * 0.6

    when (key) {
        MeasureKey.HEIGHT -> vline(bm.shoulderHalf * 2.0, 0.0, bm.H)
        MeasureKey.CHEST -> ring(0.0, bm.armpitY + 20.0, bm.chestHalf * 1.05)
        MeasureKey.WAIST -> ring(0.0, bm.waistY, bm.waistHalf * 1.06)
        MeasureKey.HIP -> ring(0.0, bm.hipY, bm.hipHalf * 1.05)
        MeasureKey.BACK_WIDTH -> hline(bm.shY + (bm.armpitY - bm.shY) * 0.45, -bm.shoulderHalf * 0.78, bm.shoulderHalf * 0.78)
        MeasureKey.SHOULDER_DROP -> {
            hline(bm.shY, bm.neckHalf, bm.shoulderHalf * 0.95)
            vline(bm.shoulderHalf * 0.92, bm.shY, bm.shY + bm.drop)
        }
        MeasureKey.NECK -> ring(0.0, bm.shY - 24.0, bm.neckHalf * 1.12)
        MeasureKey.FRONT_LENGTH -> vline(bm.chestHalf * 0.55, bm.shY, bm.shY + value)
        MeasureKey.BACK_LENGTH -> vline(-bm.chestHalf * 0.55, bm.shY, bm.shY + value)
        MeasureKey.SLEEVE_SHORT, MeasureKey.SLEEVE_LONG -> {
            val sx = bm.shoulderHalf * 0.95
            val sy = bm.shY + bm.drop * 0.8
            val a = Offset(sc.x(sx), sc.y(sy))
            val b = Offset(sc.x(sx + sin(ang) * value), sc.y(sy + cos(ang) * value))
            drawLine(col, a, b, strokeWidth = sw)
            drawLine(col, Offset(a.x - 12f, a.y), Offset(a.x + 12f, a.y), strokeWidth = sw)
            drawLine(col, Offset(b.x - 12f, b.y), Offset(b.x + 12f, b.y), strokeWidth = sw)
        }
        MeasureKey.ARM -> ring(armX + sin(ang) * bm.armLen * 0.3, armY + cos(ang) * bm.armLen * 0.3, bm.armHalf * 1.12)
        MeasureKey.CUFF -> ring(armX + sin(ang) * bm.armLen * 0.97, armY + cos(ang) * bm.armLen * 0.97, bm.wristHalf * 1.25)
        MeasureKey.PANTS_LENGTH, MeasureKey.SHORT_LENGTH -> vline(bm.hipHalf * 1.2, bm.waistY, bm.waistY + value)
        MeasureKey.RISE_FRONT -> vline(bm.hipHalf * 0.12, bm.waistY, bm.waistY + value)
        MeasureKey.RISE_BACK -> vline(-bm.hipHalf * 0.12, bm.waistY, bm.waistY + value)
        MeasureKey.THIGH -> ring(bm.hipHalf * 0.5, bm.crotchY + 25.0, bm.thighHalf * 1.06)
        MeasureKey.KNEE -> ring(bm.hipHalf * 0.46, bm.kneeY, bm.kneeHalf * 1.08)
        MeasureKey.HEM -> ring(bm.hipHalf * 0.4, bm.ankleY - 6.0, bm.ankleHalf * 1.2)
    }
}
