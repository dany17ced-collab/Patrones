package com.amuli.studiocad.model

data class MeasurementRecord(
    val id: String,
    val clientId: String,
    val measurements: com.amuli.studiocad.model.Measurements,
    val date: Long
)
