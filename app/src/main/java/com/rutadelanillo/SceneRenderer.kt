package com.rutadelanillo

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

fun rgb(v: Int): Int = v or 0xFF000000.toInt()

fun withAlpha(color: Int, a: Float): Int =
    (color and 0x00FFFFFF) or ((a.coerceIn(0f, 1f) * 255f).roundToInt() shl 24)

fun mix(a: Int, b: Int, t: Float): Int {
    val u = t.coerceIn(0f, 1f)
    fun ch(x: Int, y: Int) = (x + (y - x) * u).roundToInt()
    return Color.argb(
        ch(Color.alpha(a), Color.alpha(b)), ch(Color.red(a), Color.red(b)),
        ch(Color.green(a), Color.green(b)), ch(Color.blue(a), Color.blue(b)),
    )
}

/** Cuánta luz hay según la altura del sol (en grados). */
class Light(elevation: Double) {
    val day: Float = ((elevation + 6) / 12).coerceIn(0.0, 1.0).toFloat()
    val night: Float = 1f - day
    val twilight: Float = (1 - abs(elevation) / 9).coerceIn(0.0, 1.0).toFloat()
}

/**
 * Dibuja el paisaje de una zona con el caminante encapuchado.
 * Lo usan tanto la pantalla de la app como el widget (que lo pinta en un bitmap).
 */
class SceneRenderer {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()
    private val atop = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    private var w = 1f
    private var h = 1f
    private val gy: Float get() = h * 0.76f
    private val py: Float get() = h * 0.875f

    /** Color del horizonte: las capas lejanas se funden con él (perspectiva atmosférica). */
    private var horizon = Color.WHITE
    /** De dónde viene la luz: del sol por el día y de la luna (a la derecha) por la noche. */
    private var lightLeft = true
    private var kind = Kind.SHIRE

    /** Luces (ventanas, lava, faroles…) que se pintan encima de la oscuridad nocturna. */
    private val emissive = ArrayList<Pair<Boolean, (Canvas, Float) -> Unit>>()

    /**
     * [hero]: el personaje que has elegido ser (null = el caminante encapuchado).
     * [companion]: quien camina contigo hoy, si hay alguien.
     */
    fun draw(
        c: Canvas, width: Float, height: Float, zone: Zone, progress: Float, sun: Sun.Info,
        hero: Look? = null, companion: Look? = null,
    ) {
        w = width
        h = height
        emissive.clear()
        val kind = zone.kind
        this.kind = kind
        val light = Light(sun.elevation)
        lightLeft = sun.elevation > -4 && sun.hourAngle < 0

        drawSky(c, kind, light, sun, zone.index)

        val layer = c.saveLayer(0f, 0f, w, h, null)
        val rnd = Random(zone.index * 7919 + 17)
        landscape(c, kind, rnd)
        val x = w * (0.1f + 0.8f * progress.coerceIn(0f, 1f))
        val size = h * 0.17f
        if (companion != null) {
            // Detrás del caminante; si no cabe por la izquierda, delante.
            val gap = size * (if (companion.figure == Figure.PONY) 0.95f else 0.62f)
            val cx = if (x - gap > size * 0.35f) x - gap else x + gap
            figure(c, companion, cx, py - size * 0.03f, size * 0.97f)
        }
        if (hero == null) walker(c, x, py) else figure(c, hero, x, py, size)

        // Oscurece solo el paisaje (no el cielo) según la hora.
        reset()
        p.xfermode = atop
        val dark = when (kind) {
            Kind.CAVE -> 0f
            Kind.ASH, Kind.VOLCANO -> 0.4f
            else -> 0.58f
        }
        if (light.night > 0f && dark > 0f) {
            p.color = withAlpha(rgb(0x0A1030), light.night * dark)
            c.drawRect(0f, 0f, w, h, p)
        }
        if (light.twilight > 0f && kind != Kind.CAVE) {
            p.color = withAlpha(rgb(0xFF8A3D), light.twilight * 0.16f)
            c.drawRect(0f, 0f, w, h, p)
        }
        p.xfermode = null
        c.restoreToCount(layer)

        for ((always, f) in emissive) {
            val a = if (kind == Kind.CAVE || always) 0.55f + 0.45f * light.night else light.night.pow(1.3f)
            if (a > 0.04f) {
                reset()
                f(c, a)
            }
        }
        // Viñeteado suave
        reset()
        p.alpha = 255
        p.shader = RadialGradient(
            w * 0.5f, h * 0.45f, max(w, h) * 0.75f,
            intArrayOf(0, 0, withAlpha(Color.BLACK, 0.28f)), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, w, h, p)
        reset()
    }

    // ------------------------------------------------------------------ cielo

    private fun skyTint(kind: Kind): Pair<Int, Float> = when (kind) {
        Kind.ASH -> rgb(0x8A3A22) to 0.6f
        Kind.VOLCANO -> rgb(0x9A3015) to 0.7f
        Kind.PASS -> rgb(0x3A3048) to 0.45f
        Kind.DEADMARSH -> rgb(0x9AA394) to 0.45f
        Kind.SNOW -> rgb(0xC5CFD8) to 0.4f
        else -> 0 to 0f
    }

