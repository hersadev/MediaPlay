package com.rutadelanillo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Una entrada de km. [dated] = se apuntó para otro día (su hora no es real: solo cuenta la fecha).
 * [steps] = la sumó la app a partir de los pasos de Health Connect.
 */
data class Entry(val t: Long, val km: Double, val dated: Boolean = false, val steps: Boolean = false)

/**
 * Un premio. [km] es el punto del viaje en el que se desbloquea: es interno y no se muestra.
 * [order] es su posición en la lista que ve la persona.
 * [fixed]: fijo en su sitio, no entra en el orden sorpresa (p. ej. «al llegar a Rivendel»).
 */
class Reward(
    val id: Long,
    var name: String,
    var km: Double,
    var redeemedAt: Long = 0L,
    var order: Int = 0,
    var fixed: Boolean = false,
) {
    val redeemed: Boolean get() = redeemedAt != 0L
}

class AddResult(
    val total: Double,
    val before: Double,
    val newZone: Zone?,
    val unlocked: List<Reward>,
    val waypoints: List<Waypoint> = emptyList(),
    /** Días que llevabas sin apuntar nada antes de esta entrada (null si es la primera). */
    val daysAway: Long? = null,
) {
    val finishedNow: Boolean get() = before < Route.TOTAL_KM && total >= Route.TOTAL_KM

    /** Vuelves tras unos días sin caminar: toca darte la bienvenida, no reñirte. */
    val welcomeBack: Boolean get() = (daysAway ?: 0) >= Snapshot.WELCOME_BACK_DAYS

    val km: Double get() = total - before

    /** Mensajes para avisar de lo que ha pasado al sumar (sin el total). */
    fun highlights(): List<String> = buildList {
        if (welcomeBack) add("👋 ¡Qué bien verte de nuevo en el camino!")
        newZone?.let { add("✨ Entras en ${it.name}") }
        waypoints.forEach { add("📍 Hito: ${it.name}") }
        unlocked.forEach { add("🎁 ¡Premio desbloqueado: ${it.name}!") }
        if (finishedNow) add("🌋 ¡Has llegado al Monte del Destino!")
    }

    companion object {
        /** Junta varias sumas seguidas (p. ej. los pasos de varios días) en una sola. */
        fun merge(list: List<AddResult>): AddResult? {
            if (list.isEmpty()) return null
            return AddResult(
                total = list.last().total,
                before = list.first().before,
                newZone = list.mapNotNull { it.newZone }.lastOrNull(),
                unlocked = list.flatMap { it.unlocked },
                waypoints = list.flatMap { it.waypoints },
                daysAway = list.first().daysAway,
            )
        }
    }
}

