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
    fun widgetSoloAvisaDeInactividadA14Dias() {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        assertEquals("", store.snapshot(now).widgetNotice()) // sin datos: no dice nada

        store.add(3.0, now - 13 * day)
        val s13 = store.snapshot(now)
        assertFalse(s13.inactive)
        assertEquals("", s13.widgetNotice())

        val s14 = store.snapshot(now + day)
        assertTrue(s14.inactive)
        assertEquals("Llevas 14 días sin caminar", s14.widgetNotice())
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
}
