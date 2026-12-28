package com.rutadelanillo

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.LocalDate
import java.time.ZoneId

/**
 * Alarmas de la app: el recordatorio amable de la tarde, la llegada o marcha de los compañeros y
 * la lectura de pasos cada hora.
 * Son inexactas (Android puede retrasarlas unos minutos para ahorrar batería).
 */
object Alarms {
    const val ACTION_REMIND = "com.rutadelanillo.REMIND"
    const val ACTION_COMPANION = "com.rutadelanillo.COMPANION"
    const val ACTION_STEPS = "com.rutadelanillo.STEPS"
    private const val CHANNEL = "camino"
    private const val ID_REMIND = 1
    private const val ID_COMPANION = 2

    fun scheduleAll(context: Context) {
        scheduleReminder(context)
        scheduleCompanion(context)
        scheduleSteps(context)
    }

    /**
     * Con los pasos activados, los lee más o menos cada hora para que «Hoy +X km» del widget vaya
     * al día. No despierta al teléfono: si está en reposo, lo hace al encender la pantalla. Solo
     * suma algo si Health Connect deja leer los pasos en segundo plano.
     */
    fun scheduleSteps(context: Context, now: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, ACTION_STEPS, 32)
        if (!Store(context).stepsOn()) {
            am.cancel(pi)
            return
        }
        am.setInexactRepeating(AlarmManager.RTC, now + AlarmManager.INTERVAL_HOUR, AlarmManager.INTERVAL_HOUR, pi)
    }

    fun scheduleReminder(context: Context, now: Long = System.currentTimeMillis()) {
        val store = Store(context)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, ACTION_REMIND, 30)
        if (!store.remindersOn()) {
            am.cancel(pi)
            return
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextReminder(store.remindAt(), now), pi)
    }

    /** Próxima vez que toca la hora del recordatorio ([minutes] desde medianoche). */
    fun nextReminder(minutes: Int, now: Long): Long {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.ofEpochDay(epochDay(now))
        val at = today.atTime(minutes / 60, minutes % 60).atZone(zone).toInstant().toEpochMilli()
        return if (at > now + 30_000L) at else today.plusDays(1).atTime(minutes / 60, minutes % 60).atZone(zone).toInstant().toEpochMilli()
    }

    fun scheduleCompanion(context: Context, now: Long = System.currentTimeMillis()) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, ACTION_COMPANION, 31)
        val at = Store(context).nextCompanionChange(now)
        if (at == null) {
            am.cancel(pi)
            return
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.coerceAtLeast(now + 5_000L), pi)
    }

    private fun pending(context: Context, action: String, req: Int): PendingIntent = PendingIntent.getBroadcast(
        context, req, Intent(context, AlarmReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Si Android deja enviar notificaciones (en Android 13+ hace falta permiso). */
    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() == true
    }

    fun notifyReminder(context: Context, text: String, name: String?) =
        notify(context, ID_REMIND, name?.let { "Hola, $it" } ?: "Ruta del anillo", text)

    fun notifyCompanion(context: Context, v: Visit, name: String?) = notify(
        context, ID_COMPANION,
        "${v.character.emoji} ${v.character.name} se une a tu camino",
        "Estará contigo 24 horas${name?.let { ", $it" } ?: ""}. ¿Dais un paseo juntos?",
    )

    private fun notify(context: Context, id: Int, title: String, text: String) {
        if (!canNotify(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Avisos del camino", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Recordatorios amables y llegadas de compañeros"
            },
        )
        val open = PendingIntent.getActivity(
            context, 40, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(id, n)
    }
}

/** Recibe las alarmas y vuelve a programarlas al reiniciar el teléfono o actualizar la app. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val done = goAsync()
        Thread {
            try {
                handle(context.applicationContext, action)
            } catch (_: Throwable) {
                // Una alarma que falla no debe cerrar nada: la próxima lo intentará de nuevo.
            } finally {
                done.finish()
            }
        }.start()
    }

    private fun handle(context: Context, action: String?) {
        val store = Store(context)
        when (action) {
            Alarms.ACTION_REMIND -> {
                // Primero los pasos: no vamos a recordar caminar a quien ya ha caminado con el móvil.
                if (store.stepsOn()) Steps.sync(context, background = true)
                store.reminderDue()?.let {
                    Alarms.notifyReminder(context, it, store.playerName())
                    store.markReminded()
                }
                Alarms.scheduleReminder(context)
            }

            Alarms.ACTION_COMPANION -> {
                val v = store.companion()
                if (v != null && !v.seen && store.remindersOn() && System.currentTimeMillis() - v.from < 3_600_000L) {
                    Alarms.notifyCompanion(context, v, store.playerName())
                }
                Alarms.scheduleCompanion(context)
            }

            Alarms.ACTION_STEPS -> {
                if (store.stepsOn() && Steps.sync(context, background = true).getOrNull() != null) AutoBackup.run(context)
            }

            else -> Alarms.scheduleAll(context) // reinicio o actualización
        }
        RutaWidget.updateAll(context)
    }
}
