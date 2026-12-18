package com.rutadelanillo

import android.content.Context
import android.graphics.Canvas
import android.view.View

/** Retrato de un personaje (null = el caminante encapuchado), para elegir quién eres. */
class PortraitView(context: Context) : View(context) {
    var look: Look? = null
        set(value) {
            field = value
            invalidate()
        }
    private val renderer = SceneRenderer()

    override fun onDraw(canvas: Canvas) {
        renderer.portrait(canvas, width.toFloat(), height.toFloat(), look)
    }
}

/** Vista que muestra el paisaje de la zona actual en la app. */
class SceneView(context: Context) : View(context) {

    class State(
        val zone: Zone,
        val progress: Float,
        val sun: Sun.Info,
        val hero: Look? = null,
        val companion: Look? = null,
    )

    var source: (() -> State)? = null
    private val renderer = SceneRenderer()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, (w * 0.52f).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val s = source?.invoke() ?: return
        renderer.draw(canvas, width.toFloat(), height.toFloat(), s.zone, s.progress, s.sun, s.hero, s.companion)
    }
}
