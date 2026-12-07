package com.amuli.studiocad.parametric

enum class Season(val label: String) {
    SUMMER("Verano"),
    AUTUMN("Otoño"),
    WINTER("Invierno"),
    MID("Media estación")
}

enum class GarmentGroup(val label: String) {
    TOP("Polos, camisas y tops"),
    WINTER("Abrigo e invierno"),
    BOTTOM("Pantalones y shorts")
}

enum class SleeveStyle(val label: String) {
    NONE("Manga cero / bividí"),
    SHORT("Manga corta"),
    LONG("Manga larga"),
    RAGLAN_SHORT("Ranglán corta"),
    RAGLAN_LONG("Ranglán larga")
}

enum class CuffStyle(val label: String) {
    NONE("Sin puño"),
    RIB("Puño en rib"),
    SHIRT("Puño camisero")
}

enum class CollarStyle(val label: String) {
    NONE("Sin cuello"),
    ROUND_RIB("Redondo (rib)"),
    V_POINT("En V punta"),
    V_CROSS("En V cruzado"),
    SHIRT("Camisero con pie"),
    BOX("Camisero box (piqué)"),
    MANDARIN("Chino / mao"),
    TURTLE("Tortuga / alto")
}

enum class PlacketStyle(val label: String) {
    NONE("Sin abertura"),
    POLO("Tapeta de polo"),
    SHIRT("Pechera camisera"),
    HIDDEN("Pechera oculta"),
    ZIP_FULL("Cierre completo"),
    ZIP_HALF("Medio cierre")
}

enum class PocketStyle(val label: String) {
    PATCH_ROUND("Parche redondeado"),
    PATCH_POINT("Parche en punta"),
    PATCH_FLAP("Parche con tapa"),
    CARGO("Cargo con fuelle"),
    KANGAROO("Canguro"),
    SIDE_DIAGONAL("Diagonal / costado"),
    WELT("Ojal / vivo")
}

enum class HoodStyle(val label: String) {
    NONE("Sin capucha"),
    TWO_PIECE("Capucha 2 piezas"),
    THREE_PIECE("Capucha 3 piezas")
}

enum class HemStyle(val label: String) {
    PLAIN("Basta simple"),
    RIB_BAND("Puño en basta (rib)")
}

enum class WaistStyle(val label: String) {
    ELASTIC("Pretina elástica"),
    STRAIGHT("Pretina recta"),
    ANATOMIC("Pretina anatómica")
}

enum class LegStyle(val label: String) {
    STRAIGHT("Recto"),
    JOGGER("Jogger"),
    CARGO("Cargo"),
    SHORT("Short"),
    SHORT_CUFF("Short con puño"),
    BERMUDA("Bermuda")
}

data class TopConfig(
    val sleeve: SleeveStyle = SleeveStyle.SHORT,
    val cuff: CuffStyle = CuffStyle.NONE,
    val collar: CollarStyle = CollarStyle.ROUND_RIB,
    val placket: PlacketStyle = PlacketStyle.NONE,
    val pockets: List<PocketStyle> = emptyList(),
    val hem: HemStyle = HemStyle.PLAIN,
    val hood: HoodStyle = HoodStyle.NONE,
    val lengthFactor: Double = 1.45,
    val easeBase: Double = 90.0
)

data class BottomConfig(
    val leg: LegStyle = LegStyle.STRAIGHT,
    val waist: WaistStyle = WaistStyle.ELASTIC,
    val pockets: List<PocketStyle> = emptyList(),
    val easeHip: Double = 50.0
)

/** Una prenda = un preset + módulos editables. isTop decide qué configuración se usa. */
data class GarmentConfig(
    val id: String,
    val name: String,
    val group: GarmentGroup,
    val seasons: Set<Season>,
    val isTop: Boolean,
    val top: TopConfig,
    val bottom: BottomConfig
)

object Presets {
    private val ALL_SEASONS: Set<Season> = setOf(Season.SUMMER, Season.AUTUMN, Season.WINTER, Season.MID)

    private fun top(
        id: String,
        name: String,
        group: GarmentGroup,
        seasons: Set<Season>,
        cfg: TopConfig
    ): GarmentConfig = GarmentConfig(id, name, group, seasons, true, cfg, BottomConfig())

    private fun bottom(
        id: String,
        name: String,
        seasons: Set<Season>,
        cfg: BottomConfig
    ): GarmentConfig = GarmentConfig(id, name, GarmentGroup.BOTTOM, seasons, false, TopConfig(), cfg)

    private val summer: Set<Season> = setOf(Season.SUMMER, Season.MID)
    private val cold: Set<Season> = setOf(Season.AUTUMN, Season.WINTER)
    private val mid: Set<Season> = setOf(Season.AUTUMN, Season.MID)

