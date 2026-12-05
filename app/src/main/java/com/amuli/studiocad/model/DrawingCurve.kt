package com.amuli.studiocad.model

data class DrawingCurve(
    val start: DrawingPoint,
    val end: DrawingPoint,
    val control: DrawingPoint
)
