package com.amuli.studiocad.model

data class SizeMeasurement(
    val name: String,
    var valueMm: Double,
    var editable: Boolean = true
)

data class SizeTable(
    val tableName: String,
    val sizeLabel: String,
    val measurements: MutableList<SizeMeasurement>
)
