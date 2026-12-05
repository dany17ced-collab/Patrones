package com.amuli.studiocad.parametric

import com.amuli.studiocad.model.SizeTable

object ChildrenSizeCurves {
    val availableSizes = listOf("2", "4", "6", "8", "10", "12", "14", "16")

    fun getBaseSizeTable(size: String): SizeTable {
        return SizeTable(
            tableName = "Niños Base",
            sizeLabel = size,
            measurements = mutableListOf(
                com.amuli.studiocad.model.SizeMeasurement("Contorno Pecho", 560.0),
                com.amuli.studiocad.model.SizeMeasurement("Cintura", 540.0),
                com.amuli.studiocad.model.SizeMeasurement("Cadera", 580.0),
                com.amuli.studiocad.model.SizeMeasurement("Largo Talle Delantero", 320.0)
            )
        )
    }
}
