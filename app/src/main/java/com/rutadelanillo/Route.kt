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

/** Un hito dentro de una zona: una parada con nombre en mitad del camino. */
data class Waypoint(
    val index: Int,
    val name: String,
    val km: Double,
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

    /**
     * Hitos dentro de las zonas: pequeñas paradas para que entre una zona y la siguiente nunca
     * pasen más de unos 50 km sin que ocurra nada.
     */
    val waypoints: List<Waypoint> = listOf(
        25.0 to ("La Colina queda atrás" to "Miras atrás por última vez: tu casa se pierde entre las colinas."),
        55.0 to ("La balsadera" to "Una barca cruza el río al anochecer. Al otro lado, el bosque."),
        100.0 to ("El Sauce Viejo" to "Un árbol enorme junto al río que da mucho, mucho sueño."),
        145.0 to ("La casa de la colina" to "Una casa acogedora con el fuego encendido y canciones hasta tarde."),
        170.0 to ("Entre la niebla" to "La bruma lo cubre todo. Mejor no detenerse junto a los túmulos."),
        220.0 to ("La posada" to "Ruido, cerveza, fuego y un forastero callado en un rincón."),
        275.0 to ("Entre juncos" to "Los mosquitos no dan tregua. Cada paso hace chof."),
        310.0 to ("Campamento en lo seco" to "Un montículo seco para dormir lejos del agua."),
        345.0 to ("Colinas a la vista" to "Por fin el terreno sube y el aire se aclara."),
        405.0 to ("Las ruinas de la torre" to "Piedras caídas en lo alto y una vista que llega muy lejos."),
        440.0 to ("La hondonada" to "Un rincón resguardado al pie de la colina para recuperar fuerzas."),
        505.0 to ("El Puente Último" to "Un puente de piedra sobre un río rápido y frío."),
        545.0 to ("Los trolls de piedra" to "Tres figuras enormes que el primer sol de la mañana convirtió en roca."),
        590.0 to ("Bosques de pinos" to "El viento huele a resina y la marcha se hace más fácil."),
        625.0 to ("La senda firme" to "El camino vuelve a ser de piedra. El río ya no está lejos."),
        700.0 to ("Se oye el agua" to "El rumor del Bruinen anuncia que Rivendel está cerca."),
        780.0 to ("El Salón del Fuego" to "Canciones y relatos junto a una chimenea que nunca se apaga."),
        820.0 to ("El Concilio" to "Bajo los árboles se decide el rumbo del viaje."),
        865.0 to ("La armería" to "Se reforjan espadas y se preparan las mochilas."),
        910.0 to ("Paseos por el valle" to "Días tranquilos de cascadas, pinares y mapas antiguos."),
        955.0 to ("La partida" to "Nueve caminantes salen al atardecer hacia el sur."),
        1005.0 to ("Las tierras altas" to "Colinas frías y vacías. Toca caminar de noche."),
        1100.0 to ("Los cuervos negros" to "Bandadas de aves espían desde el cielo. ¡A cubierto!"),
        1150.0 to ("El viejo camino" to "Restos de una calzada élfica entre los acebos."),
        1245.0 to ("La ventisca" to "La nieve llega a la cintura: hay que abrir camino a paladas."),
        1310.0 to ("La puerta del lago" to "Una puerta de piedra que solo se abre con la palabra «amigo»."),
        1335.0 to ("Salas sin fin" to "Columnas que se pierden en la oscuridad. Ni un ruido."),
        1365.0 to ("El puente estrecho" to "Un puente finísimo sobre un abismo. No mires abajo."),
        1440.0 to ("El río de la doncella" to "Agua clara y fría que alivia los pies cansados."),
        1480.0 to ("La ciudad de los árboles" to "Luces y escaleras que suben hasta las copas."),
        1520.0 to ("El espejo de agua" to "Un estanque de plata que enseña lo que fue, lo que es y lo que podría ser."),
        1600.0 to ("Las barcas grises" to "Tres barcas ligeras y unas capas que te esconden en el paisaje."),
        1650.0 to ("Las Tierras Pardas" to "Orillas desnudas, sin un árbol, a los dos lados del río."),
        1700.0 to ("Noche en una isla" to "Un campamento tranquilo con el murmullo del río."),
        1750.0 to ("Algo en la corriente" to "Un tronco flota detrás de las barcas… ¿o no es un tronco?"),
        1800.0 to ("Remos al alba" to "Niebla sobre el agua y el primer sol en la cara."),
        1850.0 to ("Los rápidos" to "El río se pone bravo: toca llevar las barcas por tierra."),
        1900.0 to ("Los reyes de piedra" to "Dos estatuas gigantes guardan el paso del río."),
        1950.0 to ("El lago entre colinas" to "Un lago en calma. Se oye a lo lejos el estruendo de las cataratas."),
        2000.0 to ("El asiento de piedra" to "Una colina desde la que se ve medio mundo."),
        2080.0 to ("A la otra orilla" to "Dos caminantes siguen solos hacia el este."),
        2150.0 to ("La cuerda élfica" to "Bajar un acantilado con una cuerda que parece tener vida propia."),
        2195.0 to ("Un guía inesperado" to "Alguien conoce los caminos… aunque no es muy de fiar."),
        2280.0 to ("Luces pálidas" to "No mires las luces del agua. Sigue el paso."),
        2320.0 to ("El páramo" to "Tierra gris y quemada. El aire huele a humo."),
        2360.0 to ("La Puerta Negra" to "Unas puertas colosales cerradas a cal y canto. Hay que buscar otro camino."),
        2450.0 to ("Hierbas y conejos" to "Un guiso al fuego entre tomillo y laurel."),
        2500.0 to ("La cueva de la cascada" to "Un refugio escondido tras una cortina de agua."),
        2550.0 to ("El cruce de caminos" to "La estatua de un rey sin cabeza… coronada de flores."),
        2640.0 to ("Las escaleras" to "Escalones interminables en la roca. Uno detrás de otro."),
        2720.0 to ("En fila con las tropas" to "Caminar sin llamar la atención entre miles de pies."),
        2760.0 to ("Sin agua" to "Cada sorbo cuenta. Ya se ve la montaña."),
        2830.0 to ("La ladera" to "Si no puedes con la carga, alguien te lleva a hombros."),
    ).mapIndexed { i, (km, t) -> Waypoint(i, t.first, km, t.second) }

    /** Hitos entre [before] (sin incluir) y [after] (incluido). */
    fun waypointsBetween(before: Double, after: Double): List<Waypoint> =
        waypoints.filter { it.km > before && it.km <= after }

    /** Hitos de una zona. */
    fun waypointsOf(zoneIndex: Int): List<Waypoint> {
        val start = zones[zoneIndex].startKm
        val end = endKm(zoneIndex)
        return waypoints.filter { it.km > start && it.km < end }
    }

    /** Siguiente hito por delante de [km], si está antes de la siguiente zona. */
    fun nextWaypoint(km: Double): Waypoint? {
        val end = endKm(zoneIndexFor(km))
        return waypoints.firstOrNull { it.km > km && it.km < end }
    }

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