    private fun drawSky(c: Canvas, kind: Kind, l: Light, sun: Sun.Info, seed: Int) {
        reset()
        if (kind == Kind.CAVE) {
            horizon = rgb(0x2C2833)
            p.alpha = 255
            p.shader = RadialGradient(w * 0.5f, h * 0.45f, w * 0.7f, rgb(0x2C2833), rgb(0x0E0C12), Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, p)
            p.shader = null
            return
        }
        var top = mix(mix(rgb(0x0A1230), rgb(0x4A8FD8), l.day), rgb(0x4B4C8F), l.twilight * 0.55f)
        var bot = mix(mix(rgb(0x24335E), rgb(0xBFE2F2), l.day), rgb(0xF7A05A), l.twilight * 0.85f)
        val (tint0, ts) = skyTint(kind)
        if (ts > 0f) {
            val tint = mix(tint0, rgb(0x1A0A08), l.night * 0.6f)
            top = mix(top, tint, ts * (0.5f + 0.5f * l.day))
            bot = mix(bot, tint, ts)
        }
        horizon = bot
        val midSky = mix(mix(top, bot, 0.55f), Color.WHITE, 0.04f * l.day)
        p.alpha = 255
        p.shader = LinearGradient(
            0f, 0f, 0f, h * 0.8f, intArrayOf(top, midSky, bot), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        // Resplandor del horizonte
        p.alpha = 255
        p.shader = LinearGradient(
            0f, h * 0.4f, 0f, h * 0.78f,
            intArrayOf(withAlpha(bot, 0f), withAlpha(mix(bot, Color.WHITE, 0.35f), 0.35f + 0.3f * l.twilight)),
            null, Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, h * 0.4f, w, h * 0.78f, p)
        p.shader = null

        // Estrellas
        val starA = ((l.night - 0.35f) / 0.65f).coerceIn(0f, 1f) * (1f - ts)
        if (starA > 0f) {
            val r = Random(99)
            repeat(70) {
                val x = r.nextFloat() * w
                val y = r.nextFloat() * h * 0.6f
                val s = (0.6f + r.nextFloat() * 1.2f) * h / 220f
                p.color = withAlpha(Color.WHITE, starA * (0.4f + 0.6f * r.nextFloat()))
                c.drawCircle(x, y, s, p)
            }
        }

        // Luna
        if (l.night > 0.45f) {
            val a = ((l.night - 0.45f) / 0.4f).coerceIn(0f, 1f)
            val mx = w * 0.82f
            val my = h * 0.17f
            val mr = h * 0.055f
            halo(c, mx, my, mr * 3.5f, rgb(0xFFF4D6), a * 0.25f)
            p.color = withAlpha(rgb(0xFFF4D6), a)
            c.drawCircle(mx, my, mr, p)
            p.color = withAlpha(mix(top, bot, 0.2f), a)
            c.drawCircle(mx + mr * 0.45f, my - mr * 0.2f, mr * 0.85f, p)
        }

        // Sol
        if (sun.elevation > -4) {
            val x = (w * (0.5f + (sun.hourAngle / 150.0).toFloat() * 0.45f)).coerceIn(w * 0.06f, w * 0.94f)
            val y = h * 0.64f - (sun.elevation / 55.0).toFloat() * h * 0.52f
            val sr = h * 0.06f
            val col = mix(rgb(0xFFE680), rgb(0xFF7A2E), l.twilight)
            val a = ((sun.elevation + 4) / 6).toFloat().coerceIn(0f, 1f) * (1f - ts * 0.5f)
            halo(c, x, y, sr * 4f, col, a * 0.45f)
            p.color = withAlpha(col, a)
            c.drawCircle(x, y, sr, p)
        }

        // Nubes
        if (kind == Kind.ASH || kind == Kind.VOLCANO) {
            clouds(c, seed, rgb(0x3A2A28), 0.75f)
        } else if (l.day > 0.1f) {
            clouds(c, seed, mix(Color.WHITE, rgb(0xFFC08A), l.twilight), 0.75f * l.day)
        }
    }

    private fun clouds(c: Canvas, seed: Int, color: Int, a: Float) {
        val r = Random(seed * 31 + 5)
        val shade = mix(color, rgb(0x7D8CA8), 0.45f)
        repeat(3) {
            val cx = r.nextFloat() * w
            val cy = h * (0.1f + r.nextFloat() * 0.25f)
            val s = h * (0.05f + r.nextFloat() * 0.04f)
            path.reset()
            for (k in 0..6) {
                val big = 1f - abs(k - 3) / 3f
                val rad = s * (0.45f + 0.55f * big) * rr(r, 0.85f, 1.1f)
                path.addCircle(cx + (k - 3) * s * 0.55f, cy - rad * 0.35f + s * 0.2f, rad, Path.Direction.CW)
            }
            path.addRect(cx - s * 1.7f, cy, cx + s * 1.7f, cy + s * 0.45f, Path.Direction.CW)
            reset()
            p.maskFilter = BlurMaskFilter(s * 0.12f, BlurMaskFilter.Blur.NORMAL)
            p.alpha = 255
            p.shader = LinearGradient(0f, cy - s * 1.1f, 0f, cy + s * 0.5f, withAlpha(color, a), withAlpha(shade, a), Shader.TileMode.CLAMP)
            c.drawPath(path, p)
            reset()
        }
    }

    // ------------------------------------------------------------------ paisajes

    private fun landscape(c: Canvas, k: Kind, r: Random) {
        when (k) {
            Kind.SHIRE -> {
                ridge(c, rgb(0x9CC27A), h * 0.58f, h * 0.06f, 11, 1.3f)
                ridge(c, rgb(0x7DB25A), h * 0.67f, h * 0.05f, 12, 2.1f)
                ground(c, rgb(0x64993F))
                hillHouse(c, w * 0.30f, h * 0.26f, rgb(0x6FA34C), rgb(0x2F6B3A))
                hillHouse(c, w * 0.74f, h * 0.21f, rgb(0x6AA048), rgb(0xD39A2E))
                roundTree(c, w * 0.10f, gy + h * 0.02f, h * 0.34f, rgb(0x4C8A33))
                roundTree(c, w * 0.52f, gy, h * 0.24f, rgb(0x569438))
                roundTree(c, w * 0.93f, gy + h * 0.03f, h * 0.36f, rgb(0x4A8431))
                flowers(c, r, 26, listOf(rgb(0xE85D5D), rgb(0xF2D04B), Color.WHITE, rgb(0xC77DDB)))
                road(c, rgb(0xCBAE72))
            }

            Kind.FOREST -> {
                ridge(c, rgb(0x4E7748), h * 0.50f, h * 0.05f, 21, 3f)
                repeat(16) { pine(c, rr(r, 0f, w), h * rr(r, 0.66f, 0.72f), h * rr(r, 0.22f, 0.3f), rgb(0x34553A)) }
                ground(c, rgb(0x3F5D33))
                repeat(7) { roundTree(c, rr(r, 0f, w), gy + h * rr(r, 0f, 0.03f), h * rr(r, 0.3f, 0.42f), rgb(0x2F5233)) }
                road(c, rgb(0x8C7A55))
                roundTree(c, w * 0.02f, h * 1.02f, h * 0.8f, rgb(0x2B4430), rgb(0x4A3624))
                roundTree(c, w * 0.98f, h * 1.02f, h * 0.85f, rgb(0x2B4430), rgb(0x4A3624))
                fireflies(r, 9, h * 0.45f, h * 0.85f, rgb(0xD8F27A))
            }

            Kind.DOWNS -> {
                ridge(c, rgb(0xA3B58F), h * 0.58f, h * 0.07f, 31, 1.2f)
                ridge(c, rgb(0x8BA375), h * 0.68f, h * 0.06f, 32, 1.7f)
                ground(c, rgb(0x7D985F))
                for ((cx, size) in listOf(w * 0.3f to 1f, w * 0.72f to 0.8f)) {
                    reset()
                    p.color = rgb(0x86A06A)
                    rect.set(cx - w * 0.14f * size, gy - h * 0.09f * size, cx + w * 0.14f * size, gy + h * 0.07f * size)
                    c.drawOval(rect, p)
                    stone(c, cx - w * 0.04f * size, gy - h * 0.06f * size, h * 0.035f, h * 0.1f * size, rgb(0x8F8D87))
                    stone(c, cx + w * 0.01f * size, gy - h * 0.075f * size, h * 0.04f, h * 0.13f * size, rgb(0x99968F))
                    stone(c, cx + w * 0.06f * size, gy - h * 0.055f * size, h * 0.03f, h * 0.08f * size, rgb(0x8A8882))
                }
                mist(c, h * 0.55f, h * 0.82f, 0.4f)
                road(c, rgb(0xBBA77C))
            }

            Kind.TOWN -> {
                ridge(c, rgb(0x86A870), h * 0.57f, h * 0.05f, 41, 1.4f)
                ground(c, rgb(0x6F8E4E))
                var x = 0f
                while (x < w * 0.3f) {
                    reset()
                    p.color = rgb(0x6E4E2E)
                    val sw = w * 0.018f
                    c.drawRect(x, gy - h * 0.13f, x + sw, gy + h * 0.01f, p)
                    path.reset()
                    path.moveTo(x, gy - h * 0.13f)
                    path.lineTo(x + sw / 2, gy - h * 0.16f)
                    path.lineTo(x + sw, gy - h * 0.13f)
                    path.close()
                    c.drawPath(path, p)
                    x += w * 0.022f
                }
                house(c, w * 0.44f, gy + h * 0.02f, h * 0.22f, rgb(0xD8C8A0), rgb(0x7A3B2A))
                house(c, w * 0.63f, gy + h * 0.03f, h * 0.30f, rgb(0xE2D2AA), rgb(0x5A4A3A))
                house(c, w * 0.83f, gy + h * 0.02f, h * 0.20f, rgb(0xCDBB92), rgb(0x8A4A30))
                // Cartel de la posada
                reset()
                p.color = rgb(0x4A3420)
                p.style = Paint.Style.STROKE
                p.strokeWidth = h * 0.008f
                c.drawLine(w * 0.63f + h * 0.15f, gy - h * 0.12f, w * 0.63f + h * 0.22f, gy - h * 0.12f, p)
                p.style = Paint.Style.FILL
                p.color = rgb(0xB8862E)
                c.drawRect(w * 0.63f + h * 0.18f, gy - h * 0.115f, w * 0.63f + h * 0.23f, gy - h * 0.08f, p)
                road(c, rgb(0xB79C6B))
            }

            Kind.MARSH -> {
                ridge(c, rgb(0x86987A), h * 0.62f, h * 0.025f, 51, 1.5f)
                ground(c, rgb(0x6B7A42), h * 0.66f)
                repeat(6) { pool(c, rr(r, 0f, w), h * rr(r, 0.7f, 0.97f), w * rr(r, 0.06f, 0.13f), h * rr(r, 0.015f, 0.03f), rgb(0x5E7F8C)) }
                repeat(14) { reeds(c, rr(r, 0f, w), h * rr(r, 0.7f, 1f), h * rr(r, 0.06f, 0.1f), rgb(0x4B5A2B)) }
                mist(c, h * 0.6f, h * 0.84f, 0.3f)
                reset()
                p.color = withAlpha(rgb(0x222222), 0.7f)
                repeat(22) { c.drawCircle(w * 0.7f + rr(r, -0.06f, 0.06f) * w, h * rr(r, 0.45f, 0.6f), h * 0.004f, p) }
                road(c, rgb(0x9C8C5E))
            }

            Kind.HILLTOP -> {
                ridge(c, rgb(0x93AC80), h * 0.6f, h * 0.05f, 61, 1.4f)
                reset()
                rect.set(w * 0.3f, h * 0.3f, w * 1.0f, h * 1.3f)
                p.alpha = 255
                p.shader = RadialGradient(w * (0.65f + litSide * 0.12f), h * 0.32f, w * 0.55f,
                    rgb(0xA3B26A), rgb(0x6E7D42), Shader.TileMode.CLAMP)
                c.drawOval(rect, p)
                p.shader = null
                val cx = w * 0.65f
                for (i in 0 until 7) {
                    val ang = Math.PI * (0.1 + i * 0.8 / 6)
                    val sx = cx + cos(ang).toFloat() * w * 0.12f
                    val base = h * 0.33f + abs(sin(ang)).toFloat() * h * 0.015f
                    stone(c, sx, base, h * 0.035f, h * rr(r, 0.03f, 0.09f), rgb(0x8A877E))
                }
                ground(c, rgb(0x9DA968))
                road(c, rgb(0xBBA372))
            }

            Kind.TROLLS -> {
                peaks(c, rgb(0x7C8CA0), h * 0.6f, h * 0.3f, 4, 71)
                ridge(c, rgb(0x667552), h * 0.69f, h * 0.04f, 72, 2f)
                repeat(8) { pine(c, rr(r, 0f, w), h * rr(r, 0.7f, 0.74f), h * rr(r, 0.16f, 0.24f), rgb(0x3D5A3D)) }
                ground(c, rgb(0x7D7450))
                trollRock(c, w * 0.30f, gy + h * 0.04f, h * 0.10f, rgb(0x8B8478))
                trollRock(c, w * 0.43f, gy + h * 0.03f, h * 0.12f, rgb(0x938C80))
                trollRock(c, w * 0.57f, gy + h * 0.045f, h * 0.09f, rgb(0x857E72))
                road(c, rgb(0xA8946A))
            }

            Kind.FORD -> {
                peaks(c, rgb(0x8494AC), h * 0.58f, h * 0.3f, 5, 81, snow = true)
                ridge(c, rgb(0x5E8A4E), h * 0.67f, h * 0.035f, 82, 2f)
                repeat(10) { pine(c, rr(r, 0f, w), h * rr(r, 0.68f, 0.71f), h * rr(r, 0.14f, 0.2f), rgb(0x355C3C)) }
                ground(c, rgb(0x6E8F4E))
                water(c, h * 0.71f, h * 0.81f, rgb(0x7FB0CC), rgb(0x4A7E9E), r)
                reset()
                p.color = rgb(0x9A968C)
                for (i in 0 until 5) {
                    val sx = w * (0.4f + i * 0.05f)
                    rect.set(sx - w * 0.015f, h * 0.755f, sx + w * 0.015f, h * 0.775f)
                    c.drawOval(rect, p)
                }
                road(c, rgb(0xB5A27A))
            }

            Kind.VALLEY -> {
                peaks(c, rgb(0x8B9AAE), h * 0.5f, h * 0.25f, 4, 91, snow = true)
                path.reset()
                path.moveTo(0f, h * 0.15f); path.lineTo(w * 0.2f, h * 0.3f); path.lineTo(w * 0.28f, h * 0.55f)
                path.lineTo(w * 0.33f, h); path.lineTo(0f, h); path.close()
                fillShaded(c, path, rgb(0x5F7060), h * 0.15f, gy)
                path.reset()
                path.moveTo(w, h * 0.12f); path.lineTo(w * 0.8f, h * 0.28f); path.lineTo(w * 0.72f, h * 0.5f)
                path.lineTo(w * 0.66f, h); path.lineTo(w, h); path.close()
                fillShaded(c, path, rgb(0x5A6B5C), h * 0.12f, gy)
                waterfall(c, w * 0.12f, w * 0.145f, h * 0.22f, gy)
                waterfall(c, w * 0.855f, w * 0.878f, h * 0.2f, gy)
                ground(c, rgb(0x5F9150))
                elvenHouse(c, w * 0.5f, gy + h * 0.01f, h * 0.36f)
                elvenHouse(c, w * 0.38f, gy + h * 0.02f, h * 0.2f)
                elvenHouse(c, w * 0.62f, gy + h * 0.02f, h * 0.22f)
                pine(c, w * 0.26f, gy + h * 0.03f, h * 0.3f, rgb(0x2F5A3A))
                pine(c, w * 0.75f, gy + h * 0.03f, h * 0.34f, rgb(0x2F5A3A))
                road(c, rgb(0xC9B98E))
            }

            Kind.HOLLIN -> {
                peaks(c, rgb(0x8A93A6), h * 0.6f, h * 0.36f, 4, 101, snow = true)
                ridge(c, rgb(0x9A8A5A), h * 0.7f, h * 0.04f, 102, 1.6f)
                ground(c, rgb(0x8C8F55))
                stone(c, w * 0.6f, gy + h * 0.02f, h * 0.045f, h * 0.16f, rgb(0xB7B1A2))
                reset()
                p.color = rgb(0xA9A394)
                c.drawRect(w * 0.64f, gy - h * 0.005f, w * 0.64f + h * 0.12f, gy + h * 0.03f, p)
                for (x in listOf(0.14f, 0.36f, 0.82f, 0.95f)) {
                    hollyTree(c, w * x, gy + h * rr(r, 0.01f, 0.04f), h * rr(r, 0.26f, 0.36f), r)
                }
                road(c, rgb(0xB59C6E))
            }

            Kind.SNOW -> {
                peaks(c, rgb(0xA9B4C2), h * 0.55f, h * 0.3f, 3, 111, snow = true)
                peaks(c, rgb(0x8F9BAE), gy + h * 0.02f, h * 0.68f, 1, 117, snow = true, widthScale = 0.55f, centered = true)
                ridge(c, rgb(0xE6ECF2), gy, h * 0.02f, 112, 2f)
                repeat(6) {
                    val x = rr(r, 0f, w)
                    val b = gy + h * rr(r, 0.01f, 0.05f)
                    val s = h * rr(r, 0.14f, 0.22f)
                    pine(c, x, b, s, rgb(0x2E4A3E))
                    reset()
                    p.color = rgb(0xF4F7FA)
                    c.drawCircle(x, b - s * 0.95f, s * 0.07f, p)
                }
                road(c, rgb(0xC8D1DA))
                reset()
                repeat(80) {
                    p.color = withAlpha(Color.WHITE, rr(r, 0.6f, 0.95f))
                    c.drawCircle(rr(r, 0f, w), rr(r, 0f, h), h * rr(r, 0.004f, 0.01f), p)
                }
            }

            Kind.CAVE -> {
                ground(c, rgb(0x2E2A33))
                val n = 6
                val pw = w * 0.045f
                // Luz que entra desde arriba
                path.reset()
                path.moveTo(w * 0.55f, 0f); path.lineTo(w * 0.62f, 0f); path.lineTo(w * 0.72f, gy); path.lineTo(w * 0.47f, gy); path.close()
                reset()
                p.alpha = 255
                p.shader = LinearGradient(0f, 0f, 0f, gy, withAlpha(rgb(0xBFD8FF), 0.22f), withAlpha(rgb(0xBFD8FF), 0f), Shader.TileMode.CLAMP)
                c.drawPath(path, p)
                p.shader = null
                for (i in 0 until n) {
                    val x = w * (i + 0.5f) / n
                    reset()
                    p.color = rgb(0x3A3540)
                    c.drawRect(x - pw, h * 0.05f, x + pw, gy + h * 0.02f, p)
                    p.color = rgb(0x332F39)
                    c.drawRect(x - pw * 1.3f, gy - h * 0.02f, x + pw * 1.3f, gy + h * 0.03f, p)
                    c.drawRect(x - pw * 1.3f, h * 0.05f, x + pw * 1.3f, h * 0.09f, p)
                    val ly = h * 0.42f
                    p.color = rgb(0x1E1B22)
                    c.drawRect(x - pw * 0.3f, ly - pw * 0.4f, x + pw * 0.3f, ly + pw * 0.4f, p)
                    if (i % 2 == 0) {
                        emit(true) { cv, a ->
                            halo(cv, x, ly, h * 0.22f, rgb(0xFFB04A), a * 0.45f)
                            p.color = withAlpha(rgb(0xFFD27A), a)
                            cv.drawCircle(x, ly, pw * 0.25f, p)
                        }
                    }
                }
                reset()
                p.style = Paint.Style.STROKE
                p.strokeWidth = h * 0.03f
                p.color = rgb(0x3A3540)
                for (i in 0 until n - 1) {
                    rect.set(w * (i + 0.5f) / n, h * 0.07f, w * (i + 1.5f) / n, h * 0.4f)
                    c.drawArc(rect, 180f, 180f, false, p)
                }
                road(c, rgb(0x45404C))
            }

            Kind.GOLDEN -> {
                ridge(c, rgb(0xB9AE62), h * 0.6f, h * 0.04f, 121, 1.5f)
                repeat(9) { mallorn(c, rr(r, 0f, w), h * rr(r, 0.7f, 0.74f), h * rr(r, 0.38f, 0.5f), rgb(0xD4AE36)) }
                ground(c, rgb(0x9FA24C))
                flowers(c, r, 18, listOf(rgb(0xFFF3B0), Color.WHITE))
                road(c, rgb(0xD8C690))
                mallorn(c, w * 0.12f, h * 0.95f, h * 0.85f, rgb(0xE6C246))
                mallorn(c, w * 0.86f, h * 0.97f, h * 0.9f, rgb(0xEBC84E))
                for ((lx, ly) in listOf(w * 0.12f to h * 0.35f, w * 0.86f to h * 0.3f, w * 0.45f to h * 0.42f, w * 0.62f to h * 0.38f)) {
                    emit(false) { cv, a ->
                        halo(cv, lx, ly, h * 0.08f, rgb(0xCFE8FF), a * 0.6f)
                        p.color = withAlpha(rgb(0xEAF4FF), a)
                        cv.drawCircle(lx, ly, h * 0.01f, p)
                    }
                }
            }

            Kind.RIVER -> {
                ridge(c, rgb(0x5F8350), h * 0.55f, h * 0.035f, 131, 2f)
                repeat(18) { pine(c, rr(r, 0f, w), h * rr(r, 0.6f, 0.63f), h * rr(r, 0.12f, 0.18f), rgb(0x3F6440)) }
                water(c, h * 0.6f, h * 0.8f, rgb(0x6A9CBC), rgb(0x3E6F8F), r)
                boat(c, w * 0.62f, h * 0.7f, h * 0.12f)
                ground(c, rgb(0x5F8A47), h * 0.8f)
                repeat(8) { reeds(c, rr(r, 0f, w), h * rr(r, 0.82f, 0.86f), h * rr(r, 0.05f, 0.08f), rgb(0x3F6A33)) }
                road(c, rgb(0xB9A57A))
            }

            Kind.FALLS -> {
                reset()
                p.color = rgb(0x5E86A6)
                c.drawRect(w * 0.3f, h * 0.27f, w * 0.7f, h * 0.31f, p)
                statue(c, w * 0.18f, false)
                statue(c, w * 0.82f, true)
                path.reset()
                path.moveTo(0f, h * 0.2f); path.lineTo(w * 0.12f, h * 0.24f); path.lineTo(w * 0.3f, h * 0.27f)
                path.lineTo(w * 0.38f, h * 0.3f); path.lineTo(w * 0.38f, h); path.lineTo(0f, h); path.close()
                fillShaded(c, path, rgb(0x6E7478), h * 0.2f, gy)
                path.reset()
                path.moveTo(w, h * 0.21f); path.lineTo(w * 0.88f, h * 0.24f); path.lineTo(w * 0.7f, h * 0.27f)
                path.lineTo(w * 0.62f, h * 0.3f); path.lineTo(w * 0.62f, h); path.lineTo(w, h); path.close()
                fillShaded(c, path, rgb(0x656B70), h * 0.2f, gy)
                waterfall(c, w * 0.38f, w * 0.62f, h * 0.3f, gy)
                reset()
                path.reset()
                repeat(7) { i -> path.addCircle(w * (0.36f + i * 0.047f), gy - h * rr(r, 0f, 0.03f), h * rr(r, 0.04f, 0.07f), Path.Direction.CW) }
                fillPath(c, path, withAlpha(Color.WHITE, 0.55f))
                ground(c, rgb(0x777D70))
                repeat(6) { boulder(c, rr(r, 0f, w), gy + h * rr(r, 0.03f, 0.2f), h * rr(r, 0.02f, 0.045f), rgb(0x8A8E86)) }
                road(c, rgb(0x9E9A8A))
            }

            Kind.ROCKS -> {
                peaks(c, rgb(0x9AA0A6), h * 0.62f, h * 0.26f, 7, 141)
                peaks(c, rgb(0x7B8086), h * 0.74f, h * 0.22f, 9, 142)
                ground(c, rgb(0x7D7A73))
                repeat(8) { boulder(c, rr(r, 0f, w), gy + h * rr(r, 0.02f, 0.2f), h * rr(r, 0.02f, 0.05f), rgb(0x8E8A82)) }
                road(c, rgb(0x9C988E))
            }

            Kind.DEADMARSH -> {
                ridge(c, rgb(0x727A6A), h * 0.63f, h * 0.02f, 151, 2f)
                ground(c, rgb(0x5D6450), h * 0.66f)
                repeat(7) {
                    val x = rr(r, 0f, w)
                    val y = h * rr(r, 0.7f, 0.97f)
                    pool(c, x, y, w * rr(r, 0.05f, 0.12f), h * rr(r, 0.015f, 0.03f), rgb(0x34433D))
                    emit(true) { cv, a ->
                        halo(cv, x, y - h * 0.01f, h * 0.05f, rgb(0xCFF5E0), a * 0.5f)
                        p.color = withAlpha(rgb(0xE8FFF2), a * 0.8f)
                        cv.drawCircle(x, y - h * 0.01f, h * 0.006f, p)
                    }
                }
                repeat(12) { reeds(c, rr(r, 0f, w), h * rr(r, 0.7f, 1f), h * rr(r, 0.05f, 0.09f), rgb(0x6B6248)) }
                repeat(3) { deadTree(c, rr(r, 0f, w), h * rr(r, 0.72f, 0.8f), h * rr(r, 0.18f, 0.28f), rgb(0x4A4438)) }
                mist(c, h * 0.56f, h * 0.86f, 0.45f)
                road(c, rgb(0x6F6A55))
            }

            Kind.ITHILIEN -> {
                peaks(c, rgb(0x5A4E66), h * 0.6f, h * 0.16f, 7, 161)
                ridge(c, rgb(0x5E994A), h * 0.69f, h * 0.04f, 162, 1.8f)
                repeat(7) { cypress(c, rr(r, 0f, w), h * rr(r, 0.7f, 0.74f), h * rr(r, 0.28f, 0.4f), rgb(0x2F5E3A)) }
                ground(c, rgb(0x5A9445))
                roundTree(c, w * 0.08f, gy + h * 0.03f, h * 0.34f, rgb(0x4C8A3E))
                roundTree(c, w * 0.9f, gy + h * 0.02f, h * 0.3f, rgb(0x4C8A3E))
                flowers(c, r, 40, listOf(rgb(0x9B6BC9), rgb(0xE85D5D), rgb(0xF2D04B), Color.WHITE))
                road(c, rgb(0xB8A57A))
            }

            Kind.PASS -> {
                peaks(c, rgb(0x2E2A33), h * 0.62f, h * 0.2f, 6, 171)
                path.reset()
                path.moveTo(w * 0.25f, gy); path.lineTo(w * 0.55f, h * 0.3f); path.lineTo(w * 0.62f, h * 0.22f)
                path.lineTo(w * 0.7f, h * 0.28f); path.lineTo(w * 1.05f, gy); path.lineTo(w * 1.05f, h)
                path.lineTo(w * 0.25f, h); path.close()
                fillShaded(c, path, rgb(0x3C3842), h * 0.22f, gy)
                reset()
                p.color = rgb(0x24212A)
                c.drawRect(w * 0.615f, h * 0.06f, w * 0.665f, h * 0.3f, p)
                for (i in 0..2) {
                    val x = w * (0.612f + i * 0.021f)
                    c.drawRect(x, h * 0.035f, x + w * 0.012f, h * 0.07f, p)
                }
                emit(true) { cv, a ->
                    halo(cv, w * 0.64f, h * 0.12f, h * 0.07f, rgb(0xFF4A2A), a * 0.6f)
                    p.color = withAlpha(rgb(0xFF6A3A), a)
                    cv.drawRect(w * 0.635f, h * 0.105f, w * 0.645f, h * 0.135f, p)
                }
                reset()
                p.style = Paint.Style.STROKE
                p.strokeWidth = h * 0.012f
                p.color = rgb(0x5A5462)
                path.reset()
                path.moveTo(w * 0.2f, gy)
                path.lineTo(w * 0.42f, h * 0.62f); path.lineTo(w * 0.36f, h * 0.52f)
                path.lineTo(w * 0.52f, h * 0.42f); path.lineTo(w * 0.48f, h * 0.36f); path.lineTo(w * 0.6f, h * 0.31f)
                c.drawPath(path, p)
                ground(c, rgb(0x3E3942))
                road(c, rgb(0x57515E))
            }

            Kind.ASH -> {
                peaks(c, rgb(0x3B2B2A), h * 0.64f, h * 0.14f, 9, 181)
                path.reset()
                path.moveTo(w * 0.62f, h * 0.66f); path.lineTo(w * 0.76f, h * 0.36f); path.lineTo(w * 0.8f, h * 0.36f)
                path.lineTo(w * 0.94f, h * 0.66f); path.close()
                fillShaded(c, path, rgb(0x3A2A28), h * 0.36f, h * 0.66f)
                emit(true) { cv, a -> halo(cv, w * 0.78f, h * 0.36f, h * 0.12f, rgb(0xFF5A1A), a * 0.7f) }
                ground(c, rgb(0x574842), h * 0.66f)
                repeat(5) { crack(c, r, rr(r, 0f, w * 0.7f), h * rr(r, 0.7f, 0.97f), w * rr(r, 0.15f, 0.3f)) }
                repeat(6) { boulder(c, rr(r, 0f, w), h * rr(r, 0.72f, 1f), h * rr(r, 0.015f, 0.035f), rgb(0x4A3C38)) }
                road(c, rgb(0x6B5B53))
                embers(r, 14)
            }

            Kind.VOLCANO -> {
                peaks(c, rgb(0x2A1E1E), h * 0.66f, h * 0.12f, 8, 191)
                path.reset()
                for (i in 0 until 6) path.addCircle(w * (0.5f + i * 0.05f), h * (0.15f - i * 0.025f), h * (0.05f + i * 0.015f), Path.Direction.CW)
                fillPath(c, path, withAlpha(rgb(0x3A3030), 0.85f))
                path.reset()
                path.moveTo(w * 0.08f, gy); path.lineTo(w * 0.4f, h * 0.2f); path.lineTo(w * 0.6f, h * 0.2f)
                path.lineTo(w * 0.92f, gy); path.lineTo(w * 0.92f, h); path.lineTo(w * 0.08f, h); path.close()
                fillShaded(c, path, rgb(0x3A2C2A), h * 0.2f, gy)
                path.reset()
                path.moveTo(w * 0.5f, h * 0.2f); path.lineTo(w * 0.6f, h * 0.2f); path.lineTo(w * 0.92f, gy); path.lineTo(w * 0.6f, gy); path.close()
                fillPath(c, path, withAlpha(Color.BLACK, 0.18f))
                emit(true) { cv, a -> halo(cv, w * 0.5f, h * 0.2f, h * 0.22f, rgb(0xFF5A1A), a * 0.8f) }
                lava(c, floatArrayOf(0.47f, 0.21f, 0.44f, 0.33f, 0.46f, 0.45f, 0.41f, 0.58f, 0.43f, 0.74f))
                lava(c, floatArrayOf(0.55f, 0.21f, 0.58f, 0.35f, 0.56f, 0.48f, 0.62f, 0.62f, 0.6f, 0.72f))
                ground(c, rgb(0x3D302D))
                repeat(3) { crack(c, r, rr(r, 0f, w * 0.7f), h * rr(r, 0.8f, 0.97f), w * rr(r, 0.15f, 0.3f)) }
                road(c, rgb(0x574540))
                embers(r, 20)
            }
        }
    }

    // ------------------------------------------------------------------ caminante

    private fun walker(c: Canvas, x: Float, foot: Float, s: Float = h * 0.17f) {
        val cloak = rgb(0x4E5A3A)
        reset()
        p.color = withAlpha(Color.BLACK, 0.25f)
        rect.set(x - s * 0.3f, foot - s * 0.04f, x + s * 0.34f, foot + s * 0.05f)
        c.drawOval(rect, p)
        // Bastón
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = s * 0.05f
        p.color = rgb(0x6B4A2B)
        c.drawLine(x + s * 0.22f, foot - s * 1.05f, x + s * 0.32f, foot, p)
        p.style = Paint.Style.FILL
        // Piernas
        p.color = rgb(0x3A3328)
        c.drawRect(x - s * 0.11f, foot - s * 0.2f, x - s * 0.03f, foot, p)
        c.drawRect(x + s * 0.04f, foot - s * 0.2f, x + s * 0.12f, foot - s * 0.02f, p)
        // Mochila
        p.color = rgb(0x7A5A36)
        rect.set(x - s * 0.3f, foot - s * 0.74f, x - s * 0.1f, foot - s * 0.36f)
        c.drawRoundRect(rect, s * 0.05f, s * 0.05f, p)
        // Capa
        path.reset()
        path.moveTo(x - s * 0.12f, foot - s * 0.8f)
        path.quadTo(x - s * 0.27f, foot - s * 0.4f, x - s * 0.25f, foot - s * 0.15f)
        path.lineTo(x + s * 0.21f, foot - s * 0.15f)
        path.quadTo(x + s * 0.21f, foot - s * 0.5f, x + s * 0.13f, foot - s * 0.8f)
        path.close()
        p.alpha = 255
        p.shader = LinearGradient(x - s * 0.27f, 0f, x + s * 0.21f, 0f,
            if (lightLeft) mix(cloak, Color.WHITE, 0.18f) else mix(cloak, Color.BLACK, 0.3f),
            if (lightLeft) mix(cloak, Color.BLACK, 0.3f) else mix(cloak, Color.WHITE, 0.18f), Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = null
        p.color = cloak
        // Capucha y cara en sombra
        c.drawCircle(x + s * 0.01f, foot - s * 0.86f, s * 0.15f, p)
        p.color = rgb(0x2A2420)
        c.drawCircle(x + s * 0.075f, foot - s * 0.85f, s * 0.075f, p)
        // Brazo que sujeta el bastón
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.08f
        p.color = mix(cloak, Color.BLACK, 0.2f)
        c.drawLine(x + s * 0.05f, foot - s * 0.62f, x + s * 0.25f, foot - s * 0.64f, p)
        reset()
    }

    // ------------------------------------------------------------------ personajes

    /** Retrato para elegir personaje: la figura grande sobre un fondo sencillo de cielo y hierba. [look] null = el caminante. */
    fun portrait(c: Canvas, width: Float, height: Float, look: Look?) {
        w = width
        h = height
        lightLeft = true
        reset()
        p.shader = LinearGradient(0f, 0f, 0f, h, rgb(0x9CC3E6), rgb(0xE8EFD8), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null
        p.color = rgb(0x8DB062)
        rect.set(-w * 0.2f, h * 0.8f, w * 1.2f, h * 1.25f)
        c.drawOval(rect, p)
        val foot = h * 0.9f
        // Los altos (magos, montaraces, elfos) miden 1,32 veces el caminante, y el sombrero sobresale.
        val size = h * 0.52f
        val x = w * 0.5f
        if (look == null) walker(c, x, foot, size) else figure(c, look, x, foot, size)
        reset()
    }

    /** Un personaje mirando a la derecha con los pies en [foot]. [s0] es la altura del caminante. */
    private fun figure(c: Canvas, look: Look, x: Float, foot: Float, s0: Float) {
        when (look.figure) {
            Figure.PONY -> return pony(c, look, x, foot, s0)
            Figure.CREATURE -> return creature(c, look, x, foot, s0)
            else -> Unit
        }
        val tall = when (look.figure) {
            Figure.HOBBIT -> 0.95f
            Figure.DWARF -> 0.9f
            Figure.ELF, Figure.LADY -> 1.3f
            else -> 1.32f
        }
        val wide = when (look.figure) {
            Figure.DWARF -> 1.45f
            Figure.HOBBIT -> 1.12f
            Figure.ELF, Figure.LADY -> 0.85f
            else -> 1f
        }
        val s = s0 * tall
        val robe = look.figure == Figure.WIZARD || look.figure == Figure.LADY
        val skin = rgb(0xE2B790)
        val coat = look.coat
        val dark = mix(coat, Color.BLACK, 0.35f)
        val bw = s * 0.13f * wide
        val shoulder = foot - s * 0.72f
        val waist = foot - s * 0.42f
        val hem = if (robe) foot - s * 0.015f else foot - s * 0.27f
        val hr = s * (if (look.figure == Figure.DWARF) 0.105f else 0.088f) * (if (look.figure == Figure.HOBBIT) 1.12f else 1f)
        val hy = shoulder - hr * 0.95f

        reset()
        p.color = withAlpha(Color.BLACK, 0.25f)
        rect.set(x - bw * 2.2f, foot - s * 0.035f, x + bw * 2.4f, foot + s * 0.045f)
        c.drawOval(rect, p)

        // --- Lo que va detrás del cuerpo
        if (look.longHair) {
            p.color = look.hair
            rect.set(x - hr * 1.05f, hy - hr * 0.3f, x + hr * 0.15f, shoulder + s * 0.16f)
            c.drawRoundRect(rect, hr * 0.5f, hr * 0.5f, p)
        }
        if (look.figure == Figure.RANGER || look.figure == Figure.WARRIOR || look.figure == Figure.ELF) {
            path.reset()
            path.moveTo(x - bw * 0.6f, shoulder - s * 0.02f)
            path.quadTo(x - bw * 1.9f, waist, x - bw * 2.1f, foot - s * 0.16f)
            path.lineTo(x - bw * 0.2f, foot - s * 0.22f)
            path.close()
            p.color = mix(dark, Color.BLACK, 0.15f)
            c.drawPath(path, p)
        }
        if (look.prop == Prop.BOW) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = s * 0.022f
            p.color = rgb(0x8A6238)
            rect.set(x - bw * 2.1f, shoulder - s * 0.12f, x - bw * 0.2f, waist + s * 0.12f)
            c.drawArc(rect, 100f, 160f, false, p)
            p.strokeWidth = s * 0.006f
            p.color = rgb(0xD8D0B8)
            c.drawLine(x - bw * 1.15f, shoulder - s * 0.11f, x - bw * 1.15f, waist + s * 0.11f, p)
            p.style = Paint.Style.FILL
        }
        if (look.prop == Prop.PANS) {
            p.color = rgb(0x7A5A36)
            rect.set(x - bw * 2.0f, shoulder + s * 0.0f, x - bw * 0.6f, waist + s * 0.02f)
            c.drawRoundRect(rect, s * 0.03f, s * 0.03f, p)
            p.color = rgb(0x4A4A4E)
            c.drawCircle(x - bw * 1.95f, shoulder + s * 0.13f, s * 0.07f, p)
            p.color = rgb(0x6A6A70)
            c.drawCircle(x - bw * 1.95f, shoulder + s * 0.13f, s * 0.045f, p)
        }

        // --- Piernas y pies
        if (!robe) {
            p.color = mix(coat, Color.BLACK, 0.55f)
            c.drawRect(x - bw * 0.75f, hem - s * 0.02f, x - bw * 0.12f, foot - s * 0.02f, p)
            c.drawRect(x + bw * 0.12f, hem - s * 0.02f, x + bw * 0.75f, foot - s * 0.035f, p)
            val feet = when {
                look.figure == Figure.HOBBIT && look.head == Headwear.FEATHER_HAT -> look.trim
                look.figure == Figure.HOBBIT -> skin
                else -> rgb(0x3A2C22)
            }
            p.color = feet
            val fw = if (look.figure == Figure.HOBBIT) bw * 1.05f else bw * 0.85f
            rect.set(x - bw * 0.85f, foot - s * 0.05f, x - bw * 0.85f + fw, foot + s * 0.005f)
            c.drawOval(rect, p)
            rect.set(x + bw * 0.05f, foot - s * 0.065f, x + bw * 0.05f + fw, foot - s * 0.01f)
            c.drawOval(rect, p)
        }

        // --- Cuerpo
        path.reset()
        path.moveTo(x - bw, shoulder)
        path.lineTo(x + bw * 0.95f, shoulder)
        path.quadTo(x + bw * 1.15f, (shoulder + hem) / 2, x + bw * (if (robe) 1.5f else 1.2f), hem)
        path.lineTo(x - bw * (if (robe) 1.6f else 1.25f), hem)
        path.quadTo(x - bw * 1.2f, (shoulder + hem) / 2, x - bw, shoulder)
        path.close()
        p.color = Color.BLACK // opaco: el degradado se multiplica por la opacidad de la pintura
        p.shader = LinearGradient(
            x - bw * 1.5f, 0f, x + bw * 1.5f, 0f,
            if (lightLeft) mix(coat, Color.WHITE, 0.18f) else mix(coat, Color.BLACK, 0.3f),
            if (lightLeft) mix(coat, Color.BLACK, 0.3f) else mix(coat, Color.WHITE, 0.18f), Shader.TileMode.CLAMP,
        )
        c.drawPath(path, p)
        p.shader = null
        if (look.trim != coat && look.figure == Figure.HOBBIT) {
            // Chaleco
            p.color = look.trim
            rect.set(x - bw * 0.15f, shoulder + s * 0.01f, x + bw * 0.95f, waist + s * 0.02f)
            c.drawRect(rect, p)
        }
        if (!robe || look.figure == Figure.WIZARD) {
            p.color = if (look.figure == Figure.WIZARD) mix(coat, Color.BLACK, 0.45f) else rgb(0x4A3626)
            c.drawRect(x - bw * 1.12f, waist, x + bw * 1.08f, waist + s * 0.035f, p)
        }
        if (look.prop == Prop.SWORD) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = s * 0.03f
            p.color = rgb(0x2E2A28)
            c.drawLine(x - bw * 0.3f, waist + s * 0.02f, x - bw * 1.9f, foot - s * 0.1f, p)
            p.color = rgb(0xB8A070)
            p.strokeWidth = s * 0.02f
            c.drawLine(x - bw * 0.05f, waist - s * 0.03f, x - bw * 0.45f, waist + s * 0.07f, p)
            p.style = Paint.Style.FILL
        }

        // --- Cabeza
        p.color = look.hair
        c.drawCircle(x - hr * 0.15f, hy - hr * 0.1f, hr * 1.02f, p)
        p.color = skin
        c.drawCircle(x + hr * 0.18f, hy + hr * 0.08f, hr * 0.85f, p)
        if (look.head == Headwear.NONE || look.head == Headwear.FEATHER_HAT) {
            // Flequillo
            p.color = look.hair
            rect.set(x - hr * 0.8f, hy - hr * 1.05f, x + hr * 1.0f, hy - hr * 0.3f)
            c.drawArc(rect, 180f, 180f, true, p)
        }
        p.color = rgb(0x2A2018)
        c.drawCircle(x + hr * 0.62f, hy - hr * 0.02f, hr * 0.11f, p)
        if (look.beard > 0f) {
            path.reset()
            path.moveTo(x - hr * 0.05f, hy + hr * 0.25f)
            path.lineTo(x + hr * 1.02f, hy + hr * 0.22f)
            path.quadTo(x + hr * 0.9f, hy + hr * 0.7f + s * 0.3f * look.beard, x + hr * 0.25f, hy + hr * 0.9f + s * 0.32f * look.beard)
            path.quadTo(x - hr * 0.1f, hy + hr * 0.6f, x - hr * 0.05f, hy + hr * 0.25f)
            path.close()
            p.color = look.beardColor
            c.drawPath(path, p)
        }
        when (look.head) {
            Headwear.HOOD -> {
                p.color = dark
                rect.set(x - hr * 1.3f, hy - hr * 1.3f, x + hr * 1.1f, hy + hr * 0.9f)
                c.drawArc(rect, 160f, 220f, true, p)
            }
            Headwear.POINTY_HAT -> {
                val hat = mix(coat, Color.BLACK, 0.2f)
                p.color = hat
                rect.set(x - hr * 1.9f, hy - hr * 1.0f, x + hr * 2.0f, hy - hr * 0.55f)
                c.drawOval(rect, p)
                path.reset()
                path.moveTo(x - hr * 0.95f, hy - hr * 0.8f)
                path.lineTo(x + hr * 1.05f, hy - hr * 0.8f)
                path.quadTo(x + hr * 0.2f, hy - hr * 2.3f, x - hr * 1.6f, hy - hr * 3.7f)
                path.close()
                c.drawPath(path, p)
            }
            Headwear.HELMET -> {
                p.color = look.trim
                rect.set(x - hr * 1.15f, hy - hr * 1.25f, x + hr * 1.15f, hy + hr * 0.6f)
                c.drawArc(rect, 180f, 180f, true, p)
                p.color = mix(look.trim, Color.BLACK, 0.3f)
                c.drawRect(x - hr * 1.15f, hy - hr * 0.4f, x + hr * 1.15f, hy - hr * 0.25f, p)
            }
            Headwear.FEATHER_HAT -> {
                p.color = mix(coat, Color.BLACK, 0.35f)
                rect.set(x - hr * 1.6f, hy - hr * 1.05f, x + hr * 1.7f, hy - hr * 0.65f)
                c.drawOval(rect, p)
                rect.set(x - hr * 0.9f, hy - hr * 1.85f, x + hr * 0.95f, hy - hr * 0.8f)
                c.drawRoundRect(rect, hr * 0.3f, hr * 0.3f, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = hr * 0.22f
                p.color = rgb(0x4A9A6A)
                c.drawLine(x - hr * 0.6f, hy - hr * 1.6f, x - hr * 1.6f, hy - hr * 2.6f, p)
                p.style = Paint.Style.FILL
            }
            Headwear.NONE -> Unit
        }

        // --- Brazo y lo que lleva en la mano
        val handX = x + bw * 1.55f
        val handY = waist - s * 0.02f
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = s * 0.07f * (if (look.figure == Figure.DWARF) 1.2f else 1f)
        p.color = mix(coat, Color.BLACK, 0.18f)
        c.drawLine(x + bw * 0.35f, shoulder + s * 0.05f, handX, handY, p)
        p.style = Paint.Style.FILL
        when (look.prop) {
            Prop.STAFF -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = s * 0.035f
                p.color = rgb(0x6B4A2B)
                c.drawLine(handX + s * 0.04f, foot, handX - s * 0.02f, hy - hr * 1.6f, p)
                p.style = Paint.Style.FILL
            }
            Prop.AXE -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = s * 0.035f
                p.color = rgb(0x5A3E26)
                val topY = shoulder - s * 0.12f
                c.drawLine(handX, handY + s * 0.08f, handX - s * 0.04f, topY, p)
                p.style = Paint.Style.FILL
                p.color = rgb(0x9A9EA2)
                path.reset()
                path.moveTo(handX - s * 0.04f, topY + s * 0.02f)
                path.quadTo(handX + s * 0.18f, topY - s * 0.06f, handX + s * 0.16f, topY + s * 0.14f)
                path.lineTo(handX - s * 0.03f, topY + s * 0.1f)
                path.close()
                c.drawPath(path, p)
            }
            Prop.SHIELD -> {
                p.color = look.trim
                c.drawCircle(x + bw * 1.05f, waist - s * 0.05f, s * 0.15f, p)
                p.color = rgb(0xB8A070)
                c.drawCircle(x + bw * 1.05f, waist - s * 0.05f, s * 0.04f, p)
            }
            Prop.BOOK -> {
                p.color = rgb(0x7A2E22)
                rect.set(handX - s * 0.06f, handY - s * 0.09f, handX + s * 0.05f, handY + s * 0.04f)
                c.drawRect(rect, p)
            }
            else -> Unit
        }
        p.color = skin
        c.drawCircle(handX, handY, s * 0.032f, p)
        reset()
    }

