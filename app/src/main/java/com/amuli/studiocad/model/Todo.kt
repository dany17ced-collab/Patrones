package com.amuli.studiocad.model

data class Todo(
    val id: String,
    val title: String,
    val completed: Boolean,
    val dueDate: Long
)
