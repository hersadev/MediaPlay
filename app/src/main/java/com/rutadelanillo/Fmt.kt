package com.rutadelanillo

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor
import kotlin.math.roundToLong

object Fmt {
    private val es: Locale = Locale.forLanguageTag("es-ES")
    private val dateTime = DateTimeFormatter.ofPattern("d MMM, HH:mm", es)
    private val dayFmt = DateTimeFormatter.ofPattern("d MMM yyyy", es)

    /** 1.234,5 · sin decimales si es un número redondo. */
    fun km(v: Double): String {
        val r = (v * 10).roundToLong() / 10.0
        return if (r == floor(r)) String.format(es, "%,.0f", r) else String.format(es, "%,.1f", r)
    }

    /** Para escribir en un campo de texto: sin separador de miles. */
    fun kmPlain(v: Double): String {
        val r = (v * 10).roundToLong() / 10.0
        return if (r == floor(r)) r.toLong().toString() else String.format(es, "%.1f", r)
    }

    fun pct(v: Double): String = String.format(es, "%.1f", v)

    fun days(d: Double): String = when {
        d < 1 -> "menos de un día"
        d < 1.5 -> "1 día"
        else -> "${d.roundToLong()} días"
    }

    fun date(t: Long): String = dateTime.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))
    fun day(t: Long): String = dayFmt.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))

    /** Acepta "3,5", "3.5" y "1.050" (miles). Devuelve null si no es un número. */
    fun parseKm(input: CharSequence): Double? {
        var s = input.toString().trim().replace(" ", "")
        if (s.isEmpty()) return null
        s = when {
            s.contains(',') && s.contains('.') -> s.replace(".", "").replace(',', '.')
            s.contains(',') -> s.replace(',', '.')
            Regex("^\\d{1,3}(\\.\\d{3})+$").matches(s) -> s.replace(".", "")
            else -> s
        }
        return s.toDoubleOrNull()
    }
}
