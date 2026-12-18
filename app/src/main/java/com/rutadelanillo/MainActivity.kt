package com.rutadelanillo

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.Settings
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class MainActivity : Activity() {

    companion object {
        private const val REQ_EXPORT = 1
        private const val REQ_IMPORT = 2
        private const val REQ_FOLDER = 3
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

        /** Texto oscuro fijo, para encima del dorado (se lee igual en claro y en oscuro). */
        private val ON_GOLD = rgb(0x2B2419)
        private val GOLD = rgb(0xE2AE3A)
        private val THEMES = arrayOf("Como el sistema", "Claro", "Oscuro")
    }

    // Colores: pergamino de día, cuero y madera de noche.
    private val dark: Boolean by lazy {
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    private fun c(light: Int, night: Int) = rgb(if (dark) night else light)
    private val INK by lazy { c(0x2B2419, 0xEDE4D0) }
    private val MUTED by lazy { c(0x7A6E5C, 0xA99C86) }
    private val ACCENT by lazy { c(0x8A5A1F, 0xE0A95E) }
    private val FILL by lazy { c(0x8A5A1F, 0x9A6526) }
    private val PAPER by lazy { c(0xF4EEDF, 0x17140F) }
    private val CARD by lazy { c(0xFFFBF2, 0x221E17) }
    private val LINE by lazy { c(0xE3D6B8, 0x3B3427) }
    private val GREEN by lazy { c(0x4E7D3A, 0x8DBF6E) }
    private val RED by lazy { c(0xA8402E, 0xE5806B) }
    private val NOTICE by lazy { c(0xFFF1C9, 0x3A3020) }

    private lateinit var store: Store
    private lateinit var scene: SceneView
    private lateinit var banner: TextView
    private lateinit var zoneName: TextView
    private lateinit var zoneBlurb: TextView
    private lateinit var zoneInfo: TextView
    private lateinit var totalText: TextView
    private lateinit var bar: ProgressBar
    private lateinit var etaText: TextView
    private lateinit var undoBtn: ImageView
    private lateinit var rewardsTitle: TextView
    private lateinit var rewardsBox: LinearLayout
    private lateinit var randomSwitch: Switch
    private lateinit var rewardsHint: TextView
    private lateinit var routeBox: LinearLayout
    private lateinit var historyBox: LinearLayout
    private lateinit var cityText: TextView
    private lateinit var themeText: TextView
    private lateinit var autoText: TextView
    private lateinit var autoButtons: LinearLayout
    private var celebrating = false
    private lateinit var updateCard: LinearLayout
    private lateinit var updateText: TextView
    private var pendingRelease: Updater.Release? = null
    private var checking = false

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            scene.invalidate()
            handler.postDelayed(this, 60_000L)
        }
    }

    /** Aplica el tema elegido en Ajustes (si no es «como el sistema»). */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        val mode = Store(newBase).theme()
        if (mode != 0) {
            val night = if (mode == 2) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            applyOverrideConfiguration(
                Configuration().apply {
                    uiMode = (newBase.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
                },
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)

        val scroll = ScrollView(this).apply {
            setBackgroundColor(PAPER)
            clipToPadding = false
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(28))
        }
        scroll.addView(root, ViewGroup.LayoutParams(MATCH, WRAP))
        setContentView(scroll)
        setupWindow()
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val (top, bottom) = barInsets(insets)
            v.setPadding(0, top, 0, bottom)
            insets
        }

        buildUi(root)
    }

    override fun onResume() {
        super.onResume()
        refresh()
        store.pendingCelebration()?.let { showCelebration(it, emptyList()) } // p. ej. si llegaste desde el widget
        handler.postDelayed(tick, 60_000L)
        checkUpdates(manual = false) // cada vez que se abre o se vuelve a la app
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    // ------------------------------------------------------------------ ventana

    @Suppress("DEPRECATION")
    private fun setupWindow() {
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
        } else {
            var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (!dark) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility = flags
        }
    }

    @Suppress("DEPRECATION")
    private fun barInsets(i: WindowInsets): Pair<Int, Int> =
        if (Build.VERSION.SDK_INT >= 30) {
            val s = i.getInsets(WindowInsets.Type.systemBars())
            s.top to s.bottom
        } else {
            i.systemWindowInsetTop to i.systemWindowInsetBottom
        }

    // ------------------------------------------------------------------ pantalla

    private fun buildUi(root: LinearLayout) {
        root.addView(text("Ruta del anillo", 24f, INK, bold = true, serif = true), lp(bottom = 10))

        updateCard = vBox().apply {
            background = rounded(NOTICE, GOLD)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            visibility = View.GONE
        }
        updateText = text("", 15f, INK, bold = true)
        updateCard.addView(updateText, lp(bottom = 8))
        updateCard.addView(button("Actualizar ahora", filled = true) { pendingRelease?.let { startUpdate(it) } })
        root.addView(updateCard, lp(bottom = 12))

        scene = SceneView(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(16).toFloat())
                }
            }
            clipToOutline = true
            source = {
                val s = store.snapshot()
                SceneView.State(s.zone, s.progress, Sun.at(store.city()))
            }
        }
        root.addView(scene, lp(bottom = 12))

        banner = TextView(this).apply {
            text = "✨ ¡Hoy has entrado en una zona nueva!"
            textSize = 14f
            setTextColor(ON_GOLD)
            typeface = Typeface.DEFAULT_BOLD
            background = rounded(GOLD)
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        root.addView(banner, LinearLayout.LayoutParams(WRAP, WRAP).apply { bottomMargin = dp(8) })

        zoneName = text("", 22f, INK, bold = true, serif = true)
        root.addView(zoneName)
        zoneBlurb = text("", 14f, MUTED)
        root.addView(zoneBlurb, lp(bottom = 4))
        zoneInfo = text("", 14f, INK)
        root.addView(zoneInfo, lp(bottom = 14))

        totalText = text("", 16f, INK, bold = true)
        root.addView(totalText, lp(bottom = 6))
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressTintList = ColorStateList.valueOf(ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(LINE)
        }
        root.addView(bar, LinearLayout.LayoutParams(MATCH, dp(10)).apply { bottomMargin = dp(6) })
        etaText = text("", 14f, MUTED)
        root.addView(etaText, lp(bottom = 16))

        val row = hRow()
        // Los mismos botones que el widget: +0,5, +1, +5 y deshacer.
        // Mantener pulsado cualquiera de ellos abre «otra cantidad / otro día».
        for (km in listOf(0.5, 1.0, 5.0)) {
            val b = button("+${Fmt.km(km)}", filled = true) { addKm(km) }
            b.setOnLongClickListener {
                askCustom()
                true
            }
            row.addView(b, weightLp())
        }
        undoBtn = ImageView(this).apply {
            setImageResource(R.drawable.ic_undo)
            imageTintList = ColorStateList.valueOf(ACCENT)
            scaleType = ImageView.ScaleType.CENTER
            background = RippleDrawable(ColorStateList.valueOf(0x33000000), rounded(CARD, LINE), null)
            minimumHeight = dp(48)
            setOnClickListener { undo() }
        }
        row.addView(undoBtn, weightLp())
        root.addView(row, lp(bottom = 6))
        root.addView(
            text("Mantén pulsado +0,5, +1 o +5 para escribir otra cantidad o apuntarla en otro día.", 12f, MUTED).apply {
                gravity = Gravity.CENTER
                setOnClickListener { askCustom() }
            },
            lp(bottom = 20),
        )

        val rc = card(root)
        rewardsTitle = text("", 18f, INK, bold = true, serif = true)
        rc.addView(rewardsTitle)
        randomSwitch = Switch(this).apply {
            text = "Orden sorpresa"
            textSize = 15f
            setTextColor(INK)
            setOnCheckedChangeListener { _, checked ->
                if (checked != store.rewardsRandom()) {
                    store.setRewardsRandom(checked)
                    changed()
                    toast(if (checked) "Los premios saldrán en orden sorpresa" else "Los premios saldrán en el orden de la lista")
                }
            }
        }
        rc.addView(randomSwitch, lp(top = 6))
        rewardsHint = text("", 12f, MUTED)
        rc.addView(rewardsHint, lp(bottom = 6))
        rewardsBox = vBox()
        rc.addView(rewardsBox)
        rc.addView(button("Añadir premio", filled = false) { editReward(null) }, lp(top = 8))

        val zc = card(root)
        zc.addView(text("La ruta", 18f, INK, bold = true, serif = true), lp(bottom = 6))
        routeBox = vBox()
        zc.addView(routeBox)

        val hc = card(root)
        hc.addView(text("Últimas entradas", 18f, INK, bold = true, serif = true), lp(bottom = 6))
        historyBox = vBox()
        hc.addView(historyBox)

        val sc = card(root)
        sc.addView(text("Ajustes y copia de seguridad", 18f, INK, bold = true, serif = true))
        cityText = text("", 15f, ACCENT).apply {
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { chooseCity() }
        }
        sc.addView(cityText)
        themeText = text("", 15f, ACCENT).apply {
            setPadding(0, 0, 0, dp(12))
            setOnClickListener { chooseTheme() }
        }
        sc.addView(themeText)
        sc.addView(text("Copia automática", 15f, INK, bold = true), lp(top = 4))
        autoText = text("", 13f, MUTED)
        sc.addView(autoText, lp(top = 2, bottom = 8))
        autoButtons = hRow()
        sc.addView(autoButtons, lp(bottom = 14))
        sc.addView(text("Copia a mano", 15f, INK, bold = true))
        sc.addView(button("Guardar copia de seguridad", filled = false) { exportBackup() }, lp(top = 8))
        sc.addView(button("Restaurar una copia", filled = false) { importBackup() }, lp(top = 8))
        sc.addView(button("Reiniciar el viaje", filled = false, danger = true) { confirmReset() }, lp(top = 8))

        val uc = card(root)
        uc.addView(text("Actualizaciones", 18f, INK, bold = true, serif = true))
        uc.addView(text("Versión instalada: ${Updater.installedVersionName(this)}", 14f, MUTED), lp(top = 4, bottom = 8))
        uc.addView(button("Buscar actualizaciones", filled = false) { checkUpdates(manual = true) })

        root.addView(
            text(
                "Las distancias son aproximadas. Los datos se guardan solo en este teléfono: " +
                    "activa la copia automática o guarda una copia de vez en cuando.",
                12f, MUTED,
            ),
            lp(top = 4),
        )
    }

    private fun refresh() {
        val s = store.snapshot()
        scene.invalidate()
        banner.visibility = if (s.newZoneToday) View.VISIBLE else View.GONE
        zoneName.text = s.zone.name
        zoneBlurb.text = s.zone.blurb
        zoneInfo.text = s.zoneLine()
        totalText.text = "${Fmt.km(s.total)} de ${Fmt.km(Route.TOTAL_KM)} km · ${Fmt.pct(s.percent)} %"
        bar.progress = s.progressPermille
        etaText.text = s.etaLine()

        val last = store.lastEntry()
        undoBtn.isEnabled = last != null
        undoBtn.alpha = if (last != null) 1f else 0.45f
        undoBtn.contentDescription = if (last != null) "Deshacer la última entrada (+${Fmt.km(last.km)} km)" else "No hay nada que deshacer"

        buildRewards(s)
        buildRoute(s)
        buildHistory()
        cityText.text = "Día y noche según el sol de: ${store.city().name}  ›"
        themeText.text = "Tema: ${THEMES[store.theme()].lowercase()}  ›"
        refreshAutoBackup()
    }

    private fun changed() {
        refresh()
        RutaWidget.updateAll(this)
        val app = applicationContext
        Thread {
            AutoBackup.run(app)
            runOnUiThread { if (!isFinishing && !isDestroyed) refreshAutoBackup() }
        }.start()
    }

    private fun refreshAutoBackup() {
        autoButtons.removeAllViews()
        val folder = store.autoBackupFolder()
        if (folder == null) {
            autoText.text = "Desactivada. Si la activas, la app guarda sola una copia cada día en una carpeta del " +
                "teléfono y conserva las de los últimos ${AutoBackup.KEEP} días."
            autoButtons.addView(button("Activar copia automática", filled = false) { chooseBackupFolder() }, LinearLayout.LayoutParams(0, WRAP, 1f))
            return
        }
        val at = store.autoBackupAt()
        autoText.text = buildString {
            append("Activada en la carpeta «${folderName(folder)}». ")
            when {
                store.autoBackupFailed() -> append("⚠️ La última copia falló: elige otra vez la carpeta.")
                at > 0 -> append("Última copia: ${Fmt.date(at)}.")
                else -> append("Se hará con el próximo cambio.")
            }
        }
        autoButtons.addView(button("Cambiar carpeta", filled = false, small = true) { chooseBackupFolder() }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6) })
        autoButtons.addView(button("Desactivar", filled = false, small = true, danger = true) { disableAutoBackup() }, LinearLayout.LayoutParams(0, WRAP, 1f))
    }

    private fun folderName(uri: String): String = runCatching {
        DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':').ifBlank { "almacenamiento interno" }
    }.getOrDefault("elegida")

    private fun buildRewards(s: Snapshot) {
        rewardsBox.removeAllViews()
        val done = s.rewards.count { it.redeemed }
        rewardsTitle.text = "Premios · $done de ${s.rewards.size} canjeados"
        val random = store.rewardsRandom()
        randomSwitch.isChecked = random
        rewardsHint.text = if (random) {
            "Cada vez que llegues a un hito te tocará uno al azar. Los marcados como 📍 fijos se quedan en su sitio. Toca ✎ para cambiar, fijar o borrar un premio."
        } else {
            "Saldrán en el orden de la lista. Toca ✎ para cambiar, mover o borrar un premio."
        }
        for (rw in s.rewards) {
            val row = hRow().apply { setPadding(0, dp(8), 0, dp(8)) }
            val reached = s.total >= rw.km
            val col = vBox()
            col.addView(text(rw.name, 15f, if (rw.redeemed) MUTED else INK, bold = reached && !rw.redeemed))
            val sub = when {
                rw.redeemed -> "Canjeado el ${Fmt.day(rw.redeemedAt)}"
                reached -> "¡Disponible!"
                random && rw.fixed -> "Por conseguir · 📍 fijo"
                else -> "Por conseguir"
            }
            col.addView(text(sub, 12f, if (reached && !rw.redeemed) ACCENT else MUTED))
            row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
            when {
                rw.redeemed -> row.addView(text("✓", 20f, GREEN, bold = true))
                reached -> row.addView(button("Canjear", filled = true, small = true) { confirmRedeem(rw) })
                else -> row.addView(text("🔒", 16f, MUTED))
            }
            row.addView(
                button("✎", filled = false, small = true) { editReward(rw) },
                LinearLayout.LayoutParams(dp(44), dp(40)).apply { marginStart = dp(8) },
            )
            rewardsBox.addView(row)
        }
    }

    private fun buildRoute(s: Snapshot) {
        routeBox.removeAllViews()
        for (z in Route.zones) {
            val passed = z.index < s.zone.index || s.finished
            val current = z.index == s.zone.index && !s.finished
            val color = when {
                current -> ACCENT
                passed -> INK
                else -> MUTED
            }
            val row = hRow().apply { setPadding(0, dp(5), 0, dp(5)) }
            row.addView(text(if (passed) "✓" else if (current) "➤" else "·", 15f, color, bold = true), LinearLayout.LayoutParams(dp(26), WRAP))
            row.addView(text(z.name, 15f, color, bold = current), LinearLayout.LayoutParams(0, WRAP, 1f))
            row.addView(text("${Fmt.km(z.startKm)} km", 13f, MUTED))
            routeBox.addView(row)
        }
        val end = hRow().apply { setPadding(0, dp(5), 0, dp(5)) }
        end.addView(text(if (s.finished) "✓" else "🌋", 15f, if (s.finished) INK else MUTED, bold = true), LinearLayout.LayoutParams(dp(26), WRAP))
        end.addView(text("Final del viaje", 15f, if (s.finished) INK else MUTED), LinearLayout.LayoutParams(0, WRAP, 1f))
        end.addView(text("${Fmt.km(Route.TOTAL_KM)} km", 13f, MUTED))
        routeBox.addView(end)
    }

    private fun buildHistory() {
        historyBox.removeAllViews()
        val list = store.entries().takeLast(12).reversed()
        if (list.isEmpty()) {
            historyBox.addView(text("Aún no has apuntado ningún kilómetro.", 14f, MUTED))
            return
        }
        for (e in list) {
            val row = hRow().apply { setPadding(0, dp(4), 0, dp(4)) }
            row.addView(text("+${Fmt.km(e.km)} km", 15f, INK, bold = true), LinearLayout.LayoutParams(0, WRAP, 1f))
            row.addView(text(if (e.dated) Fmt.day(e.t) else Fmt.date(e.t), 13f, MUTED))
            historyBox.addView(row)
        }
    }

    // ------------------------------------------------------------------ acciones

    /** Suma km; [day] (días desde 1970) para apuntarlos en un día pasado. */
    private fun addKm(km: Double, day: Long? = null) {
        val r = store.add(km, day = day)
        changed()
        val unlocked = r.unlocked.map { "🎁 Premio desbloqueado: ${it.name}" }
        val celebration = store.pendingCelebration()
        when {
            celebration != null -> showCelebration(celebration, unlocked)
            unlocked.isNotEmpty() -> AlertDialog.Builder(this)
                .setTitle("¡Bien hecho!")
                .setMessage(unlocked.joinToString("\n\n"))
                .setPositiveButton("Seguir", null)
                .show()
            else -> {
                val whenTxt = if (day != null && day < LocalDate.now().toEpochDay()) " el ${dayLabel(LocalDate.ofEpochDay(day))}" else ""
                toast("+${Fmt.km(km)} km$whenTxt · llevas ${Fmt.km(r.total)} km")
            }
        }
    }

    /** La pantalla especial al entrar en una zona nueva (o al terminar el viaje). */
    private fun showCelebration(idx: Int, extra: List<String>) {
        if (celebrating) return
        celebrating = true
        store.clearCelebration()
        val finished = idx >= Route.zones.size
        val zone = Route.zones[idx.coerceAtMost(Route.zones.size - 1)]
        val sun = Sun.at(store.city())
        val pic = SceneView(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(14).toFloat())
                }
            }
            clipToOutline = true
            source = { SceneView.State(zone, if (finished) 1f else 0.04f, sun) }
        }
        val box = vBox().apply {
            setPadding(dp(20), dp(20), dp(20), dp(4))
            addView(pic, lp(bottom = 16))
            addView(
                text(if (finished) "Fin del viaje · ${Fmt.km(Route.TOTAL_KM)} km" else "✨ Zona ${idx + 1} de ${Route.zones.size}", 13f, ACCENT, bold = true),
            )
            addView(text(if (finished) "¡Has llegado al Monte del Destino!" else zone.name, 24f, INK, bold = true, serif = true), lp(top = 2, bottom = 6))
            addView(
                text(
                    if (finished) "Cada paso ha contado. El viaje ha terminado: date el gran premio que te has ganado."
                    else zone.blurb,
                    15f, MUTED,
                ),
            )
            if (!finished) {
                Route.zones.getOrNull(idx + 1)?.let {
                    addView(text("Siguiente parada: ${it.name}, a ${Fmt.km(it.startKm - zone.startKm)} km.", 14f, INK), lp(top = 12))
                }
            }
            extra.forEach { addView(text(it, 15f, INK, bold = true), lp(top = 10)) }
        }
        AlertDialog.Builder(this)
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton(if (finished) "¡Lo he conseguido!" else "Seguir el camino", null)
            .setOnDismissListener { celebrating = false }
            .show()
    }

    private fun undo() {
        val e = store.undo() ?: return
        changed()
        toast("Deshecho: +${Fmt.km(e.km)} km")
    }

    /** Otra cantidad u otro día: se abre manteniendo pulsado un botón de km. */
    private fun askCustom() {
        val input = numberInput("Km, por ejemplo 3,5")
        val today = LocalDate.now()
        var day = today
        val dayText = text("", 15f, ACCENT).apply { setPadding(0, dp(14), 0, dp(6)) }
        fun showDay() { dayText.text = "Día: ${dayLabel(day)}  ›" }
        showDay()
        dayText.setOnClickListener {
            DatePickerDialog(this, { _, y, m, d ->
                day = LocalDate.of(y, m + 1, d)
                showDay()
            }, day.year, day.monthValue - 1, day.dayOfMonth).apply {
                val zone = ZoneId.systemDefault()
                datePicker.maxDate = today.atTime(LocalTime.MAX).atZone(zone).toInstant().toEpochMilli()
                datePicker.minDate = today.minusDays(365).atStartOfDay(zone).toInstant().toEpochMilli()
            }.show()
        }
        val box = vBox().apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(input)
            addView(dayText)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Añadir kilómetros")
            .setView(box)
            .setPositiveButton("Añadir") { _, _ ->
                val v = Fmt.parseKm(input.text)
                if (v == null || v <= 0 || v > 200) toast("Escribe un número entre 0 y 200") else addKm(v, day.toEpochDay())
            }
            .setNegativeButton("Cancelar", null)
            .create()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()
        input.requestFocus()
    }

    private fun dayLabel(d: LocalDate): String {
        val today = LocalDate.now()
        val ms = d.atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return when (d) {
            today -> "hoy"
            today.minusDays(1) -> "ayer (${Fmt.day(ms)})"
            else -> Fmt.day(ms)
        }
    }

    private fun confirmRedeem(rw: Reward) {
        AlertDialog.Builder(this)
            .setTitle("¿Canjear el premio?")
            .setMessage("«${rw.name}»\n\nQuedará marcado como canjeado. ¡Disfrútalo!")
            .setPositiveButton("Canjear") { _, _ ->
                store.redeem(rw.id)
                changed()
            }
            .setNegativeButton("Todavía no", null)
            .show()
    }

    private fun editReward(rw: Reward?) {
        val nameIn = EditText(this).apply {
            hint = "Premio"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setText(rw?.name ?: "")
        }
        val redeemedBox = CheckBox(this).apply {
            text = "Ya canjeado"
            isChecked = rw?.redeemed == true
        }
        val fixedBox = CheckBox(this).apply {
            text = "📍 Fijo en su sitio (no entra en el orden sorpresa)"
            isChecked = rw?.fixed == true
        }
        val box = vBox().apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(nameIn)
            if (rw != null) {
                addView(redeemedBox)
                addView(fixedBox)
            }
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(if (rw == null) "Nuevo premio" else "Cambiar premio")
            .setView(box)
            .setPositiveButton("Guardar") { _, _ ->
                val name = nameIn.text.toString().trim()
                if (name.isEmpty()) {
                    toast("Escribe el nombre del premio")
                    return@setPositiveButton
                }
                if (rw == null) store.addReward(name) else store.renameReward(rw.id, name, redeemedBox.isChecked, fixedBox.isChecked)
                changed()
            }
            .setNegativeButton("Cancelar", null)
            .apply {
                if (rw != null) {
                    setNeutralButton("Eliminar") { _, _ ->
                        AlertDialog.Builder(this@MainActivity)
                            .setMessage("¿Eliminar «${rw.name}»?")
                            .setPositiveButton("Eliminar") { _, _ ->
                                store.deleteReward(rw.id)
                                changed()
                            }
                            .setNegativeButton("Cancelar", null)
                            .show()
                    }
                }
            }
            .create()
        if (rw != null) {
            val list = store.rewards()
            val i = list.indexOfFirst { it.id == rw.id }
            val moves = hRow().apply { setPadding(0, dp(8), 0, 0) }
            fun move(label: String, delta: Int, enabled: Boolean) {
                val b = button(label, filled = false, small = true) {
                    store.moveReward(rw.id, delta)
                    changed()
                    dialog.dismiss()
                }
                b.isEnabled = enabled
                b.alpha = if (enabled) 1f else 0.4f
                moves.addView(b, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginEnd = dp(6) })
            }
            move("↑ Subir", -1, i > 0)
            move("↓ Bajar", 1, i in 0 until list.size - 1)
            box.addView(moves)
        }
        dialog.show()
    }

    private fun chooseCity() {
        val names = Sun.cities.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("¿Dónde caminas?")
            .setSingleChoiceItems(names, store.cityIndex()) { d, which ->
                store.setCity(which)
                d.dismiss()
                changed()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun chooseTheme() {
        AlertDialog.Builder(this)
            .setTitle("Tema de la app")
            .setSingleChoiceItems(THEMES, store.theme()) { d, which ->
                d.dismiss()
                if (which != store.theme()) {
                    store.setTheme(which)
                    recreate()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun chooseBackupFolder() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
        )
        try {
            startActivityForResult(i, REQ_FOLDER)
        } catch (e: ActivityNotFoundException) {
            toast("No hay ninguna app para elegir carpetas")
        }
    }

    private fun disableAutoBackup() {
        store.autoBackupFolder()?.let { old ->
            runCatching {
                contentResolver.releasePersistableUriPermission(
                    Uri.parse(old), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        store.setAutoBackupFolder(null)
        refreshAutoBackup()
        toast("Copia automática desactivada. Las copias ya guardadas siguen en la carpeta.")
    }

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle("¿Reiniciar el viaje?")
            .setMessage(
                "El contador vuelve a 0, se borra el historial y los premios quedan sin canjear. " +
                    "Los premios que hayas creado se conservan.\n\nSi quieres poder volver atrás, guarda antes una copia.",
            )
            .setPositiveButton("Reiniciar") { _, _ ->
                store.reset()
                changed()
                toast("Viaje reiniciado. ¡A la Comarca!")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ------------------------------------------------------------------ actualizaciones

    private fun checkUpdates(manual: Boolean) {
        if (checking) return
        checking = true
        if (manual) toast("Buscando actualizaciones…")
        Thread {
            val result = runCatching { Updater.fetchLatest(this) }
            runOnUiThread {
                checking = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                val r = result.getOrNull()
                when {
                    result.isFailure -> if (manual) toast("No se pudo conectar con GitHub. ¿Tienes internet?")
                    r != null && r.versionCode > Updater.installedVersionCode(this) -> {
                        pendingRelease = r
                        updateText.text = "Hay una versión nueva: ${r.name}"
                        updateCard.visibility = View.VISIBLE
                        if (manual) startUpdate(r)
                    }
                    else -> {
                        updateCard.visibility = View.GONE
                        if (manual) toast("Ya tienes la última versión")
                    }
                }
            }
        }.start()
    }

    private fun startUpdate(r: Updater.Release) {
        if (!packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this)
                .setTitle("Falta un permiso")
                .setMessage(
                    "Para instalar actualizaciones, Android necesita que permitas a Ruta del anillo instalar apps. " +
                        "Actívalo en la pantalla que se abre, vuelve atrás y pulsa otra vez «Actualizar».",
                )
                .setPositiveButton("Abrir ajustes") { _, _ ->
                    startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                }
                .setNegativeButton("Cancelar", null)
                .show()
            return
        }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = ColorStateList.valueOf(ACCENT)
        }
        val msg = buildString {
            append("Descargando ${r.name}…")
            if (r.notes.isNotBlank()) append("\n\n").append(r.notes.trim())
        }
        val box = vBox().apply {
            setPadding(dp(20), dp(8), dp(20), dp(8))
            addView(text(msg, 14f, INK), lp(bottom = 12))
            addView(bar, LinearLayout.LayoutParams(MATCH, dp(10)))
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Actualizando")
            .setView(box)
            .setCancelable(false)
            .show()
        Thread {
            val result = runCatching { Updater.install(this, r) { pct -> runOnUiThread { bar.progress = pct } } }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                dialog.dismiss()
                result.exceptionOrNull()?.let { toast("No se pudo descargar la actualización: ${it.message}") }
            }
        }.start()
    }

    // ------------------------------------------------------------------ copia de seguridad

    private fun exportBackup() {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json")
            .putExtra(Intent.EXTRA_TITLE, "ruta-del-anillo-${LocalDate.now()}.json")
        try {
            startActivityForResult(i, REQ_EXPORT)
        } catch (e: ActivityNotFoundException) {
            toast("No hay ninguna app para guardar archivos")
        }
    }

    private fun importBackup() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        try {
            startActivityForResult(i, REQ_IMPORT)
        } catch (e: ActivityNotFoundException) {
            toast("No hay ninguna app para abrir archivos")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        when (requestCode) {
            REQ_FOLDER -> {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                val old = store.autoBackupFolder()
                try {
                    contentResolver.takePersistableUriPermission(uri, flags)
                } catch (e: SecurityException) {
                    toast("No se pudo usar esa carpeta")
                    return
                }
                if (old != null && old != uri.toString()) runCatching { contentResolver.releasePersistableUriPermission(Uri.parse(old), flags) }
                store.setAutoBackupFolder(uri.toString())
                AutoBackup.run(this)
                refreshAutoBackup()
                toast(if (store.autoBackupFailed()) "No se pudo guardar en esa carpeta" else "Copia automática activada")
            }

            REQ_EXPORT -> try {
                contentResolver.openOutputStream(uri)?.use { it.write(store.exportJson().toByteArray(Charsets.UTF_8)) }
                toast("Copia guardada")
            } catch (e: Exception) {
                toast("No se pudo guardar la copia")
            }

            REQ_IMPORT -> {
                val txt = try {
                    contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                } catch (e: Exception) {
                    null
                }
                val km = txt?.let { runCatching { store.backupTotal(it) }.getOrNull() }
                if (txt == null || km == null) {
                    toast("Ese archivo no es una copia válida")
                    return
                }
                AlertDialog.Builder(this)
                    .setTitle("¿Restaurar la copia?")
                    .setMessage("La copia tiene ${Fmt.km(km)} km. Sustituirá a tu progreso actual (${Fmt.km(store.total())} km).")
                    .setPositiveButton("Restaurar") { _, _ ->
                        store.importJson(txt)
                        changed()
                        toast("Copia restaurada")
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
            }
        }
    }

    // ------------------------------------------------------------------ piezas de interfaz

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false, serif: Boolean = false) =
        TextView(this).apply {
            text = s
            textSize = size
            setTextColor(color)
            typeface = Typeface.create(if (serif) Typeface.SERIF else Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
            setLineSpacing(0f, 1.1f)
        }

    private fun lp(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(MATCH, WRAP).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun weightLp() =
        LinearLayout.LayoutParams(0, dp(52), 1f).apply {
            marginStart = dp(3)
            marginEnd = dp(3)
        }

    private fun hRow() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun vBox() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun rounded(color: Int, stroke: Int? = null) = GradientDrawable().apply {
        cornerRadius = dp(12).toFloat()
        setColor(color)
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun card(root: LinearLayout): LinearLayout {
        val c = vBox().apply {
            background = rounded(CARD, LINE)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        root.addView(c, lp(bottom = 14))
        return c
    }

    private fun button(
        label: String,
        filled: Boolean,
        small: Boolean = false,
        danger: Boolean = false,
        onClick: () -> Unit,
    ): TextView = TextView(this).apply {
        text = label
        gravity = Gravity.CENTER
        textSize = if (small) 14f else 16f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(
            when {
                filled -> Color.WHITE
                danger -> RED
                else -> ACCENT
            },
        )
        val bg = if (filled) rounded(FILL) else rounded(CARD, if (danger) RED else LINE)
        background = RippleDrawable(ColorStateList.valueOf(0x33000000), bg, null)
        minHeight = dp(if (small) 38 else 48)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    private fun numberInput(hint: String) = EditText(this).apply {
        this.hint = hint
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        keyListener = DigitsKeyListener.getInstance("0123456789.,")
        setTextColor(INK)
        setHintTextColor(MUTED)
    }

    private fun padded(v: View) = vBox().apply {
        setPadding(dp(20), dp(8), dp(20), 0)
        addView(v)
    }
}
