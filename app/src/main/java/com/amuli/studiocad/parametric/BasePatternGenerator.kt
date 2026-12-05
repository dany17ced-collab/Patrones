package com.amuli.studiocad.parametric

import com.amuli.studiocad.cad.BezierNode
import com.amuli.studiocad.model.PatternPiece
import com.amuli.studiocad.model.SizeTable

object BasePatternGenerator {
    fun generateBasicTShirtBody(sizeTable: SizeTable): PatternPiece {
        val chest = sizeTable.measurements.first { it.name == "Contorno Pecho" }.valueMm
        return PatternPiece(
            id = "body_${sizeTable.sizeLabel}",
            name = "Cuerpo Básico",
            nodes = mutableListOf(
                BezierNode(0.0, 0.0),
                BezierNode(chest / 2, 0.0),
                BezierNode(chest / 2, 450.0),
                BezierNode(0.0, 450.0)
            ),
            sizeReference = sizeTable.sizeLabel
        )
    }
}
