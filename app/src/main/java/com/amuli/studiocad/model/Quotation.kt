package com.amuli.studiocad.model

data class Quotation(
    val id: String,
    val clientId: String,
    val total: Double,
    val validUntil: Long
)
