package com.rutadelanillo

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Actualizaciones desde las releases de GitHub.
 *
 * Cada release debe llevar un APK llamado `ruta-del-anillo-<versionCode>.apk`
 * (lo hace solo el script publicar.sh). Si su versionCode es mayor que el instalado,
 * la app lo descarga y abre el instalador de Android, que pide confirmación.
 */
object Updater {
    const val REPO = "hersadev/MediaPlay"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val CHECK_EVERY_MS = 12 * 60 * 60 * 1000L
    private val ASSET = Regex("""^ruta-del-anillo-(\d+)\.apk$""")

    class Release(val name: String, val versionCode: Long, val url: String, val size: Long, val notes: String)

    fun installedVersionCode(ctx: Context): Long {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
    }

    fun installedVersionName(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"

    /** Lee la respuesta de la API de GitHub. Devuelve null si la release no trae un APK válido. */
    fun parse(json: String): Release? {
        val o = JSONObject(json)
        val assets = o.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val m = ASSET.matchEntire(a.optString("name")) ?: continue
            return Release(
                name = o.optString("name").ifBlank { o.optString("tag_name") },
                versionCode = m.groupValues[1].toLong(),
                url = a.getString("browser_download_url"),
                size = a.optLong("size", -1L),
                notes = o.optString("body"),
            )
        }
        return null
    }

    /** Hay que comprobar otra vez si han pasado más de 12 horas desde la última. */
    fun shouldAutoCheck(ctx: Context): Boolean {
        val p = ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE)
        return System.currentTimeMillis() - p.getLong("lastUpdateCheck", 0L) > CHECK_EVERY_MS
    }

    /** Consulta GitHub. Bloquea el hilo: llámalo fuera del hilo principal. */
    fun fetchLatest(ctx: Context): Release? {
        val c = open(API).apply { setRequestProperty("Accept", "application/vnd.github+json") }
        try {
            val code = c.responseCode
            if (code == 404) return null // todavía no hay ninguna release
            if (code != 200) throw IOException("GitHub respondió $code")
            val release = parse(c.inputStream.bufferedReader().use { it.readText() })
            ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit()
                .putLong("lastUpdateCheck", System.currentTimeMillis()).apply()
            return release
        } finally {
            c.disconnect()
        }
    }

    /** Descarga el APK y lo entrega al instalador de Android. Bloquea el hilo. */
    fun install(ctx: Context, r: Release, onProgress: (Int) -> Unit) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (r.size > 0) setSize(r.size)
        }
        val id = pi.createSession(params)
        val session = pi.openSession(id)
        try {
            val c = open(r.url)
            try {
                if (c.responseCode != 200) throw IOException("La descarga falló (${c.responseCode})")
                val total = c.contentLengthLong.takeIf { it > 0 } ?: r.size
                c.inputStream.use { input ->
                    session.openWrite("ruta.apk", 0, total).use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var last = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt()
                                if (pct != last) {
                                    last = pct
                                    onProgress(pct)
                                }
                            }
                        }
                        session.fsync(out)
                    }
                }
            } finally {
                c.disconnect()
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val status = PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java), flags)
            session.commit(status.intentSender)
            session.close()
        } catch (e: Exception) {
            session.abandon()
            throw e
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "RutaDelAnillo")
    }
}

/** Recibe el resultado del instalador de Android. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                confirm?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }

            PackageInstaller.STATUS_SUCCESS -> Unit // Android cierra la app y la sustituye por la nueva

            PackageInstaller.STATUS_FAILURE_ABORTED ->
                Toast.makeText(context, "Actualización cancelada", Toast.LENGTH_SHORT).show()

            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "error desconocido"
                Toast.makeText(context, "No se pudo actualizar: $msg", Toast.LENGTH_LONG).show()
            }
        }
    }
}
