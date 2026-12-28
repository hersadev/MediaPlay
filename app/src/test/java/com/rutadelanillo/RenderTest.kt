package com.rutadelanillo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ScrollView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowDialog
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Dibuja todos los paisajes y el widget en PNG (app/build/renders) para revisarlos a ojo.
 * Sirve también para comprobar que ningún paisaje falla al dibujarse.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RenderTest {
    private val out = File("build/renders").apply { mkdirs() }

    @Test
    fun paisajes() {
        val lights = mapOf(
            "dia" to Sun.Info(40.0, -20.0),
            "atardecer" to Sun.Info(1.0, 85.0),
            "noche" to Sun.Info(-25.0, 170.0),
        )
        val r = SceneRenderer()
        val cw = 600
        val ch = 312
        val cols = 3
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            setShadowLayer(4f, 0f, 1f, Color.BLACK)
        }
        for ((name, sun) in lights) {
            val rows = (Route.zones.size + cols - 1) / cols
            val bmp = Bitmap.createBitmap(cw * cols, ch * rows, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            for (z in Route.zones) {
                c.save()
                c.translate(((z.index % cols) * cw).toFloat(), ((z.index / cols) * ch).toFloat())
                c.clipRect(0, 0, cw - 4, ch - 4)
                r.draw(c, (cw - 4).toFloat(), (ch - 4).toFloat(), z, 0.5f, sun)
                c.drawText("${z.index + 1}. ${z.name}", 12f, 34f, label)
                c.restore()
            }
            save(bmp, "escenas_$name.png")
        }
    }

    /** Cada personaje como protagonista, con otro de compañero. */
    @Test
    fun personajes() {
        val r = SceneRenderer()
        val cw = 600
        val ch = 312
        val cols = 3
        val all = Companions.all
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            setShadowLayer(4f, 0f, 1f, Color.BLACK)
        }
        val rows = (all.size + 1 + cols - 1) / cols
        val bmp = Bitmap.createBitmap(cw * cols, ch * rows, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sun = Sun.Info(40.0, -20.0)
        for (i in 0..all.size) {
            val hero = all.getOrNull(i - 1)
            val mate = all[(i + 3) % all.size]
            val zone = Route.zones[(i * 3) % Route.zones.size]
            c.save()
            c.translate(((i % cols) * cw).toFloat(), ((i / cols) * ch).toFloat())
            c.clipRect(0, 0, cw - 4, ch - 4)
            r.draw(c, (cw - 4).toFloat(), (ch - 4).toFloat(), zone, 0.5f, sun, hero?.look, mate.look)
            c.drawText("${hero?.name ?: "Caminante"} + ${mate.name}", 12f, 34f, label)
            c.restore()
        }
        save(bmp, "personajes.png")

        // Detalle grande, para ver bien las siluetas: escenas altas y estrechas (la figura escala con el alto).
        val dw = 360
        val dh = 760
        val dcols = 6
        val drows = (all.size + dcols - 1) / dcols
        val big = Bitmap.createBitmap(dw * dcols, dh * drows, Bitmap.Config.ARGB_8888)
        val bc = Canvas(big)
        all.forEachIndexed { i, who ->
            bc.save()
            bc.translate(((i % dcols) * dw).toFloat(), ((i / dcols) * dh).toFloat())
            bc.clipRect(0, 0, dw - 4, dh - 4)
            r.draw(bc, (dw - 4).toFloat(), (dh - 4).toFloat(), Route.zones[0], 0.7f, sun, who.look, null)
            bc.drawText(who.name, 12f, 34f, label)
            bc.restore()
        }
        save(big, "personajes_detalle.png")
    }

    @Test
    fun widget() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().commit()
        val store = Store(ctx)
        store.add(150.0)
        store.add(55.5)
        // Con personaje elegido y un compañero de visita, para ver su frase en el widget.
        store.setHero("sam")
        store.setPlayerName("Juanjo")
        val now = System.currentTimeMillis()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit()
            .putString("compId", "trancos").putLong("compFrom", now).putLong("compUntil", now + Companions.STAY_MS)
            .putBoolean("compSeen", true).commit()
        val d = ctx.resources.displayMetrics.density
        for ((name, size) in listOf("widget_pequeno" to (300 to 120), "widget_pequeno_alto" to (330 to 145), "widget_grande_bajo" to (330 to 165), "widget_grande" to (300 to 200))) {
            val rv = RutaWidget.build(ctx, size.first, size.second, Sun.Info(20.0, 30.0))
            val v = rv.apply(ctx, FrameLayout(ctx))
            val wPx = (size.first * d).toInt()
            val hPx = (size.second * d).toInt()
            v.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, wPx, hPx)
            val bmp = Bitmap.createBitmap(wPx + 60, hPx + 60, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.rgb(70, 90, 120))
            c.translate(30f, 30f)
            v.draw(c)
            save(bmp, "$name.png")
        }
        for ((name, size) in listOf("widget_mini" to (300 to 50), "widget_mini_estrecho" to (120 to 50))) {
            val v = RutaWidget.buildMini(ctx, size.first).apply(ctx, FrameLayout(ctx))
            val wPx = (size.first * d).toInt()
            val hPx = (size.second * d).toInt()
            v.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, wPx, hPx)
            val bmp = Bitmap.createBitmap(wPx + 60, hPx + 60, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.rgb(70, 90, 120))
            c.translate(30f, 30f)
            v.draw(c)
            save(bmp, "$name.png")
        }
    }

    @Test
    fun pantallaPrincipal() = pantalla("app", celebration = "celebracion")

    @Test
    @Config(qualifiers = "+night")
    fun pantallaOscura() = pantalla("app_oscuro", celebration = "celebracion_oscuro")

    @Test
    fun elTemaElegidoAManoManda() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        for ((mode, paper) in listOf(2 to 0x17140F, 1 to 0xF4EEDF)) {
            ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().putInt("theme", mode).commit()
            val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
            val root = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
            org.junit.Assert.assertEquals(rgb(paper), (root.background as android.graphics.drawable.ColorDrawable).color)
        }
    }

    private fun pantalla(name: String, celebration: String) {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().commit()
        Store(ctx).apply {
            add(150.0)
            add(55.5)
            redeem(1L)
            setHero("merry")
        }
        val now = System.currentTimeMillis()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit()
            .putString("compId", "gandalf").putLong("compFrom", now).putLong("compUntil", now + Companions.STAY_MS)
            .putBoolean("compSeen", false).commit()
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        // Al abrir, sale la pantalla de zona nueva (se entró en Bree).
        // Después, al cerrarla, la llegada del compañero.
        for (file in listOf(celebration, "${celebration}_companero")) {
            val dialog = ShadowDialog.getLatestDialog() ?: break
            val decor = dialog.window!!.decorView
            val w = (activity.resources.displayMetrics.widthPixels * 0.9f).toInt()
            decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            decor.layout(0, 0, w, decor.measuredHeight)
            val b = Bitmap.createBitmap(w, decor.measuredHeight, Bitmap.Config.ARGB_8888)
            Canvas(b).apply { drawColor(Color.rgb(60, 60, 60)) }.also { decor.draw(it) }
            save(b, "$file.png")
            dialog.dismiss()
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
        }

        val root = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ViewGroup
        val paper = (root.background as android.graphics.drawable.ColorDrawable).color
        val wPx = activity.resources.displayMetrics.widthPixels
        val hPx = activity.resources.displayMetrics.heightPixels

        // La pantalla tal cual se ve al abrir: pestaña Camino y la barra de abajo.
        root.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, wPx, hPx)
        Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888).also { b ->
            Canvas(b).also { root.draw(it) }
            save(b, "$name.png")
        }

        // Cada pestaña entera, de arriba abajo.
        for (i in 0 until 5) {
            val page = root.findViewWithTag<View>("page_$i")
            page.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            page.layout(0, 0, wPx, page.measuredHeight)
            val bmp = Bitmap.createBitmap(wPx, page.measuredHeight, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(paper)
            page.draw(c)
            save(bmp, "${name}_pestana$i.png")
        }

        // El editor del personaje propio.
        MainActivity::class.java.getDeclaredMethod("editCustomLook").apply { isAccessible = true }.invoke(activity)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        ShadowDialog.getLatestDialog()?.let { dialog ->
            val decor = dialog.window!!.decorView
            val w = (wPx * 0.9f).toInt()
            decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            decor.layout(0, 0, w, decor.measuredHeight)
            val b = Bitmap.createBitmap(w, decor.measuredHeight, Bitmap.Config.ARGB_8888)
            Canvas(b).apply { drawColor(Color.rgb(60, 60, 60)) }.also { decor.draw(it) }
            save(b, "${name}_personaje_propio.png")
            dialog.dismiss()
        }
    }

    private fun save(b: Bitmap, name: String) = File(out, name).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