    val all: List<GarmentConfig> = listOf(
        top(
            "tee", "Camiseta básica", GarmentGroup.TOP, summer,
            TopConfig(sleeve = SleeveStyle.SHORT, collar = CollarStyle.ROUND_RIB)
        ),
        top(
            "polo_basico", "Polo básico (manga corta)", GarmentGroup.TOP, summer,
            TopConfig(sleeve = SleeveStyle.SHORT, collar = CollarStyle.BOX, placket = PlacketStyle.POLO)
        ),
        top(
            "polo_ml", "Polo manga larga", GarmentGroup.TOP, mid,
            TopConfig(
                sleeve = SleeveStyle.LONG, cuff = CuffStyle.RIB,
                collar = CollarStyle.BOX, placket = PlacketStyle.POLO
            )
        ),
        top(
            "polo_cero", "Polo manga cero / bividí", GarmentGroup.TOP, summer,
            TopConfig(sleeve = SleeveStyle.NONE, collar = CollarStyle.BOX, placket = PlacketStyle.POLO)
        ),
        top(
            "polo_ranglan", "Polo ranglán", GarmentGroup.TOP, summer,
            TopConfig(sleeve = SleeveStyle.RAGLAN_SHORT, collar = CollarStyle.BOX, placket = PlacketStyle.POLO)
        ),
        top(
            "polo_puno", "Polo con puño en manga y basta", GarmentGroup.TOP, mid,
            TopConfig(
                sleeve = SleeveStyle.SHORT, cuff = CuffStyle.RIB, collar = CollarStyle.BOX,
                placket = PlacketStyle.POLO, hem = HemStyle.RIB_BAND
            )
        ),
        top(
            "polo_chino", "Polo cuello chino (nerú / mao)", GarmentGroup.TOP, summer,
            TopConfig(sleeve = SleeveStyle.SHORT, collar = CollarStyle.MANDARIN, placket = PlacketStyle.POLO)
        ),
        top(
            "polo_chino_pechera", "Cuello chino con pechera camisera", GarmentGroup.TOP, summer,
            TopConfig(sleeve = SleeveStyle.SHORT, collar = CollarStyle.MANDARIN, placket = PlacketStyle.SHIRT)
        ),
        top(
            "camisa", "Camisa clásica", GarmentGroup.TOP, mid,
            TopConfig(
                sleeve = SleeveStyle.LONG, cuff = CuffStyle.SHIRT, collar = CollarStyle.SHIRT,
                placket = PlacketStyle.SHIRT, pockets = listOf(PocketStyle.PATCH_ROUND),
                lengthFactor = 1.55, easeBase = 110.0
            )
        ),
        top(
            "camisa_sport", "Camisa sport (manga corta)", GarmentGroup.TOP, summer,
            TopConfig(
                sleeve = SleeveStyle.SHORT, collar = CollarStyle.SHIRT,
                placket = PlacketStyle.SHIRT, pockets = listOf(PocketStyle.PATCH_POINT),
                lengthFactor = 1.5, easeBase = 110.0
            )
        ),
        top(
            "crop", "Crop top", GarmentGroup.TOP, summer,
            TopConfig(sleeve = SleeveStyle.SHORT, collar = CollarStyle.ROUND_RIB, lengthFactor = 1.0, easeBase = 50.0)
        ),
        top(
            "top_dep", "Top deportivo", GarmentGroup.TOP, summer,
            TopConfig(sleeve = SleeveStyle.NONE, collar = CollarStyle.ROUND_RIB, lengthFactor = 0.95, easeBase = 40.0)
        ),
        top(
            "sudadera", "Sudadera / polera cerrada", GarmentGroup.WINTER, cold,
            TopConfig(
                sleeve = SleeveStyle.LONG, cuff = CuffStyle.RIB, collar = CollarStyle.ROUND_RIB,
                hem = HemStyle.RIB_BAND, lengthFactor = 1.5, easeBase = 140.0
            )
        ),
        top(
            "polera_capucha", "Polera con capucha y canguro (2 piezas)", GarmentGroup.WINTER, cold,
            TopConfig(
                sleeve = SleeveStyle.LONG, cuff = CuffStyle.RIB, collar = CollarStyle.NONE,
                hem = HemStyle.RIB_BAND, hood = HoodStyle.TWO_PIECE,
                pockets = listOf(PocketStyle.KANGAROO), lengthFactor = 1.5, easeBase = 140.0
            )
        ),
        top(
            "polera_capucha3", "Polera con capucha de 3 piezas", GarmentGroup.WINTER, cold,
            TopConfig(
                sleeve = SleeveStyle.LONG, cuff = CuffStyle.RIB, collar = CollarStyle.NONE,
                hem = HemStyle.RIB_BAND, hood = HoodStyle.THREE_PIECE,
                pockets = listOf(PocketStyle.KANGAROO), lengthFactor = 1.5, easeBase = 140.0
            )
        ),
        top(
            "casaca_bomber", "Casaca bomber con cierre", GarmentGroup.WINTER, cold,
            TopConfig(
                sleeve = SleeveStyle.LONG, cuff = CuffStyle.RIB, collar = CollarStyle.ROUND_RIB,
                placket = PlacketStyle.ZIP_FULL, hem = HemStyle.RIB_BAND,
                pockets = listOf(PocketStyle.WELT), lengthFactor = 1.4, easeBase = 150.0
            )
        ),
        top(
            "casaca_dep", "Casaca deportiva con cierre", GarmentGroup.WINTER, mid,
            TopConfig(
                sleeve = SleeveStyle.RAGLAN_LONG, cuff = CuffStyle.RIB, collar = CollarStyle.MANDARIN,
                placket = PlacketStyle.ZIP_FULL, hem = HemStyle.RIB_BAND,
                pockets = listOf(PocketStyle.WELT), lengthFactor = 1.5, easeBase = 150.0
            )
        ),
        top(
            "casaca_capucha", "Casaca con capucha y cierre", GarmentGroup.WINTER, cold,
            TopConfig(
                sleeve = SleeveStyle.LONG, cuff = CuffStyle.RIB, collar = CollarStyle.NONE,
                placket = PlacketStyle.ZIP_FULL, hem = HemStyle.RIB_BAND, hood = HoodStyle.TWO_PIECE,
                pockets = listOf(PocketStyle.WELT), lengthFactor = 1.5, easeBase = 150.0
            )
        ),
        top(
            "chaleco", "Chaleco acolchado / polar", GarmentGroup.WINTER, cold,
            TopConfig(
                sleeve = SleeveStyle.NONE, collar = CollarStyle.MANDARIN, placket = PlacketStyle.ZIP_FULL,
                pockets = listOf(PocketStyle.WELT), lengthFactor = 1.5, easeBase = 150.0
            )
        ),
        top(
            "tortuga", "Polera cuello tortuga / alto", GarmentGroup.WINTER, cold,
            TopConfig(
                sleeve = SleeveStyle.LONG, cuff = CuffStyle.RIB, collar = CollarStyle.TURTLE,
                lengthFactor = 1.45, easeBase = 60.0
            )
        ),
        bottom(
            "pant_recto", "Pantalón clásico recto", ALL_SEASONS,
            BottomConfig(LegStyle.STRAIGHT, WaistStyle.STRAIGHT, listOf(PocketStyle.SIDE_DIAGONAL), 50.0)
        ),
        bottom(
            "pant_buzo", "Pantalón de buzo deportivo", cold,
            BottomConfig(LegStyle.STRAIGHT, WaistStyle.ELASTIC, listOf(PocketStyle.SIDE_DIAGONAL), 60.0)
        ),
        bottom(
            "jogger", "Jogger (pretina elástica y puño)", mid,
            BottomConfig(LegStyle.JOGGER, WaistStyle.ELASTIC, listOf(PocketStyle.SIDE_DIAGONAL), 60.0)
        ),
        bottom(
            "cargo", "Pantalón cargo", ALL_SEASONS,
            BottomConfig(
                LegStyle.CARGO, WaistStyle.STRAIGHT,
                listOf(PocketStyle.SIDE_DIAGONAL, PocketStyle.CARGO), 70.0
            )
        ),
        bottom(
            "short_basico", "Short básico", summer,
            BottomConfig(LegStyle.SHORT, WaistStyle.STRAIGHT, listOf(PocketStyle.SIDE_DIAGONAL), 50.0)
        ),
        bottom(
            "short_dep", "Short deportivo", summer,
            BottomConfig(LegStyle.SHORT, WaistStyle.ELASTIC, listOf(PocketStyle.SIDE_DIAGONAL), 60.0)
        ),
        bottom(
            "short_puno", "Short con puño", summer,
            BottomConfig(LegStyle.SHORT_CUFF, WaistStyle.ELASTIC, listOf(PocketStyle.SIDE_DIAGONAL), 60.0)
        ),
        bottom(
            "bermuda", "Bermuda", summer,
            BottomConfig(LegStyle.BERMUDA, WaistStyle.STRAIGHT, listOf(PocketStyle.SIDE_DIAGONAL), 55.0)
        )
    )

    fun byId(id: String): GarmentConfig {
        for (g in all) if (g.id == id) return g
        return all[0]
    }
}
