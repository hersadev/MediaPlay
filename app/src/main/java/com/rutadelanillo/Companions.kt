package com.rutadelanillo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Silueta de un compañero. */
enum class Figure { HOBBIT, WIZARD, RANGER, ELF, DWARF, WARRIOR, LADY, PONY, CREATURE }

enum class Headwear { NONE, HOOD, POINTY_HAT, HELMET, FEATHER_HAT }

enum class Prop { NONE, STAFF, SWORD, BOW, AXE, SHIELD, PANS, BOOK }

/** Cómo se dibuja un compañero junto al caminante. */
class Look(
    val figure: Figure,
    /** Color de la ropa o del pelaje. */
    val coat: Int,
    val hair: Int = rgb(0x5A3A22),
    val head: Headwear = Headwear.NONE,
    /** Largo de la barba: 0 = sin barba, 1 = hasta la cintura. */
    val beard: Float = 0f,
    val beardColor: Int = hair,
    val prop: Prop = Prop.NONE,
    val longHair: Boolean = false,
    /** Segundo color: chaleco, cinturón o crin. */
    val trim: Int = coat,
)

/**
 * Un personaje que puede acompañarte un día. Solo aparece en el tramo del viaje
 * entre [fromKm] (incluido) y [toKm] (sin incluir).
 */
class Character(
    val id: String,
    val name: String,
    val emoji: String,
    val fromKm: Double,
    val toKm: Double,
    val look: Look,
    /** Lo que se cuenta cuando llega. */
    val intro: String,
    /** Frases que dice mientras camina contigo (al menos una por cada tramo de 4 horas de la visita). */
    val lines: List<String>,
    /** Quién es en realidad: dos personajes con la misma [person] son la misma persona (p. ej. los dos Gandalf). */
    val person: String = id,
)

object Companions {
    /** Lo que dura la visita de un compañero. */
    const val STAY_MS = 24 * 60 * 60 * 1000L

    /** Cada cuánto cambia de frase (contando solo las horas de día). */
    const val LINE_MS = 4 * 60 * 60 * 1000L

    /** De noche (de 23:00 a 9:00) el compañero descansa: no habla y sus frases no avanzan. */
    const val WAKE_HOUR = 9
    const val SLEEP_HOUR = 23

    private const val END = Route.TOTAL_KM + 1

