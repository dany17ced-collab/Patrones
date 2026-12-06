package com.amuli.studiocad.model

data class Order(
    val id: String,
    val clientId: String,
    val patternId: String,
    val status: String,
    val date: Long
)
