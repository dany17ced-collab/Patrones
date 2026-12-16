package com.amuli.studiocad.model

enum class MeasureKey(val label: String) {
    HEIGHT("Estatura"),
    CHEST("Contorno de pecho / tórax"),
    WAIST("Cintura"),
    HIP("Cadera"),
    BACK_WIDTH("Ancho de espalda"),
    SHOULDER_DROP("Caída de hombro"),
    NECK("Contorno de cuello"),
    FRONT_LENGTH("Largo de talle delantero"),
    BACK_LENGTH("Largo de talle espalda"),
    SLEEVE_SHORT("Largo de manga corta"),
    SLEEVE_LONG("Largo de manga larga"),
    ARM("Contorno de brazo"),
    CUFF("Contorno de puño"),
    PANTS_LENGTH("Largo de pantalón"),
    SHORT_LENGTH("Largo de short"),
    RISE_FRONT("Altura de tiro delantero"),
    RISE_BACK("Altura de tiro trasero"),
    THIGH("Contorno de muslo"),
    KNEE("Contorno de rodilla"),
    HEM("Contorno de basta")
}

object SizeCatalog {
    val kids: List<String> = listOf("2", "4", "6", "8", "10", "12", "14", "16")
    val adults: List<String> = listOf("XS", "S", "M", "L", "XL", "XXL")
}

/** Valores en milímetros por talla. */
data class SizeTable(
    val id: String,
    val name: String,
    val sizes: List<String>,
    val values: Map<String, Map<MeasureKey, Double>>
) {
    fun get(size: String, key: MeasureKey): Double {
        val r = values[size]
        if (r != null) {
            val v = r[key]
            if (v != null) return v
        }
        return 0.0
    }

    fun row(size: String): Map<MeasureKey, Double> {
        val r = values[size]
        if (r != null) return r
        // talla inexistente: usar la primera
        val first = sizes.firstOrNull()
        if (first != null) {
            val f = values[first]
            if (f != null) return f
        }
        return Defaults.row(true, 3)
    }

    fun withValue(size: String, key: MeasureKey, mm: Double): SizeTable {
        val nv = HashMap<String, Map<MeasureKey, Double>>(values)
        val updated = HashMap<MeasureKey, Double>(row(size))
        updated[key] = mm
        nv[size] = updated
        return copy(values = nv)
    }

    /** Aplica un incremento por talla desde fromSize hacia las tallas siguientes. */
    fun withProgression(fromSize: String, key: MeasureKey, incMm: Double): SizeTable {
        val start = sizes.indexOf(fromSize)
        if (start < 0) return this
        var t = this
        var prev = get(fromSize, key)
        for (i in start + 1 until sizes.size) {
            prev += incMm
            t = t.withValue(sizes[i], key, prev)
        }
        return t
    }

    fun withNewSize(label: String, copyFrom: String): SizeTable {
        if (sizes.contains(label)) return this
        val nv = HashMap<String, Map<MeasureKey, Double>>(values)
        nv[label] = HashMap<MeasureKey, Double>(row(copyFrom))
        return copy(sizes = sizes + label, values = nv)
    }

    fun withoutSize(label: String): SizeTable {
        if (sizes.size <= 1) return this
        val nv = HashMap<String, Map<MeasureKey, Double>>(values)
        nv.remove(label)
        return copy(sizes = sizes.filter { it != label }, values = nv)
    }
}

enum class FabricCategory(val label: String) {
    KNIT("Punto"),
    WOVEN("Plano")
}

/** shrinkW/shrinkL en % (encogimiento), stretch en % (elasticidad/rebote). */
data class Fabric(
    val id: String,
    val name: String,
    val category: FabricCategory,
    val shrinkW: Double,
    val shrinkL: Double,
    val stretch: Double,
    val color: Long
) {
    fun kx(): Double = 1.0 + shrinkW / 100.0
    fun ky(): Double = 1.0 + shrinkL / 100.0

    /** Holgura efectiva: telas elásticas permiten menos holgura. */
    fun ease(baseMm: Double): Double {
        val s = stretch.coerceIn(0.0, 80.0) / 80.0
        return baseMm * (1.0 - s * 0.7)
    }
}

object Defaults {
    private class Prog(
        val kidStart: Double,
        val kidStep: Double,
        val adultStart: Double,
        val adultStep: Double
    )

    // valores en cm
    private val progs: Map<MeasureKey, Prog> = mapOf(
        MeasureKey.HEIGHT to Prog(92.0, 10.0, 160.0, 4.0),
        MeasureKey.CHEST to Prog(53.0, 4.0, 88.0, 6.0),
        MeasureKey.WAIST to Prog(51.0, 3.5, 72.0, 6.0),
        MeasureKey.HIP to Prog(55.0, 4.5, 94.0, 6.0),
        MeasureKey.BACK_WIDTH to Prog(25.0, 1.6, 37.0, 2.0),
        MeasureKey.SHOULDER_DROP to Prog(3.5, 0.15, 4.5, 0.2),
        MeasureKey.NECK to Prog(28.0, 1.0, 36.0, 1.5),
        MeasureKey.FRONT_LENGTH to Prog(24.0, 2.0, 43.0, 1.0),
        MeasureKey.BACK_LENGTH to Prog(23.0, 1.9, 41.0, 1.0),
        MeasureKey.SLEEVE_SHORT to Prog(12.0, 1.2, 20.0, 0.8),
        MeasureKey.SLEEVE_LONG to Prog(36.0, 3.8, 58.0, 1.2),
        MeasureKey.ARM to Prog(17.0, 1.1, 28.0, 2.0),
        MeasureKey.CUFF to Prog(13.0, 0.6, 17.0, 1.0),
        MeasureKey.PANTS_LENGTH to Prog(50.0, 6.5, 98.0, 2.0),
        MeasureKey.SHORT_LENGTH to Prog(28.0, 2.4, 46.0, 1.5),
        MeasureKey.RISE_FRONT to Prog(20.0, 1.2, 24.0, 1.0),
        MeasureKey.RISE_BACK to Prog(24.0, 1.4, 28.0, 1.0),
        MeasureKey.THIGH to Prog(31.0, 2.6, 54.0, 3.0),
        MeasureKey.KNEE to Prog(24.0, 1.8, 38.0, 2.0),
        MeasureKey.HEM to Prog(20.0, 1.4, 36.0, 1.5)
    )