    val all: List<Character> = listOf(
        Character(
            "frodo", "Frodo", "💍", 0.0, END,
            Look(Figure.HOBBIT, rgb(0x5E6E4A), hair = rgb(0x3A2618), prop = Prop.SWORD, trim = rgb(0x8A7A5A)),
            "Un hobbit de ojos claros y capa gris se pone a tu lado. Él también sabe lo que es un viaje largo.",
            listOf(
                "Si tú sigues, yo sigo. Así de sencillo.",
                "No tengo prisa por llegar. Tengo ganas de seguir.",
                "Cada paso pesa menos cuando se da acompañado.",
                "Echo de menos mi casa, pero mira qué paisaje.",
                "Hoy toca un tramo corto. Mañana, otro.",
                "Lo difícil no es el camino, es empezar. Y ya hemos empezado.",
                "Llevo algo pesado en el bolsillo, pero contigo pesa menos.",
                "Cuando volvamos a casa, nos sentaremos al sol.",
                "Hay días en que el camino pesa. Hoy no es uno de ellos.",
                "Me gusta oír tus pasos al lado de los míos.",
                "Mira atrás un momento: todo eso lo has andado tú.",
                "A veces basta con llegar al siguiente árbol.",
                "Un poco de sol en la cara y se me olvida el cansancio.",
                "Seguro que en casa nos imaginan ya muy lejos.",
                "No sé qué hay detrás de la colina, pero quiero verlo.",
                "Gracias por no dejarme caminar solo.",
            ),
        ),
        Character(
            "sam", "Sam", "🍲", 0.0, END,
            Look(Figure.HOBBIT, rgb(0x8A6A3A), hair = rgb(0x8A5A2B), prop = Prop.PANS, trim = rgb(0x5E7A3A)),
            "Sam aparece con la mochila llena de cazuelas y una sonrisa. No piensa dejarte caminar solo.",
            listOf(
                "Un paso detrás de otro. Así se llega a todas partes.",
                "Si caminamos un poco más, esta noche hay guiso.",
                "No hace falta ir deprisa, solo seguir.",
                "Yo llevo la sal. Tú pon los pies.",
                "Un poco más y vemos el siguiente recodo.",
                "Hoy el camino huele a pan recién hecho. O será mi mochila.",
                "No mires lo que falta. Mira lo que ya has andado.",
                "Si te cansas, paramos. Pero luego seguimos, ¿eh?",
                "Ojalá hubiera traído más patatas. Siempre faltan patatas.",
                "Mi tío decía que el camino se come a bocados pequeños.",
                "Tú no te preocupes, que yo vigilo la mochila.",
                "Un trago de agua y seguimos, que se nos va el día.",
                "Esto lo contaremos en la posada, ya verás.",
                "Andar con buen tiempo es como cuidar un jardín: da gusto.",
                "Cuando lleguemos, te preparo algo caliente.",
                "Mira esas flores. En casa no tenemos de esas.",
            ),
        ),
        Character(
            "merry", "Merry", "🍎", 0.0, END,
            Look(Figure.HOBBIT, rgb(0x3F6A8A), hair = rgb(0xB0793A), prop = Prop.SWORD, trim = rgb(0xC9A24A)),
            "Merry llega con un mapa doblado y muchas ganas de ver qué hay detrás de la próxima colina.",
            listOf(
                "Según el mapa, lo bonito empieza justo después de esa curva.",
                "Un paseo corto también cuenta en el mapa.",
                "¿Una manzana? Para el camino.",
                "Si nos perdemos, al menos será una buena historia.",
                "Paso corto, paso firme: así se cruzan los bosques.",
                "Desde aquí ya se ve más mundo que ayer.",
                "Venga, hasta aquel poste y luego decidimos.",
                "Un buen explorador también disfruta del paseo.",
                "He marcado en el mapa dónde paramos. Y dónde seguimos.",
                "Si este mapa no miente, vamos mejor de lo previsto.",
                "Los mapas no dicen lo bien que sienta andar.",
                "Apunto este tramo como recorrido con éxito.",
                "Un explorador vuelve siempre con kilómetros nuevos.",
                "Esa colina no estaba en el mapa. Mejor: así la estrenamos.",
                "Paso a paso se dibuja el mapa de verdad.",
                "¿Por dónde seguimos? Por donde nos lleven los pies.",
            ),
        ),
        Character(
            "pippin", "Pippin", "🍄", 0.0, END,
            Look(Figure.HOBBIT, rgb(0x6E8A3A), hair = rgb(0xC08A4A), trim = rgb(0xA84A2E)),
            "Pippin se une al grupo preguntando cuándo es la próxima comida. Hoy el camino será más divertido.",
            listOf(
                "¿Ya es la hora del segundo desayuno?",
                "Si llegamos al siguiente árbol, descansamos. Prometido.",
                "Caminar es mejor con compañía. Y con setas.",
                "¡Mira, una seta! Bueno, sigamos.",
                "Caminar abre el apetito. Y eso es estupendo.",
                "¿Echamos una carrera? Vale, mejor andando.",
                "Cuando lleguemos, nos contaremos esto mil veces.",
                "Si cantamos, el camino se hace corto.",
                "¿Eso que huele es pan? Bueno, sigamos andando.",
                "Llevo un bocadillo de reserva. Por si acaso.",
                "Prometo no tocar nada raro por el camino. Casi seguro.",
                "Andar despierta las ganas de comer. ¡Y de seguir!",
                "¿Cuánto falta? Da igual, lo estamos pasando bien.",
                "Me he aprendido una canción nueva para este tramo.",
                "Si me pierdo, sígueme igual: siempre acabo llegando.",
                "Hoy me siento capaz de andar hasta la hora de la cena.",
            ),
        ),
        Character(
            "gandalf", "Gandalf", "🧙", 0.0, 1365.0,
            Look(
                Figure.WIZARD, rgb(0x7D7F80), hair = rgb(0xB9B9B4), head = Headwear.POINTY_HAT,
                beard = 1f, beardColor = rgb(0xC9C9C2), prop = Prop.STAFF,
            ),
            "Un mago de sombrero puntiagudo se pone a tu lado sin avisar. Llega justo cuando quiere.",
            listOf(
                "No hace falta ver todo el camino. Basta con el próximo paso.",
                "Hasta el paseo más corto cambia el rumbo de un viaje.",
                "No llegas tarde. Llegas cuando llegas.",
                "Incluso el viaje más largo se recorre a pasos pequeños.",
                "Sal por la puerta. El camino se encarga del resto.",
                "La pipa puede esperar. El paseo, mejor ahora.",
                "No es la prisa lo que lleva lejos, es la constancia.",
                "Cada vuelta a la manzana es una pequeña aventura.",
                "Un mago nunca va con prisa, y tú tampoco lo necesitas.",
                "Lo que importa es qué haces con el camino que tienes.",
                "Has hecho más de lo que crees. Sigue así.",
                "Hasta los pasos pequeños dejan huella.",
                "El camino siempre sigue. La cuestión es si lo sigues tú.",
                "Abre bien los ojos: hay maravillas en cada recodo.",
                "Descansar no es rendirse. Es prepararse.",
                "Un día sin caminar no borra los que sí caminaste.",
            ),
        ),
        Character(
            "gandalf_blanco", "Gandalf el Blanco", "🤍", 1400.0, END,
            Look(
                Figure.WIZARD, rgb(0xE8E6DE), hair = rgb(0xF2F0EA), head = Headwear.NONE,
                beard = 1f, beardColor = rgb(0xF2F0EA), prop = Prop.STAFF, longHair = true,
            ),
            "Una figura vestida de blanco aparece en el camino. Tiene la mirada de un viejo amigo.",
            listOf(
                "Volver a empezar no es fracasar: es seguir.",
                "El amanecer siempre llega. Camina hacia él.",
                "Aún queda camino, y lo estás haciendo.",
                "La luz vuelve siempre, aunque tarde.",
                "Has parado y has vuelto a empezar. Eso es lo que cuenta.",
                "No camines por obligación: camina porque puedes.",
                "Hoy es un buen día para dar un paso más que ayer.",
                "Lo que empezaste sigue esperándote. Y vas bien.",
                "Lo que parecía perdido vuelve cuando sigues andando.",
                "Cada mañana trae otra oportunidad de dar un paso.",
                "Tu paso se ha vuelto más firme. Se nota.",
                "No mires las sombras. Mira hacia donde va la luz.",
                "El viaje te ha cambiado, y para bien.",
                "Lo largo del camino es lo que lo hace grande.",
                "Hasta la noche más larga termina en amanecer.",
                "Sigue. Lo mejor del camino aún está por llegar.",
            ),
            person = "gandalf",
        ),
        Character(
            "trancos", "Trancos", "🗡️", 200.0, END,
            Look(Figure.RANGER, rgb(0x3E4A36), hair = rgb(0x2E2620), head = Headwear.HOOD, beard = 0.25f, prop = Prop.SWORD),
            "Un montaraz de capa gastada sale de entre los árboles. Conoce atajos que no salen en ningún mapa.",
            listOf(
                "Sin prisa, pero sin pausa. Así se cruzan las tierras salvajes.",
                "Hoy marcaremos el paso juntos.",
                "Un buen montaraz descansa, y luego sigue.",
                "Mira bien: el camino enseña a quien lo anda.",
                "Los montaraces no corren. Caminan siempre.",
                "Respira hondo. El aire libre cura muchas cosas.",
                "Un paso firme vale más que diez apresurados.",
                "Esta noche, fuego y descanso. Ahora, un tramo más.",
                "Aprende a leer el terreno y el terreno te guiará.",
                "Los atajos tientan, pero el camino seguro llega.",
                "El cansancio pasa. Lo andado se queda.",
                "Hasta el más curtido empezó con un primer paso.",
                "Mantén el paso y la mirada al frente.",
                "He cruzado estas tierras muchas veces. Contigo es mejor.",
                "La lluvia no detiene a quien sabe adónde va.",
                "Cuida tus pies, que son tu mejor montura.",
            ),
        ),
        Character(
            "legolas", "Legolas", "🏹", 737.0, END,
            Look(Figure.ELF, rgb(0x5E7A42), hair = rgb(0xE6CF8A), prop = Prop.BOW, longHair = true, trim = rgb(0x8A6A3A)),
            "Un elfo de paso ligero se une a ti. Apenas deja huellas sobre la hierba.",
            listOf(
                "Escucha: los árboles dicen que vas por buen camino.",
                "Mis ojos ven lejos, y veo que vas a llegar.",
                "El aire de la mañana es mejor caminando.",
                "Las hojas caen despacio, y aun así llegan al suelo.",
                "Pisa suave, mira lejos.",
                "Los elfos no tenemos prisa. Y tú tampoco la necesitas.",
                "Hay estrellas que solo se ven después de un buen paseo.",
                "El bosque agradece a quien lo cruza sin ruido.",
                "El viento sopla a favor. Aprovechémoslo.",
                "Un elfo cuenta el tiempo en estaciones, no en prisas.",
                "Hay un pájaro cantando. Creo que te anima a ti.",
                "Mira arriba de vez en cuando: el cielo también acompaña.",
                "Tu paso es más ligero que ayer. Lo noto.",
                "Los caminos largos se vuelven hermosos al recorrerlos.",
                "Desde lo alto de ese árbol se ve tu próxima meta.",
                "Hasta las montañas parecen pequeñas paso a paso.",
            ),
        ),
        Character(
            "gimli", "Gimli", "🪓", 737.0, END,
            Look(
                Figure.DWARF, rgb(0x7A3A2A), hair = rgb(0x9A4A22), head = Headwear.HELMET,
                beard = 1f, beardColor = rgb(0xA8522A), prop = Prop.AXE, trim = rgb(0x8A8A8A),
            ),
            "Un enano con barba trenzada y un hacha al hombro se planta a tu lado. Dice que nadie camina más que él.",
            listOf(
                "¿Cansancio? Los enanos no conocemos esa palabra. Bueno, un poco.",
                "Cuenta tus pasos, que yo cuento los míos.",
                "Piedra a piedra se hace una montaña. Paso a paso, un viaje.",
                "Ningún elfo me va a ganar hoy. Ni a ti tampoco.",
                "Un enano siempre termina lo que empieza.",
                "Mis piernas son cortas, pero no se rinden.",
                "Paso a paso, como quien pica piedra.",
                "Cuando lleguemos, brindaremos. Con agua, si hace falta.",
                "Las piernas de un enano valen por dos. ¡O casi!",
                "¡Adelante! Que no se diga que nos paramos.",
                "Una buena hacha y un buen paso: no hace falta más.",
                "Esto no es nada. He andado túneles el triple de largos.",
                "Si un elfo puede, un enano puede el doble.",
                "Mi barba creció despacio, y mira qué larga. Como el viaje.",
                "Un poco de esfuerzo hoy y mañana presumimos.",
                "Las montañas se respetan, pero también se cruzan.",
            ),
        ),
        Character(
            "boromir", "Boromir", "🛡️", 737.0, 2050.0,
            Look(Figure.WARRIOR, rgb(0x7A2E2A), hair = rgb(0x6A4A2A), beard = 0.3f, prop = Prop.SHIELD, trim = rgb(0x3A3A40)),
            "Un guerrero del sur con escudo redondo y un cuerno al cinto camina contigo. Dice que hoy marcas tú el paso.",
            listOf(
                "Un guerrero también se entrena paso a paso.",
                "Mi ciudad está lejos, pero hoy caminamos hacia ella.",
                "Hoy el cuerno suena por ti.",
                "La fuerza se gana con cada paso que das.",
                "Un guerrero descansa, pero no abandona.",
                "Hoy sostengo yo el escudo. Tú sostén el ritmo.",
                "Las murallas se levantan piedra a piedra.",
                "Mira al frente: allí está tu siguiente meta.",
                "Un escudo pesa menos cuando se lleva con orgullo.",
                "Hasta el más valiente necesita compañía en el camino.",
                "Cada paso de hoy te hace más fuerte mañana.",
                "No hay batalla sin marcha, ni marcha sin primer paso.",
                "Mi padre estaría orgulloso de este paso firme.",
                "El sur nos espera. Sigamos sin desfallecer.",
                "Erguido y con paso firme: así se camina.",
                "Descansa si hace falta, pero no bajes el escudo.",
            ),
        ),
        Character(
            "bill", "Bill el poni", "🐴", 200.0, 1310.0,
            Look(Figure.PONY, rgb(0x8A6038), hair = rgb(0x3A2A1E)),
            "Un poni flaco pero valiente se suma a la marcha. Lleva parte de la carga, así que hoy pesas menos.",
            listOf(
                "(Bill resopla contento y mueve la cola.)",
                "(Bill se para a mordisquear hierba. Luego te alcanza.)",
                "(Bill empuja tu mano con el hocico: quiere seguir.)",
                "(Bill trota a tu lado, con las orejas tiesas.)",
                "(Bill relincha bajito cuando os ponéis en marcha.)",
                "(Bill se sacude el polvo y espera a que sigas.)",
                "(Bill olfatea el aire: huele a buen camino.)",
                "(Bill apoya la cabeza en tu hombro un momento.)",
                "(Bill mueve las orejas hacia el camino, impaciente.)",
                "(Bill acepta encantado una zanahoria imaginaria.)",
                "(Bill te mira de reojo, como pidiendo un poco más.)",
                "(Bill marca un paso tranquilo y constante.)",
                "(Bill bebe de un arroyo y vuelve a tu lado.)",
                "(Bill sacude la crin al sol, feliz.)",
                "(Bill resopla y aprieta el paso un poquito.)",
                "(Bill se queda quieto a escuchar los pájaros.)",
            ),
        ),
        Character(
            "tom", "Tom Bombadil", "🎶", 80.0, 240.0,
            Look(
                Figure.HOBBIT, rgb(0x3A62A8), hair = rgb(0x6A4A2A), head = Headwear.FEATHER_HAT,
                beard = 0.5f, beardColor = rgb(0x6A4A2A), trim = rgb(0xE0B42A),
            ),
            "Un hombrecillo de botas amarillas sale cantando del bosque. Con él, el camino parece más corto.",
            listOf(
                "¡Hop, hop, a caminar, que el bosque quiere cantar!",
                "Ningún sendero es largo si se va cantando.",
                "El sol, el río y tus pies: no hace falta más.",
                "¡Bajo el sauce y junto al río, cada paso trae su brío!",
                "Ven, ven, que el camino está bien.",
                "Ríe y camina, que el día se ilumina.",
                "Hasta el viento camina, y nunca se cansa.",
                "Un pie, otro pie, ¡y ya sé que llegaré!",
                "¡Tom no tiene prisa, y el camino le sonríe!",
                "Canta conmigo, viajero, que el bosque es compañero.",
                "¡Hoy el agua corre clara y tu paso no se para!",
                "Las hojas bailan, los pies avanzan.",
                "Un paso al sol, otro a la sombra, ¡y la tarde se asombra!",
                "Ríe el río y ríe el monte, ¡anda hacia el horizonte!",
                "Botas amarillas, paso ligero, ¡qué bonito es el sendero!",
                "¡Corre el agua, sopla el viento, y tú avanzas tan contento!",
            ),
        ),
        Character(
            "bilbo", "Bilbo", "📖", 737.0, 1050.0,
            Look(Figure.HOBBIT, rgb(0xA8402E), hair = rgb(0xD8D2C6), prop = Prop.BOOK, trim = rgb(0xC9A24A)),
            "Un hobbit mayor con un libro bajo el brazo te acompaña un rato. Quiere apuntar tus aventuras.",
            listOf(
                "Las mejores historias empiezan al cruzar la puerta.",
                "Cada kilómetro es una página más del libro.",
                "Salir por la puerta es lo más difícil. Ya lo has hecho.",
                "Nunca sabes adónde te llevarán los pies.",
                "Apuntaré este paseo con buena letra.",
                "Una aventura no necesita dragones: basta con salir.",
                "Volveré a casa con historias. Tú también.",
                "Un hobbit con buen paso es un hobbit feliz.",
                "Una vez anduve muchísimo más lejos. Y volví con historias.",
                "Escribiré que seguiste caminando. Es un buen capítulo.",
                "Un buen paseo abre el apetito y la imaginación.",
                "Los caminos empiezan en la puerta de casa. No lo olvides.",
                "Este tramo merece un capítulo entero.",
                "Cuando era joven también tenía tus ganas de andar.",
                "No hay libro sin páginas ni viaje sin pasos.",
                "Me encantan los mapas, pero más los caminos.",
            ),
        ),
        Character(
            "galadriel", "Galadriel", "✨", 1400.0, 1560.0,
            Look(Figure.LADY, rgb(0xEDEBE2), hair = rgb(0xE8D08A), longHair = true),
            "Una dama de luz camina un tramo contigo bajo los árboles dorados.",
            listOf(
                "Lo pequeño, hecho cada día, se vuelve grande.",
                "Que esta luz te acompañe en los días oscuros.",
                "Tu camino es tuyo. Nadie más puede andarlo.",
                "Camina despacio: el bosque dorado no tiene prisa.",
                "Lo que haces hoy brilla más de lo que crees.",
                "Cada paso deja luz detrás de ti.",
                "No temas al camino largo. Ya estás en él.",
                "Lleva contigo esta calma cuando salgas del bosque.",
                "Mira el agua del arroyo: sigue, sin detenerse.",
                "Llevas dentro más fuerza de la que imaginas.",
                "El tiempo aquí corre despacio. Disfrútalo.",
                "Cada día que caminas, tu luz crece un poco.",
                "Las hojas doradas caen, pero el árbol sigue en pie.",
                "Confía en tu paso. Te ha traído hasta aquí.",
                "Hay belleza en el camino, no solo en la meta.",
                "Que tus pies encuentren siempre un sendero amable.",
            ),
        ),
        Character(
            "faramir", "Faramir", "🌿", 2400.0, 2600.0,
            Look(Figure.RANGER, rgb(0x4E6A3A), hair = rgb(0x5A3E26), head = Headwear.NONE, prop = Prop.BOW),
            "Un capitán de mirada tranquila sale de entre los cipreses. Hoy te guía por los senderos ocultos.",
            listOf(
                "Descansa un poco. Luego seguimos juntos.",
                "Este bosque es más amable cuando se camina despacio.",
                "La valentía también es dar un paso pequeño cada día.",
                "Los senderos ocultos se descubren andando.",
                "Aquí el aire huele a hierbas. Respira.",
                "No hace falta ser el más fuerte, solo seguir.",
                "Un buen capitán conoce el valor de un paso tranquilo.",
                "Mañana también estará el camino. Hoy, un poco más.",
                "Hay más valor en seguir que en correr.",
                "Un paseo tranquilo aclara la mente.",
                "Escucha el bosque: aquí nadie tiene prisa.",
                "Andar sin ruido es un arte. Y lo estás aprendiendo.",
                "El camino largo enseña paciencia.",
                "Hay días de marcha y días de calma. Hoy, un poco de cada.",
                "Yo también prefiero un buen libro, pero ahora toca andar.",
                "Cuidaré de que este tramo sea tranquilo.",
            ),
        ),
        Character(
            "smeagol", "Sméagol", "🐟", 2110.0, END,
            Look(Figure.CREATURE, rgb(0x8E9478), hair = rgb(0x4A4A3A)),
            "Una criatura flaca de ojos grandes se arrastra a tu lado. Dice que conoce el camino… y parece contento.",
            listOf(
                "Sí, sí, por aquí, por aquí. Caminamos, sí.",
                "No pararse, no. Seguir, seguir.",
                "Pescadito fresco al final del día, sí.",
                "Caminar, caminar, sí, que es bueno para nosotros.",
                "Por aquí no, por aquí sí. Seguimos, seguimos.",
                "Sméagol conoce atajos… bueno, alguno.",
                "Nos gusta el camino cuando no quema el sol, no.",
                "Un pasito, otro pasito. Así, así.",
                "Nos gusta andar a la sombra, sí, a la sombra.",
                "Pies descalzos, piedras frías. Seguimos, seguimos.",
                "No es lejos, no, no. Bueno, un poco.",
                "Sméagol camina bien, muy bien. Y tú también, sí.",
                "Agua fresca más adelante, sí. La olemos.",
                "Despacio, despacio, que nos cansamos, sí.",
                "Buen viajero, sí. Amable con Sméagol.",
                "Un poquito más, y luego descansamos. Lo prometemos.",
            ),
        ),
    )