    /** Un poni con alforjas. */
    private fun pony(c: Canvas, look: Look, x: Float, foot: Float, s: Float) {
        val coat = look.coat
        val bodyY = foot - s * 0.48f
        reset()
        p.color = withAlpha(Color.BLACK, 0.25f)
        rect.set(x - s * 0.5f, foot - s * 0.035f, x + s * 0.55f, foot + s * 0.045f)
        c.drawOval(rect, p)
        // Patas
        p.color = mix(coat, Color.BLACK, 0.25f)
        for (lx in floatArrayOf(-0.36f, -0.22f, 0.2f, 0.33f)) {
            c.drawRect(x + s * lx, bodyY, x + s * (lx + 0.075f), foot - s * (if (lx < 0) 0.0f else 0.015f), p)
        }
        p.color = rgb(0x2A2018)
        for (lx in floatArrayOf(-0.36f, -0.22f, 0.2f, 0.33f)) {
            c.drawRect(x + s * lx, foot - s * 0.04f, x + s * (lx + 0.075f), foot, p)
        }
        // Cola
        p.color = look.hair
        path.reset()
        path.moveTo(x - s * 0.4f, bodyY - s * 0.1f)
        path.quadTo(x - s * 0.62f, bodyY + s * 0.05f, x - s * 0.52f, bodyY + s * 0.3f)
        path.lineTo(x - s * 0.42f, bodyY + s * 0.02f)
        path.close()
        c.drawPath(path, p)
        // Cuerpo
        rect.set(x - s * 0.44f, bodyY - s * 0.2f, x + s * 0.44f, bodyY + s * 0.12f)
        p.shader = LinearGradient(0f, rect.top, 0f, rect.bottom, mix(coat, Color.WHITE, 0.12f), mix(coat, Color.BLACK, 0.25f), Shader.TileMode.CLAMP)
        c.drawOval(rect, p)
        p.shader = null
        // Cuello y cabeza
        p.color = coat
        path.reset()
        path.moveTo(x + s * 0.22f, bodyY - s * 0.15f)
        path.lineTo(x + s * 0.4f, bodyY - s * 0.5f)
        path.lineTo(x + s * 0.52f, bodyY - s * 0.42f)
        path.lineTo(x + s * 0.42f, bodyY - s * 0.02f)
        path.close()
        c.drawPath(path, p)
        rect.set(x + s * 0.36f, bodyY - s * 0.58f, x + s * 0.66f, bodyY - s * 0.38f)
        c.drawRoundRect(rect, s * 0.08f, s * 0.08f, p)
        // Oreja, crin y ojo
        path.reset()
        path.moveTo(x + s * 0.4f, bodyY - s * 0.55f)
        path.lineTo(x + s * 0.42f, bodyY - s * 0.67f)
        path.lineTo(x + s * 0.47f, bodyY - s * 0.56f)
        path.close()
        c.drawPath(path, p)
        p.color = look.hair
        path.reset()
        path.moveTo(x + s * 0.38f, bodyY - s * 0.55f)
        path.lineTo(x + s * 0.2f, bodyY - s * 0.16f)
        path.lineTo(x + s * 0.27f, bodyY - s * 0.14f)
        path.lineTo(x + s * 0.43f, bodyY - s * 0.48f)
        path.close()
        c.drawPath(path, p)
        p.color = rgb(0x1A1410)
        c.drawCircle(x + s * 0.5f, bodyY - s * 0.5f, s * 0.018f, p)
        // Alforjas y manta
        p.color = rgb(0x7A3A2A)
        rect.set(x - s * 0.18f, bodyY - s * 0.23f, x + s * 0.12f, bodyY - s * 0.12f)
        c.drawRect(rect, p)
        p.color = rgb(0x8A6A3A)
        rect.set(x - s * 0.2f, bodyY - s * 0.14f, x - s * 0.02f, bodyY + s * 0.06f)
        c.drawRoundRect(rect, s * 0.03f, s * 0.03f, p)
        rect.set(x + s * 0.0f, bodyY - s * 0.14f, x + s * 0.16f, bodyY + s * 0.04f)
        c.drawRoundRect(rect, s * 0.03f, s * 0.03f, p)
        reset()
    }