class Snapshot(
    val total: Double,
    val zone: Zone,
    val progress: Float,
    val next: Zone?,
    val kmToNext: Double,
    val rate: Double?,
    val newZoneToday: Boolean,
    val rewards: List<Reward>,
    /** Días desde la última entrada (0 = hoy). null si no hay entradas. */
    val daysSinceLast: Long? = null,
    /** Km apuntados hoy. */
    val todayKm: Double = 0.0,
    /** Días de camino contando hoy (1 = empezaste hoy). 0 si aún no hay entradas. */
    val daysOnRoad: Long = 0,
    /** Quien camina contigo ahora, si hay alguien. */
    val companion: Visit? = null,
    /** El personaje que has elegido ser; null = el caminante encapuchado. */
    val hero: Character? = null,
    /** Cómo quieres que te llamen; null si no has puesto nombre. */
    val playerName: String? = null,
    /** La zona y lo que ha pasado hoy, para que el compañero hable de ello. */
    val moment: Moment = Moment(zone.kind),
) {
    companion object {
        /** A partir de cuántos días sin apuntar nada te espera el caminante en el widget. */
        const val INACTIVE_DAYS = 2

        /** Tras cuántos días sin caminar se da la bienvenida al volver. */
        const val WELCOME_BACK_DAYS = 3

        /** Días de camino necesarios antes de calcular la llegada (con menos, el ritmo engaña). */
        const val MIN_DAYS_FOR_ETA = 3
    }

    val finished: Boolean get() = total >= Route.TOTAL_KM
    val percent: Double get() = (total / Route.TOTAL_KM * 100).coerceAtMost(100.0)
    val progressPermille: Int get() = (total / Route.TOTAL_KM * 1000).toInt().coerceIn(0, 1000)
    val etaDays: Double? get() = if (rate != null && rate > 0 && !finished && daysOnRoad >= MIN_DAYS_FOR_ETA) kmToNext / rate else null
    val inactive: Boolean get() = (daysSinceLast ?: 0) >= INACTIVE_DAYS
    val available: List<Reward> get() = rewards.filter { !it.redeemed && total >= it.km }
    val nextReward: Reward? get() = rewards.filter { !it.redeemed && it.km > total }.minByOrNull { it.km }
    private val target: String get() = next?.name ?: "la cima"

    /** Siguiente hito de esta zona, si queda alguno antes de la siguiente. */
    val nextWaypoint: Waypoint? get() = if (finished) null else Route.nextWaypoint(total)

    /** Línea del próximo hito; vacía si no queda ninguno en esta zona. */
    fun waypointLine(): String =
        nextWaypoint?.let { "📍 Próximo hito: ${it.name}, a ${Fmt.km(it.km - total)} km" } ?: ""

    /** Etiqueta del widget con los km de hoy; vacía si hoy no se ha caminado. */
    fun todayLine(): String = if (todayKm > 0) "Hoy +${Fmt.km(todayKm)} km" else ""

    fun zoneLine(): String = when {
        finished -> "Zona ${zone.index + 1} de ${Route.zones.size} · ¡viaje completado!"
        else -> "Zona ${zone.index + 1} de ${Route.zones.size} · faltan ${Fmt.km(kmToNext)} km para $target"
    }

    fun etaLine(): String {
        val eta = etaDays
        return when {
            finished -> "Has llegado al final del viaje."
            rate == null -> "Apunta tus primeros kilómetros para calcular la llegada."
            daysOnRoad < MIN_DAYS_FOR_ETA -> "Cuando lleves $MIN_DAYS_FOR_ETA días de camino calcularé cuándo llegarás a $target."
            eta == null -> "Sin ritmo en los últimos días: camina un poco para estimar la llegada."
            else -> "A tu ritmo (${Fmt.km(rate)} km/día) llegarás a $target en ${Fmt.days(eta)}."
        }
    }

    /** Zona y km hasta la siguiente, versión corta para el widget. */
    /** Frase del compañero para el widget y la app (de noche, que descansa); vacía si caminas sin compañía. */
    fun companionSays(now: Long): String = companion?.says(now, playerName, moment) ?: ""

    fun widgetZoneLine(): String = when {
        finished -> "Zona ${zone.index + 1} de ${Route.zones.size} · ¡viaje completado!"
        next == null -> "Zona ${zone.index + 1} de ${Route.zones.size} · quedan ${Fmt.km(kmToNext)} km para la cima"
        else -> "Zona ${zone.index + 1} de ${Route.zones.size} · quedan ${Fmt.km(kmToNext)} km para la siguiente"
    }

    /** Los km que faltan, versión corta para cuando la línea comparte fila con una pastilla. */
    fun widgetKmLeft(): String = when {
        finished -> "¡Viaje completado!"
        next == null -> "Faltan ${Fmt.km(kmToNext)} km para la cima"
        else -> "Faltan ${Fmt.km(kmToNext)} km"
    }

    /** Aviso amable del widget tras unos días sin caminar. Vacío en otro caso (el widget lo oculta). */
    fun widgetNotice(): String = when {
        !inactive || finished -> ""
        companion != null && playerName != null -> "${companion.character.name} te espera en ${zone.name}, $playerName"
        companion != null -> "${companion.character.name} te espera en ${zone.name}"
        playerName != null -> "El camino te espera en ${zone.name}, $playerName"
        else -> "Tu caminante te espera en ${zone.name}"
    }

    /** Línea de premio del widget: solo si ya hay uno para canjear. Nunca dice cuál es el siguiente. */
    fun rewardLine(): String = available.firstOrNull()?.let { "🎁 Premio disponible: ${it.name}" } ?: ""
}

fun epochDay(t: Long): Long = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

private fun r2(x: Double): Double = (x * 100).roundToLong() / 100.0