    fun row(kids: Boolean, index: Int): Map<MeasureKey, Double> {
        val m = HashMap<MeasureKey, Double>()
        for (k in MeasureKey.values()) {
            val p = progs[k]
            if (p != null) {
                val cm = if (kids) p.kidStart + p.kidStep * index else p.adultStart + p.adultStep * index
                m[k] = Math.round(cm * 100.0) / 10.0 // cm -> mm con 1 decimal
            }
        }
        return m
    }

    fun kidsTable(): SizeTable {
        val values = HashMap<String, Map<MeasureKey, Double>>()
        for (i in SizeCatalog.kids.indices) values[SizeCatalog.kids[i]] = row(true, i)
        return SizeTable("tabla_ninos", "Niños / Niñas 2–16", SizeCatalog.kids, values)
    }

    fun adultsTable(): SizeTable {
        val values = HashMap<String, Map<MeasureKey, Double>>()
        for (i in SizeCatalog.adults.indices) values[SizeCatalog.adults[i]] = row(false, i)
        return SizeTable("tabla_adultos", "Adultos XS–XXL", SizeCatalog.adults, values)
    }

    fun tables(): List<SizeTable> = listOf(kidsTable(), adultsTable())

    private fun knit(id: String, name: String, sw: Double, sl: Double, st: Double, col: Long): Fabric =
        Fabric(id, name, FabricCategory.KNIT, sw, sl, st, col)

    private fun woven(id: String, name: String, sw: Double, sl: Double, st: Double, col: Long): Fabric =
        Fabric(id, name, FabricCategory.WOVEN, sw, sl, st, col)

    fun fabrics(): List<Fabric> = listOf(
        knit("jersey20", "Jersey 20/1", 4.0, 4.0, 25.0, 0xFFE8B4A0),
        knit("jersey24", "Jersey 24/1", 4.0, 4.0, 25.0, 0xFFE3C2A6),
        knit("jersey30", "Jersey 30/1", 4.0, 4.0, 25.0, 0xFFD9A38C),
        knit("jersey40", "Jersey 40/1", 3.5, 4.0, 28.0, 0xFFCFB8A8),
        knit("jersey50", "Jersey 50/1", 3.0, 3.5, 28.0, 0xFFC9D2D8),
        knit("pima", "Algodón Pima", 4.0, 4.0, 25.0, 0xFFF1DEC4),
        knit("gamuza", "Gamuza Pima", 4.0, 5.0, 20.0, 0xFFD8B58A),
        knit("ft20", "French Terry 20/1", 4.0, 5.0, 15.0, 0xFF9DB4A8),
        knit("ft24", "French Terry 24/1", 4.0, 5.0, 15.0, 0xFF8FA8B5),
        knit("ft30", "French Terry 30/1", 4.0, 5.0, 15.0, 0xFFA8A1C0),
        knit("fran_react", "Franela reactiva", 4.0, 5.0, 12.0, 0xFFC96F4A),
        knit("fran_card", "Franela cardada", 4.0, 5.0, 12.0, 0xFFB5543A),
        knit("fran_perch", "Franela perchada", 4.0, 5.0, 12.0, 0xFF9C4A3A),
        knit("pique", "Piqué", 4.0, 4.0, 20.0, 0xFF3F8F8B),
        knit("interlock", "Interlock", 3.0, 4.0, 25.0, 0xFFE0C36A),
        knit("modal", "Modal", 3.0, 4.0, 30.0, 0xFFB7A7C9),
        knit("viscosa", "Viscosa / Lycra", 3.0, 3.0, 45.0, 0xFFC27A8E),
        knit("rib11", "Rib 1x1 (complemento)", 3.0, 3.0, 80.0, 0xFFD6A25E),
        knit("rib21", "Rib 2x1 (complemento)", 3.0, 3.0, 80.0, 0xFFCB8F4B),
        woven("lino", "Lino", 0.0, 0.0, 0.0, 0xFFD9CDB0),
        woven("popelina", "Popelina", 0.0, 0.0, 0.0, 0xFFBFD3E0),
        woven("drill", "Drill", 0.0, 0.0, 3.0, 0xFFA88F68),
        woven("gabardina", "Gabardina", 0.0, 0.0, 3.0, 0xFF7C8A6A),
        woven("denim", "Denim / Mezclilla", 0.0, 0.0, 3.0, 0xFF3E5C86),
        woven("taslan", "Taslán", 0.0, 0.0, 0.0, 0xFF5A6B7A),
        woven("chalis", "Chalis", 0.0, 0.0, 0.0, 0xFFC98FA0),
        woven("oxford", "Oxford", 0.0, 0.0, 0.0, 0xFFA9C4DA),
        woven("polar", "Polar / Micropolar", 0.0, 0.0, 5.0, 0xFF8E9A7B)
    )
}
