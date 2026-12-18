package com.rutadelanillo

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.min
import kotlin.math.sqrt

/** Widget de la pantalla de inicio. Funciona sin abrir la app. */
class RutaWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_ADD = "com.rutadelanillo.widget.ADD"
        const val ACTION_UNDO = "com.rutadelanillo.widget.UNDO"
        const val ACTION_MIDNIGHT = "com.rutadelanillo.widget.MIDNIGHT"
        const val EXTRA_KM = "km"

        /** Límite de píxeles del paisaje, para no superar el tamaño que Android deja enviar al widget. */
        private const val MAX_PIXELS = 140_000f

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, RutaWidget::class.java))
            for (id in ids) update(context, mgr, id)
            if (ids.isNotEmpty()) scheduleMidnight(context)
        }

        /**
         * Pide a Android que vuelva a pintar el widget justo después de medianoche, para que
         * «Hoy +X km» y «Zona nueva» desaparezcan al cambiar de día. No despierta al teléfono:
         * si está en reposo, se pinta en cuanto se encienda la pantalla.
         */
        fun scheduleMidnight(context: Context) {
            val zone = ZoneId.systemDefault()
            val at = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + 5_000L
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            am.set(AlarmManager.RTC, at, midnightIntent(context))
        }

        private fun midnightIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context, 20, Intent(context, RutaWidget::class.java).setAction(ACTION_MIDNIGHT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun update(context: Context, mgr: AppWidgetManager, id: Int) {
            val opts: Bundle = mgr.getAppWidgetOptions(id)
            val wDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 250
            val hDp = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 110
            mgr.updateAppWidget(id, build(context, wDp, hDp))
        }

        /** Construye el widget para un tamaño dado (en dp). */
        fun build(context: Context, wDp: Int, hDp: Int, sun: Sun.Info? = null): RemoteViews {
            val store = Store(context)
            val s = store.snapshot()
            val large = hDp >= 160

            val rv = RemoteViews(context.packageName, if (large) R.layout.widget_large else R.layout.widget_small)

            renderScene(context, s, wDp, hDp, sun ?: Sun.at(store.city()))?.let { rv.setImageViewBitmap(R.id.scene, it) }

            rv.setTextViewText(R.id.zone, s.zone.name)
            rv.setTextViewText(R.id.km, "${Fmt.km(s.total)} / ${Fmt.km(Route.TOTAL_KM)} km")
            rv.setProgressBar(R.id.progress, 1000, s.progressPermille, false)

            val hasReward = s.available.isNotEmpty()
            val banner = when {
                s.newZoneToday && hasReward -> "✨ Zona nueva · 🎁 Premio"
                s.newZoneToday -> "✨ ¡Zona nueva!"
                hasReward && !large -> "🎁 Premio disponible"
                else -> null
            }

            // Lo que dice el compañero de hoy.
            val says = s.companionSays(System.currentTimeMillis())
            rv.setTextViewText(R.id.say, says)
            rv.setViewVisibility(R.id.say, if (says.isEmpty()) View.GONE else View.VISIBLE)
            if (banner != null) {
                rv.setTextViewText(R.id.banner, banner)
                rv.setViewVisibility(R.id.banner, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.banner, View.GONE)
            }

            val today = s.todayLine()
            rv.setTextViewText(R.id.today, today)
            rv.setViewVisibility(R.id.today, if (today.isEmpty()) View.GONE else View.VISIBLE)

            if (large) {
                rv.setTextViewText(R.id.info, s.widgetZoneLine())
                val eta = s.widgetNotice()
                rv.setTextViewText(R.id.eta, eta)
                rv.setViewVisibility(R.id.eta, if (eta.isEmpty()) View.GONE else View.VISIBLE)
                val reward = s.rewardLine()
                rv.setTextViewText(R.id.reward, reward)
                rv.setViewVisibility(R.id.reward, if (reward.isEmpty()) View.GONE else View.VISIBLE)
            }

            val open = PendingIntent.getActivity(
                context, 10, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            rv.setOnClickPendingIntent(R.id.scene, open)
            rv.setOnClickPendingIntent(R.id.top, open)
            rv.setOnClickPendingIntent(R.id.btnHalf, add(context, 0.5, 3))
            rv.setOnClickPendingIntent(R.id.btn1, add(context, 1.0, 1))
            rv.setOnClickPendingIntent(R.id.btn5, add(context, 5.0, 5))
            rv.setOnClickPendingIntent(
                R.id.btnUndo,
                PendingIntent.getBroadcast(
                    context, 9, Intent(context, RutaWidget::class.java).setAction(ACTION_UNDO),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return rv
        }

        private fun add(context: Context, km: Double, req: Int): PendingIntent =
            PendingIntent.getBroadcast(
                context, req,
                Intent(context, RutaWidget::class.java).setAction(ACTION_ADD).putExtra(EXTRA_KM, km),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        private fun renderScene(context: Context, s: Snapshot, wDp: Int, hDp: Int, sun: Sun.Info): Bitmap? = try {
            val dens = context.resources.displayMetrics.density
            var bw = wDp * dens
            var bh = hDp * dens
            val scale = min(1f, sqrt(MAX_PIXELS / (bw * bh)))
            bw *= scale
            bh *= scale
            val bmp = Bitmap.createBitmap(bw.toInt().coerceAtLeast(1), bh.toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val radius = 18f * dens * scale
            c.clipPath(Path().apply {
                addRoundRect(RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat()), radius, radius, Path.Direction.CW)
            })
            // El paisaje ocupa solo la franja que queda por encima de los botones,
            // para que el caminante no quede tapado. Debajo, un fondo oscuro.
            c.drawColor(rgb(0x1F1D18))
            val reserveDp = if (hDp >= 160) {
                val says = s.companionSays(System.currentTimeMillis())
                val sayLines = when {
                    says.isEmpty() -> 0
                    says.length > 46 -> 2
                    else -> 1
                }
                val lines = 1 + sayLines + (if (s.widgetNotice().isEmpty()) 0 else 1) + (if (s.rewardLine().isEmpty()) 0 else 1)
                62f + 18f * lines
            } else {
                56f
            }
            val sceneH = (bmp.height - reserveDp * dens * scale).coerceAtLeast(bmp.height * 0.45f)
            c.save()
            c.clipRect(0f, 0f, bmp.width.toFloat(), sceneH)
            SceneRenderer().draw(c, bmp.width.toFloat(), sceneH, s.zone, s.progress, sun, s.hero?.look, s.companion?.character?.look)
            c.restore()
            bmp
        } catch (e: Throwable) {
            null
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) update(context, appWidgetManager, id)
        scheduleMidnight(context)
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(midnightIntent(context))
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        update(context, appWidgetManager, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_ADD -> {
                val km = intent.getDoubleExtra(EXTRA_KM, 0.0)
                if (km <= 0) return
                val r = Store(context).add(km)
                updateAll(context)
                AutoBackup.run(context)
                val extra = r.highlights()
                val msg = (listOf("+${Fmt.km(km)} km · llevas ${Fmt.km(r.total)} km") + extra).joinToString("\n")
                val long = extra.isNotEmpty()
                Toast.makeText(context, msg, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
            }

            ACTION_UNDO -> {
                val e = Store(context).undo()
                updateAll(context)
                if (e != null) AutoBackup.run(context)
                val msg = if (e != null) "Deshecho: +${Fmt.km(e.km)} km" else "No hay nada que deshacer"
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }

            ACTION_MIDNIGHT -> {
                updateAll(context)
                // Con permiso para leer en segundo plano, suma los pasos que falten del día que acaba.
                if (Store(context).stepsOn()) {
                    val done = goAsync()
                    val app = context.applicationContext
                    Thread {
                        try {
                            if (Steps.sync(app, background = true).getOrNull() != null) {
                                updateAll(app)
                                AutoBackup.run(app)
                            }
                        } finally {
                            done.finish()
                        }
                    }.start()
                }
            }

            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> updateAll(context)

            else -> super.onReceive(context, intent)
        }
    }
}
