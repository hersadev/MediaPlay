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
    fun pantallaPrincipal() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().commit()
        Store(ctx).apply {
            add(150.0)
            add(55.5)
            redeem(1L)
        }
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val scroll = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ScrollView
        val content = scroll.getChildAt(0)
        val wPx = activity.resources.displayMetrics.widthPixels
        content.measure(View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        content.layout(0, 0, wPx, content.measuredHeight)
        val bmp = Bitmap.createBitmap(wPx, content.measuredHeight, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(rgb(0xF4EEDF))
        content.draw(c)
        save(bmp, "app.png")
        save(Bitmap.createBitmap(bmp, 0, 0, bmp.width, minOf(bmp.height, bmp.width * 3 / 2)), "app_arriba.png")
    }

    private fun save(b: Bitmap, name: String) = File(out, name).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
