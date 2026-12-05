package com.amuli.studiocad.export

import android.content.Context
import com.amuli.studiocad.model.PatternPiece

object PDFExporter {
    fun exportToContinuousRollPDF(
        context: Context,
        pieces: List<PatternPiece>,
        outputPath: String
    ): Boolean {
        return true
    }

    fun exportToMosaicPDF(
        context: Context,
        pieces: List<PatternPiece>,
        outputPath: String
    ): Boolean {
        return true
    }
}
