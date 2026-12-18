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

    @Test
    fun widget() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().commit()
        val store = Store(ctx)
        store.add(150.0)
        store.add(55.5)
        val d = ctx.resources.displayMetrics.density
        for ((name, size) in listOf("widget_pequeno" to (300 to 120), "widget_grande" to (300 to 200))) {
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
            val scroll = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ScrollView
            org.junit.Assert.assertEquals(rgb(paper), (scroll.background as android.graphics.drawable.ColorDrawable).color)
        }
    }

    private fun pantalla(name: String, celebration: String) {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().commit()
        Store(ctx).apply {
            add(150.0)
            add(55.5)
            redeem(1L)
        }
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()

        // Al abrir, sale la pantalla de zona nueva (se entró en Bree).
        val dialog = ShadowDialog.getLatestDialog()
        if (dialog != null) {
            val decor = dialog.window!!.decorView
            val w = (activity.resources.displayMetrics.widthPixels * 0.9f).toInt()
            decor.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            decor.layout(0, 0, w, decor.measuredHeight)
            val b = Bitmap.createBitmap(w, decor.measuredHeight, Bitmap.Config.ARGB_8888)
            Canvas(b).apply { drawColor(Color.rgb(60, 60, 60)) }.also { decor.draw(it) }
            save(b, "$celebration.png")
            dialog.dismiss()
        }

        val scroll = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ScrollView
        val content = scroll.getChildAt(0)
        val wPx = activity.resources.displayMetrics.widthPixels
        content.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        content.layout(0, 0, wPx, content.measuredHeight)
        val bmp = Bitmap.createBitmap(wPx, content.measuredHeight, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor((scroll.background as android.graphics.drawable.ColorDrawable).color)
        content.draw(c)
        save(bmp, "$name.png")
        save(Bitmap.createBitmap(bmp, 0, 0, bmp.width, minOf(bmp.height, bmp.width * 3 / 2)), "${name}_arriba.png")
        // La parte de ajustes, al final de la pantalla.
        val tail = minOf(bmp.height, bmp.width * 3 / 2)
        save(Bitmap.createBitmap(bmp, 0, bmp.height - tail, bmp.width, tail), "${name}_ajustes.png")
    }

    private fun save(b: Bitmap, name: String) = File(out, name).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
