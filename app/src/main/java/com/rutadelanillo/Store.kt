package com.rutadelanillo

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToLong

data class Entry(val t: Long, val km: Double)

class Reward(val id: Long, var name: String, var km: Double, var redeemedAt: Long = 0L) {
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

    fun rewardLine(): String {
        val av = available.firstOrNull()
        val nx = nextReward
        return when {
            av != null -> "🎁 Premio disponible: ${av.name}"
            nx != null -> "Próximo premio: ${nx.name}"
            else -> "Todos los premios conseguidos"
        }
    }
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
            .putString("rewards", rewardsJson(rw).toString())
            .commit()
    }

    // ---------- Premios ----------

    fun rewards(): MutableList<Reward> {
        val s = p.getString("rewards", null)
        if (s == null) {
            val d = Route.defaultRewards()
            saveRewards(d)
            return d
        }
        return parseRewards(s)
    }

    fun saveRewards(list: List<Reward>) {
        p.edit().putString("rewards", rewardsJson(list.sortedBy { it.km }).toString()).commit()
    }

    fun redeem(id: Long) {
        val list = rewards()
        list.find { it.id == id }?.redeemedAt = System.currentTimeMillis()
        saveRewards(list)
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
            put(JSONObject().put("id", it.id).put("name", it.name).put("km", it.km).put("redeemedAt", it.redeemedAt))
        }
    }

    private fun parseRewards(s: String): MutableList<Reward> {
        val a = JSONArray(s)
        return MutableList(a.length()) { i ->
            a.getJSONObject(i).let {
                Reward(it.getLong("id"), it.getString("name"), it.getDouble("km"), it.optLong("redeemedAt", 0L))
            }
        }
    }
}