    fun byId(id: String?): Character? = all.firstOrNull { it.id == id }

    /** Id del personaje que se crea cada persona en la app. */
    const val CUSTOM_ID = "propio"

    /** Tu personaje propio, con el aspecto que has elegido y tu nombre (si lo has puesto). */
    fun custom(look: Look, name: String?): Character =
        Character(CUSTOM_ID, name ?: "Tu personaje", "⭐", 0.0, END, look, intro = "", lines = emptyList())

    /** Aspecto con el que se empieza a crear un personaje propio. */
    val DEFAULT_LOOK = Look(Figure.HOBBIT, rgb(0x5E6E4A), hair = rgb(0x8A5A2B), head = Headwear.HOOD, trim = rgb(0x8A7A5A))

    /** Palabras que van siempre en mayúscula (nombres propios): si una frase empieza así, no se le antepone el nombre. */
    private val properNames: Set<String> by lazy { all.flatMap { it.name.split(" ") }.toSet() }

    /**
     * La frase dicha a [name]: «Juanjo, un paso detrás de otro…». Sin nombre, o si la frase
     * es una acotación «(Bill resopla…)» o empieza por un nombre propio, se deja como está.
     */
    fun addressed(line: String, name: String?): String {
        if (name.isNullOrBlank() || line.startsWith("(")) return line
        val lead = line.takeWhile { it == '¡' || it == '¿' }
        val rest = line.drop(lead.length)
        if (rest.takeWhile { it.isLetter() } in properNames) return line
        return "$name, $lead${rest.replaceFirstChar { it.lowercase() }}"
    }

