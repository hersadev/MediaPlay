package com.rutadelanillo

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** Posición aproximada del sol, para pintar el día, el atardecer y la noche. */
object Sun {
    data class City(val name: String, val lat: Double, val lon: Double)

    val cities = listOf(
        City("Madrid", 40.42, -3.70),
        City("Barcelona", 41.39, 2.17),
        City("Valencia", 39.47, -0.38),
        City("Sevilla", 37.39, -5.98),
        City("Málaga", 36.72, -4.42),
        City("Zaragoza", 41.65, -0.88),
        City("Bilbao", 43.26, -2.93),
        City("A Coruña", 43.36, -8.41),
        City("Palma", 39.57, 2.65),
        City("Las Palmas", 28.12, -15.43),
    )

    /** elevation: grados sobre el horizonte. hourAngle: -180..180 (negativo por la mañana). */
    data class Info(val elevation: Double, val hourAngle: Double)

    fun at(city: City, millis: Long = System.currentTimeMillis()): Info = at(city.lat, city.lon, millis)

    fun at(lat: Double, lon: Double, millis: Long): Info {
        val d = millis / 86_400_000.0 + 2440587.5 - 2451545.0
        val g = Math.toRadians(norm(357.529 + 0.98560028 * d))
        val q = norm(280.459 + 0.98564736 * d)
        val lam = Math.toRadians(norm(q + 1.915 * sin(g) + 0.020 * sin(2 * g)))
        val eps = Math.toRadians(23.439 - 0.00000036 * d)
        val ra = Math.toDegrees(atan2(cos(eps) * sin(lam), cos(lam)))
        val dec = asin(sin(eps) * sin(lam))
        val gmst = norm(280.46061837 + 360.98564736629 * d)
        var ha = norm(gmst + lon - ra)
        if (ha > 180) ha -= 360
        val la = Math.toRadians(lat)
        val el = Math.toDegrees(asin(sin(la) * sin(dec) + cos(la) * cos(dec) * cos(Math.toRadians(ha))))
        return Info(el, ha)
    }

    private fun norm(x: Double) = ((x % 360) + 360) % 360
}
