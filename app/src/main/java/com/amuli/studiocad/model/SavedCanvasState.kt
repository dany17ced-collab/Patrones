package com.amuli.studiocad.model

data class SavedCanvasState(
    val lines: List<DrawingLine>,
    val curves: List<DrawingCurve>,
    val scale: Double
)
