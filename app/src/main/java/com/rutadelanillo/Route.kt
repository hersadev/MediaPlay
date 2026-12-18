package com.rutadelanillo

/** Tipo de paisaje que se dibuja para cada zona. */
enum class Kind {
    SHIRE, FOREST, DOWNS, TOWN, MARSH, HILLTOP, TROLLS, FORD, VALLEY, HOLLIN, SNOW,
    CAVE, GOLDEN, RIVER, FALLS, ROCKS, DEADMARSH, ITHILIEN, PASS, ASH, VOLCANO
}

data class Zone(
    val index: Int,
    val name: String,
    val startKm: Double,
    val kind: Kind,
    val blurb: String,
)

object Route {
    /** Distancia total aproximada desde la Comarca hasta el Monte del Destino. */
    const val TOTAL_KM = 2860.0

    private val raw = listOf(
        Triple("La Comarca", 0.0, Kind.SHIRE) to "Colinas verdes, huertos y caminos tranquilos.",
        Triple("El Bosque Viejo", 80.0, Kind.FOREST) to "Árboles antiguos que parecen moverse cuando no miras.",
        Triple("Las Quebradas de los Túmulos", 120.0, Kind.DOWNS) to "Lomas con piedras erguidas y mucha niebla.",
        Triple("Bree", 200.0, Kind.TOWN) to "Un pueblo con posada donde se cruzan los caminos.",
        Triple("Las Ciénagas de Moscagua", 240.0, Kind.MARSH) to "Agua estancada, juncos y mosquitos.",
        Triple("La Cima de los Vientos", 380.0, Kind.HILLTOP) to "Una colina con las ruinas de una vieja torre de vigía.",
        Triple("Las Landas de los Trolls", 470.0, Kind.TROLLS) to "Rocas enormes con formas extrañas y bosques de pinos.",
        Triple("El Vado del Bruinen", 660.0, Kind.FORD) to "El río que marca la frontera de Rivendel.",
        Triple("Rivendel", 737.0, Kind.VALLEY) to "Un valle escondido de cascadas y casas élficas.",
        Triple("Acebeda", 1050.0, Kind.HOLLIN) to "Tierras de acebos y ruinas al pie de las montañas.",
        Triple("El Caradhras", 1200.0, Kind.SNOW) to "Un paso de montaña cubierto de nieve.",
        Triple("Moria", 1290.0, Kind.CAVE) to "Salas y columnas interminables bajo la montaña.",
        Triple("Lothlórien", 1400.0, Kind.GOLDEN) to "Un bosque de árboles altísimos y hojas doradas.",
        Triple("El Río Anduin", 1560.0, Kind.RIVER) to "Muchos días de barca río abajo.",
        Triple("Las cataratas de Rauros", 2050.0, Kind.FALLS) to "El río se despeña entre acantilados y estatuas.",
        Triple("Emyn Muil", 2110.0, Kind.ROCKS) to "Un laberinto de rocas afiladas.",
        Triple("Las Ciénagas de los Muertos", 2240.0, Kind.DEADMARSH) to "Pantanos con luces pálidas bajo el agua.",
        Triple("Ithilien", 2400.0, Kind.ITHILIEN) to "Un jardín salvaje de hierbas, flores y cipreses.",
        Triple("Cirith Ungol", 2600.0, Kind.PASS) to "Escaleras empinadas hacia una torre oscura.",
        Triple("Mordor", 2680.0, Kind.ASH) to "Llanuras de ceniza bajo un cielo rojizo.",
        Triple("El Monte del Destino", 2800.0, Kind.VOLCANO) to "El último ascenso.",
    )

    val zones: List<Zone> = raw.mapIndexed { i, (t, blurb) -> Zone(i, t.first, t.second, t.third, blurb) }

    fun zoneIndexFor(km: Double): Int = zones.indexOfLast { km >= it.startKm }.coerceAtLeast(0)

    fun endKm(index: Int): Double = zones.getOrNull(index + 1)?.startKm ?: TOTAL_KM

    /** Premios iniciales. Se pueden cambiar desde la app. */
    fun defaultRewards(): MutableList<Reward> = listOf(
        30.0 to "Capricho en Amazon (hasta 20 €)",
        80.0 to "Comida fuera de casa",
        150.0 to "Tarde libre sin obligaciones",
        220.0 to "Cena especial",
        380.0 to "Capricho en Amazon (hasta 40 €)",
        550.0 to "Comida fuera de casa",
        737.0 to "Cena especial al llegar a Rivendel",
        950.0 to "Tarde libre sin obligaciones",
        1150.0 to "Capricho mayor (hasta 60 €)",
        1400.0 to "Cena especial",
        1600.0 to "Comida fuera de casa",
        1850.0 to "Tarde libre sin obligaciones",
        2050.0 to "Capricho mayor (hasta 80 €)",
        2240.0 to "Cena especial",
        2450.0 to "Comida fuera de casa",
        2680.0 to "Día libre completo",
        TOTAL_KM to "Gran premio final",
    ).mapIndexed { i, (km, name) ->
        // Fijos: el ligado a un lugar y el del final, para que el orden sorpresa no los mueva.
        Reward(i + 1L, name, km, order = i, fixed = km == 737.0 || km == TOTAL_KM)
    }.toMutableList()
}
