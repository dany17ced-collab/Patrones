package com.amuli.studiocad.model

data class UndoRedoStack(
    val undoStack: MutableList<SavedCanvasState>,
    val redoStack: MutableList<SavedCanvasState>
)
