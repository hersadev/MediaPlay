package com.rutadelanillo

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.random.Random
import java.time.LocalDateTime
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StoreTest {
    private lateinit var ctx: Context
    private lateinit var store: Store

    @Before
    fun setUp() {
        ctx = RuntimeEnvironment.getApplication()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().commit()
        store = Store(ctx)
    }

    @Test
    fun sumaSinErroresDeRedondeo() {
        repeat(10) { store.add(0.1) }
        assertEquals(1.0, store.total(), 0.0)
    }

    @Test
    fun desbloqueaPremioYZonaAlCruzarUmbral() {
        store.add(29.0)
        val r1 = store.add(2.0)
        assertEquals(listOf(30.0), r1.unlocked.map { it.km })
        assertNull(r1.newZone)

        val r2 = store.add(50.0) // 81 km: entra en el Bosque Viejo y pasa el premio de 80
        assertEquals("El Bosque Viejo", r2.newZone?.name)
        assertEquals(listOf(80.0), r2.unlocked.map { it.km })
        assertTrue(store.snapshot().newZoneToday)
    }

    @Test
    fun deshacerQuitaLaUltimaEntradaYElAvisoDeZona() {
        assertNull(store.undo())
        store.add(70.0)
        store.add(15.0)
        assertTrue(store.snapshot().newZoneToday)
        assertEquals(15.0, store.undo()!!.km, 0.0)
        assertEquals(70.0, store.total(), 0.0)
        assertFalse(store.snapshot().newZoneToday)
    }

    @Test
    fun elWidgetSoloDeshaceLoDeHoy() {
        val now = System.currentTimeMillis()
        val today = epochDay(now)
        store.add(4.0, now - 86_400_000L) // ayer
        assertNull(store.undo(onlyToday = true, now = now))
        assertEquals(4.0, store.total(), 0.0)

        store.add(1.0, now)
        store.add(2.0, now, day = today - 3) // apuntado hoy, pero para hace tres días
        assertEquals(1.0, store.undo(onlyToday = true, now = now)!!.km, 0.0)
        assertNull(store.undo(onlyToday = true, now = now))
        assertEquals(6.0, store.total(), 0.0)
    }

    @Test
    fun premioCanjeadoSigueCanjeadoAunqueDeshagas() {
        store.add(35.0)
        val first = store.rewards().first()
        store.redeem(first.id)
        store.undo()
        val s = store.snapshot()
        assertTrue(s.rewards.first().redeemed)
        assertTrue(s.available.isEmpty())
    }

    @Test
    fun ritmoYLlegadaEstimada() {
        assertNull(store.snapshot().rate)
        val now = System.currentTimeMillis()
        store.add(30.0, now - 2 * 86_400_000L) // tercer día de camino
        val s = store.snapshot(now)
        assertEquals(10.0, s.rate!!, 1e-9)
        assertEquals(5.0, s.etaDays!!, 1e-9) // faltan 50 km hasta el Bosque Viejo
    }

    @Test
    fun losPrimerosDiasNoCalculaLaLlegada() {
        val now = System.currentTimeMillis()
        store.add(10.0, now)
        val s = store.snapshot(now)
        assertEquals(10.0, s.rate!!, 1e-9)
        assertNull(s.etaDays)
        assertEquals("Cuando lleves 3 días de camino calcularé cuándo llegarás a El Bosque Viejo.", s.etaLine())
        assertTrue(store.snapshot(now + 2 * 86_400_000L).etaDays != null)
    }

    @Test
    fun apuntarKmEnUnDiaPasado() {
        val now = System.currentTimeMillis()
        val today = epochDay(now)
        store.add(5.0, now, day = today - 1)
        val e = store.lastEntry()!!
        assertTrue(e.dated)
        assertEquals(today - 1, epochDay(e.t))
        var s = store.snapshot(now)
        assertEquals("", s.todayLine()) // no cuenta como de hoy
        assertEquals(1L, s.daysSinceLast)
        assertEquals(2L, s.daysOnRoad) // empezó ayer

        store.add(1.0, now, day = today) // hoy: entrada normal
        assertFalse(store.lastEntry()!!.dated)
        s = store.snapshot(now)
        assertEquals("Hoy +1 km", s.todayLine())
        assertEquals(0L, s.daysSinceLast)
        assertEquals(6.0, s.total, 0.0)

        // Apuntar algo aún más antiguo no cambia «la última vez que caminaste».
        store.add(2.0, now, day = today - 5)
        assertEquals(0L, store.snapshot(now).daysSinceLast)
        assertEquals(6L, store.snapshot(now).daysOnRoad)
        assertEquals(2.0, store.undo()!!.km, 0.0) // deshacer quita lo último que se apuntó
    }

    @Test
    fun ritmoUsaSoloLosUltimos14Dias() {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        store.add(100.0, now - 30 * day) // fuera de la ventana
        store.add(28.0, now)
        val s = store.snapshot(now)
        assertEquals(2.0, s.rate!!, 1e-9)
    }

    @Test
    fun sinRitmoNoHayLlegada() {
        val now = System.currentTimeMillis()
        store.add(5.0, now - 20 * 86_400_000L)
        val s = store.snapshot(now)
        assertEquals(0.0, s.rate!!, 0.0)
        assertNull(s.etaDays)
    }

    @Test
    fun widgetEsperaConCarinoTrasDosDiasSinCaminar() {
        store.setCompanionDays(0)
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        assertEquals("", store.snapshot(now).widgetNotice()) // sin datos: no dice nada

        store.add(3.0, now - day)
        val s1 = store.snapshot(now)
        assertFalse(s1.inactive)
        assertEquals("", s1.widgetNotice())

        val s2 = store.snapshot(now + day)
        assertTrue(s2.inactive)
        assertEquals("Tu caminante te espera en La Comarca", s2.widgetNotice())
        assertFalse(s2.widgetNotice().contains("sin caminar")) // nada de reproches
    }

    @Test
    fun widgetMuestraZonaYKmSinDias() {
        store.add(205.5)
        val line = store.snapshot().widgetZoneLine()
        assertEquals("Zona 4 de 21 · quedan 34,5 km para la siguiente", line)
        assertFalse(line.contains("día"))
    }

    @Test
    fun ritmoMuyBajoSigueDandoLlegada() {
        val now = System.currentTimeMillis()
        store.add(0.5, now - 2 * 86_400_000L)
        assertTrue(store.snapshot(now).etaDays != null)
    }

    @Test
    fun losPremiosFijosNoSeBarajan() {
        val rivendel = store.rewards().first { it.name.contains("Rivendel") }
        assertTrue(rivendel.fixed)
        repeat(20) {
            store.setRewardsRandom(true)
            val list = store.rewards()
            assertEquals(737.0, list.first { it.id == rivendel.id }.km, 0.0)
            assertEquals(Route.TOTAL_KM, list.last().km, 0.0)
            store.setRewardsRandom(false)
        }
        // Quitarle el «fijo» lo deja entrar en el sorteo.
        store.renameReward(rivendel.id, rivendel.name, redeemed = false, fixed = false)
        assertFalse(store.rewards().first { it.id == rivendel.id }.fixed)
    }

    @Test
    fun laMigracionDevuelveRivendelASuSitio() {
        // Datos de la versión 1.7: sin «fixed» y con Rivendel ya barajado a 950 km.
        val old = org.json.JSONArray()
        Route.defaultRewards().forEachIndexed { i, r ->
            val km = when (r.km) { 737.0 -> 950.0; 950.0 -> 737.0; else -> r.km }
            old.put(org.json.JSONObject().put("id", r.id).put("name", r.name).put("km", km).put("redeemedAt", 0L).put("order", i))
        }
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit()
            .putString("rewards", old.toString()).putBoolean("rewardsRandom", true).commit()
        val list = Store(ctx).rewards()
        val rivendel = list.first { it.id == 7L }
        assertTrue(rivendel.fixed)
        assertEquals(737.0, rivendel.km, 0.0)
        assertEquals(950.0, list.first { it.id == 8L }.km, 0.0)
        assertEquals(17, list.size)
    }

    @Test
    fun avisaDeLaZonaNuevaHastaQueSeVe() {
        assertNull(store.pendingCelebration())
        store.add(85.0) // entra en El Bosque Viejo
        assertEquals(1, store.pendingCelebration())
        store.clearCelebration()
        assertNull(store.pendingCelebration())

        store.add(40.0) // Las Quebradas de los Túmulos
        store.undo() // se deshace antes de verlo: ya no se celebra
        assertNull(store.pendingCelebration())

        store.add(Route.TOTAL_KM)
        assertEquals(Route.zones.size, store.pendingCelebration())
    }

    @Test
    fun widgetNoDiceCualEsElSiguientePremio() {
        store.add(10.0)
        assertEquals("", store.snapshot().rewardLine())
        store.add(25.0) // pasa los 30 km: ya hay un premio para canjear
        assertEquals("🎁 Premio disponible: Capricho en Amazon (hasta 20 €)", store.snapshot().rewardLine())
        store.redeem(1L)
        assertEquals("", store.snapshot().rewardLine())
    }

    @Test
    fun widgetMuestraLosKmDeHoySoloSiLosHay() {
        val now = System.currentTimeMillis()
        store.add(7.0, now - 86_400_000L) // ayer
        assertEquals("", store.snapshot(now).todayLine())
        store.add(0.5, now)
        store.add(1.0, now)
        assertEquals("Hoy +1,5 km", store.snapshot(now).todayLine())
        store.undo()
        store.undo()
        assertEquals("", store.snapshot(now).todayLine())
    }

    @Test
    fun premiosSalenEnElOrdenDeLaLista() {
        val third = store.rewards()[2]
        store.moveReward(third.id, -1)
        store.moveReward(third.id, -1)
        val list = store.rewards()
        assertEquals(third.id, list[0].id)
        assertEquals(30.0, list[0].km, 0.0) // ahora es el primero en desbloquearse
        assertEquals(list.map { it.km }.sorted(), list.map { it.km })
    }

    @Test
    fun ordenSorpresaSoloBarajaLosPendientesYGuardaElFinal() {
        store.add(100.0) // ya alcanzados los de 30 y 80 km
        val before = store.rewards().associate { it.id to it.km }
        store.setRewardsRandom(true)
        val after = store.rewards()
        after.filter { before.getValue(it.id) <= 100.0 }.forEach { assertEquals(before.getValue(it.id), it.km, 0.0) }
        assertEquals(before.values.sorted(), after.map { it.km }.sorted())
        assertEquals(Route.TOTAL_KM, after.last().km, 0.0)
        assertEquals(before.keys.toList(), after.map { it.id }) // la lista no cambia de orden

        store.setRewardsRandom(false)
        val back = store.rewards()
        assertEquals(back.map { it.km }.sorted(), back.map { it.km })
    }

    @Test
    fun premioNuevoNoMueveLosDemas() {
        store.add(10.0)
        val before = store.rewards().associate { it.id to it.km }
        store.addReward("Masaje")
        val list = store.rewards()
        assertEquals(18, list.size)
        list.filter { it.id in before }.forEach { assertEquals(before.getValue(it.id), it.km, 0.0) }
        assertEquals(list.map { it.km }.sorted(), list.map { it.km })
        assertEquals("Gran premio final", list.last().name)
        val nuevo = list.first { it.name == "Masaje" }
        assertTrue(nuevo.km > 10.0 && nuevo.km < Route.TOTAL_KM)
    }

    @Test
    fun sePuedenCambiarYBorrarLosPremiosDeSerie() {
        val first = store.rewards().first()
        store.renameReward(first.id, "Libro nuevo", redeemed = false)
        assertEquals("Libro nuevo", store.rewards().first().name)
        store.deleteReward(first.id)
        assertEquals(16, store.rewards().size)
        assertTrue(store.rewards().none { it.id == first.id })
    }

    @Test
    fun reiniciarPoneACeroYConservaLosPremios() {
        store.add(40.0)
        val custom = store.rewards().apply { add(Reward(999L, "Mi premio", 10.0)) }
        store.saveRewards(custom)
        store.redeem(1L)
        store.reset()
        assertEquals(0.0, store.total(), 0.0)
        assertNull(store.lastEntry())
        assertTrue(store.rewards().none { it.redeemed })
        assertTrue(store.rewards().any { it.name == "Mi premio" })
    }

    @Test
    fun copiaDeSeguridadIdaYVuelta() {
        store.add(123.4)
        store.redeem(1L)
        store.setCity(3)
        val json = store.exportJson()
        store.reset()
        store.setCity(0)
        assertEquals(123.4, store.backupTotal(json), 1e-9)
        store.importJson(json)
        assertEquals(123.4, store.total(), 1e-9)
        assertTrue(store.rewards().first { it.id == 1L }.redeemed)
        assertEquals(3, store.cityIndex())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rechazaArchivosQueNoSonCopias() {
        store.backupTotal("{\"app\":\"otra\",\"entries\":[]}")
    }

    @Test
    fun compactaEntradasAntiguasSinPerderKm() {
        repeat(Store.MAX_ENTRIES + 50) { store.add(1.0) }
        assertEquals((Store.MAX_ENTRIES + 50).toDouble(), store.total(), 0.0)
        assertEquals(Store.MAX_ENTRIES, store.entries().size)
    }

    @Test
    fun leeNumerosEscritosEnEspanol() {
        assertEquals(3.5, Fmt.parseKm("3,5")!!, 0.0)
        assertEquals(3.5, Fmt.parseKm("3.5")!!, 0.0)
        assertEquals(1050.0, Fmt.parseKm("1.050")!!, 0.0)
        assertEquals(1050.5, Fmt.parseKm("1.050,5")!!, 0.0)
        assertNull(Fmt.parseKm("abc"))
        assertNull(Fmt.parseKm(""))
        assertEquals("2.860", Fmt.km(2860.0))
        assertEquals("12,5", Fmt.km(12.5))
    }

    @Test
    fun rutaCoherente() {
        assertEquals(21, Route.zones.size)
        Route.zones.zipWithNext().forEach { (a, b) -> assertTrue(b.startKm > a.startKm) }
        assertTrue(Route.zones.last().startKm < Route.TOTAL_KM)
        assertEquals(17, Route.defaultRewards().size)
        assertEquals(20, Route.zoneIndexFor(5000.0))
    }

    @Test
    fun solEnMadrid() {
        val madrid = Sun.cities.first()
        val mediodiaVerano = LocalDateTime.of(2026, 6, 21, 12, 15).toInstant(ZoneOffset.UTC).toEpochMilli()
        val medianoche = LocalDateTime.of(2026, 12, 21, 23, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(73.0, Sun.at(madrid, mediodiaVerano).elevation, 1.5)
        assertTrue(Sun.at(madrid, medianoche).elevation < -40)
    }

    // ---------- Hitos ----------

    @Test
    fun ningunTramoSinNadaDuraMasDe50Km() {
        val points = (Route.zones.map { it.startKm } + Route.waypoints.map { it.km } + Route.TOTAL_KM).sorted()
        val gaps = points.zipWithNext { a, b -> b - a }
        assertTrue("Tramo máximo: ${gaps.max()}", gaps.all { it <= 50.0 })
        // Ningún hito cae justo en el inicio de una zona (se taparía con la pantalla de zona).
        assertTrue(Route.waypoints.none { w -> Route.zones.any { it.startKm == w.km } })
        assertEquals(Route.waypoints.map { it.km }.sorted(), Route.waypoints.map { it.km })
    }

    @Test
    fun pasarPorUnHitoLoDejaPendienteHastaQueSeVe() {
        val r = store.add(26.0)
        assertEquals(listOf("La Colina queda atrás"), r.waypoints.map { it.name })
        assertEquals("La Colina queda atrás", store.pendingWaypoint()?.name)
        store.clearWaypoint()
        assertNull(store.pendingWaypoint())
        assertEquals("📍 Próximo hito: La balsadera, a 29 km", store.snapshot().waypointLine())
    }

    @Test
    fun deshacerAntesDelHitoQuitaElAviso() {
        store.add(20.0)
        store.add(10.0)
        store.undo()
        assertNull(store.pendingWaypoint())
    }

    // ---------- Bienvenida ----------

    @Test
    fun daLaBienvenidaAlVolverTrasTresDias() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        assertFalse(store.add(1.0, now - 5 * day).welcomeBack) // la primera vez no hay «vuelta»
        assertFalse(store.add(1.0, now - 4 * day).welcomeBack)
        val back = store.add(1.0, now)
        assertTrue(back.welcomeBack)
        assertTrue(back.highlights().first().startsWith("👋"))
        assertFalse(store.add(1.0, now).welcomeBack)
    }

    // ---------- Pasos ----------

    @Test
    fun losPasosSumanSoloLoNuevoDesdeQueSeActivan() {
        val now = System.currentTimeMillis()
        val today = epochDay(now)
        assertNull(store.applySteps(mapOf(today to 5000L), now)) // desactivado: no hace nada

        store.setStepsOn(true, now)
        // Los días anteriores a activarlo no cuentan; hoy, 2.600 pasos = 2 km (zancada normal).
        val r = store.applySteps(mapOf(today - 1 to 9000L, today to 2600L), now)!!
        assertEquals(2.0, r.km, 1e-9)
        assertEquals(2.0, store.total(), 0.0)
        assertTrue(store.lastEntry()!!.steps)

        // La misma lectura otra vez no suma nada; 650 pasos más, medio km.
        assertNull(store.applySteps(mapOf(today to 2600L), now))
        assertEquals(0.5, store.applySteps(mapOf(today to 3250L), now)!!.km, 1e-9)

        // Menos de 0,1 km no se apunta todavía, pero tampoco se pierde.
        assertNull(store.applySteps(mapOf(today to 3300L), now))
        assertEquals(0.1, store.applySteps(mapOf(today to 3400L), now)!!.km, 1e-9)
    }

    @Test
    fun deshacerUnaEntradaDePasosNoLaVuelveASumar() {
        val now = System.currentTimeMillis()
        val today = epochDay(now)
        store.setStepsOn(true, now)
        store.applySteps(mapOf(today to 1300L), now)
        store.undo()
        assertNull(store.applySteps(mapOf(today to 1300L), now))
        assertEquals(0.0, store.total(), 0.0)
    }

    @Test
    fun lospasosDeAyerSeApuntanEnSuDia() {
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        store.setStepsOn(true, now - day)
        store.applySteps(mapOf(epochDay(now - day) to 1300L), now)
        val e = store.lastEntry()!!
        assertTrue(e.dated)
        assertEquals(epochDay(now - day), epochDay(e.t))
    }

    @Test
    fun laCopiaGuardaLosPasosYaSumados() {
        val now = System.currentTimeMillis()
        val today = epochDay(now)
        store.setStepsOn(true, now)
        store.applySteps(mapOf(today to 1300L), now)
        val json = store.exportJson()
        store.reset()
        store.importJson(json)
        assertTrue(store.lastEntry()!!.steps)
        assertNull(store.applySteps(mapOf(today to 1300L), now))
    }

    // ---------- Compañeros ----------

    @Test
    fun elCompaneroLlegaSeQuedaUnDiaYVuelveAlCabo() {
        val h = 3_600_000L
        val t0 = System.currentTimeMillis()
        val rnd = Random(7)
        assertNull(store.companion(t0, rnd)) // el primero se programa para dentro de unas horas
        val arrive = store.nextCompanionChange(t0)!!
        assertTrue(arrive in t0 + 2 * h..t0 + 22 * h)

        val v = store.companion(arrive, rnd)!!
        assertFalse(v.seen)
        assertEquals(arrive + Companions.STAY_MS, v.until)
        assertEquals(v.character.id, store.companion(arrive + 23 * h, rnd)!!.character.id)
        // Mientras está, el widget se repinta al cambiar de frase (como mucho cada 4 horas) y al marcharse.
        val change = store.nextCompanionChange(arrive + h)!!
        assertEquals(minOf(v.until, v.nextLineAt(arrive + h)), change)
        assertTrue(change <= arrive + 4 * h)
        assertEquals(v.until, store.nextCompanionChange(v.until - 60_000L))

        // A las 24 horas se marcha, y el siguiente llega entre 4 y 6 días después (cada 5 por defecto).
        assertNull(store.companion(v.until, rnd))
        val next = store.nextCompanionChange(v.until)!!
        assertTrue((next - arrive) / 86_400_000.0 in 3.5..6.9)
        val v2 = store.companion(next, rnd)!!
        assertTrue(v2.character.id != v.character.id) // no repite el mismo seguido
    }

    @Test
    fun losCompanerosLleganSiempreDeDia() {
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now()
        // Se prueba la primera llegada desde cualquier hora del día, también de noche.
        for (hour in 0 until 24) {
            ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().commit()
            val st = Store(ctx)
            var t = today.atTime(hour, 30).atZone(zone).toInstant().toEpochMilli()
            val rnd = Random(hour)
            st.companion(t, rnd)
            repeat(6) {
                t = st.nextCompanionChange(t)!!
                val v = st.companion(t, rnd) ?: return@repeat
                val h = java.time.Instant.ofEpochMilli(v.from).atZone(zone).hour
                assertTrue("Llega a las $h (empezando a las $hour)", h in 9 until 20)
                assertTrue(v.from > today.atTime(hour, 30).atZone(zone).toInstant().toEpochMilli())
                t = v.until
            }
        }
    }

    @Test
    fun soloAparecenCompanerosDeEsteTramoYNuncaTuPersonaje() {
        val rnd = Random(3)
        store.setHero("sam")
        var t = System.currentTimeMillis()
        store.companion(t, rnd) // programa la primera llegada
        repeat(40) {
            t = store.nextCompanionChange(t)!!
            store.companion(t, rnd)?.let { v ->
                assertTrue(v.character.id != "sam")
                assertTrue(v.character.fromKm <= 0.0) // en la Comarca solo los que salen desde el principio
                t = v.until
            }
        }
    }

    @Test
    fun frodoPuedeAcompanarteYTambienSerTuPersonaje() {
        val frodo = Companions.byId("frodo")!!
        assertTrue(frodo in Companions.companionsFor(0.0, null))
        assertTrue(frodo in Companions.companionsFor(Route.TOTAL_KM, Companions.byId("sam")))
        assertFalse(frodo in Companions.companionsFor(100.0, frodo))
    }

    @Test
    fun siEresGandalfNoTeVisitaElOtroGandalf() {
        val gris = Companions.byId("gandalf")!!
        val blanco = Companions.byId("gandalf_blanco")!!
        assertEquals(gris.person, blanco.person)
        assertFalse(blanco in Companions.companionsFor(1500.0, gris))
        assertFalse(gris in Companions.companionsFor(500.0, blanco))
        assertTrue(blanco in Companions.companionsFor(1500.0, null))

        // Y si el que te acompaña es el otro Gandalf, se despide al elegir.
        val t0 = System.currentTimeMillis()
        store.companion(t0)
        val t = store.nextCompanionChange(t0)!!
        store.companion(t)
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().putString("compId", "gandalf_blanco").commit()
        store.setHero("gandalf")
        assertNull(store.companion(t + 60_000L))
    }

    @Test
    fun sinCompanerosNoLlegaNadie() {
        store.setCompanionDays(0)
        assertNull(store.companion(System.currentTimeMillis() + 30L * 86_400_000L))
        assertNull(store.nextCompanionChange())
    }

    @Test
    fun elCompaneroHablaEnElWidget() {
        val t = store.nextCompanionChange(System.currentTimeMillis().also { store.companion(it) })!!
        val s = store.snapshot(t)
        val c = s.companion!!.character
        assertTrue(s.companionSays(t).startsWith("${c.emoji} ${c.name}: «"))
        store.setCompanionDays(0)
        assertEquals("", store.snapshot(t).companionSays(t))
    }

    @Test
    fun elegirPersonajeDespideAlCompaneroSiEsElMismo() {
        val t0 = System.currentTimeMillis()
        store.companion(t0)
        val t = store.nextCompanionChange(t0)!!
        val v = store.companion(t)!!
        store.setHero(v.character.id)
        assertEquals(v.character.id, store.hero()!!.id)
        assertTrue(store.companion(t)?.character?.id != v.character.id)
    }

    private fun at(day: Int, hour: Int, minute: Int = 0): Long =
        java.time.LocalDate.now().plusDays(day.toLong()).atTime(hour, minute)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun cambiaDeFraseCada4HorasDeDiaYDescansaDeNoche() {
        for (c in Companions.all) {
            // Llega a las 10:00: frases a las 10, 14, 18 y 22; de 23 a 9 descansa; a las 9 sigue con la de las 22.
            val v = Visit(c, at(0, 10), at(1, 10), seen = true)
            val said = listOf(at(0, 10, 30), at(0, 14, 30), at(0, 18, 30), at(0, 22, 30)).map { v.line(it) }
            assertEquals(c.name, 4, said.toSet().size)
            assertEquals(said[0], v.line(at(0, 13, 59)))

            assertFalse(v.asleep(at(0, 22, 59)))
            assertTrue(v.asleep(at(0, 23, 0)))
            assertTrue(v.asleep(at(1, 8, 59)))
            assertTrue(v.says(at(1, 2)).startsWith("💤 ${c.name} descansa"))
            assertFalse(v.says(at(1, 2)).contains("«"))
            assertEquals(said[3], v.line(at(1, 9, 30))) // la noche no gasta frases

            // El widget se repinta al cambiar de frase, al irse a dormir y al despertar.
            assertEquals(at(0, 14), v.nextLineAt(at(0, 11)))
            assertEquals(at(0, 23), v.nextLineAt(at(0, 22, 30)))
            assertEquals(at(1, 9), v.nextLineAt(at(0, 23, 30)))
            assertEquals(at(1, 9), v.nextLineAt(at(1, 3)))
        }
    }

    @Test
    fun elCompaneroReaccionaALoQuePasaDuranteLaVisita() {
        val c = Companions.byId("sam")!!
        val r = CompanionLines.reactions.getValue("sam")
        val v = Visit(c, at(0, 10), at(1, 10), seen = true)
        // Entras en zona a las 11: lo comenta hasta su siguiente cambio de frase (14:00).
        val m = Moment(Kind.SHIRE, zoneAt = at(0, 11))
        assertEquals(r.newZone, v.line(at(0, 12), m = m))
        assertTrue(v.line(at(0, 14, 30), m = m) != r.newZone)
        // Lo que pasó antes de que llegara no lo comenta.
        assertTrue(v.line(at(0, 10, 30), m = Moment(Kind.SHIRE, zoneAt = at(0, 9))) != r.newZone)
        assertEquals(r.back, v.line(at(0, 15), m = Moment(Kind.SHIRE, backAt = at(0, 14, 30))))
        assertEquals(r.bigDay, v.line(at(0, 19), m = Moment(Kind.SHIRE, bigDayAt = at(0, 18, 10))))
        // Si no pasa nada, una de cada dos frases habla de la zona.
        assertTrue(v.line(at(0, 14, 30), m = Moment(Kind.SHIRE)) in CompanionLines.byZone.getValue("sam").getValue(Kind.SHIRE))
    }

    @Test
    fun elMomentoSaleDeLasEntradasDeHoy() {
        store.add(3.0, at(-5, 10))
        store.add(4.0, at(0, 10)) // vuelve tras cinco días
        var m = store.snapshot(at(0, 10, 5)).moment
        assertEquals(at(0, 10), m.backAt)
        assertNull(m.bigDayAt)
        store.add(2.0, at(0, 12)) // 6 km hoy: día largo
        assertEquals(at(0, 12), store.snapshot(at(0, 12, 5)).moment.bigDayAt)
        assertNull(store.snapshot(at(0, 12, 5)).moment.zoneAt)
        store.add(75.0, at(0, 13)) // 84 km: entra en el Bosque Viejo
        m = store.snapshot(at(0, 13, 5)).moment
        assertEquals(at(0, 13), m.zoneAt)
        assertEquals(Kind.FOREST, m.kind)
    }

    @Test
    fun lasFrasesDeZonaYLasReaccionesSonDePersonajesQueLasPuedenDecir() {
        for (c in Companions.all) assertTrue(c.name, c.id in CompanionLines.reactions)
        for ((id, r) in CompanionLines.reactions) {
            assertTrue(id, Companions.byId(id) != null)
            for (l in listOf(r.newZone, r.back, r.bigDay)) assertTrue("$id: $l", l.length <= 66)
        }
        for ((id, zones) in CompanionLines.byZone) {
            val c = Companions.byId(id)!!
            for ((kind, lines) in zones) {
                // Que pueda acompañarte en alguna zona de ese tipo.
                val reachable = Route.zones.any { z -> z.kind == kind && z.startKm < c.toKm && Route.endKm(z.index) > c.fromKm }
                assertTrue("$id no pasa por $kind", reachable)
                for (l in lines) assertTrue("$id: $l", l.length <= 66)
            }
        }
    }

    @Test
    fun avisaUnaSolaVezDeQueUnPaseoPuedeContarDoble() {
        assertFalse(store.stepsWarnPending()) // sin pasos no hace falta
        store.setStepsOn(true)
        assertTrue(store.stepsWarnPending())
        store.markStepsWarned()
        assertFalse(store.stepsWarnPending())
    }

    @Test
    fun elPersonajePropioSeGuardaUsaTuNombreYViajaEnLaCopia() {
        assertNull(store.customLook())
        store.setHero(Companions.CUSTOM_ID)
        assertNull(store.hero()) // sin crearlo aún, sigues siendo el caminante
        val look = Look(Figure.DWARF, rgb(0x3F6A8A), hair = rgb(0x9A4A22), head = Headwear.HELMET, beard = 1f, prop = Prop.AXE, trim = rgb(0xC9A24A))
        store.setCustomLook(look)
        assertEquals("Tu personaje", store.hero()!!.name)
        store.setPlayerName("Juanjo")
        val hero = store.hero()!!
        assertEquals("Juanjo", hero.name)
        assertEquals(Figure.DWARF, hero.look.figure)
        assertEquals(Prop.AXE, hero.look.prop)
        assertEquals(1f, hero.look.beard, 0f)
        // Ningún compañero es «la misma persona» que tu personaje propio.
        assertEquals(Companions.candidates(800.0).size, Companions.companionsFor(800.0, hero).size)

        val json = store.exportJson()
        ctx.getSharedPreferences("ruta", Context.MODE_PRIVATE).edit().clear().commit()
        assertNull(store.hero())
        store.importJson(json)
        assertEquals(Companions.CUSTOM_ID, store.hero()!!.id)
        assertEquals(rgb(0x3F6A8A), store.customLook()!!.coat)
        assertEquals(Headwear.HELMET, store.customLook()!!.head)
    }

    @Test
    fun elNombreSeGuardaLimpioYViajaEnLaCopia() {
        assertNull(store.playerName())
        store.setPlayerName("  Juan   José  ")
        assertEquals("Juan José", store.playerName())
        store.setPlayerName("Un nombre larguísimo que no cabe")
        assertEquals(Store.MAX_NAME, store.playerName()!!.length)
        store.setPlayerName("Juanjo")
        val json = store.exportJson()
        store.setPlayerName("   ")
        assertNull(store.playerName())
        store.importJson(json)
        assertEquals("Juanjo", store.playerName())
    }

    @Test
    fun elCompaneroTeLlamaPorTuNombreSinRomperLaFrase() {
        assertEquals("Juanjo, un paso detrás de otro.", Companions.addressed("Un paso detrás de otro.", "Juanjo"))
        assertEquals("Juanjo, ¿ya es la hora?", Companions.addressed("¿Ya es la hora?", "Juanjo"))
        assertEquals("Juanjo, ¡mira, una seta!", Companions.addressed("¡Mira, una seta!", "Juanjo"))
        // Las acotaciones y las frases que empiezan por un nombre propio no se tocan.
        assertEquals("(Bill resopla.)", Companions.addressed("(Bill resopla.)", "Juanjo"))
        assertEquals("Sméagol conoce atajos.", Companions.addressed("Sméagol conoce atajos.", "Juanjo"))
        assertEquals("Un paso.", Companions.addressed("Un paso.", null))

        // Una de cada dos frases lleva el nombre.
        val v = Visit(Companions.byId("sam")!!, at(0, 10), at(1, 10), seen = true)
        val said = listOf(at(0, 10, 30), at(0, 14, 30), at(0, 18, 30), at(0, 22, 30)).map { v.line(it, "Juanjo") }
        assertEquals(listOf(true, false, true, false), said.map { it.startsWith("Juanjo, ") })
        assertTrue(v.says(at(0, 10, 30), "Juanjo").startsWith("🍲 Sam: «Juanjo, "))
    }

    @Test
    fun elAvisoDelWidgetUsaTuNombre() {
        store.setCompanionDays(0)
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        store.add(3.0, now - 2 * day)
        store.setPlayerName("Juanjo")
        assertEquals("El camino te espera en La Comarca, Juanjo", store.snapshot(now).widgetNotice())
    }

    @Test
    fun siLlegaTardeLaNocheTampocoCuenta() {
        val c = Companions.all.first()
        // Llega a las 20:00: 20-23 una frase; a las 9:00 sigue la misma (lleva 3 h de día), a las 10:00 cambia.
        val v = Visit(c, at(0, 20), at(1, 20), seen = true)
        assertEquals(v.line(at(0, 20, 30)), v.line(at(1, 9, 30)))
        assertTrue(v.line(at(0, 20, 30)) != v.line(at(1, 10, 30)))
        assertEquals(at(1, 10), v.nextLineAt(at(1, 9, 30)))
        val day = (0..10).map { v.line(at(1, 9 + it, 30)) }.toSet() + v.line(at(0, 21))
        assertEquals(4, day.size) // 14 horas de día: cuatro frases por visita
    }

    @Test
    fun cadaVisitaDiceFrasesDistintas() {
        val c = Companions.all.first()
        // Cuatro frases por visita; en diez visitas salen muchas más que las de una sola.
        val seen = (0 until 10).flatMap { d ->
            val v = Visit(c, at(d * 5, 9), at(d * 5 + 1, 9), seen = true)
            (0..3).map { v.line(at(d * 5, 10 + it * 4)) }
        }.toSet()
        assertTrue("${seen.size} frases distintas", seen.size > 8)
    }

    @Test
    fun todosLosPersonajesTienenFrasesYUnTramoValido() {
        assertEquals(Companions.all.size, Companions.all.map { it.id }.toSet().size)
        for (c in Companions.all) {
            assertTrue("${c.name}: ${c.lines.size} frases", c.lines.size >= 16)
            assertEquals(c.name, c.lines.size, c.lines.toSet().size)
            // Cortas, para que quepan en dos líneas del widget con el nombre delante.
            for (l in c.lines) assertTrue("${c.name}: $l", l.length <= 66)
            assertTrue(c.fromKm < c.toKm)
        }
        // En cualquier punto del viaje hay al menos tres posibles compañeros.
        var km = 0.0
        while (km <= Route.TOTAL_KM) {
            assertTrue("km $km", Companions.candidates(km).size >= 3)
            km += 10
        }
    }

    // ---------- Recordatorios ----------

    @Test
    fun recuerdaALos2_4Y7DiasYLuegoCadaSemana() {
        store.setCompanionDays(0)
        val day = 86_400_000L
        val t0 = System.currentTimeMillis()
        store.add(1.0, t0)
        assertNull(store.reminderDue(t0 + 2 * day)) // desactivado
        store.setRemindersOn(true)
        val due = (1..21).filter { store.reminderDue(t0 + it * day) != null }
        assertEquals(listOf(2, 4, 7, 14, 21), due)

        // No repite el mismo día.
        assertTrue(store.reminderDue(t0 + 2 * day) != null)
        store.markReminded(t0 + 2 * day)
        assertNull(store.reminderDue(t0 + 2 * day))
    }

    @Test
    fun elRecordatorioLoDaElCompaneroSiHayUno() {
        store.setRemindersOn(true)
        val day = 86_400_000L
        val t0 = System.currentTimeMillis()
        store.companion(t0)
        val arrive = store.nextCompanionChange(t0)!!
        store.add(1.0, arrive - 2 * day) // dos días sin caminar justo cuando llega
        val v = store.companion(arrive)!!
        val msg = store.reminderDue(arrive)!!
        assertTrue(msg, msg.contains(v.character.name))
    }

    @Test
    fun laHoraDelRecordatorioEsHoyOMañana() {
        val zone = java.time.ZoneId.systemDefault()
        val noon = java.time.LocalDate.now().atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val evening = Alarms.nextReminder(18 * 60, noon)
        assertEquals(6 * 3_600_000L, evening - noon)
        assertEquals(evening + 86_400_000L, Alarms.nextReminder(18 * 60, evening))
    }
}