    /** Los que pueden aparecer en este punto del viaje. */
    fun candidates(km: Double): List<Character> = all.filter { km >= it.fromKm && km < it.toKm }

    /**
     * Los que pueden acompañarte en este punto del viaje si eres [hero]: nunca tu propio personaje
     * (ni otra versión de la misma persona).
     */
    fun companionsFor(km: Double, hero: Character?): List<Character> =
        candidates(km).filter { hero == null || it.person != hero.person }
}

/** El compañero que está contigo ahora. [until] es cuándo se marcha. */
class Visit(val character: Character, val from: Long, val until: Long, val seen: Boolean) {
    /** Orden de las frases en esta visita: siempre el mismo para la misma llegada. */
    private val order: List<Int> by lazy { character.lines.indices.shuffled(java.util.Random(from)) }

    fun hoursLeft(now: Long): Int = ((until - now + 3_599_999L) / 3_600_000L).toInt().coerceAtLeast(0)

    /** Si ahora está descansando (de 23:00 a 9:00). */
    fun asleep(now: Long): Boolean = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour.let {
        it >= Companions.SLEEP_HOUR || it < Companions.WAKE_HOUR
    }

    /**
     * Lo que dice ahora. Cambia cada [Companions.LINE_MS] (4 horas) de día desde que llegó: las
     * horas de noche no cuentan, así que ninguna frase se gasta mientras duermes. Cada visita
     * baraja sus frases a su manera (según cuándo llegó), así que no repite en la misma visita y
     * de una visita a otra dice cosas distintas.
     *
     * Con [m]: si durante la visita acabas de entrar en una zona, de volver tras unos días o de
     * hacer un día largo, reacciona a eso hasta su siguiente cambio de frase. Si no, una de cada
     * dos frases habla de la zona en la que estáis, cuando tiene algo que decir de ella.
     */
    fun line(now: Long, name: String? = null, m: Moment = Moment()): String {
        val lines = character.lines
        val n = awakeMs(now) / Companions.LINE_MS
        val zoneLines = m.kind?.let { CompanionLines.byZone[character.id]?.get(it) }.orEmpty()
        val line = reaction(now, n, m)
            ?: zoneLines.takeIf { n % 2 == 1L && it.isNotEmpty() }?.let { it[zoneOrder(it.size, m.kind!!)[((n / 2) % it.size).toInt()]] }
            ?: lines[order[Math.floorMod(n, lines.size.toLong()).toInt()]]
        // Te llama por tu nombre en una de cada dos frases, para que no canse.
        return if (n % 2 == 0L) Companions.addressed(line, name) else line
    }

