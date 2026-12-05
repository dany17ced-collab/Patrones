package com.amuli.studiocad.model

enum class FabricCategory {
    KNIT, WOVEN
}

data class Fabric(
    val name: String,
    val category: FabricCategory,
    val shrinkageWidthPercent: Double,
    val shrinkageLengthPercent: Double,
    val elasticityFactor: Double
)
