package com.amuli.studiocad.model

data class Project(
    val id: String,
    val name: String,
    val patterns: List<Pattern>,
    val lastOpened: Long
)