    /** Una criatura flaca, agachada, de ojos enormes. */
    private fun creature(c: Canvas, look: Look, x: Float, foot: Float, s: Float) {
        val skin = look.coat
        val limb = mix(skin, Color.BLACK, 0.15f)
        reset()
        p.color = withAlpha(Color.BLACK, 0.25f)
        rect.set(x - s * 0.3f, foot - s * 0.03f, x + s * 0.35f, foot + s * 0.04f)
        c.drawOval(rect, p)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = s * 0.045f
        p.color = limb
        // Piernas dobladas
        c.drawLine(x - s * 0.12f, foot - s * 0.3f, x - s * 0.02f, foot - s * 0.18f, p)
        c.drawLine(x - s * 0.02f, foot - s * 0.18f, x - s * 0.16f, foot - s * 0.01f, p)
        c.drawLine(x + s * 0.02f, foot - s * 0.3f, x + s * 0.14f, foot - s * 0.17f, p)
        c.drawLine(x + s * 0.14f, foot - s * 0.17f, x + s * 0.06f, foot - s * 0.01f, p)
        p.style = Paint.Style.FILL
        // Cuerpo encorvado
        p.color = skin
        rect.set(x - s * 0.2f, foot - s * 0.52f, x + s * 0.12f, foot - s * 0.24f)
        c.drawOval(rect, p)
        p.color = rgb(0x4A4236)
        rect.set(x - s * 0.18f, foot - s * 0.33f, x + s * 0.1f, foot - s * 0.24f)
        c.drawRect(rect, p)
        // Brazo largo hacia delante
        p.style = Paint.Style.STROKE
        p.color = limb
        c.drawLine(x + s * 0.02f, foot - s * 0.44f, x + s * 0.2f, foot - s * 0.26f, p)
        c.drawLine(x + s * 0.2f, foot - s * 0.26f, x + s * 0.27f, foot - s * 0.04f, p)
        p.style = Paint.Style.FILL
        // Cabeza grande y calva, con ojos enormes
        val hx = x + s * 0.12f
        val hy = foot - s * 0.55f
        p.color = skin
        c.drawCircle(hx, hy, s * 0.1f, p)
        p.color = look.hair
        c.drawCircle(hx - s * 0.04f, hy - s * 0.04f, s * 0.05f, p)
        p.color = rgb(0xD8E0B8)
        c.drawCircle(hx + s * 0.055f, hy - s * 0.005f, s * 0.035f, p)
        p.color = rgb(0x2A3A5A)
        c.drawCircle(hx + s * 0.07f, hy - s * 0.005f, s * 0.018f, p)
        reset()
    }

