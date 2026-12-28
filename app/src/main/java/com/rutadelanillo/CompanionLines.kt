package com.rutadelanillo

/**
 * Lo que rodea la frase del compañero: en qué tipo de zona estáis y cuándo ha pasado hoy algo
 * a lo que reaccionar (entrar en una zona nueva, volver tras unos días o un día de mucho andar).
 * Los momentos son instantes (ms); null si hoy no ha pasado.
 */
class Moment(
    val kind: Kind? = null,
    val zoneAt: Long? = null,
    val backAt: Long? = null,
    val bigDayAt: Long? = null,
)

/** Cómo reacciona un compañero a lo que haces. */
class Reactions(val newZone: String, val back: String, val bigDay: String)

/**
 * Frases de cada compañero según el tipo de zona y sus reacciones. Van aparte de [Companions.all]
 * para que la lista de personajes se siga leyendo bien.
 *
 * Ninguna frase empieza por un nombre de lugar: al llamarte por tu nombre se pone en minúscula
 * la primera letra («Juanjo, aquí…»), y un lugar quedaría mal escrito.
 */
object CompanionLines {
    val byZone: Map<String, Map<Kind, List<String>>> = mapOf(
        "frodo" to mapOf(
            Kind.SHIRE to listOf("Qué verde está todo. Me cuesta irme de aquí.", "Hasta el último huerto de casa merece una despedida."),
            Kind.DOWNS to listOf("Qué niebla. Menos mal que vamos juntos."),
            Kind.FORD to listOf("El agua suena fuerte. Al otro lado nos esperan."),
            Kind.VALLEY to listOf("Por fin un sitio donde descansar de verdad."),
            Kind.CAVE to listOf("Qué oscuro. Menos mal que vamos juntos por aquí."),
            Kind.ROCKS to listOf("Un laberinto de piedra. Pero salimos, ya verás."),
            Kind.DEADMARSH to listOf("Qué sitio tan triste. Andemos un poco más rápido."),
            Kind.PASS to listOf("Cuesta arriba se avanza despacio, pero se avanza."),
            Kind.ASH to listOf("La ceniza pesa, pero ya casi estamos."),
            Kind.VOLCANO to listOf("Ahí está el final. Un último esfuerzo."),
        ),
        "sam" to mapOf(
            Kind.SHIRE to listOf("Aquí cada sendero lleva a una buena cocina.", "Mira esos huertos. Mi padre estaría orgulloso."),
            Kind.FOREST to listOf("No me fío de estos árboles. Sigamos andando."),
            Kind.TOWN to listOf("Una cama de verdad esta noche. Qué lujo."),
            Kind.MARSH to listOf("Estos mosquitos me han elegido a mí. Sigamos rápido."),
            Kind.TROLLS to listOf("Esas rocas tienen cara de troll. Mejor no despertarlas."),
            Kind.VALLEY to listOf("Aquí hasta el pan sabe a canción."),
            Kind.SNOW to listOf("Ojalá tuviera una manta más. O dos."),
            Kind.GOLDEN to listOf("Esto parece un cuento. Y nosotros andamos dentro."),
            Kind.ROCKS to listOf("Estas rocas no se acaban nunca. Nosotros tampoco."),
            Kind.DEADMARSH to listOf("No mires el agua. Mira mis pies y sígueme."),
            Kind.ITHILIEN to listOf("¡Hierbas para el guiso! Esto sí que es tierra buena."),
            Kind.PASS to listOf("Escalón a escalón. Yo voy detrás de ti."),
            Kind.ASH to listOf("Si te cansas, apóyate en mí. Queda poco."),
            Kind.VOLCANO to listOf("Mira dónde estamos. Ya solo queda subir."),
        ),
        "merry" to mapOf(
            Kind.SHIRE to listOf("Conozco cada atajo de por aquí. Bueno, casi todos."),
            Kind.FOREST to listOf("Este bosque se mueve cuando no miras. No mires mucho."),
            Kind.RIVER to listOf("Nunca había visto un río tan largo en un mapa."),
        ),
        "pippin" to mapOf(
            Kind.SHIRE to listOf("Por aquí hay setas buenísimas. Lo sé por experiencia."),
            Kind.FOREST to listOf("¿Ese árbol se ha movido? Mejor sigamos."),
            Kind.TOWN to listOf("¡Una posada! ¿Paramos a cenar? Solo un poquito."),
            Kind.MARSH to listOf("¿De qué viven aquí los mosquitos? Ah, ya: de nosotros."),
            Kind.TROLLS to listOf("¿Esas rocas son trolls? No pienso hacer ruido."),
            Kind.SNOW to listOf("¿Hacemos un muñeco de nieve? Luego, luego."),
            Kind.CAVE to listOf("Prometo no tirar nada a ningún pozo esta vez."),
        ),
        "gandalf" to mapOf(
            Kind.SHIRE to listOf("Siempre me alegra volver a estas colinas tranquilas."),
            Kind.HILLTOP to listOf("Una vieja torre en ruinas. Las piedras también descansan."),
            Kind.FORD to listOf("El río protege a quien llega con buena intención."),
            Kind.HOLLIN to listOf("Los acebos marcan el camino. Antes esto era tierra de elfos."),
            Kind.CAVE to listOf("Aquí dentro, silencio y paso firme."),
        ),
        "gandalf_blanco" to mapOf(
            Kind.GOLDEN to listOf("En este bosque la luz dura más que en ningún sitio."),
            Kind.ITHILIEN to listOf("Hasta aquí llega la primavera. Disfrútala."),
            Kind.ASH to listOf("Hasta la tierra más gris tiene un final."),
            Kind.VOLCANO to listOf("El último ascenso es el más corto. Ánimo."),
        ),
        "trancos" to mapOf(
            Kind.TOWN to listOf("En la posada me miran raro. Mejor seguimos camino."),
            Kind.MARSH to listOf("Pisa donde piso yo y saldremos pronto del pantano."),
            Kind.HILLTOP to listOf("Desde aquí arriba se ve todo el camino recorrido."),
            Kind.TROLLS to listOf("Hace mucho que estos trolls no se mueven. Calma."),
            Kind.FORD to listOf("Cruzamos el río y estaremos en casa de amigos."),
            Kind.RIVER to listOf("Muchos días de río por delante. Sin prisa."),
            Kind.FALLS to listOf("El ruido de la catarata se oye desde muy lejos."),
        ),
        "legolas" to mapOf(
            Kind.VALLEY to listOf("Las casas de mi gente se ven entre los árboles."),
            Kind.HOLLIN to listOf("Esta tierra aún recuerda a los elfos que vivieron aquí."),
            Kind.SNOW to listOf("Yo camino sobre la nieve. Vosotros, por dentro."),
            Kind.GOLDEN to listOf("Aquí canta mi gente. ¿Lo oyes?"),
            Kind.RIVER to listOf("El río habla, y dice que sigamos."),
            Kind.FALLS to listOf("Mira esas estatuas: guardan el río desde hace siglos."),
        ),
        "gimli" to mapOf(
            Kind.VALLEY to listOf("Bonito valle. Demasiadas hojas para mi gusto."),
            Kind.HOLLIN to listOf("Esas montañas me llaman. Ahí dentro hay salas enormes."),
            Kind.SNOW to listOf("La nieve no es enemiga de un enano. Solo molesta."),
            Kind.CAVE to listOf("Salas de mis antepasados. Mira qué columnas.", "Bajo la montaña, un enano está en casa."),
            Kind.GOLDEN to listOf("Nunca pensé que un bosque me gustaría tanto."),
            Kind.ASH to listOf("Hasta aquí ha llegado un enano. ¡Que lo sepan todos!"),
        ),
        "boromir" to mapOf(
            Kind.VALLEY to listOf("He viajado muchos días para llegar a este valle."),
            Kind.SNOW to listOf("El frío fortalece. Sigamos sin parar."),
            Kind.RIVER to listOf("Este río lleva a mi tierra. Remar también es avanzar."),
        ),
        "bill" to mapOf(
            Kind.TOWN to listOf("(Bill se anima al ver el pueblo: aquí lo conocen todos.)"),
            Kind.MARSH to listOf("(Bill sacude las orejas para espantar los mosquitos.)"),
            Kind.SNOW to listOf("(Bill hunde las patas en la nieve, pero no se queja.)"),
        ),
        "tom" to mapOf(
            Kind.FOREST to listOf("En mi bosque los árboles me hacen caso. ¡Andando!", "No temas a las ramas: aquí manda el viejo Tom."),
            Kind.DOWNS to listOf("La niebla se levanta si cantas fuerte. ¡Prueba!"),
            Kind.TOWN to listOf("Hasta en el pueblo se oye cantar al bosque."),
        ),
        "bilbo" to mapOf(
            Kind.VALLEY to listOf("Aquí escribo mejor que en ningún sitio.", "Las cascadas de este valle me ayudan a pensar."),
        ),
        "galadriel" to mapOf(
            Kind.GOLDEN to listOf("Te doy la bienvenida a mi bosque. Aquí el tiempo descansa.", "Las hojas doradas no caen hasta la primavera."),
        ),
        "faramir" to mapOf(
            Kind.ITHILIEN to listOf("Este jardín salvaje es mi tierra. Respira hondo.", "Hierbas, flores y cipreses: aquí se camina en paz."),
        ),
        "smeagol" to mapOf(
            Kind.ROCKS to listOf("Rocas, rocas, todo rocas. Pero Sméagol sabe pasar.", "Por aquí, por la grieta, sí. Cuidado con los pies."),
            Kind.DEADMARSH to listOf("No mires las luces, no. Sigue a Sméagol."),
            Kind.ITHILIEN to listOf("Demasiadas flores, sí. Huelen raro, huelen raro."),
            Kind.PASS to listOf("Escaleras, muchas escaleras. Sméagol sube rápido."),
            Kind.VOLCANO to listOf("Fuego, mucho fuego. Sméagol no quiere subir, no."),
        ),
    )

