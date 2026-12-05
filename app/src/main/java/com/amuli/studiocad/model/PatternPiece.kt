package com.amuli.studiocad.model

import com.amuli.studiocad.cad.BezierNode

data class PatternPiece(
    val id: String,
    val name: String,
    val nodes: MutableList<BezierNode>,
    var grainLineAngle: Double = 0.0,
    var seamAllowanceMm: Double = 10.0,
    var sizeReference: String = ""
)