/** Guarda todo en el propio teléfono (SharedPreferences). */
class Store(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("ruta", Context.MODE_PRIVATE)

    companion object {
        /** Entradas que se conservan una a una (las más antiguas se suman a un total fijo). */
        const val MAX_ENTRIES = 1000

        /** Km de un día a partir de los que el compañero te felicita por la caminata. */
        const val BIG_DAY_KM = 5.0
        const val APP_ID = "ruta-del-anillo"

        /** Pasos por km según la zancada: corta, normal y larga. */
        val STEPS_PER_KM = intArrayOf(1500, 1300, 1150)

        /** Cada cuántos días (más o menos) llega un compañero. 0 = nunca. */
        val COMPANION_DAYS = intArrayOf(0, 3, 5, 7, 10)
        const val DEFAULT_COMPANION_DAYS = 5

        /** Días sin caminar tras los que se envía el recordatorio (y luego cada semana). */
        val REMIND_ON_DAYS = longArrayOf(2, 4, 7)

        /** Largo máximo del nombre, para que quepa en el widget. */
        const val MAX_NAME = 20

        /** Para que el widget, las alarmas y la app no sumen a la vez. */
        private val LOCK = Any()
    }

    // ---------- Kilómetros ----------

    fun baseKm(): Double = p.getString("base", null)?.toDoubleOrNull() ?: 0.0

    fun entries(): MutableList<Entry> = parseEntries(p.getString("entries", null))

    fun total(): Double = r2(baseKm() + entries().sumOf { it.km })

    fun lastEntry(): Entry? = entries().lastOrNull()

    /**
     * Suma km. [day] (días desde 1970, como [epochDay]) sirve para apuntarlos en un día pasado;
     * sin él, o si es hoy, cuentan como de ahora mismo.
     */
    fun add(km: Double, now: Long = System.currentTimeMillis(), day: Long? = null, steps: Boolean = false): AddResult = synchronized(LOCK) {
        val list = entries()
        var base = baseKm()
        val before = r2(base + list.sumOf { it.km })
        val pastDay = day != null && day < epochDay(now)
        val daysAway = if (pastDay) null else list.maxOfOrNull { it.t }?.let { epochDay(now) - epochDay(it) }
        val t = if (pastDay) {
            LocalDate.ofEpochDay(day!!).atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } else {
            now
        }
        list.add(Entry(t, km, dated = pastDay, steps = steps))
        while (list.size > MAX_ENTRIES) base += list.removeAt(0).km
        val after = r2(before + km)

        val e = p.edit()
            .putString("base", base.toString())
            .putString("entries", entriesJson(list).toString())
        val started = p.getLong("startedAt", 0L)
        if (started == 0L || t < started) e.putLong("startedAt", t)
        val zb = Route.zoneIndexFor(before)
        val za = Route.zoneIndexFor(after)
        if (za > zb) e.putInt("zoneIdx", za).putLong("zoneDay", epochDay(now)).putInt("celebrate", za)
        if (before < Route.TOTAL_KM && after >= Route.TOTAL_KM) e.putInt("celebrate", Route.zones.size)
        val passed = Route.waypointsBetween(before, after)
        if (passed.isNotEmpty()) e.putInt("waypoint", passed.last().index)
        e.commit()

        val unlocked = rewards().filter { !it.redeemed && it.km > before && it.km <= after }
        return AddResult(after, before, if (za > zb) Route.zones[za] else null, unlocked, passed, daysAway)
    }

    /**
     * Quita lo último que se apuntó. Con [onlyToday] (el widget) solo quita km de hoy: la última
     * entrada de hoy, aunque después se haya apuntado algo en un día pasado. Null si no hay nada.
     */
    fun undo(onlyToday: Boolean = false, now: Long = System.currentTimeMillis()): Entry? = synchronized(LOCK) {
        val list = entries()
        val today = epochDay(now)
        val i = if (onlyToday) list.indexOfLast { !it.dated && epochDay(it.t) == today } else list.lastIndex
        if (i < 0) return@synchronized null
        val removed = list.removeAt(i)
        p.edit().putString("entries", entriesJson(list).toString()).commit()
        return removed
    }

    /**
     * Zona nueva que aún no se ha celebrado en la app (también si se llegó desde el widget).
     * Devuelve su índice, o [Route.zones].size si se acaba de terminar el viaje; null si no hay nada.
     */
    fun pendingCelebration(): Int? {
        val c = p.getInt("celebrate", -1)
        if (c <= 0) return null
        val total = total()
        val still = if (c >= Route.zones.size) total >= Route.TOTAL_KM else Route.zoneIndexFor(total) >= c
        if (!still) {
            clearCelebration()
            return null
        }
        return c
    }

    fun clearCelebration() { p.edit().remove("celebrate").commit() }

    /** Último hito por el que has pasado y que aún no se ha enseñado en la app. */
    fun pendingWaypoint(): Waypoint? {
        val i = p.getInt("waypoint", -1)
        val w = Route.waypoints.getOrNull(i) ?: return null
        if (total() < w.km) {
            clearWaypoint()
            return null
        }
        return w
    }

    fun clearWaypoint() { p.edit().remove("waypoint").commit() }

    fun reset() {
        val rw = rewards().onEach { it.redeemedAt = 0L }
        p.edit()
            .remove("base").remove("entries").remove("startedAt")
            .remove("zoneIdx").remove("zoneDay").remove("celebrate").remove("waypoint")
            .commit()
        saveRewards(reassign(rw, 0.0))
    }

    // ---------- Premios ----------

    /** Premios en el orden de la lista. */
    fun rewards(): MutableList<Reward> {
        val s = p.getString("rewards", null)
        if (s == null) {
            val d = Route.defaultRewards()
            saveRewards(d)
            return d
        }
        val list = parseRewards(s).sortedBy { it.order }.toMutableList()
        if (!p.getBoolean("rewardsFixedV1", false)) migrateFixed(list)
        return list
    }

    /**
     * Las versiones anteriores no tenían premios fijos. Marca como fijos los de serie ligados a un
     * lugar o al final del viaje y, si el orden sorpresa ya los había movido, los devuelve a su sitio.
     */
    private fun migrateFixed(list: MutableList<Reward>) {
        val total = total()
        for (d in Route.defaultRewards().filter { it.fixed }) {
            val r = list.find { it.id == d.id && it.name == d.name } ?: continue
            r.fixed = true
            if (r.km != d.km && r.km > total) {
                list.find { it !== r && it.km == d.km && it.km > total && !it.fixed }?.let { other ->
                    other.km = r.km
                    r.km = d.km
                }
            }
        }
        p.edit().putBoolean("rewardsFixedV1", true).commit()
        saveRewards(list)
    }

    /** Guarda la lista tal cual viene: su posición pasa a ser el orden. */
    fun saveRewards(list: List<Reward>) {
        list.forEachIndexed { i, r -> r.order = i }
        p.edit().putString("rewards", rewardsJson(list).toString()).commit()
    }

    fun redeem(id: Long) {
        val list = rewards()
        list.find { it.id == id }?.redeemedAt = System.currentTimeMillis()
        saveRewards(list)
    }

    /** Si los premios se desbloquean en orden sorpresa en vez del orden de la lista. */
    fun rewardsRandom(): Boolean = p.getBoolean("rewardsRandom", false)

    fun setRewardsRandom(random: Boolean) {
        p.edit().putBoolean("rewardsRandom", random).commit()
        saveRewards(reassign(rewards(), total()))
    }

    /**
     * Añade un premio con su propio hito, en el tramo más largo que queda por recorrer.
     * Se coloca en la lista donde le toca por ese hito, así ningún otro premio cambia.
     * En orden sorpresa, además, entra en el sorteo.
     */
    fun addReward(name: String) {
        val list = rewards()
        val total = total()
        val reward = Reward(System.currentTimeMillis(), name, newSlotKm(list, total))
        val at = list.indexOfFirst { it.km > reward.km }.let { if (it < 0) list.size else it }
        list.add(at, reward)
        saveRewards(if (rewardsRandom()) reassign(list, total) else list)
    }

    fun renameReward(id: Long, name: String, redeemed: Boolean, fixed: Boolean? = null) {
        val list = rewards()
        list.find { it.id == id }?.let {
            it.name = name
            if (fixed != null) it.fixed = fixed
            it.redeemedAt = when {
                !redeemed -> 0L
                it.redeemedAt != 0L -> it.redeemedAt
                else -> System.currentTimeMillis()
            }
        }
        saveRewards(list)
    }

    fun deleteReward(id: Long) {
        saveRewards(reassign(rewards().filter { it.id != id }.toMutableList(), total()))
    }

    /** Sube (delta = -1) o baja (delta = 1) un premio en la lista. */
    fun moveReward(id: Long, delta: Int) {
        val list = rewards()
        val i = list.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in list.indices) return
        list.add(j, list.removeAt(i))
        saveRewards(reassign(list, total()))
    }

    /**
     * Reparte los puntos de desbloqueo que aún no se han alcanzado entre los premios pendientes:
     * en el orden de la lista o, en orden sorpresa, barajados. En orden sorpresa los premios fijos
     * se quedan donde están. Los premios ya alcanzados no se tocan nunca.
     */
    private fun reassign(list: MutableList<Reward>, total: Double): MutableList<Reward> {
        val random = rewardsRandom()
        val pending = list.filter { it.km > total && !(random && it.fixed) }
        if (pending.size < 2) return list
        val slots = pending.map { it.km }.sorted()
        val targets = if (random) pending.shuffled() else pending
        targets.forEachIndexed { i, r -> r.km = slots[i] }
        return list
    }

    /** Punto de desbloqueo para un premio nuevo: el centro del tramo más largo que queda por recorrer. */
    private fun newSlotKm(list: List<Reward>, total: Double): Double {
        if (total >= Route.TOTAL_KM) return total
        val points = (listOf(total, Route.TOTAL_KM) + list.map { it.km }.filter { it > total }).distinct().sorted()
        val (a, b) = points.zipWithNext().maxByOrNull { (x, y) -> y - x } ?: return Route.TOTAL_KM
        return Math.round((a + b) / 2).toDouble()
    }

    // ---------- Ajustes ----------

    fun cityIndex(): Int = p.getInt("city", 0).coerceIn(0, Sun.cities.size - 1)
    fun city(): Sun.City = Sun.cities[cityIndex()]
    fun setCity(i: Int) { p.edit().putInt("city", i).commit() }

    /** Tema de la app: 0 = como el sistema, 1 = claro, 2 = oscuro. */
    fun theme(): Int = p.getInt("theme", 0).coerceIn(0, 2)
    fun setTheme(t: Int) { p.edit().putInt("theme", t).commit() }

    /** Carpeta (árbol SAF) de la copia automática, o null si está desactivada. */
    fun autoBackupFolder(): String? = p.getString("autoBackupUri", null)
    fun setAutoBackupFolder(uri: String?) {
        p.edit().apply { if (uri == null) remove("autoBackupUri") else putString("autoBackupUri", uri) }
            .remove("autoBackupAt").remove("autoBackupFailed").commit()
    }
    fun autoBackupAt(): Long = p.getLong("autoBackupAt", 0L)
    fun autoBackupFailed(): Boolean = p.getBoolean("autoBackupFailed", false)
    fun setAutoBackupResult(ok: Boolean, now: Long = System.currentTimeMillis()) {
        p.edit().apply { if (ok) putLong("autoBackupAt", now) }.putBoolean("autoBackupFailed", !ok).commit()
    }

    // ---------- Pasos (Health Connect) ----------

    /** Si se suman los pasos de Health Connect. */
    fun stepsOn(): Boolean = p.getLong("stepsSince", -1L) >= 0

    /**
     * Si toca avisar, una sola vez, de que con los pasos activados un paseo apuntado a mano
     * puede contarse dos veces.
     */
    fun stepsWarnPending(): Boolean = stepsOn() && !p.getBoolean("stepsWarned", false)
    fun markStepsWarned() { p.edit().putBoolean("stepsWarned", true).commit() }

    /** Desde qué día (días desde 1970) se cuentan los pasos: los anteriores no se suman. */
    fun stepsSince(): Long = p.getLong("stepsSince", -1L)

    fun setStepsOn(on: Boolean, now: Long = System.currentTimeMillis()) {
        p.edit().apply { if (on) putLong("stepsSince", epochDay(now)) else remove("stepsSince") }.commit()
    }

    /** Zancada: 0 = corta, 1 = normal, 2 = larga. */
    fun stride(): Int = p.getInt("stride", 1).coerceIn(0, STEPS_PER_KM.size - 1)
    fun setStride(i: Int) { p.edit().putInt("stride", i).commit() }
    fun stepsPerKm(): Int = STEPS_PER_KM[stride()]

    fun stepsSyncedAt(): Long = p.getLong("stepsSyncedAt", 0L)
    fun setStepsSyncedAt(t: Long) { p.edit().putLong("stepsSyncedAt", t).commit() }

    /** Pasos ya convertidos en km de cada día. */
    private fun stepsCounted(): MutableMap<Long, Long> {
        val o = JSONObject(p.getString("stepsCounted", null) ?: "{}")
        return o.keys().asSequence().associate { it.toLong() to o.getLong(it) }.toMutableMap()
    }

    /**
     * Suma los pasos nuevos de cada día ([daily]: día → pasos totales de ese día).
     * Solo cuenta lo que no se había sumado antes, en tramos de 0,1 km; lo que sobra se suma
     * la próxima vez. Si deshaces una entrada de pasos, no vuelve a sumarse.
     */
    fun applySteps(daily: Map<Long, Long>, now: Long = System.currentTimeMillis()): AddResult? = synchronized(LOCK) {
        if (!stepsOn()) return@synchronized null
        val since = stepsSince()
        val today = epochDay(now)
        val spk = stepsPerKm().toDouble()
        val counted = stepsCounted()
        val results = mutableListOf<AddResult>()
        for ((day, steps) in daily.toSortedMap()) {
            if (day < since || day > today) continue
            val prev = counted[day] ?: 0L
            val km = floor((steps - prev) / spk * 10) / 10
            if (km < 0.1) continue
            counted[day] = prev + Math.round(km * spk)
            results += add(km, now, day = day, steps = true)
        }
        val keep = counted.filterKeys { it >= today - 60 }
        p.edit().putString("stepsCounted", JSONObject(keep.mapKeys { it.key.toString() }).toString()).commit()
        AddResult.merge(results)
    }

    // ---------- Tu personaje ----------

    /** Cómo quieres que te llamen; null si no has puesto nombre. */
    fun playerName(): String? = p.getString("name", null)?.takeIf { it.isNotBlank() }

    /** Guarda el nombre (sin espacios sobrantes y de 20 letras como mucho); vacío lo quita. */
    fun setPlayerName(name: String?) {
        val n = name?.trim()?.replace(Regex("\\s+"), " ")?.take(MAX_NAME)
        p.edit().apply { if (n.isNullOrEmpty()) remove("name") else putString("name", n) }.commit()
    }

    /** El personaje que has elegido ser; null = el caminante encapuchado. */
    fun hero(): Character? = when (val id = p.getString("hero", null)) {
        Companions.CUSTOM_ID -> customLook()?.let { Companions.custom(it, playerName()) }
        else -> Companions.byId(id)
    }

    /** El aspecto de tu personaje propio; null si aún no lo has creado. */
    fun customLook(): Look? = p.getString("customLook", null)?.let { runCatching { parseLook(JSONObject(it)) }.getOrNull() }

    fun setCustomLook(look: Look) { p.edit().putString("customLook", lookJson(look).toString()).commit() }

    fun setHero(id: String?) {
        val e = p.edit().apply { if (id == null) remove("hero") else putString("hero", id) }
        // Si el compañero de hoy es tu nuevo personaje (o la misma persona), se despide.
        val hero = Companions.byId(id)
        val mate = Companions.byId(p.getString("compId", null))
        if (hero != null && mate != null && hero.person == mate.person) e.remove("compUntil")
        e.commit()
    }

    // ---------- Compañeros ----------

    /** Cada cuántos días llega un compañero, más o menos. 0 = nunca. */
    fun companionDays(): Int = p.getInt("compDays", DEFAULT_COMPANION_DAYS)

    fun setCompanionDays(days: Int) {
        val e = p.edit().putInt("compDays", days).remove("compNext")
        if (days == 0) e.remove("compId").remove("compFrom").remove("compUntil")
        e.commit()
    }

    /**
     * Quien camina contigo ahora. Si ya toca, llega uno nuevo al azar entre los que encajan en
     * este punto del viaje; se queda [Companions.STAY_MS] (24 horas) y se programa el siguiente.
     */
    fun companion(now: Long = System.currentTimeMillis(), rnd: Random = Random.Default): Visit? = synchronized(LOCK) {
        val days = companionDays()
        if (days <= 0) return@synchronized null
        val until = p.getLong("compUntil", 0L)
        if (until > now) {
            val c = Companions.byId(p.getString("compId", null))
            if (c != null) return@synchronized Visit(c, p.getLong("compFrom", now), until, p.getBoolean("compSeen", true))
        }
        var next = p.getLong("compNext", 0L)
        if (next == 0L) {
            // El primero llega pronto, para que se vea que existen; los demás, cada [days] días.
            next = daytime(now + (2 + rnd.nextInt(20)) * 3_600_000L, rnd)
            p.edit().putLong("compNext", next).commit()
        }
        if (now < next) return@synchronized null
        val last = p.getString("compId", null)
        val hero = hero()
        val pool = Companions.companionsFor(total(), hero)
            .ifEmpty { Companions.all.filter { hero == null || it.person != hero.person } }
        val c = pool.filter { it.id != last }.ifEmpty { pool }.random(rnd)
        val leave = now + Companions.STAY_MS
        p.edit()
            .putString("compId", c.id).putLong("compFrom", now).putLong("compUntil", leave)
            .putBoolean("compSeen", false)
            .putLong("compNext", nextArrival(now, days, rnd).coerceAtLeast(leave + 6 * 3_600_000L))
            .commit()
        Visit(c, now, leave, seen = false)
    }

    /**
     * Las llegadas son siempre de día (de 9:00 a 20:00), para que el aviso no suene de madrugada.
     * Si [t] cae de noche, pasa a la mañana siguiente (o a la de hoy, si es de madrugada).
     */
    private fun daytime(t: Long, rnd: Random): Long {
        val zone = ZoneId.systemDefault()
        val at = Instant.ofEpochMilli(t).atZone(zone)
        if (at.hour in 9 until 20) return t
        val day = if (at.hour >= 20) at.toLocalDate().plusDays(1) else at.toLocalDate()
        return day.atTime(9 + rnd.nextInt(3), rnd.nextInt(60)).atZone(zone).toInstant().toEpochMilli()
    }

    /** Un día entre [days] - 1 y [days] + 1 después, a una hora al azar entre las 9 y las 20. */
    private fun nextArrival(from: Long, days: Int, rnd: Random): Long {
        val zone = ZoneId.systemDefault()
        val d = LocalDate.ofEpochDay(epochDay(from)).plusDays((days - 1 + rnd.nextInt(3)).toLong().coerceAtLeast(1))
        return d.atTime(9 + rnd.nextInt(11), rnd.nextInt(60)).atZone(zone).toInstant().toEpochMilli()
    }

    fun markCompanionSeen() { p.edit().putBoolean("compSeen", true).commit() }

    /**
     * Cuándo cambia algo del compañero (llega, cambia de frase o se va), para repintar el widget;
     * null si están desactivados.
     */
    fun nextCompanionChange(now: Long = System.currentTimeMillis()): Long? {
        if (companionDays() <= 0) return null
        val until = p.getLong("compUntil", 0L)
        if (until > now) {
            val c = Companions.byId(p.getString("compId", null)) ?: return until
            val v = Visit(c, p.getLong("compFrom", now), until, seen = true)
            return minOf(until, v.nextLineAt(now))
        }
        return p.getLong("compNext", 0L).takeIf { it > 0 }
    }

    // ---------- Recordatorios ----------

    fun remindersOn(): Boolean = p.getBoolean("remind", false)
    fun setRemindersOn(on: Boolean) { p.edit().putBoolean("remind", on).commit() }

    /** Hora del recordatorio, en minutos desde medianoche (18:00 por defecto). */
    fun remindAt(): Int = p.getInt("remindAt", 18 * 60)
    fun setRemindAt(minutes: Int) { p.edit().putInt("remindAt", minutes).commit() }

    /**
     * Mensaje del recordatorio de hoy, o null si no toca: solo tras 2, 4 y 7 días sin caminar,
     * y luego una vez por semana. Nunca dos veces el mismo día.
     */
    fun reminderDue(now: Long = System.currentTimeMillis()): String? {
        if (!remindersOn()) return null
        val s = snapshot(now)
        val away = s.daysSinceLast ?: return null
        if (s.finished) return null
        val today = epochDay(now)
        if (p.getLong("remindDay", -1L) == today) return null
        val due = away in REMIND_ON_DAYS || (away > REMIND_ON_DAYS.last() && away % 7 == 0L)
        if (!due) return null
        return reminderText(s, today)
    }

    fun markReminded(now: Long = System.currentTimeMillis()) { p.edit().putLong("remindDay", epochDay(now)).commit() }

    private fun reminderText(s: Snapshot, today: Long): String {
        val next = s.nextWaypoint?.let { it.name to it.km - s.total } ?: s.next?.let { it.name to it.startKm - s.total }
        val options = buildList {
            s.companion?.let { add("${it.character.emoji} ${it.character.name} te espera en ${s.zone.name}. ¿Dais un paseo corto juntos?") }
            add("Tu caminante descansa en ${s.zone.name}. Con 10 minutos de paseo ya avanzas.")
            add("El camino sigue ahí, sin prisa. Medio kilómetro hoy también cuenta.")
            next?.let { (name, km) -> add("Quedan ${Fmt.km(km)} km para $name. ¿Te acercas un poco hoy?") }
        }
        // Si hay compañero, siempre habla él; si no, se van turnando los demás.
        return if (s.companion != null) options.first() else options[Math.floorMod(today, options.size.toLong()).toInt()]
    }

    // ---------- Resumen para la pantalla y el widget ----------

    fun snapshot(now: Long = System.currentTimeMillis()): Snapshot {
        val list = entries()
        val total = r2(baseKm() + list.sumOf { it.km })
        val idx = Route.zoneIndexFor(total)
        val zone = Route.zones[idx]
        val end = Route.endKm(idx)
        val progress = ((total - zone.startKm) / (end - zone.startKm)).toFloat().coerceIn(0f, 1f)
        val today = epochDay(now)
        val started = p.getLong("startedAt", 0L)
        val newZoneToday = idx > 0 && p.getInt("zoneIdx", -1) == idx && p.getLong("zoneDay", -1L) == today
        return Snapshot(
            total = total,
            zone = zone,
            progress = progress,
            next = Route.zones.getOrNull(idx + 1),
            kmToNext = (end - total).coerceAtLeast(0.0),
            rate = rate(list, today),
            newZoneToday = newZoneToday,
            daysSinceLast = list.maxOfOrNull { it.t }?.let { today - epochDay(it) },
            todayKm = r2(list.filter { epochDay(it.t) == today }.sumOf { it.km }),
            daysOnRoad = if (started == 0L) 0 else (today - epochDay(started) + 1).coerceAtLeast(1),
            rewards = rewards(),
            companion = companion(now),
            hero = hero(),
            playerName = playerName(),
            moment = moment(list, zone, today),
        )
    }

    /**
     * Cuándo ha pasado hoy algo a lo que el compañero reacciona: entrar en la zona actual, volver
     * tras [Snapshot.WELCOME_BACK_DAYS] días o más sin caminar, o pasar de [BIG_DAY_KM] km (o de
     * vez y media lo habitual, si sueles andar más).
     */
    private fun moment(list: List<Entry>, zone: Zone, today: Long): Moment {
        var running = baseKm()
        var zoneAt: Long? = null
        for (e in list) {
            val before = running
            running += e.km
            if (zone.index > 0 && before < zone.startKm && running >= zone.startKm) zoneAt = e.t
        }
        val todays = list.filter { !it.dated && epochDay(it.t) == today }
        val backAt = todays.minByOrNull { it.t }?.let { first ->
            val prev = list.filter { it.t < first.t }.maxOfOrNull { it.t } ?: return@let null
            first.t.takeIf { today - epochDay(prev) >= Snapshot.WELCOME_BACK_DAYS }
        }
        val usual = list.filter { epochDay(it.t) in (today - 14) until today }.sumOf { it.km } / 14
        val big = maxOf(BIG_DAY_KM, usual * 1.5)
        var day = 0.0
        val bigDayAt = todays.sortedBy { it.t }.firstOrNull { day += it.km; day >= big }?.t
        return Moment(zone.kind, zoneAt?.takeIf { epochDay(it) == today }, backAt, bigDayAt)
    }

    /** Km por día de los últimos 14 días (o desde que empezaste, si hace menos). */
    private fun rate(list: List<Entry>, today: Long): Double? {
        val started = p.getLong("startedAt", 0L)
        if (started == 0L) return null
        val span = (today - epochDay(started) + 1).coerceIn(1L, 14L)
        val from = today - span + 1
        return list.filter { epochDay(it.t) >= from }.sumOf { it.km } / span
    }

    // ---------- Copia de seguridad ----------

    fun exportJson(): String = JSONObject().apply {
        put("app", APP_ID)
        put("version", 1)
        put("exportedAt", System.currentTimeMillis())
        put("base", baseKm())
        put("entries", entriesJson(entries()))
        put("startedAt", p.getLong("startedAt", 0L))
        put("zoneIdx", p.getInt("zoneIdx", -1))
        put("zoneDay", p.getLong("zoneDay", -1L))
        put("rewards", rewardsJson(rewards()))
        put("city", cityIndex())
        put("rewardsRandom", rewardsRandom())
        put("stride", stride())
        hero()?.let { put("hero", it.id) }
        customLook()?.let { put("customLook", lookJson(it)) }
        playerName()?.let { put("name", it) }
        put("stepsCounted", JSONObject(p.getString("stepsCounted", null) ?: "{}"))
    }.toString(2)

    /** Comprueba la copia y devuelve los km que contiene. Lanza una excepción si no es válida. */
    fun backupTotal(text: String): Double {
        val o = JSONObject(text)
        require(o.optString("app") == APP_ID) { "No es una copia de Ruta del anillo" }
        return r2(o.optDouble("base", 0.0) + parseEntries(o.getJSONArray("entries").toString()).sumOf { it.km })
    }

    fun importJson(text: String) {
        backupTotal(text)
        val o = JSONObject(text)
        val e = p.edit()
            .putString("base", o.optDouble("base", 0.0).toString())
            .putString("entries", o.getJSONArray("entries").toString())
            .putLong("startedAt", o.optLong("startedAt", 0L))
            .putInt("zoneIdx", o.optInt("zoneIdx", -1))
            .putLong("zoneDay", o.optLong("zoneDay", -1L))
            .putInt("city", o.optInt("city", 0))
            .putBoolean("rewardsRandom", o.optBoolean("rewardsRandom", false))
            .putInt("stride", o.optInt("stride", 1))
        if (o.has("hero")) e.putString("hero", o.getString("hero")) else e.remove("hero")
        o.optJSONObject("customLook")?.let { e.putString("customLook", it.toString()) } ?: e.remove("customLook")
        if (o.has("name")) e.putString("name", o.getString("name")) else e.remove("name")
        // Los pasos ya sumados viajan con la copia, para no volver a sumarlos en otro teléfono.
        o.optJSONObject("stepsCounted")?.let { e.putString("stepsCounted", it.toString()) }
        o.optJSONArray("rewards")?.let {
            e.putString("rewards", it.toString())
            e.putBoolean("rewardsFixedV1", it.length() > 0 && it.getJSONObject(0).has("fixed"))
        }
        e.remove("celebrate").remove("waypoint")
        e.commit()
    }

    // ---------- JSON ----------

    private fun entriesJson(list: List<Entry>) = JSONArray().apply {
        list.forEach { e -> put(
                JSONObject().put("t", e.t).put("km", e.km).apply {
                    if (e.dated) put("d", true)
                    if (e.steps) put("s", true)
                },
            ) }
    }

    private fun parseEntries(s: String?): MutableList<Entry> {
        if (s.isNullOrEmpty()) return mutableListOf()
        val a = JSONArray(s)
        return MutableList(a.length()) { i -> a.getJSONObject(i).let { Entry(it.getLong("t"), it.getDouble("km"), it.optBoolean("d", false), it.optBoolean("s", false)) } }
    }

    private fun rewardsJson(list: List<Reward>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().put("id", it.id).put("name", it.name).put("km", it.km).put("redeemedAt", it.redeemedAt).put("order", it.order).put("fixed", it.fixed))
        }
    }

    private fun parseRewards(s: String): MutableList<Reward> {
        val a = JSONArray(s)
        return MutableList(a.length()) { i ->
            a.getJSONObject(i).let {
                Reward(it.getLong("id"), it.getString("name"), it.getDouble("km"), it.optLong("redeemedAt", 0L), it.optInt("order", i), it.optBoolean("fixed", false))
            }
        }
    }
}