    /** La reacción a algo que ha pasado durante la visita en este mismo tramo de frase, si lo hay. */
    private fun reaction(now: Long, n: Long, m: Moment): String? {
        val r = CompanionLines.reactions[character.id] ?: return null
        fun happened(t: Long?) = t != null && t >= from && t <= now && awakeMs(t) / Companions.LINE_MS == n
        return when {
            happened(m.zoneAt) -> r.newZone
            happened(m.backAt) -> r.back
            happened(m.bigDayAt) -> r.bigDay
            else -> null
        }
    }

    private fun zoneOrder(size: Int, kind: Kind): List<Int> = (0 until size).shuffled(java.util.Random(from xor kind.ordinal.toLong()))

    /** Lo que se enseña en la app y el widget: la frase de día o que está descansando de noche. */
    fun says(now: Long, name: String? = null, m: Moment = Moment()): String = if (asleep(now)) {
        "💤 ${character.name} descansa junto al fuego hasta las ${Companions.WAKE_HOUR}:00."
    } else {
        "${character.emoji} ${character.name}: «${line(now, name, m)}»"
    }

    /** Cuándo cambia lo que dice: la siguiente frase, la hora de dormir o la de despertar. */
    fun nextLineAt(now: Long): Long {
        val zone = ZoneId.systemDefault()
        val at = Instant.ofEpochMilli(now).atZone(zone)
        val day = at.toLocalDate()
        if (asleep(now)) {
            val wake = if (at.hour >= Companions.SLEEP_HOUR) day.plusDays(1) else day
            return wake.atTime(Companions.WAKE_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
        }
        val nextLine = now + (Companions.LINE_MS - awakeMs(now) % Companions.LINE_MS)
        val sleep = day.atTime(Companions.SLEEP_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
        return minOf(nextLine, sleep)
    }

    /** Tiempo de día (de 9:00 a 23:00) que ha pasado desde que llegó. */
    private fun awakeMs(now: Long): Long {
        if (now <= from) return 0L
        val zone = ZoneId.systemDefault()
        var day = Instant.ofEpochMilli(from).atZone(zone).toLocalDate()
        val last: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        var total = 0L
        while (!day.isAfter(last)) {
            val wake = day.atTime(Companions.WAKE_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
            val sleep = day.atTime(Companions.SLEEP_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
            total += (minOf(sleep, now) - maxOf(wake, from)).coerceAtLeast(0L)
            day = day.plusDays(1)
        }
        return total
    }
}

/** El aspecto en JSON, para guardarlo y para la copia de seguridad. */
fun lookJson(l: Look): org.json.JSONObject = org.json.JSONObject()
    .put("figure", l.figure.name).put("coat", l.coat).put("hair", l.hair).put("head", l.head.name)
    .put("beard", l.beard.toDouble()).put("beardColor", l.beardColor).put("prop", l.prop.name)
    .put("longHair", l.longHair).put("trim", l.trim)

/** Lee un aspecto guardado con [lookJson]. Lanza una excepción si no es válido. */
fun parseLook(o: org.json.JSONObject): Look {
    val coat = o.getInt("coat")
    val hair = o.optInt("hair", rgb(0x5A3A22))
    return Look(
        figure = Figure.valueOf(o.getString("figure")),
        coat = coat,
        hair = hair,
        head = Headwear.valueOf(o.optString("head", Headwear.NONE.name)),
        beard = o.optDouble("beard", 0.0).toFloat().coerceIn(0f, 1f),
        beardColor = o.optInt("beardColor", hair),
        prop = Prop.valueOf(o.optString("prop", Prop.NONE.name)),
        longHair = o.optBoolean("longHair", false),
        trim = o.optInt("trim", coat),
    )
}
