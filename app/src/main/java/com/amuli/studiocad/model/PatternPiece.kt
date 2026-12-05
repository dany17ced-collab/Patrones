package com.amuli.studiocad.model

data class PatternPiece(
    val name: String,
    val lines: List<DrawingLine>,
    val curves: List<DrawingCurve>
)