    // ------------------------------------------------------------------ piezas

    private fun reset() {
        p.shader = null
        p.xfermode = null
        p.maskFilter = null
        p.alpha = 255 // los degradados se multiplican por la opacidad de la pintura
        p.style = Paint.Style.FILL
        p.strokeCap = Paint.Cap.ROUND
        p.strokeWidth = 1f
    }

    // ------------------------------------------------------------------ ruido y atmósfera

    private fun hash(i: Int, seed: Int): Float {
        var n = i * 374761393 + seed * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0x7fffffff) / 1073741823.5f - 1f
    }

    private fun noise1(x: Float, seed: Int): Float {
        val i = floor(x).toInt()
        val f = x - i
        val u = f * f * (3f - 2f * f)
        val a = hash(i, seed)
        return a + (hash(i + 1, seed) - a) * u
    }

    /** Ruido fractal en [-1, 1] aprox.: bordes naturales para crestas, nieve y orillas. */
    private fun fbm(x: Float, seed: Int, octaves: Int = 5): Float {
        var amp = 0.5f
        var fr = 1f
        var sum = 0f
        for (o in 0 until octaves) {
            sum += amp * noise1(x * fr, seed + o * 1013)
            fr *= 2.03f
            amp *= 0.5f
        }
        return sum
    }

    /** Aclara hacia el color del horizonte lo que está lejos (más arriba en el dibujo). */
    private fun hazed(color: Int, y: Float): Int {
        val depth = ((gy - y) / (gy - h * 0.3f)).coerceIn(0f, 1f)
        return mix(color, horizon, depth * 0.6f)
    }

    /** Lado iluminado: -1 izquierda, 1 derecha. */
    private val litSide: Float get() = if (lightLeft) -1f else 1f

    private fun rr(r: Random, a: Float, b: Float) = a + r.nextFloat() * (b - a)

    private fun emit(always: Boolean, f: (Canvas, Float) -> Unit) {
        emissive.add(always to f)
    }

    /** Relleno con luz arriba y sombra abajo, y algo de bruma si está lejos. */
    private fun fillShaded(c: Canvas, pth: Path, color: Int, yTop: Float, yBottom: Float) {
        reset()
        p.shader = LinearGradient(0f, yTop, 0f, yBottom,
            hazed(mix(color, Color.WHITE, 0.12f), yTop), mix(color, Color.BLACK, 0.25f), Shader.TileMode.CLAMP)
        c.drawPath(pth, p)
        p.shader = null
    }

    private fun fillPath(c: Canvas, pth: Path, color: Int) {
        reset()
        p.color = color
        c.drawPath(pth, p)
    }

    private fun halo(c: Canvas, x: Float, y: Float, r: Float, color: Int, a: Float) {
        if (r <= 0f || a <= 0f) return
        p.style = Paint.Style.FILL
        p.alpha = 255
        p.shader = RadialGradient(x, y, r, withAlpha(color, a), withAlpha(color, 0f), Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p)
        p.shader = null
    }

    private fun ridge(c: Canvas, color: Int, baseY: Float, amp: Float, seed: Int, waves: Float) {
        val r = Random(seed)
        val a = rr(r, 0f, 6.28f)
        val b = rr(r, 0f, 6.28f)
        path.reset()
        path.moveTo(0f, h)
        val n = 120
        var minY = baseY
        for (i in 0..n) {
            val t = i / n.toFloat()
            val y = baseY - amp * (0.55f * sin(t * waves * 6.283f + a) +
                0.25f * sin(t * waves * 2.3f * 6.283f + b) +
                0.5f * fbm(t * waves * 4f, seed))
            minY = min(minY, y)
            path.lineTo(t * w, y)
        }
        path.lineTo(w, h)
        path.close()
        reset()
        p.alpha = 255
        p.shader = LinearGradient(
            0f, minY, 0f, baseY + (h - baseY) * 0.5f,
            hazed(mix(color, Color.WHITE, 0.07f), baseY), hazed(mix(color, Color.BLACK, 0.2f), baseY + amp),
            Shader.TileMode.CLAMP,
        )
        c.drawPath(path, p)
        p.shader = null
    }

    private fun peaks(
        c: Canvas, color: Int, baseY: Float, height: Float, count: Int, seed: Int,
        snow: Boolean = false, widthScale: Float = 1f, centered: Boolean = false,
    ) {
        val r = Random(seed)
        val slot = w / count
        val cxs = FloatArray(count)
        val phs = FloatArray(count)
        val halves = FloatArray(count)
        for (i in 0 until count) {
            cxs[i] = slot * (i + 0.5f) + rr(r, -0.3f, 0.3f) * slot * (if (centered) 0.15f else 1f)
            phs[i] = height * (if (centered) 1f else rr(r, 0.65f, 1f))
            halves[i] = slot * rr(r, 0.75f, 1.2f) * widthScale
        }
        // Silueta con crestas irregulares
        val n = 180
        val ys = FloatArray(n + 1)
        for (i in 0..n) {
            val x = i * w / n
            var top = baseY
            for (k in 0 until count) {
                val d = abs(x - cxs[k]) / halves[k]
                if (d < 1f) top = min(top, baseY - phs[k] * (1f - d).pow(1.2f))
            }
            val elev = (baseY - top) / height
            ys[i] = (top + fbm(x / w * 14f, seed) * height * 0.12f * elev).coerceAtMost(baseY)
        }
        fun sil(x: Float): Float {
            val fx = (x / w * n).coerceIn(0f, n.toFloat())
            val i = fx.toInt().coerceAtMost(n - 1)
            return ys[i] + (ys[i + 1] - ys[i]) * (fx - i)
        }
        path.reset()
        path.moveTo(0f, h)
        for (i in 0..n) path.lineTo(i * w / n, ys[i])
        path.lineTo(w, h)
        path.close()
        val body = hazed(color, baseY - height * 0.5f)
        reset()
        p.alpha = 255
        p.shader = LinearGradient(
            0f, baseY - height, 0f, baseY + (h - baseY) * 0.4f,
            mix(body, Color.WHITE, 0.1f), mix(body, Color.BLACK, 0.15f), Shader.TileMode.CLAMP,
        )
        c.drawPath(path, p)
        p.shader = null

        // Nieve con borde irregular
        if (snow) {
            for (k in 0 until count) {
                val apex = baseY - phs[k]
                val line = apex + phs[k] * 0.34f
                val x0 = cxs[k] - halves[k] * 0.55f
                val x1 = cxs[k] + halves[k] * 0.55f
                val steps = 40
                path.reset()
                for (j in 0..steps) {
                    val x = x0 + (x1 - x0) * j / steps
                    if (j == 0) path.moveTo(x, sil(x)) else path.lineTo(x, sil(x))
                }
                for (j in steps downTo 0) {
                    val x = x0 + (x1 - x0) * j / steps
                    path.lineTo(x, max(sil(x), line + fbm(x / w * 40f, seed + k * 7) * phs[k] * 0.2f))
                }
                path.close()
                fillPath(c, path, hazed(rgb(0xF4F7FA), apex))
            }
        }

        // Cara en sombra de cada pico (la contraria a la luz), hasta el valle con el vecino
        val dir = -litSide
        val step = w / n
        for (k in 0 until count) {
            val ax = cxs[k]
            val ay = sil(ax)
            if (ay < baseY - phs[k] - height * 0.05f) continue // otro pico más alto lo tapa
            var x = ax
            var xe = ax
            var ye = ay
            while (abs(x - ax) < halves[k]) {
                x += dir * step
                val y = sil(x)
                if (y > ye) {
                    ye = y
                    xe = x
                } else if (y < ye - height * 0.08f) {
                    break // vuelve a subir: hemos pasado el valle
                }
            }
            if (abs(xe - ax) < step * 3) continue
            val gx = ax + (xe - ax) * 0.3f
            val gyy = ye + (baseY - ye) * 0.5f
            path.reset()
            path.moveTo(ax, ay)
            val steps = 30
            for (j in 1..steps) {
                val xx = ax + (xe - ax) * j / steps
                path.lineTo(xx, sil(xx))
            }
            path.lineTo(gx, gyy)
            for (j in steps downTo 0) {
                val t = j / steps.toFloat()
                path.lineTo(ax + (gx - ax) * t + fbm(t * 6f, seed + k) * halves[k] * 0.08f, ay + (gyy - ay) * t)
            }
            path.close()
            fillPath(c, path, withAlpha(rgb(0x1A2340), 0.24f))
        }
    }

    private fun ground(c: Canvas, color: Int, y: Float = gy) {
        reset()
        p.alpha = 255
        p.shader = LinearGradient(0f, y, 0f, h, mix(color, Color.WHITE, 0.07f), mix(color, Color.BLACK, 0.25f), Shader.TileMode.CLAMP)
        c.drawRect(0f, y, w, h, p)
        p.shader = null
        texture(c, color, y)
    }

    /** Textura del suelo según el paisaje: hierba, piedras, ceniza o nieve. */
    private fun texture(c: Canvas, color: Int, y: Float) {
        val r = Random((y * 31).toInt() + kind.ordinal * 7)
        val grassy = kind !in setOf(Kind.SNOW, Kind.CAVE, Kind.ROCKS, Kind.FALLS, Kind.PASS, Kind.ASH, Kind.VOLCANO)
        val n = (w / h * if (grassy) 150 else 90).toInt()
        reset()
        if (grassy) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = h * 0.0045f
            repeat(n) {
                val yy = rr(r, y + h * 0.01f, h)
                val depth = (yy - y) / (h - y)
                val len = h * (0.012f + 0.025f * depth) * rr(r, 0.6f, 1.2f)
                val x = rr(r, 0f, w)
                p.color = mix(color, if (r.nextBoolean()) Color.BLACK else rgb(0xEFF5C0), rr(r, 0.12f, 0.32f))
                c.drawLine(x, yy, x + rr(r, -0.4f, 0.4f) * len, yy - len, p)
            }
        } else {
            repeat(n) {
                val yy = rr(r, y + h * 0.01f, h)
                val depth = (yy - y) / (h - y)
                val light = r.nextBoolean()
                p.color = withAlpha(if (light) mix(color, Color.WHITE, 0.4f) else mix(color, Color.BLACK, 0.4f), rr(r, 0.35f, 0.7f))
                c.drawCircle(rr(r, 0f, w), yy, h * (0.003f + 0.006f * depth) * rr(r, 0.6f, 1.4f), p)
            }
        }
        reset()
    }

    private fun road(c: Canvas, color: Int) {
        val t = h * 0.035f
        path.reset()
        path.moveTo(0f, py - t * 0.8f)
        path.quadTo(w * 0.5f, py - t * 1.4f, w, py - t * 0.8f)
        path.lineTo(w, py + t * 1.1f)
        path.quadTo(w * 0.5f, py + t * 0.6f, 0f, py + t * 1.1f)
        path.close()
        reset()
        p.alpha = 255
        p.shader = LinearGradient(0f, py - t * 1.4f, 0f, py + t * 1.1f, mix(color, Color.BLACK, 0.12f), mix(color, Color.WHITE, 0.12f), Shader.TileMode.CLAMP)
        c.drawPath(path, p)
        p.shader = null
        // Grava y piedrecitas
        val r = Random(kind.ordinal * 97 + 3)
        c.save()
        c.clipPath(path)
        repeat((w / h * 45).toInt()) {
            val light = r.nextBoolean()
            p.color = withAlpha(if (light) mix(color, Color.WHITE, 0.45f) else mix(color, Color.BLACK, 0.35f), rr(r, 0.4f, 0.8f))
            rect.set(0f, 0f, h * rr(r, 0.006f, 0.014f), h * rr(r, 0.003f, 0.007f))
            rect.offset(rr(r, 0f, w), rr(r, py - t * 1.3f, py + t))
            c.drawOval(rect, p)
        }
        c.restore()
        // Borde superior en sombra
        p.style = Paint.Style.STROKE
        p.strokeWidth = h * 0.004f
        p.color = withAlpha(Color.BLACK, 0.15f)
        path.reset()
        path.moveTo(0f, py - t * 0.8f)
        path.quadTo(w * 0.5f, py - t * 1.4f, w, py - t * 0.8f)
        c.drawPath(path, p)
        reset()
    }

    private fun mist(c: Canvas, y1: Float, y2: Float, a: Float) {
        reset()
        p.alpha = 255
        p.shader = LinearGradient(
            0f, y1, 0f, y2,
            intArrayOf(withAlpha(Color.WHITE, 0f), withAlpha(Color.WHITE, a), withAlpha(Color.WHITE, 0f)),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, y1, w, y2, p)
        p.shader = null
    }

    private fun water(c: Canvas, y1: Float, y2: Float, top: Int, bottom: Int, r: Random) {
        reset()
        // El agua refleja el horizonte arriba y se oscurece hacia la orilla cercana
        p.alpha = 255
        p.shader = LinearGradient(0f, y1, 0f, y2, mix(top, horizon, 0.45f), bottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, y1, w, y2, p)
        p.shader = null
        // Reflejo oscuro de la orilla de enfrente
        p.alpha = 255
        p.shader = LinearGradient(0f, y1, 0f, y1 + (y2 - y1) * 0.35f, withAlpha(Color.BLACK, 0.22f), withAlpha(Color.BLACK, 0f), Shader.TileMode.CLAMP)
        c.drawRect(0f, y1, w, y1 + (y2 - y1) * 0.35f, p)
        p.shader = null
        // Destellos
        p.style = Paint.Style.STROKE
        repeat(26) {
            val y = rr(r, y1 + (y2 - y1) * 0.15f, y2 - (y2 - y1) * 0.08f)
            val depth = (y - y1) / (y2 - y1)
            val x = rr(r, 0f, w)
            p.strokeWidth = h * (0.003f + 0.004f * depth)
            p.color = withAlpha(Color.WHITE, rr(r, 0.2f, 0.5f))
            c.drawLine(x, y, x + w * rr(r, 0.015f, 0.05f) * (0.5f + depth), y, p)
        }
        reset()
    }

    private fun waterfall(c: Canvas, x1: Float, x2: Float, y1: Float, y2: Float) {
        reset()
        p.alpha = 255
        p.shader = LinearGradient(0f, y1, 0f, y2, withAlpha(Color.WHITE, 0.95f), withAlpha(rgb(0xBFDDF0), 0.85f), Shader.TileMode.CLAMP)
        c.drawRect(x1, y1, x2, y2, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = (x2 - x1) * 0.06f
        p.color = withAlpha(rgb(0x9CC4DE), 0.6f)
        var x = x1 + (x2 - x1) * 0.15f
        while (x < x2) {
            c.drawLine(x, y1, x, y2, p)
            x += (x2 - x1) * 0.22f
        }
        reset()
    }

    private fun roundTree(c: Canvas, x: Float, base: Float, s: Float, leaf: Int, trunk: Int = rgb(0x6B4A2E)) {
        val r = Random((x * 7 + s * 13).toInt())
        reset()
        // Sombra en el suelo
        p.color = withAlpha(Color.BLACK, 0.18f)
        rect.set(x - s * 0.38f, base - s * 0.04f, x + s * 0.38f, base + s * 0.05f)
        rect.offset(-litSide * s * 0.08f, 0f)
        c.drawOval(rect, p)
        // Tronco con volumen
        p.alpha = 255
        p.shader = LinearGradient(x - s * 0.06f, 0f, x + s * 0.06f, 0f,
            if (lightLeft) mix(trunk, Color.WHITE, 0.15f) else mix(trunk, Color.BLACK, 0.3f),
            if (lightLeft) mix(trunk, Color.BLACK, 0.3f) else mix(trunk, Color.WHITE, 0.15f), Shader.TileMode.CLAMP)
        path.reset()
        path.moveTo(x - s * 0.075f, base)
        path.lineTo(x - s * 0.04f, base - s * 0.55f)
        path.lineTo(x + s * 0.04f, base - s * 0.55f)
        path.lineTo(x + s * 0.075f, base)
        path.close()
        c.drawPath(path, p)
        p.shader = null
        // Copa: sombra, tono medio y luces
        val cy = base - s * 0.66f
        val rad = s * 0.36f
        blobs(c, r, x, cy, rad, mix(leaf, Color.BLACK, 0.35f), 14, 1f)
        blobs(c, r, x + litSide * rad * 0.12f, cy - rad * 0.1f, rad * 0.85f, leaf, 14, 0.9f)
        blobs(c, r, x + litSide * rad * 0.32f, cy - rad * 0.32f, rad * 0.5f, mix(leaf, rgb(0xE8F0A0), 0.28f), 9, 0.8f)
    }

    /** Manchas de follaje agrupadas. */
    private fun blobs(c: Canvas, r: Random, cx: Float, cy: Float, rad: Float, color: Int, n: Int, spread: Float) {
        p.color = color
        repeat(n) {
            val ang = r.nextFloat() * 6.283f
            val d = sqrt(r.nextFloat()) * rad * spread * 0.7f
            c.drawCircle(cx + cos(ang) * d * 1.15f, cy + sin(ang) * d * 0.85f, rad * rr(r, 0.28f, 0.45f), p)
        }
    }

    private fun hollyTree(c: Canvas, x: Float, base: Float, s: Float, r: Random) {
        roundTree(c, x, base, s, rgb(0x2C5A33))
        reset()
        p.color = rgb(0xC0392B)
        repeat(9) { c.drawCircle(x + s * rr(r, -0.35f, 0.35f), base - s * rr(r, 0.45f, 0.95f), s * 0.025f, p) }
    }

    private fun pine(c: Canvas, x: Float, base: Float, s: Float, color: Int) {
        val r = Random((x * 11 + s * 3).toInt())
        reset()
        p.color = rgb(0x4A3322)
        c.drawRect(x - s * 0.035f, base - s * 0.25f, x + s * 0.035f, base, p)
        val tiers = 5
        for (i in 0 until tiers) {
            val t = i / (tiers - 1f)
            val by = base - s * (0.12f + t * 0.66f)
            val hw = s * (0.3f - t * 0.2f)
            val top = by - s * (0.3f - t * 0.05f)
            path.reset()
            path.moveTo(x, top)
            val zig = 3
            for (z in 1..zig) {
                val f = z / zig.toFloat()
                path.lineTo(x + hw * f * 0.82f, top + (by - top) * f - s * 0.02f)
                path.lineTo(x + hw * f, top + (by - top) * f + s * 0.015f)
            }
            path.lineTo(x + hw * 0.5f, by - s * 0.01f)
            path.lineTo(x, by + s * 0.02f)
            path.lineTo(x - hw * 0.5f, by - s * 0.01f)
            for (z in zig downTo 1) {
                val f = z / zig.toFloat()
                path.lineTo(x - hw * f, top + (by - top) * f + s * 0.015f)
                path.lineTo(x - hw * f * 0.82f, top + (by - top) * f - s * 0.02f)
            }
            path.close()
            fillPath(c, path, color)
            // Mitad en sombra
            c.save()
            if (lightLeft) c.clipRect(x, top - s, x + hw * 2, by + s) else c.clipRect(x - hw * 2, top - s, x, by + s)
            p.color = withAlpha(Color.BLACK, 0.25f)
            c.drawPath(path, p)
            c.restore()
            // Brillos en el lado iluminado
            p.color = withAlpha(mix(color, rgb(0xD8F0B0), 0.5f), 0.35f)
            repeat(3) { c.drawCircle(x + litSide * hw * rr(r, 0.1f, 0.6f), top + (by - top) * rr(r, 0.45f, 0.9f), s * 0.018f, p) }
        }
    }

    private fun cypress(c: Canvas, x: Float, base: Float, s: Float, color: Int) {
        val r = Random((x * 5 + s).toInt())
        reset()
        p.color = rgb(0x5A3E28)
        c.drawRect(x - s * 0.025f, base - s * 0.12f, x + s * 0.025f, base, p)
        rect.set(x - s * 0.11f, base - s, x + s * 0.11f, base - s * 0.08f)
        p.alpha = 255
        p.shader = LinearGradient(x - s * 0.11f, 0f, x + s * 0.11f, 0f,
            if (lightLeft) mix(color, Color.WHITE, 0.15f) else mix(color, Color.BLACK, 0.3f),
            if (lightLeft) mix(color, Color.BLACK, 0.3f) else mix(color, Color.WHITE, 0.15f), Shader.TileMode.CLAMP)
        c.drawOval(rect, p)
        p.shader = null
        p.color = withAlpha(mix(color, Color.BLACK, 0.4f), 0.5f)
        repeat(10) {
            val yy = base - s * rr(r, 0.15f, 0.9f)
            c.drawCircle(x + s * rr(r, -0.07f, 0.07f), yy, s * 0.03f, p)
        }
    }

    private fun mallorn(c: Canvas, x: Float, base: Float, s: Float, canopy: Int) {
        val r = Random((x * 13 + s).toInt())
        reset()
        p.alpha = 255
        p.shader = LinearGradient(x - s * 0.045f, 0f, x + s * 0.045f, 0f,
            if (lightLeft) rgb(0xE6E3DA) else rgb(0x9C978B), if (lightLeft) rgb(0x9C978B) else rgb(0xE6E3DA), Shader.TileMode.CLAMP)
        c.drawRect(x - s * 0.045f, base - s * 0.85f, x + s * 0.045f, base, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.025f
        p.color = rgb(0xBDB8AC)
        c.drawLine(x, base - s * 0.55f, x - s * 0.18f, base - s * 0.72f, p)
        c.drawLine(x, base - s * 0.6f, x + s * 0.2f, base - s * 0.76f, p)
        p.style = Paint.Style.FILL
        val cy = base - s * 0.86f
        val rad = s * 0.32f
        blobs(c, r, x, cy, rad, mix(canopy, rgb(0x8A6212), 0.35f), 16, 1f)
        blobs(c, r, x + litSide * rad * 0.12f, cy - rad * 0.1f, rad * 0.85f, canopy, 16, 0.9f)
        blobs(c, r, x + litSide * rad * 0.3f, cy - rad * 0.3f, rad * 0.5f, mix(canopy, rgb(0xFFF4B8), 0.4f), 10, 0.8f)
    }

    private fun deadTree(c: Canvas, x: Float, base: Float, s: Float, color: Int) {
        reset()
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.04f
        p.color = color
        c.drawLine(x, base, x + s * 0.03f, base - s * 0.8f, p)
        c.drawLine(x + s * 0.02f, base - s * 0.5f, x - s * 0.2f, base - s * 0.7f, p)
        c.drawLine(x + s * 0.03f, base - s * 0.6f, x + s * 0.22f, base - s * 0.78f, p)
        c.drawLine(x - s * 0.1f, base - s * 0.62f, x - s * 0.16f, base - s * 0.84f, p)
        reset()
    }

    private fun boulder(c: Canvas, x: Float, base: Float, s: Float, color: Int) {
        reset()
        rect.set(x - s, base - s * 1.2f, x + s, base + s * 0.15f)
        p.alpha = 255
        p.shader = RadialGradient(x + litSide * s * 0.45f, base - s * 0.9f, s * 1.6f,
            mix(color, Color.WHITE, 0.25f), mix(color, Color.BLACK, 0.4f), Shader.TileMode.CLAMP)
        c.drawOval(rect, p)
        p.shader = null
    }

    private fun trollRock(c: Canvas, x: Float, base: Float, s: Float, color: Int) {
        reset()
        p.color = withAlpha(Color.BLACK, 0.2f)
        rect.set(x - s * 1.1f, base - s * 0.08f, x + s * 1.1f, base + s * 0.12f)
        c.drawOval(rect, p)
        p.alpha = 255
        p.shader = RadialGradient(x + litSide * s * 0.5f, base - s * 1.1f, s * 2f,
            mix(color, Color.WHITE, 0.22f), mix(color, Color.BLACK, 0.45f), Shader.TileMode.CLAMP)
        rect.set(x - s, base - s * 1.3f, x + s * 0.9f, base + s * 0.1f)
        c.drawOval(rect, p)
        c.drawCircle(x + s * 0.6f, base - s * 1.2f, s * 0.38f, p)
        p.shader = null
        // Musgo
        p.color = withAlpha(rgb(0x6E8A4A), 0.85f)
        c.drawCircle(x - s * 0.5f, base - s * 1.05f, s * 0.18f, p)
        c.drawCircle(x - s * 0.25f, base - s * 1.2f, s * 0.12f, p)
    }

    private fun stone(c: Canvas, x: Float, base: Float, sw: Float, sh: Float, color: Int) {
        reset()
        rect.set(x - sw / 2, base - sh, x + sw / 2, base)
        p.alpha = 255
        p.shader = LinearGradient(x - sw / 2, 0f, x + sw / 2, 0f,
            if (lightLeft) mix(color, Color.WHITE, 0.2f) else mix(color, Color.BLACK, 0.35f),
            if (lightLeft) mix(color, Color.BLACK, 0.35f) else mix(color, Color.WHITE, 0.2f), Shader.TileMode.CLAMP)
        c.drawRoundRect(rect, sw * 0.35f, sw * 0.35f, p)
        p.shader = null
    }

    private fun window(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        reset()
        p.color = rgb(0x3A3025)
        c.drawRect(l, t, r, b, p)
        emit(false) { cv, a ->
            p.color = withAlpha(rgb(0xFFC65A), a)
            cv.drawRect(l, t, r, b, p)
            halo(cv, (l + r) / 2, (t + b) / 2, (r - l) * 2.2f, rgb(0xFFB040), a * 0.5f)
        }
    }

    private fun house(c: Canvas, x: Float, base: Float, s: Float, wall: Int, roof: Int) {
        reset()
        p.color = mix(roof, Color.BLACK, 0.2f)
        c.drawRect(x + s * 0.25f, base - s * 0.98f, x + s * 0.36f, base - s * 0.7f, p)
        p.color = wall
        c.drawRect(x - s * 0.5f, base - s * 0.6f, x + s * 0.5f, base, p)
        path.reset()
        path.moveTo(x - s * 0.62f, base - s * 0.58f)
        path.lineTo(x, base - s * 1.05f)
        path.lineTo(x + s * 0.62f, base - s * 0.58f)
        path.close()
        fillPath(c, path, roof)
        p.color = rgb(0x5A3A22)
        c.drawRect(x + s * 0.12f, base - s * 0.34f, x + s * 0.32f, base, p)
        window(c, x - s * 0.32f, base - s * 0.42f, x - s * 0.08f, base - s * 0.22f)
    }

    private fun hillHouse(c: Canvas, cx: Float, s: Float, hill: Int, door: Int) {
        reset()
        p.color = hill
        rect.set(cx - s * 1.1f, gy - s * 0.5f, cx + s * 1.1f, gy + s * 0.35f)
        c.drawOval(rect, p)
        p.color = rgb(0x7A5A36)
        c.drawCircle(cx, gy - s * 0.1f, s * 0.18f, p)
        p.color = door
        c.drawCircle(cx, gy - s * 0.1f, s * 0.15f, p)
        p.color = rgb(0xE8C24A)
        c.drawCircle(cx, gy - s * 0.1f, s * 0.02f, p)
        val wx = cx + s * 0.45f
        val wy = gy - s * 0.18f
        val wr = s * 0.07f
        p.color = rgb(0x3A3025)
        c.drawCircle(wx, wy, wr, p)
        emit(false) { cv, a ->
            p.color = withAlpha(rgb(0xFFC65A), a)
            cv.drawCircle(wx, wy, wr, p)
            halo(cv, wx, wy, wr * 3f, rgb(0xFFB040), a * 0.5f)
        }
    }

    private fun elvenHouse(c: Canvas, x: Float, base: Float, s: Float) {
        reset()
        p.color = rgb(0xEFEADC)
        c.drawRect(x - s * 0.12f, base - s * 0.8f, x + s * 0.12f, base, p)
        path.reset()
        path.moveTo(x - s * 0.17f, base - s * 0.78f)
        path.lineTo(x, base - s * 1.05f)
        path.lineTo(x + s * 0.17f, base - s * 0.78f)
        path.close()
        fillPath(c, path, rgb(0x5F8F8A))
        for (i in 0..1) {
            val wy = base - s * (0.3f + i * 0.28f)
            val ww = s * 0.05f
            p.color = rgb(0x3A3A3A)
            c.drawRect(x - ww, wy - ww * 1.4f, x + ww, wy + ww * 1.4f, p)
            c.drawCircle(x, wy - ww * 1.4f, ww, p)
            emit(false) { cv, a ->
                p.color = withAlpha(rgb(0xFFE3A0), a)
                cv.drawRect(x - ww, wy - ww * 1.4f, x + ww, wy + ww * 1.4f, p)
                cv.drawCircle(x, wy - ww * 1.4f, ww, p)
                halo(cv, x, wy, ww * 5f, rgb(0xFFD27A), a * 0.4f)
            }
        }
    }

    private fun statue(c: Canvas, x: Float, mirror: Boolean) {
        reset()
        p.color = rgb(0x5A6066)
        c.drawRect(x - w * 0.03f, h * 0.14f, x + w * 0.03f, h * 0.3f, p)
        c.drawCircle(x, h * 0.12f, w * 0.022f, p)
        val ax = if (mirror) x - w * 0.045f else x + w * 0.02f
        c.drawRect(ax, h * 0.05f, ax + w * 0.025f, h * 0.2f, p)
    }

    private fun pool(c: Canvas, x: Float, y: Float, rw: Float, rh: Float, color: Int) {
        reset()
        p.color = color
        rect.set(x - rw, y - rh, x + rw, y + rh)
        c.drawOval(rect, p)
        p.color = withAlpha(Color.WHITE, 0.18f)
        rect.set(x - rw * 0.6f, y - rh * 0.5f, x + rw * 0.2f, y - rh * 0.1f)
        c.drawOval(rect, p)
    }

    private fun reeds(c: Canvas, x: Float, base: Float, s: Float, color: Int) {
        reset()
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.06f
        p.color = color
        c.drawLine(x, base, x - s * 0.2f, base - s * 0.9f, p)
        c.drawLine(x, base, x, base - s, p)
        c.drawLine(x, base, x + s * 0.25f, base - s * 0.85f, p)
        p.style = Paint.Style.FILL
        p.color = rgb(0x6B4A2B)
        rect.set(x - s * 0.05f, base - s * 1.05f, x + s * 0.05f, base - s * 0.8f)
        c.drawOval(rect, p)
    }

    private fun boat(c: Canvas, x: Float, y: Float, s: Float) {
        path.reset()
        path.moveTo(x - s, y)
        path.lineTo(x + s, y)
        path.quadTo(x + s * 0.6f, y + s * 0.35f, x, y + s * 0.35f)
        path.quadTo(x - s * 0.6f, y + s * 0.35f, x - s, y)
        path.close()
        fillPath(c, path, rgb(0xD9D4C5))
        p.style = Paint.Style.STROKE
        p.strokeWidth = s * 0.08f
        p.color = rgb(0xD9D4C5)
        c.drawLine(x + s, y, x + s * 1.12f, y - s * 0.35f, p)
        p.style = Paint.Style.FILL
        p.color = rgb(0x4E5A3A)
        c.drawCircle(x - s * 0.2f, y - s * 0.12f, s * 0.14f, p)
        reset()
    }

    private fun flowers(c: Canvas, r: Random, n: Int, colors: List<Int>) {
        reset()
        repeat(n) {
            p.color = colors[r.nextInt(colors.size)]
            c.drawCircle(rr(r, 0f, w), rr(r, gy + h * 0.02f, h), h * rr(r, 0.006f, 0.011f), p)
        }
    }

    private fun fireflies(r: Random, n: Int, y1: Float, y2: Float, color: Int) {
        val xs = FloatArray(n) { rr(r, 0f, w) }
        val ys = FloatArray(n) { rr(r, y1, y2) }
        emit(false) { cv, a ->
            for (i in 0 until n) {
                halo(cv, xs[i], ys[i], h * 0.025f, color, a * 0.6f)
                p.color = withAlpha(color, a)
                cv.drawCircle(xs[i], ys[i], h * 0.005f, p)
            }
        }
    }

    private fun embers(r: Random, n: Int) {
        val xs = FloatArray(n) { rr(r, 0f, w) }
        val ys = FloatArray(n) { rr(r, h * 0.2f, h * 0.9f) }
        emit(true) { cv, a ->
            for (i in 0 until n) {
                p.color = withAlpha(rgb(0xFF9A4A), a * 0.9f)
                cv.drawCircle(xs[i], ys[i], h * 0.005f, p)
            }
        }
    }

    private fun crack(c: Canvas, r: Random, x0: Float, y0: Float, len: Float) {
        val pp = Path()
        pp.moveTo(x0, y0)
        val segs = 6
        for (i in 1..segs) pp.lineTo(x0 + len * i / segs, y0 + h * rr(r, -0.015f, 0.015f))
        reset()
        p.style = Paint.Style.STROKE
        p.strokeWidth = h * 0.009f
        p.color = rgb(0x2A1C18)
        c.drawPath(pp, p)
        reset()
        emit(true) { cv, a ->
            p.style = Paint.Style.STROKE
            p.strokeWidth = h * 0.03f
            p.color = withAlpha(rgb(0xFF5A1A), a * 0.25f)
            cv.drawPath(pp, p)
            p.strokeWidth = h * 0.008f
            p.color = withAlpha(rgb(0xFF8A3A), a)
            cv.drawPath(pp, p)
        }
    }

    private fun lava(c: Canvas, pts: FloatArray) {
        val pp = Path()
        pp.moveTo(w * pts[0], h * pts[1])
        for (i in 2 until pts.size step 2) pp.lineTo(w * pts[i], h * pts[i + 1])
        reset()
        p.style = Paint.Style.STROKE
        p.strokeWidth = h * 0.02f
        p.color = rgb(0x5A2418)
        c.drawPath(pp, p)
        reset()
        emit(true) { cv, a ->
            p.style = Paint.Style.STROKE
            p.strokeWidth = h * 0.045f
            p.color = withAlpha(rgb(0xFF5A1A), a * 0.3f)
            cv.drawPath(pp, p)
            p.strokeWidth = h * 0.014f
            p.color = withAlpha(rgb(0xFFA040), a)
            cv.drawPath(pp, p)
        }
    }
}
