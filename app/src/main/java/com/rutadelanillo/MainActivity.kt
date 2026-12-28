package com.rutadelanillo

import android.app.Activity
import android.app.AlertDialog
import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.pm.PackageManager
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
import android.widget.FrameLayout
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
        private const val REQ_HEALTH = 4
        private const val REQ_NOTIFY = 5
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

        /** Texto oscuro fijo, para encima del dorado (se lee igual en claro y en oscuro). */
        private val ON_GOLD = rgb(0x2B2419)
        private val GOLD = rgb(0xE2AE3A)

        /** Opciones para crear tu personaje. */
        private val CUSTOM_FIGURES = listOf(
            Figure.HOBBIT to "Hobbit", Figure.WIZARD to "Mago", Figure.RANGER to "Montaraz", Figure.ELF to "Elfo",
            Figure.DWARF to "Enano", Figure.WARRIOR to "Guerrero", Figure.LADY to "Dama",
        )
        private val CUSTOM_HEADS = listOf(
            Headwear.NONE to "Nada", Headwear.HOOD to "Capucha", Headwear.POINTY_HAT to "Sombrero de mago",
            Headwear.HELMET to "Casco", Headwear.FEATHER_HAT to "Sombrero con pluma",
        )
        private val CUSTOM_BEARDS = listOf(0f to "Sin barba", 0.25f to "Corta", 0.5f to "Media", 1f to "Larga")
        private val CUSTOM_PROPS = listOf(
            Prop.NONE to "Nada", Prop.STAFF to "Bastón", Prop.SWORD to "Espada", Prop.BOW to "Arco",
            Prop.AXE to "Hacha", Prop.SHIELD to "Escudo", Prop.PANS to "Cazuelas", Prop.BOOK to "Libro",
        )
        private val CUSTOM_COATS = listOf(
            rgb(0x5E6E4A) to "Verde", rgb(0x3E4A36) to "Verde oscuro", rgb(0x8A6A3A) to "Marrón", rgb(0x3F6A8A) to "Azul",
            rgb(0x3A62A8) to "Azul vivo", rgb(0x7A2E2A) to "Granate", rgb(0xA8402E) to "Rojo", rgb(0x5A3E6E) to "Morado",
            rgb(0x7D7F80) to "Gris", rgb(0xE8E6DE) to "Blanco", rgb(0x2E2E34) to "Negro",
        )
        private val CUSTOM_TRIMS = listOf(
            rgb(0x8A7A5A) to "Arena", rgb(0xC9A24A) to "Dorado", rgb(0x5E7A3A) to "Verde", rgb(0xA84A2E) to "Teja",
            rgb(0xE0B42A) to "Amarillo", rgb(0x8A8A8A) to "Plata", rgb(0x3A3A40) to "Oscuro", rgb(0xEDEBE2) to "Blanco",
        )
        private val CUSTOM_HAIR = listOf(
            rgb(0x2E2620) to "Negro", rgb(0x3A2618) to "Castaño oscuro", rgb(0x8A5A2B) to "Castaño", rgb(0xB0793A) to "Rubio oscuro",
            rgb(0xE6CF8A) to "Rubio", rgb(0x9A4A22) to "Pelirrojo", rgb(0xB9B9B4) to "Canoso", rgb(0xF2F0EA) to "Blanco",
        )
        private val THEMES = arrayOf("Como el sistema", "Claro", "Oscuro")
        private val STRIDES = arrayOf("Corta", "Normal", "Larga")

        /** Pestañas de abajo: icono y nombre. */
        private val TABS = listOf("🥾" to "Camino", "🎁" to "Premios", "🗺️" to "Ruta", "🧙" to "Personajes", "⚙️" to "Ajustes")
        const val TAB_CAMINO = 0
        const val TAB_PREMIOS = 1
        const val TAB_RUTA = 2
        const val TAB_PERSONAJES = 3
        const val TAB_AJUSTES = 4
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
    /** Hay abierto un diálogo de zona, hito o compañero: los demás esperan a que se cierre. */
    private var celebrating = false
    private lateinit var waypointText: TextView
    private lateinit var companionCard: LinearLayout
    private lateinit var companionTitle: TextView
    private lateinit var companionText: TextView
    private lateinit var nameText: TextView
    private val heroCells = mutableListOf<Pair<String?, LinearLayout>>()
    private var customPortrait: PortraitView? = null
    private var customLabel: TextView? = null
    private lateinit var mateBox: LinearLayout
    private lateinit var matePortrait: PortraitView
    private lateinit var mateTitle: TextView
    private lateinit var mateText: TextView
    private lateinit var mayVisitText: TextView
    private val pages = mutableListOf<ScrollView>()
    private val tabIcons = mutableListOf<TextView>()
    private val tabLabels = mutableListOf<TextView>()
    private var tab = TAB_CAMINO
    private lateinit var companionDaysText: TextView
    private lateinit var stepsText: TextView
    private lateinit var stepsButtons: LinearLayout
    private lateinit var strideText: TextView
    private lateinit var remindSwitch: Switch
    private lateinit var remindTimeText: TextView
    private var syncing = false
    private lateinit var updateCard: LinearLayout
    private lateinit var updateText: TextView
    private var pendingRelease: Updater.Release? = null
    private var checking = false

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            scene.invalidate()
            refreshCompanion() // por si llega o se va un compañero con la app abierta
            showNext()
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

        // Arriba las páginas (una por pestaña) y abajo la barra de pestañas.
        val frame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(PAPER)
        }
        val pagesBox = FrameLayout(this)
        frame.addView(pagesBox, LinearLayout.LayoutParams(MATCH, 0, 1f))
        val roots = TABS.indices.map { i ->
            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(28))
                tag = "page_$i"
            }
            val scroll = ScrollView(this).apply {
                clipToPadding = false
                visibility = View.GONE
                addView(root, ViewGroup.LayoutParams(MATCH, WRAP))
            }
            pagesBox.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))
            pages += scroll
            root
        }
        val tabBar = hRow().apply {
            setBackgroundColor(CARD)
            elevation = dp(8).toFloat()
        }
        frame.addView(View(this).apply { setBackgroundColor(LINE) }, LinearLayout.LayoutParams(MATCH, dp(1)))
        frame.addView(tabBar, LinearLayout.LayoutParams(MATCH, WRAP))
        setContentView(frame)
        setupWindow()
        frame.setOnApplyWindowInsetsListener { _, insets ->
            val (top, bottom) = barInsets(insets)
            pagesBox.setPadding(0, top, 0, 0)
            tabBar.setPadding(0, 0, 0, bottom)
            insets
        }

        buildTabs(tabBar)
        buildUi(roots)
        selectTab(savedInstanceState?.getInt("tab", TAB_CAMINO) ?: TAB_CAMINO)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", tab)
    }

    /** Atrás vuelve primero a la pestaña Camino; desde ahí, sale de la app. */
    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (tab != TAB_CAMINO) selectTab(TAB_CAMINO) else super.onBackPressed()
    }

    private fun buildTabs(bar: LinearLayout) {
        TABS.forEachIndexed { i, (icon, label) ->
            val item = vBox().apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(6))
                background = RippleDrawable(ColorStateList.valueOf(0x22000000), null, null)
                isClickable = true
                contentDescription = label
                setOnClickListener { selectTab(i) }
            }
            val ic = text(icon, 19f, INK).apply {
                gravity = Gravity.CENTER
                setPadding(dp(14), dp(2), dp(14), dp(2))
            }
            val lb = text(label, 11f, MUTED).apply {
                gravity = Gravity.CENTER
                maxLines = 1
            }
            item.addView(ic, LinearLayout.LayoutParams(WRAP, WRAP))
            item.addView(lb, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(2) })
            tabIcons += ic
            tabLabels += lb
            bar.addView(item, LinearLayout.LayoutParams(0, WRAP, 1f))
        }
    }

    private fun selectTab(i: Int) {
        tab = i.coerceIn(0, TABS.size - 1)
        pages.forEachIndexed { j, page -> page.visibility = if (j == tab) View.VISIBLE else View.GONE }
        tabIcons.forEachIndexed { j, ic ->
            ic.background = if (j == tab) rounded(NOTICE) else null
            ic.alpha = if (j == tab) 1f else 0.6f
        }
        tabLabels.forEachIndexed { j, lb ->
            lb.setTextColor(if (j == tab) ACCENT else MUTED)
            lb.typeface = if (j == tab) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
    }

    /** Pone un número o un punto en las pestañas que tienen algo pendiente (premios, versión nueva). */
    private fun refreshTabs(s: Snapshot) {
        val ready = s.available.size
        tabLabels[TAB_PREMIOS].text = if (ready > 0) "Premios · $ready" else "Premios"
        tabLabels[TAB_AJUSTES].text = if (pendingRelease != null) "Ajustes ●" else "Ajustes"
    }

    override fun onResume() {
        super.onResume()
        refresh()
        showNext() // zona, hito o compañero pendientes (p. ej. si llegaste desde el widget)
        handler.postDelayed(tick, 60_000L)
        Alarms.scheduleAll(this)
        if (store.stepsOn() && System.currentTimeMillis() - store.stepsSyncedAt() > 60_000L) syncSteps(manual = false)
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

    private fun buildUi(roots: List<LinearLayout>) {
        buildCamino(roots[TAB_CAMINO])
        buildPremios(roots[TAB_PREMIOS])
        buildRuta(roots[TAB_RUTA])
        buildPersonajes(roots[TAB_PERSONAJES])
        buildAjustes(roots[TAB_AJUSTES])
    }

    private fun pageTitle(root: LinearLayout, title: String, hint: String? = null) {
        root.addView(text(title, 24f, INK, bold = true, serif = true), lp(bottom = if (hint == null) 10 else 2))
        hint?.let { root.addView(text(it, 13f, MUTED), lp(bottom = 12)) }
    }

    /** Un enlace a otra pestaña («Ver la ruta ›»). */
    private fun link(label: String, toTab: Int) = text("$label  ›", 14f, ACCENT).apply {
        setPadding(0, dp(6), 0, dp(6))
        setOnClickListener { selectTab(toTab) }
    }

    private fun buildCamino(root: LinearLayout) {
        pageTitle(root, "Ruta del anillo")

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
                SceneView.State(s.zone, s.progress, Sun.at(store.city()), s.hero?.look, s.companion?.character?.look)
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

        companionCard = vBox().apply {
            background = rounded(NOTICE, GOLD)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            visibility = View.GONE
            setOnClickListener { selectTab(TAB_PERSONAJES) }
        }
        companionTitle = text("", 15f, INK, bold = true)
        companionCard.addView(companionTitle)
        companionText = text("", 14f, INK)
        companionCard.addView(companionText, lp(top = 2))
        root.addView(companionCard, lp(bottom = 10))

        zoneName = text("", 22f, INK, bold = true, serif = true)
        root.addView(zoneName)
        zoneBlurb = text("", 14f, MUTED)
        root.addView(zoneBlurb, lp(bottom = 4))
        zoneInfo = text("", 14f, INK)
        root.addView(zoneInfo, lp(bottom = 2))
        waypointText = text("", 14f, ACCENT).apply { setOnClickListener { selectTab(TAB_RUTA) } }
        root.addView(waypointText, lp(bottom = 14))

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
            lp(bottom = 12),
        )
        root.addView(link("Ver la ruta y tu diario", TAB_RUTA))
    }

    private fun buildPremios(root: LinearLayout) {
        pageTitle(root, "Premios", "Se desbloquean al avanzar por el camino. Cuando uno esté disponible, canjéalo y disfrútalo.")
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
    }

    private fun buildRuta(root: LinearLayout) {
        pageTitle(root, "Ruta", "Las 21 zonas del viaje. En la zona en la que estás se ven también sus hitos.")
        val zc = card(root)
        zc.addView(text("El camino", 18f, INK, bold = true, serif = true), lp(bottom = 6))
        routeBox = vBox()
        zc.addView(routeBox)

        val hc = card(root)
        hc.addView(text("Tu diario", 18f, INK, bold = true, serif = true))
        hc.addView(text("Tus últimas entradas. 👣 = sumadas desde tus pasos.", 12f, MUTED), lp(bottom = 6))
        historyBox = vBox()
        hc.addView(historyBox)
    }

    private fun buildPersonajes(root: LinearLayout) {
        pageTitle(root, "Personajes")

        val me = card(root)
        me.addView(text("Tú", 18f, INK, bold = true, serif = true))
        nameText = text("", 15f, ACCENT).apply {
            setPadding(0, dp(10), 0, dp(4))
            setOnClickListener { askName() }
        }
        me.addView(nameText)
        me.addView(text("Los compañeros y los avisos te llamarán así.", 12f, MUTED), lp(bottom = 12))
        me.addView(text("¿Quién eres?", 15f, INK, bold = true))
        me.addView(text("Así te verás en el paisaje de la app y del widget. Tu personaje nunca te visitará como compañero.", 12f, MUTED), lp(bottom = 8))

        // Cuadrícula de retratos: el caminante, todos los personajes y, al final, el tuyo propio.
        val mine = Companions.custom(store.customLook() ?: Companions.DEFAULT_LOOK, store.playerName())
        val options: List<Character?> = listOf<Character?>(null) + Companions.all + mine
        heroCells.clear()
        for (chunk in options.chunked(3)) {
            val row = hRow().apply { gravity = Gravity.TOP }
            for (c in chunk) {
                val cell = vBox().apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(4), dp(4), dp(4), dp(6))
                    isClickable = true
                    contentDescription = when {
                        c?.id == Companions.CUSTOM_ID -> if (store.customLook() == null) "Crear tu personaje" else "Tu personaje. Toca para cambiarlo"
                        else -> c?.name ?: "Caminante encapuchado"
                    }
                    setOnClickListener { if (c?.id == Companions.CUSTOM_ID) editCustomLook() else setHero(c) }
                }
                val pic = PortraitView(this).apply {
                    look = c?.look
                    if (c?.id == Companions.CUSTOM_ID) customPortrait = this
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(10).toFloat())
                        }
                    }
                    clipToOutline = true
                }
                cell.addView(pic, LinearLayout.LayoutParams(MATCH, dp(104)))
                cell.addView(
                    text(
                        when {
                            c?.id == Companions.CUSTOM_ID -> if (store.customLook() == null) "✏️ Crear el mío" else "⭐ El mío"
                            else -> c?.let { "${it.emoji} ${it.name}" } ?: "🧥 Caminante"
                        },
                        12f, INK, bold = true,
                    ).apply {
                        gravity = Gravity.CENTER
                        maxLines = 2
                        if (c?.id == Companions.CUSTOM_ID) customLabel = this
                    },
                    lp(top = 4),
                )
                heroCells += (c?.id to cell)
                row.addView(cell, LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                    marginStart = dp(3)
                    marginEnd = dp(3)
                })
            }
            repeat(3 - chunk.size) {
                row.addView(View(this), LinearLayout.LayoutParams(0, 0, 1f).apply {
                    marginStart = dp(3)
                    marginEnd = dp(3)
                })
            }
            me.addView(row, lp(bottom = 4))
        }

        val mc = card(root)
        mc.addView(text("Compañeros de viaje", 18f, INK, bold = true, serif = true))
        mc.addView(
            text(
                "De vez en cuando alguien se une a tu camino durante 24 horas. Camina a tu lado en el paisaje y sus " +
                    "frases salen en la app y en el widget (cambian cada 4 horas; de 23:00 a 9:00 descansa).",
                12f, MUTED,
            ),
            lp(top = 4, bottom = 10),
        )
        mateBox = hRow().apply {
            background = rounded(NOTICE, GOLD)
            setPadding(dp(10), dp(10), dp(12), dp(10))
        }
        matePortrait = PortraitView(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(10).toFloat())
                }
            }
            clipToOutline = true
        }
        mateBox.addView(matePortrait, LinearLayout.LayoutParams(dp(76), dp(92)))
        val mateCol = vBox()
        mateTitle = text("", 15f, INK, bold = true)
        mateCol.addView(mateTitle)
        mateText = text("", 14f, INK)
        mateCol.addView(mateText, lp(top = 2))
        mateBox.addView(mateCol, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginStart = dp(12) })
        mc.addView(mateBox, lp(bottom = 10))
        companionDaysText = text("", 15f, ACCENT).apply {
            setPadding(0, dp(8), 0, dp(4))
            setOnClickListener { chooseCompanionDays() }
        }
        mc.addView(companionDaysText)
        mayVisitText = text("", 12f, MUTED)
        mc.addView(mayVisitText, lp(top = 4))
    }

    private fun buildAjustes(root: LinearLayout) {
        pageTitle(root, "Ajustes")

        val uc = card(root)
        uc.addView(text("Actualizaciones", 18f, INK, bold = true, serif = true))
        uc.addView(text("Versión instalada: ${Updater.installedVersionName(this)}", 14f, MUTED), lp(top = 4, bottom = 8))
        uc.addView(button("Buscar actualizaciones", filled = false) { checkUpdates(manual = true) })

        val wc = card(root)
        wc.addView(text("Pasos", 18f, INK, bold = true, serif = true))
        stepsText = text("", 13f, MUTED)
        wc.addView(stepsText, lp(top = 4, bottom = 8))
        stepsButtons = hRow()
        wc.addView(stepsButtons)
        strideText = text("", 15f, ACCENT).apply {
            setPadding(0, dp(12), 0, dp(4))
            setOnClickListener { chooseStride() }
        }
        wc.addView(strideText)

        val ac = card(root)
        ac.addView(text("Avisos", 18f, INK, bold = true, serif = true))
        remindSwitch = Switch(this).apply {
            text = "Avisos amables"
            textSize = 15f
            setTextColor(INK)
            typeface = Typeface.DEFAULT_BOLD
            setOnCheckedChangeListener { _, checked -> if (checked != store.remindersOn()) setReminders(checked) }
        }
        ac.addView(remindSwitch, lp(top = 8))
        ac.addView(
            text(
                "Si llevas 2 días sin caminar, te escribe un mensaje del camino (y otra vez a los 4 y a los 7 días; " +
                    "después, una vez por semana). También te avisa cuando llega un compañero.",
                12f, MUTED,
            ),
        )
        remindTimeText = text("", 15f, ACCENT).apply {
            setPadding(0, dp(10), 0, dp(4))
            setOnClickListener { chooseRemindTime() }
        }
        ac.addView(remindTimeText)

        val sc = card(root)
        sc.addView(text("Aspecto", 18f, INK, bold = true, serif = true))
        cityText = text("", 15f, ACCENT).apply {
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { chooseCity() }
        }
        sc.addView(cityText)
        themeText = text("", 15f, ACCENT).apply {
            setPadding(0, 0, 0, dp(4))
            setOnClickListener { chooseTheme() }
        }
        sc.addView(themeText)

        val bc = card(root)
        bc.addView(text("Copia de seguridad", 18f, INK, bold = true, serif = true))
        bc.addView(text("Copia automática", 15f, INK, bold = true), lp(top = 10))
        autoText = text("", 13f, MUTED)
        bc.addView(autoText, lp(top = 2, bottom = 8))
        autoButtons = hRow()
        bc.addView(autoButtons, lp(bottom = 14))
        bc.addView(text("Copia a mano", 15f, INK, bold = true))
        bc.addView(button("Guardar copia de seguridad", filled = false) { exportBackup() }, lp(top = 8))
        bc.addView(button("Restaurar una copia", filled = false) { importBackup() }, lp(top = 8))

        val dc = card(root)
        dc.addView(text("Empezar de nuevo", 18f, INK, bold = true, serif = true))
        dc.addView(text("Vuelve a la Comarca con el contador a 0. Tus premios se conservan.", 12f, MUTED), lp(top = 4, bottom = 8))
        dc.addView(button("Reiniciar el viaje", filled = false, danger = true) { confirmReset() })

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
        val wp = s.waypointLine()
        waypointText.text = wp
        waypointText.visibility = if (wp.isEmpty()) View.GONE else View.VISIBLE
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
        refreshCompanion(s)
        nameText.text = "Tu nombre: ${s.playerName ?: "sin poner"}  ›"
        for ((id, cell) in heroCells) {
            val mine = id == s.hero?.id
            cell.background = if (mine) rounded(NOTICE, GOLD) else rounded(CARD, LINE)
            cell.alpha = 1f
        }
        val cd = store.companionDays()
        val may = Companions.companionsFor(s.total, s.hero)
        mayVisitText.text = if (cd == 0) {
            "Los compañeros están desactivados."
        } else {
            "En este tramo del viaje pueden visitarte: ${may.joinToString(", ") { it.name }}."
        }
        refreshTabs(s)
        companionDaysText.text = "Compañeros: ${if (cd == 0) "nunca" else "cada $cd días, más o menos"}  ›"
        refreshSteps()
        remindSwitch.isChecked = store.remindersOn()
        val m = store.remindAt()
        remindTimeText.text = "Hora del aviso: ${"%02d:%02d".format(m / 60, m % 60)}  ›"
        remindTimeText.visibility = if (store.remindersOn()) View.VISIBLE else View.GONE
    }

    private fun refreshCompanion(s: Snapshot = store.snapshot()) {
        val v = s.companion
        refreshMate(s)
        if (v == null) {
            companionCard.visibility = View.GONE
            return
        }
        companionCard.visibility = View.VISIBLE
        val now = System.currentTimeMillis()
        val h = v.hoursLeft(now)
        companionTitle.text = "${v.character.emoji} ${v.character.name} camina contigo"
        val says = if (v.asleep(now)) "💤 Descansa junto al fuego hasta las ${Companions.WAKE_HOUR}:00." else "«${v.line(now, s.playerName, s.moment)}»"
        companionText.text = "$says\nSe marcha en ${if (h <= 1) "menos de una hora" else "$h horas"}."
    }

    /** El compañero de hoy en la pestaña Personajes. */
    private fun refreshMate(s: Snapshot) {
        val v = s.companion
        val now = System.currentTimeMillis()
        if (v == null) {
            matePortrait.visibility = View.GONE
            mateTitle.text = "Hoy caminas sin compañía"
            mateText.text = when {
                store.companionDays() == 0 -> "Los compañeros están desactivados."
                else -> "Alguien se unirá a tu camino dentro de poco. Sigue andando."
            }
            return
        }
        matePortrait.visibility = View.VISIBLE
        matePortrait.look = v.character.look
        val h = v.hoursLeft(now)
        mateTitle.text = "${v.character.emoji} ${v.character.name} camina contigo"
        val says = if (v.asleep(now)) "💤 Ahora descansa junto al fuego." else "«${v.line(now, s.playerName, s.moment)}»"
        mateText.text = "$says\nSe marcha en ${if (h <= 1) "menos de una hora" else "$h horas"}."
    }

    private fun refreshSteps() {
        stepsButtons.removeAllViews()
        if (!store.stepsOn()) {
            stepsText.text = "Si tu móvil cuenta los pasos (Google Fit, Samsung Health, Fitbit…), la app puede " +
                "sumarlos sola a través de Health Connect. Se cuentan desde el día en que lo actives."
            stepsButtons.addView(button("Contar mis pasos", filled = false) { enableSteps() }, LinearLayout.LayoutParams(0, WRAP, 1f))
            strideText.visibility = View.GONE
            return
        }
        val at = store.stepsSyncedAt()
        stepsText.text = buildString {
            append("Activado. ")
            append(if (at > 0) "Última lectura: ${Fmt.date(at)}. " else "Aún no se han leído. ")
            append("Se leen al abrir la app y, si Android lo permite, también a medianoche y antes del aviso. ")
            append("Apunta a mano solo lo que el móvil no haya contado.")
        }
        stepsButtons.addView(button("Leer ahora", filled = false, small = true) { syncSteps(manual = true) }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { marginEnd = dp(6) })
        stepsButtons.addView(button("Desactivar", filled = false, small = true, danger = true) { disableSteps() }, LinearLayout.LayoutParams(0, WRAP, 1f))
        strideText.visibility = View.VISIBLE
        strideText.text = "Zancada: ${STRIDES[store.stride()].lowercase()} (${Fmt.km(store.stepsPerKm().toDouble())} pasos por km)  ›"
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
            if (current) {
                for (wp in Route.waypointsOf(z.index)) {
                    val done = s.total >= wp.km
                    val wr = hRow().apply { setPadding(dp(26), dp(2), 0, dp(2)) }
                    wr.addView(text(if (done) "✓" else "📍", 12f, if (done) INK else MUTED), LinearLayout.LayoutParams(dp(24), WRAP))
                    wr.addView(text(wp.name, 13f, if (done) INK else MUTED), LinearLayout.LayoutParams(0, WRAP, 1f))
                    wr.addView(text("${Fmt.km(wp.km)} km", 12f, MUTED))
                    routeBox.addView(wr)
                }
            }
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
            row.addView(text("+${Fmt.km(e.km)} km${if (e.steps) "  👣" else ""}", 15f, INK, bold = true), LinearLayout.LayoutParams(0, WRAP, 1f))
            row.addView(text(if (e.dated) Fmt.day(e.t) else Fmt.date(e.t), 13f, MUTED))
            historyBox.addView(row)
        }
    }

    // ------------------------------------------------------------------ acciones

    /** Suma km; [day] (días desde 1970) para apuntarlos en un día pasado. */
    private fun addKm(km: Double, day: Long? = null) {
        val warn = store.stepsWarnPending()
        val r = store.add(km, day = day)
        if (warn) store.markStepsWarned()
        changed()
        val whenTxt = if (day != null && day < LocalDate.now().toEpochDay()) " el ${dayLabel(LocalDate.ofEpochDay(day))}" else ""
        afterAdd(
            r, "+${Fmt.km(km)} km$whenTxt · llevas ${Fmt.km(r.total)} km",
            note = if (warn) "👣 Ojo: ya sumas tus pasos. Si el móvil ha contado este paseo, se sumará dos veces. Los botones sirven para lo que no cuente el móvil, por ejemplo si saliste sin él." else null,
        )
    }

    /**
     * Lo que se enseña tras sumar: la zona o el hito nuevos, los premios, la bienvenida o un aviso
     * breve. [note]: un aviso más que añadir al final.
     */
    private fun afterAdd(r: AddResult, short: String, note: String? = null) {
        val extra = buildList {
            if (r.welcomeBack) add("👋 ¡Qué bien verte de nuevo en el camino${withName()}! Volver también es avanzar.")
            r.unlocked.forEach { add("🎁 Premio desbloqueado: ${it.name}") }
            note?.let { add(it) }
        }
        when {
            store.pendingCelebration() != null || store.pendingWaypoint() != null -> showNext(extra)
            extra.isNotEmpty() -> {
                celebrating = true
                AlertDialog.Builder(this)
                    .setTitle("¡Bien hecho${withName()}!")
                    .setMessage((listOf(short) + extra).joinToString("\n\n"))
                    .setPositiveButton("Seguir", null)
                    .setOnDismissListener { celebrating = false; showNext() }
                    .show()
            }
            else -> toast(short)
        }
    }

    /**
     * Enseña lo siguiente que haya pendiente, de uno en uno: zona nueva, hito o compañero recién
     * llegado. Cada diálogo, al cerrarse, vuelve a llamar aquí.
     */
    private fun showNext(extra: List<String> = emptyList()) {
        if (celebrating || isFinishing) return
        val zone = store.pendingCelebration()
        val wp = store.pendingWaypoint()
        if (zone != null) {
            store.clearWaypoint()
            showCelebration(zone, extra + listOfNotNull(wp?.let { "📍 Por el camino: ${it.name}" }))
            return
        }
        if (wp != null) {
            showWaypoint(wp, extra)
            return
        }
        val v = store.snapshot().companion
        if (v != null && !v.seen) showCompanion(v)
    }

    /** Un paisaje pequeño para los diálogos. */
    private fun picture(zone: Zone, progress: Float, companion: Look? = null): SceneView = SceneView(this).apply {
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, dp(14).toFloat())
            }
        }
        clipToOutline = true
        val sun = Sun.at(store.city())
        val hero = store.hero()?.look
        source = { SceneView.State(zone, progress, sun, hero, companion) }
    }

    private fun showWaypoint(wp: Waypoint, extra: List<String>) {
        celebrating = true
        store.clearWaypoint()
        val zi = Route.zoneIndexFor(wp.km)
        val zone = Route.zones[zi]
        val progress = ((wp.km - zone.startKm) / (Route.endKm(zi) - zone.startKm)).toFloat()
        val box = vBox().apply {
            setPadding(dp(20), dp(20), dp(20), dp(4))
            addView(picture(zone, progress, store.snapshot().companion?.character?.look), lp(bottom = 16))
            addView(text("📍 Hito en ${zone.name}", 13f, ACCENT, bold = true))
            addView(text(wp.name, 22f, INK, bold = true, serif = true), lp(top = 2, bottom = 6))
            addView(text(wp.blurb, 15f, MUTED))
            val next = Route.nextWaypoint(wp.km)
            val line = if (next != null) {
                "Siguiente hito: ${next.name}, a ${Fmt.km(next.km - wp.km)} km."
            } else {
                Route.zones.getOrNull(zi + 1)?.let { "Siguiente zona: ${it.name}, a ${Fmt.km(it.startKm - wp.km)} km." }
            }
            line?.let { addView(text(it, 14f, INK), lp(top = 12)) }
            extra.forEach { addView(text(it, 15f, INK, bold = true), lp(top = 10)) }
        }
        AlertDialog.Builder(this)
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Seguir el camino", null)
            .setOnDismissListener { celebrating = false; showNext() }
            .show()
    }

    private fun showCompanion(v: Visit) {
        celebrating = true
        store.markCompanionSeen()
        val s = store.snapshot()
        val c = v.character
        val box = vBox().apply {
            setPadding(dp(20), dp(20), dp(20), dp(4))
            addView(picture(s.zone, s.progress, c.look), lp(bottom = 16))
            addView(text("✨ Se une a tu camino", 13f, ACCENT, bold = true))
            addView(text("${c.emoji} ${c.name}", 24f, INK, bold = true, serif = true), lp(top = 2, bottom = 6))
            addView(text(c.intro, 15f, MUTED))
            val now = System.currentTimeMillis()
            if (!v.asleep(now)) addView(text("«${v.line(now, store.playerName(), s.moment)}»", 15f, INK), lp(top = 12))
            addView(text("Estará contigo 24 horas. ¡Aprovecha para caminar juntos!", 14f, INK, bold = true), lp(top = 12))
        }
        AlertDialog.Builder(this)
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("¡Vamos!", null)
            .setOnDismissListener { celebrating = false; showNext() }
            .show()
    }

    /** La pantalla especial al entrar en una zona nueva (o al terminar el viaje). */
    private fun showCelebration(idx: Int, extra: List<String>) {
        if (celebrating) return
        celebrating = true
        store.clearCelebration()
        val finished = idx >= Route.zones.size
        val zone = Route.zones[idx.coerceAtMost(Route.zones.size - 1)]
        val pic = picture(zone, if (finished) 1f else 0.04f, store.snapshot().companion?.character?.look)
        val box = vBox().apply {
            setPadding(dp(20), dp(20), dp(20), dp(4))
            addView(pic, lp(bottom = 16))
            addView(
                text(if (finished) "Fin del viaje · ${Fmt.km(Route.TOTAL_KM)} km" else "✨ Zona ${idx + 1} de ${Route.zones.size}", 13f, ACCENT, bold = true),
            )
            addView(text(if (finished) "¡Has llegado al Monte del Destino!" else zone.name, 24f, INK, bold = true, serif = true), lp(top = 2, bottom = 6))
            addView(
                text(
                    if (finished) "Cada paso ha contado${withName()}. El viaje ha terminado: date el gran premio que te has ganado."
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
            .setOnDismissListener { celebrating = false; showNext() }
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

    /** «, Juanjo» si has puesto nombre; nada si no. */
    private fun withName(): String = store.playerName()?.let { ", $it" } ?: ""

    private fun askName() {
        val input = EditText(this).apply {
            hint = "Cómo quieres que te llamen"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_VARIATION_PERSON_NAME
            filters = arrayOf(android.text.InputFilter.LengthFilter(Store.MAX_NAME))
            setText(store.playerName() ?: "")
            setSelection(text.length)
            setTextColor(INK)
            setHintTextColor(MUTED)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Tu nombre")
            .setView(padded(input))
            .setPositiveButton("Guardar") { _, _ ->
                store.setPlayerName(input.text.toString())
                changed()
                toast(store.playerName()?.let { "¡Hola, $it! Ya sé cómo llamarte." } ?: "Nombre quitado")
            }
            .setNegativeButton("Cancelar", null)
            .apply {
                if (store.playerName() != null) {
                    setNeutralButton("Quitar") { _, _ ->
                        store.setPlayerName(null)
                        changed()
                    }
                }
            }
            .create()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        dialog.show()
        input.requestFocus()
    }

    private fun setHero(c: Character?) {
        if (c?.id == store.hero()?.id) return
        val mate = store.snapshot().companion?.character
        store.setHero(c?.id)
        changed()
        Alarms.scheduleCompanion(this)
        val bye = if (c != null && mate != null && mate.person == c.person) " ${mate.name} ya no te acompaña: ahora eres tú." else ""
        toast((if (c == null) "Vuelves a ser el caminante encapuchado." else "Ahora caminas como ${c.name}.") + bye)
    }

    /**
     * Crea o cambia tu personaje propio: silueta, colores, cabeza, barba, objeto y pelo, con una
     * vista previa que se actualiza al momento. Al guardar, pasas a caminar con él.
     */
    private fun editCustomLook() {
        val start = store.customLook() ?: Companions.DEFAULT_LOOK
        var figure = start.figure
        var coat = start.coat
        var trim = start.trim
        var hair = start.hair
        var head = start.head
        var beard = start.beard
        var prop = start.prop
        var longHair = start.longHair
        fun look() = Look(figure, coat, hair = hair, head = head, beard = beard, beardColor = hair, prop = prop, longHair = longHair, trim = trim)

        val preview = PortraitView(this).apply {
            look = look()
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(14).toFloat())
                }
            }
            clipToOutline = true
        }
        val box = vBox().apply { setPadding(dp(20), dp(16), dp(20), dp(4)) }
        box.addView(text("Tu personaje", 22f, INK, bold = true, serif = true), lp(bottom = 4))
        box.addView(text("Así caminarás en el paisaje de la app y del widget.", 13f, MUTED), lp(bottom = 10))
        box.addView(preview, LinearLayout.LayoutParams(MATCH, dp(170)).apply { bottomMargin = dp(8) })
        fun refresh() { preview.look = look() }

        choiceRow(box, "Silueta", CUSTOM_FIGURES.map { it.second }, CUSTOM_FIGURES.indexOfFirst { it.first == figure }) {
            figure = CUSTOM_FIGURES[it].first
            refresh()
        }
        colorRow(box, "Ropa", CUSTOM_COATS, coat) { coat = it; refresh() }
        colorRow(box, "Detalles (chaleco, cinturón)", CUSTOM_TRIMS, trim) { trim = it; refresh() }
        colorRow(box, "Pelo y barba", CUSTOM_HAIR, hair) { hair = it; refresh() }
        choiceRow(box, "Pelo", listOf("Corto", "Largo"), if (longHair) 1 else 0) { longHair = it == 1; refresh() }
        choiceRow(box, "Cabeza", CUSTOM_HEADS.map { it.second }, CUSTOM_HEADS.indexOfFirst { it.first == head }) {
            head = CUSTOM_HEADS[it].first
            refresh()
        }
        choiceRow(box, "Barba", CUSTOM_BEARDS.map { it.second }, CUSTOM_BEARDS.indexOfFirst { it.first == beard }.coerceAtLeast(0)) {
            beard = CUSTOM_BEARDS[it].first
            refresh()
        }
        choiceRow(box, "Lleva", CUSTOM_PROPS.map { it.second }, CUSTOM_PROPS.indexOfFirst { it.first == prop }) {
            prop = CUSTOM_PROPS[it].first
            refresh()
        }

        AlertDialog.Builder(this)
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Usar este personaje") { _, _ ->
                val wasMine = store.hero()?.id == Companions.CUSTOM_ID
                store.setCustomLook(look())
                store.setHero(Companions.CUSTOM_ID)
                customPortrait?.look = look()
                customLabel?.text = "⭐ El mío"
                changed()
                Alarms.scheduleCompanion(this)
                toast(if (wasMine) "Personaje guardado." else "Ahora caminas con tu propio personaje.")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Una fila de opciones de texto que se pueden deslizar; [onPick] recibe la elegida. */
    private fun choiceRow(box: LinearLayout, title: String, labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
        box.addView(text(title, 13f, MUTED, bold = true), lp(top = 8, bottom = 4))
        val row = hRow()
        val chips = labels.mapIndexed { i, label ->
            text(label, 14f, INK, bold = i == selected).apply {
                setPadding(dp(12), dp(7), dp(12), dp(7))
                isClickable = true
                isFocusable = true
            }
        }
        fun mark(sel: Int) = chips.forEachIndexed { i, chip ->
            chip.background = if (i == sel) rounded(NOTICE, GOLD) else rounded(CARD, LINE)
            chip.typeface = if (i == sel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            chip.isSelected = i == sel
        }
        chips.forEachIndexed { i, chip ->
            chip.setOnClickListener { mark(i); onPick(i) }
            row.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply { marginEnd = dp(6) })
        }
        mark(selected)
        box.addView(android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        })
    }

    /** Una fila de colores redondos; [onPick] recibe el elegido. */
    private fun colorRow(box: LinearLayout, title: String, colors: List<Pair<Int, String>>, selected: Int, onPick: (Int) -> Unit) {
        box.addView(text(title, 13f, MUTED, bold = true), lp(top = 8, bottom = 4))
        val row = hRow()
        val dots = colors.map { (color, name) ->
            View(this).apply {
                contentDescription = name
                isClickable = true
                isFocusable = true
                tag = color
            }
        }
        fun mark(sel: Int) = dots.forEach { d ->
            val color = d.tag as Int
            d.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                if (color == sel) setStroke(dp(3), INK) else setStroke(dp(1), LINE)
            }
            d.isSelected = color == sel
        }
        dots.forEach { d ->
            d.setOnClickListener { mark(d.tag as Int); onPick(d.tag as Int) }
            row.addView(d, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(8) })
        }
        mark(selected)
        box.addView(android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        })
    }

    private fun chooseCompanionDays() {
        val opts = Store.COMPANION_DAYS
        val names = opts.map { if (it == 0) "Nunca" else "Cada $it días, más o menos" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("¿Cada cuánto llega un compañero?")
            .setSingleChoiceItems(names, opts.indexOf(store.companionDays()).coerceAtLeast(0)) { d, which ->
                d.dismiss()
                store.setCompanionDays(opts[which])
                changed()
                Alarms.scheduleCompanion(this)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun chooseStride() {
        val names = STRIDES.mapIndexed { i, n -> "$n · ${Fmt.km(Store.STEPS_PER_KM[i].toDouble())} pasos por km" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tu zancada")
            .setSingleChoiceItems(names, store.stride()) { d, which ->
                d.dismiss()
                store.setStride(which)
                refreshSteps()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun chooseRemindTime() {
        val m = store.remindAt()
        TimePickerDialog(this, { _, h, min ->
            store.setRemindAt(h * 60 + min)
            Alarms.scheduleReminder(this)
            refresh()
        }, m / 60, m % 60, true).show()
    }

    // ------------------------------------------------------------------ avisos

    private fun setReminders(on: Boolean) {
        if (on && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            remindSwitch.isChecked = false // se marca si llega el permiso
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFY)
            return
        }
        store.setRemindersOn(on)
        Alarms.scheduleReminder(this)
        refresh()
        if (on) toast("Te avisaré si llevas un par de días sin caminar")
    }

    // ------------------------------------------------------------------ pasos

    private fun enableSteps() {
        when (Steps.status(this)) {
            Steps.Status.UNSUPPORTED -> toast("Este teléfono no tiene Health Connect")
            Steps.Status.NEEDS_INSTALL, Steps.Status.NEEDS_UPDATE -> AlertDialog.Builder(this)
                .setTitle("Falta Health Connect")
                .setMessage(
                    "Para contar tus pasos hace falta la app Health Connect de Google (gratuita), y otra que cuente " +
                        "los pasos y los guarde en ella, como Google Fit, Samsung Health o Fitbit.",
                )
                .setPositiveButton("Abrir la tienda") { _, _ ->
                    try {
                        startActivity(Steps.storeIntent())
                    } catch (e: ActivityNotFoundException) {
                        toast("No hay tienda de apps en este teléfono")
                    }
                }
                .setNegativeButton("Cancelar", null)
                .show()
            Steps.Status.READY -> {
                val perms = Steps.permissions(this)
                try {
                    if (Build.VERSION.SDK_INT >= 34) {
                        requestPermissions(perms.toTypedArray(), REQ_HEALTH)
                    } else {
                        startActivityForResult(Steps.legacyContract.createIntent(this, perms), REQ_HEALTH)
                    }
                } catch (e: ActivityNotFoundException) {
                    toast("No se pudo abrir Health Connect")
                }
            }
        }
    }

    private fun onHealthPermissions(granted: Set<String>) {
        if (Steps.READ !in granted) {
            AlertDialog.Builder(this)
                .setTitle("Sin permiso para los pasos")
                .setMessage("Sin ese permiso no puedo leer tus pasos. Si cambias de idea, vuelve a pulsar «Contar mis pasos» o dale permiso a Ruta del anillo desde la app Health Connect.")
                .setPositiveButton("Entendido", null)
                .show()
            return
        }
        store.setStepsOn(true)
        Alarms.scheduleSteps(this)
        refreshSteps()
        toast("¡Hecho! Desde hoy tus pasos suman kilómetros")
        syncSteps(manual = true)
    }

    private fun disableSteps() {
        store.setStepsOn(false)
        Alarms.scheduleSteps(this)
        refreshSteps()
        toast("Ya no se suman los pasos. Los km que sumaron se quedan.")
    }

    /** Lee los pasos en otro hilo y enseña lo que se haya sumado. */
    private fun syncSteps(manual: Boolean) {
        if (syncing) return
        syncing = true
        val app = applicationContext
        Thread {
            val result = Steps.sync(app, background = false)
            runOnUiThread {
                syncing = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                val r = result.getOrNull()
                when {
                    result.isFailure -> {
                        refreshSteps()
                        if (manual) toast("No se pudieron leer los pasos: ${result.exceptionOrNull()?.message ?: "error de Health Connect"}")
                    }
                    r == null -> {
                        refreshSteps()
                        if (manual) toast("No hay pasos nuevos que sumar")
                    }
                    else -> {
                        changed()
                        afterAdd(r, "👣 +${Fmt.km(r.km)} km de tus pasos · llevas ${Fmt.km(r.total)} km")
                    }
                }
            }
        }.start()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val granted = permissions.filterIndexed { i, _ -> grantResults.getOrNull(i) == PackageManager.PERMISSION_GRANTED }.toSet()
        when (requestCode) {
            REQ_HEALTH -> onHealthPermissions(granted)
            REQ_NOTIFY -> if (Manifest.permission.POST_NOTIFICATIONS in granted) {
                setReminders(true)
            } else {
                toast("Sin permiso para notificaciones no puedo avisarte")
                refresh()
            }
        }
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
                        refreshTabs(store.snapshot())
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
        if (requestCode == REQ_HEALTH) {
            onHealthPermissions(runCatching { Steps.legacyContract.parseResult(resultCode, data) }.getOrDefault(emptySet()))
            return
        }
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
