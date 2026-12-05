package com.amuli.studiocad.cad

data class BezierNode(
    var x: Double,
    var y: Double,
    var controlX1: Double = 0.0,
    var controlY1: Double = 0.0,
    var controlX2: Double = 0.0,
    var controlY2: Double = 0.0,
    var isCorner: Boolean = false
)
