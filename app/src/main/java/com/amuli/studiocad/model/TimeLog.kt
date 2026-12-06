package com.amuli.studiocad.model

data class TimeLog(
    val id: String,
    val projectId: String,
    val minutes: Int,
    val date: Long
)