    val reactions: Map<String, Reactions> = mapOf(
        "frodo" to Reactions(
            "Una zona nueva. Me tiemblan un poco las piernas, de emoción.",
            "Te he echado de menos en el camino. Qué bien que vuelvas.",
            "¡Menudo día llevas! Yo ya no siento los pies.",
        ),
        "sam" to Reactions(
            "¡Tierra nueva! Esto merece un buen guiso.",
            "¡Ya estás aquí! Te guardé un poco de pan.",
            "¡Qué caminata! Esta noche cenas doble.",
        ),
        "merry" to Reactions(
            "Zona nueva marcada en el mapa. ¡Qué bien!",
            "Te estaba esperando con el mapa abierto.",
            "Hoy has andado más que el mapa entero de casa.",
        ),
        "pippin" to Reactions(
            "¡Sitio nuevo! ¿Habrá comida típica?",
            "¡Has vuelto! Ya iba a salir a buscarte.",
            "¡Cuánto has andado hoy! Te mereces dos desayunos.",
        ),
        "gandalf" to Reactions(
            "Has llegado a tierras nuevas. Justo cuando debías.",
            "Vuelves cuando vuelves, y eso está bien.",
            "Hoy has caminado como un mago con prisa. Bien hecho.",
        ),
        "gandalf_blanco" to Reactions(
            "Una tierra nueva se abre ante ti.",
            "Has vuelto al camino. Eso es lo que importa.",
            "Hoy tu paso ha sido grande. Luego, descansa.",
        ),
        "trancos" to Reactions(
            "Tierras nuevas. Mira bien dónde pisas.",
            "El camino te esperaba. Yo también.",
            "Buena jornada. Hasta un montaraz estaría orgulloso.",
        ),
        "legolas" to Reactions(
            "Nuevas tierras, nuevos cantos.",
            "Sabía que volverías. Los árboles me lo dijeron.",
            "Hoy tu paso ha sido ligero como el de un elfo.",
        ),
        "gimli" to Reactions(
            "¡Tierra nueva! A ver qué piedras tiene.",
            "¡Ya era hora! Mi hacha y yo te esperábamos.",
            "¡Menuda marcha! Ni un enano lo habría hecho mejor.",
        ),
        "boromir" to Reactions(
            "Nuevas tierras ganadas, paso a paso.",
            "Un guerrero cae y se levanta. Has vuelto.",
            "Hoy has marchado como un soldado. Bien hecho.",
        ),
        "bill" to Reactions(
            "(Bill relincha al ver el paisaje nuevo.)",
            "(Bill trota hacia ti, feliz de verte otra vez.)",
            "(Bill está cansado pero contento: hoy habéis andado mucho.)",
        ),
        "tom" to Reactions(
            "¡Tierra nueva, canción nueva!",
            "¡Volviste, volviste, y el bosque está alegre!",
            "¡Hoy tus pies han bailado sin parar!",
        ),
        "bilbo" to Reactions(
            "Capítulo nuevo, tierra nueva.",
            "Me alegra verte. Hay historias que no se acaban.",
            "Hoy apuntaré una jornada de las largas.",
        ),
        "galadriel" to Reactions(
            "Has entrado en una tierra nueva. Camina con calma.",
            "Has vuelto. La luz te estaba esperando.",
            "Hoy tu paso ha brillado.",
        ),
        "faramir" to Reactions(
            "Tierras nuevas. Te enseñaré sus senderos.",
            "Volver también es de valientes.",
            "Gran jornada. Te has ganado el descanso.",
        ),
        "smeagol" to Reactions(
            "Sitio nuevo, sí. Sméagol lo conoce, sí.",
            "Volvió, volvió. Sméagol esperaba, sí.",
            "¡Mucho caminar hoy! Nos duelen los pies, sí.",
        ),
    )
}
