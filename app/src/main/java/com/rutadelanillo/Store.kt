package com.rutadelanillo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToLong

data class Entry(val t: Long, val km: Double)

/**
 * Un premio. [km] es el punto del viaje en el que se desbloquea: es interno y no se muestra.
 * [order] es su posición en la lista que ve la persona.
 */
class Reward(val id: Long, var name: String, var km: Double, var redeemedAt: Long = 0L, var order: Int = 0) {
    val redeemed: Boolean get() = redeemedAt != 0L
}

class AddResult(val total: Double, val before: Double, val newZone: Zone?, val unlocked: List<Reward>) {
    val finishedNow: Boolean get() = before < Route.TOTAL_KM && total >= Route.TOTAL_KM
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
) {
    companion object {
        /** A partir de cuántos días sin apuntar nada avisa el widget. */
        const val INACTIVE_DAYS = 14
    }

    val finished: Boolean get() = total >= Route.TOTAL_KM
    val percent: Double get() = (total / Route.TOTAL_KM * 100).coerceAtMost(100.0)
    val progressPermille: Int get() = (total / Route.TOTAL_KM * 1000).toInt().coerceIn(0, 1000)
    val etaDays: Double? get() = if (rate != null && rate > 0 && !finished) kmToNext / rate else null
    val inactive: Boolean get() = (daysSinceLast ?: 0) >= INACTIVE_DAYS
    val available: List<Reward> get() = rewards.filter { !it.redeemed && total >= it.km }
    val nextReward: Reward? get() = rewards.filter { !it.redeemed && it.km > total }.minByOrNull { it.km }
    private val target: String get() = next?.name ?: "la cima"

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
            eta == null -> "Sin ritmo en los últimos días: camina un poco para estimar la llegada."
            else -> "A tu ritmo (${Fmt.km(rate)} km/día) llegarás a $target en ${Fmt.days(eta)}."
        }
    }

    /** Zona y km hasta la siguiente, versión corta para el widget. */
    fun widgetZoneLine(): String = when {
        finished -> "Zona ${zone.index + 1} de ${Route.zones.size} · ¡viaje completado!"
        next == null -> "Zona ${zone.index + 1} de ${Route.zones.size} · quedan ${Fmt.km(kmToNext)} km para la cima"
        else -> "Zona ${zone.index + 1} de ${Route.zones.size} · quedan ${Fmt.km(kmToNext)} km para la siguiente"
    }

    /** Aviso del widget: solo tras 14 días sin caminar. Vacío en otro caso (el widget lo oculta). */
    fun widgetNotice(): String =
        if (inactive && !finished) "Llevas $daysSinceLast días sin caminar" else ""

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
        const val APP_ID = "ruta-del-anillo"
    }

    // ---------- Kilómetros ----------

    fun baseKm(): Double = p.getString("base", null)?.toDoubleOrNull() ?: 0.0

    fun entries(): MutableList<Entry> = parseEntries(p.getString("entries", null))

    fun total(): Double = r2(baseKm() + entries().sumOf { it.km })

    fun lastEntry(): Entry? = entries().lastOrNull()

    fun add(km: Double, now: Long = System.currentTimeMillis()): AddResult {
        val list = entries()
        var base = baseKm()
        val before = r2(base + list.sumOf { it.km })
        list.add(Entry(now, km))
        while (list.size > MAX_ENTRIES) base += list.removeAt(0).km
        val after = r2(before + km)

        val e = p.edit()
            .putString("base", base.toString())
            .putString("entries", entriesJson(list).toString())
        if (p.getLong("startedAt", 0L) == 0L) e.putLong("startedAt", now)
        val zb = Route.zoneIndexFor(before)
        val za = Route.zoneIndexFor(after)
        if (za > zb) e.putInt("zoneIdx", za).putLong("zoneDay", epochDay(now))
        e.commit()

        val unlocked = rewards().filter { !it.redeemed && it.km > before && it.km <= after }
        return AddResult(after, before, if (za > zb) Route.zones[za] else null, unlocked)
    }

    fun undo(): Entry? {
        val list = entries()
        if (list.isEmpty()) return null
        val removed = list.removeAt(list.size - 1)
        p.edit().putString("entries", entriesJson(list).toString()).commit()
        return removed
    }

    fun reset() {
        val rw = rewards().onEach { it.redeemedAt = 0L }
        p.edit()
            .remove("base").remove("entries").remove("startedAt")
            .remove("zoneIdx").remove("zoneDay")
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
        return parseRewards(s).sortedBy { it.order }.toMutableList()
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
     * En orden de lista se coloca donde le toca por ese hito, así ningún otro premio cambia;
     * en orden sorpresa va antes del último (el gran premio sigue al final).
     */
    fun addReward(name: String) {
        val list = rewards()
        val total = total()
        val reward = Reward(System.currentTimeMillis(), name, newSlotKm(list, total))
        val last = (list.size - 1).coerceAtLeast(0)
        val at = if (rewardsRandom()) last else list.indexOfFirst { it.km > reward.km }.let { if (it < 0) list.size else it }.coerceAtMost(last)
        list.add(at, reward)
        saveRewards(if (rewardsRandom()) reassign(list, total) else list)
    }

    fun renameReward(id: Long, name: String, redeemed: Boolean) {
        val list = rewards()
        list.find { it.id == id }?.let {
            it.name = name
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
     * en el orden de la lista o, en modo aleatorio, barajados (el último de la lista, al final).
     * Los premios ya alcanzados no se tocan.
     */
    private fun reassign(list: MutableList<Reward>, total: Double): MutableList<Reward> {
        val pending = list.filter { it.km > total }
        if (pending.size < 2) return list
        val slots = pending.map { it.km }.sorted()
        val targets = if (rewardsRandom()) {
            val last = list.last()
            if (last in pending) (pending - last).shuffled() + last else pending.shuffled()
        } else {
            pending
        }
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

    // ---------- Resumen para la pantalla y el widget ----------

    fun snapshot(now: Long = System.currentTimeMillis()): Snapshot {
        val list = entries()
        val total = r2(baseKm() + list.sumOf { it.km })
        val idx = Route.zoneIndexFor(total)
        val zone = Route.zones[idx]
        val end = Route.endKm(idx)
        val progress = ((total - zone.startKm) / (end - zone.startKm)).toFloat().coerceIn(0f, 1f)
        val today = epochDay(now)
        val newZoneToday = idx > 0 && p.getInt("zoneIdx", -1) == idx && p.getLong("zoneDay", -1L) == today
        return Snapshot(
            total = total,
            zone = zone,
            progress = progress,
            next = Route.zones.getOrNull(idx + 1),
            kmToNext = (end - total).coerceAtLeast(0.0),
            rate = rate(list, today),
            newZoneToday = newZoneToday,
            daysSinceLast = list.lastOrNull()?.let { today - epochDay(it.t) },
            todayKm = r2(list.filter { epochDay(it.t) == today }.sumOf { it.km }),
            rewards = rewards(),
        )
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
        o.optJSONArray("rewards")?.let { e.putString("rewards", it.toString()) }
        e.commit()
    }

    // ---------- JSON ----------

    private fun entriesJson(list: List<Entry>) = JSONArray().apply {
        list.forEach { put(JSONObject().put("t", it.t).put("km", it.km)) }
    }

    private fun parseEntries(s: String?): MutableList<Entry> {
        if (s.isNullOrEmpty()) return mutableListOf()
        val a = JSONArray(s)
        return MutableList(a.length()) { i -> a.getJSONObject(i).let { Entry(it.getLong("t"), it.getDouble("km")) } }
    }

    private fun rewardsJson(list: List<Reward>) = JSONArray().apply {
        list.forEach {
            put(JSONObject().put("id", it.id).put("name", it.name).put("km", it.km).put("redeemedAt", it.redeemedAt).put("order", it.order))
        }
    }

    private fun parseRewards(s: String): MutableList<Reward> {
        val a = JSONArray(s)
        return MutableList(a.length()) { i ->
            a.getJSONObject(i).let {
                Reward(it.getLong("id"), it.getString("name"), it.getDouble("km"), it.optLong("redeemedAt", 0L), it.optInt("order", i))
            }
        }
    }
}
