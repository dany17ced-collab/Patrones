package com.amuli.studiocad.model

import java.util.UUID

data class Pattern(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val measurements: Measurements = Measurements(),
    val createdAt: Long = System.currentTimeMillis()
)
