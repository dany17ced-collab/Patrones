package com.amuli.studiocad.parametric

import com.amuli.studiocad.cad.PatternPiece

/** Resultado de una revisión de calce entre dos piezas que se cosen entre sí (medidas en mm). */
class FitResult(
    val title: String,
    val aLabel: String,
    val a: Double,
    val bLabel: String,
    val b: Double,
    val verdict: String,
    /** 1 = bien, 2 = revisar */
    val level: Int
)

object FitCheck {

    fun check(pieces: List<PatternPiece>): List<FitResult> {
        val out = ArrayList<FitResult>()
        val front = pieces.firstOrNull { it.name == "Delantero" }
        val back = pieces.firstOrNull { it.name == "Espalda" }
        val sleeve = pieces.firstOrNull { it.name == "Manga" }
        if (front != null && back != null && sleeve != null &&
            front.nodes.size >= 6 && back.nodes.size >= 6 && sleeve.nodes.size == 5
        ) {
            val arm = front.edgeLen(2) + back.edgeLen(2)
            val cap = sleeve.edgeLen(0) + sleeve.edgeLen(1)
            val diff = cap - arm
            val verdict: String
            val level: Int
            if (diff < -3.0) {
                verdict = "Copa MUY CORTA: la manga tira de la sisa y la prenda se levanta al mover el brazo."
                level = 2
            } else if (diff <= 25.0) {
                verdict = "Coincide bien: la copa es igual o apenas más larga que la sisa (lo normal en tejido de punto)."
                level = 1
            } else if (diff <= 45.0) {
                verdict = "Copa algo larga: la manga se frunce o hace arrugas en el hombro."
                level = 2
            } else {
                verdict = "Copa MUY LARGA: la manga queda holgada, colgada y con exceso de tela en la sisa."
                level = 2
            }
            out.add(FitResult("Manga con sisa del cuerpo", "Sisa (delantero + espalda)", arm, "Copa de la manga", cap, verdict, level))
        }
        if (front != null && back != null && front.nodes.isNotEmpty() && back.nodes.isNotEmpty()) {
            val neck = 2.0 * (front.edgeLen(0) + back.edgeLen(0))
            val collar = pieces.firstOrNull { it.group == "Cuello" && !it.name.lowercase().contains("pie de") }
            if (collar != null && neck > 50.0) {
                val len = collar.bounds().w
                val r = len / neck
                val rib = collar.name.lowercase().contains("rib")
                val verdict: String
                val level: Int
                if (rib) {
                    if (r < 0.78) {
                        verdict = "Cuello muy chico: el rib tira, ahoga y el escote se frunce."
                        level = 2
                    } else if (r <= 0.92) {
                        verdict = "Cuello bien: el rib es 80–92 % del contorno del escote."
                        level = 1
                    } else if (r <= 1.0) {
                        verdict = "Cuello algo grande: el rib queda flojo, se abre un poco."
                        level = 2
                    } else {
                        verdict = "Cuello muy grande: el rib ondula y se abre."
                        level = 2
                    }
                } else {
                    if (r < 0.97) {
                        verdict = "Cuello chico para el escote: no alcanza a cerrar bien."
                        level = 2
                    } else if (r <= 1.15) {
                        verdict = "Cuello bien: largo parecido al contorno del escote."
                        level = 1
                    } else {
                        verdict = "Cuello grande: sobra largo y se arruga."
                        level = 2
                    }
                }
                out.add(FitResult("Cuello con escote del cuerpo", "Contorno del escote", neck, "Largo del cuello", len, verdict, level))
            }
        }
        return out
    }
}
