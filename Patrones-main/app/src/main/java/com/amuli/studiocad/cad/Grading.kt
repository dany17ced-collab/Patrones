package com.amuli.studiocad.cad

import com.amuli.studiocad.model.MeasureKey
import com.amuli.studiocad.model.SizeTable

/** Escalado (gradación) de un molde propio a las demás tallas usando la tabla de medidas. */
object Grading {
    val widthKeys: List<MeasureKey> = listOf(
        MeasureKey.CHEST, MeasureKey.HIP, MeasureKey.WAIST, MeasureKey.THIGH,
        MeasureKey.ARM, MeasureKey.NECK, MeasureKey.BACK_WIDTH, MeasureKey.CUFF,
        MeasureKey.KNEE, MeasureKey.HEM
    )
    val lengthKeys: List<MeasureKey> = listOf(
        MeasureKey.FRONT_LENGTH, MeasureKey.BACK_LENGTH, MeasureKey.PANTS_LENGTH,
        MeasureKey.SHORT_LENGTH, MeasureKey.SLEEVE_SHORT, MeasureKey.SLEEVE_LONG,
        MeasureKey.RISE_FRONT, MeasureKey.RISE_BACK, MeasureKey.HEIGHT
    )

    fun factor(table: SizeTable, from: String, to: String, key: MeasureKey): Double {
        val a = table.get(from, key)
        val b = table.get(to, key)
        return if (a > 1.0 && b > 1.0) b / a else 1.0
    }

    /** Una copia de la pieza base por cada talla de la tabla (la talla base queda igual). */
    fun gradeAll(
        table: SizeTable,
        base: PatternPiece,
        baseSize: String,
        wKey: MeasureKey,
        lKey: MeasureKey,
        stamp: Long
    ): List<PatternPiece> {
        val out = ArrayList<PatternPiece>()
        for (s in table.sizes) {
            val scaled = if (s == baseSize) base else base.scaled(factor(table, baseSize, s, wKey), factor(table, baseSize, s, lKey))
            out.add(scaled.copy(id = "custom_" + stamp + "_" + s, sizeLabel = s, group = "Propios"))
        }
        return out
    }
}
