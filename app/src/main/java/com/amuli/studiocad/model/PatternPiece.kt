package com.amuli.studiocad.model

import com.amuli.studiocad.cad.BezierNode

data class PatternPiece(
    val id: String = "",
    val name: String,
    val nodes: MutableList<BezierNode> = mutableListOf(),
    val sizeReference: String = "",
    val lines: List<DrawingLine> = emptyList(),
    val curves: List<DrawingCurve> = emptyList()
)
