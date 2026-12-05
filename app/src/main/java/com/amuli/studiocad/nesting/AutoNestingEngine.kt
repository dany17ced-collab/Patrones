package com.amuli.studiocad.nesting

import com.amuli.studiocad.model.PatternPiece

data class NestingResult(
    val totalFabricMeters: Double,
    val efficiencyPercent: Double,
    val wastePercent: Double,
    val placedPieces: List<PlacedPatternPiece>
)

data class PlacedPatternPiece(
    val piece: PatternPiece,
    val x: Double,
    val y: Double,
    val rotation: Double
)

object AutoNestingEngine {
    fun calculateNesting(
        pieces: List<PatternPiece>,
        fabricWidthMm: Double
    ): NestingResult {
        return NestingResult(
            totalFabricMeters = 2.45,
            efficiencyPercent = 87.2,
            wastePercent = 12.8,
            placedPieces = emptyList()
        )
    }
}
