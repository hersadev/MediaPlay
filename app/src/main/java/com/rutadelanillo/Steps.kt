package com.rutadelanillo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.feature.ExperimentalFeatureAvailabilityApi
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.time.LocalDate
import java.time.Period

/**
 * Lee los pasos de Health Connect y los convierte en km del viaje.
 *
 * Los pasos los cuenta otra app (Google Fit, Samsung Health, Fitbit, el propio teléfono…) y
 * los guarda en Health Connect; aquí solo se leen. No sale nada del teléfono.
 */
object Steps {
    private const val PROVIDER = "com.google.android.apps.healthdata"

    /** Días hacia atrás que se leen como mucho en cada sincronización. */
    private const val LOOKBACK_DAYS = 30L

    val READ: String = HealthPermission.getReadPermission(StepsRecord::class)
    const val BACKGROUND: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND

    enum class Status { READY, NEEDS_INSTALL, NEEDS_UPDATE, UNSUPPORTED }

    fun status(context: Context): Status = when (HealthConnectClient.getSdkStatus(context, PROVIDER)) {
        HealthConnectClient.SDK_AVAILABLE -> Status.READY
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
            if (isInstalled(context)) Status.NEEDS_UPDATE else Status.NEEDS_INSTALL
        else -> if (Build.VERSION.SDK_INT < 34) Status.NEEDS_INSTALL else Status.UNSUPPORTED
    }

    private fun isInstalled(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(PROVIDER, 0) }.isSuccess

    /** Abre la tienda para instalar o actualizar Health Connect. */
    fun storeIntent(): Intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding"),
    ).setPackage("com.android.vending")

    private fun client(context: Context) = HealthConnectClient.getOrCreate(context, PROVIDER)

    /** Si este teléfono deja leer los pasos con la app cerrada (Android 15 o Health Connect reciente). */
    @OptIn(ExperimentalFeatureAvailabilityApi::class)
    fun backgroundSupported(context: Context): Boolean = runCatching {
        client(context).features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
            HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
    }.getOrDefault(false)

    /** Los permisos que se piden: leer pasos y, si se puede, leerlos también en segundo plano. */
    fun permissions(context: Context): Set<String> =
        if (backgroundSupported(context)) setOf(READ, BACKGROUND) else setOf(READ)

    /** Contrato de Health Connect para Android 13 o anterior (en 14+ se piden como permisos normales). */
    val legacyContract by lazy { PermissionController.createRequestPermissionResultContract(PROVIDER) }

    /** Permisos concedidos. Bloquea: no llamar desde el hilo principal. */
    fun granted(context: Context): Set<String> = runCatching {
        runBlocking { withTimeout(10_000L) { client(context).permissionController.getGrantedPermissions() } }
    }.getOrDefault(emptySet())

    /**
     * Lee los pasos desde el último mes (o desde que se activó) y suma los km nuevos.
     * [background]: se llama con la app cerrada, y solo funciona si hay permiso para ello.
     * Bloquea: no llamar desde el hilo principal. Devuelve lo sumado, o null si no había nada.
     */
    fun sync(context: Context, background: Boolean): Result<AddResult?> = runCatching {
        val store = Store(context)
        if (!store.stepsOn() || status(context) != Status.READY) return@runCatching null
        runBlocking {
            withTimeout(20_000L) {
                val hc = client(context)
                val granted = hc.permissionController.getGrantedPermissions()
                if (READ !in granted) error("Falta el permiso para leer los pasos")
                if (background && BACKGROUND !in granted) return@withTimeout null

                val today = LocalDate.now()
                val from = maxOf(LocalDate.ofEpochDay(store.stepsSince()), today.minusDays(LOOKBACK_DAYS))
                val groups = hc.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(from.atStartOfDay(), today.plusDays(1).atStartOfDay()),
                        timeRangeSlicer = Period.ofDays(1),
                    ),
                )
                val daily = groups.associate { g ->
                    g.startTime.toLocalDate().toEpochDay() to (g.result[StepsRecord.COUNT_TOTAL] ?: 0L)
                }
                val now = System.currentTimeMillis()
                store.setStepsSyncedAt(now)
                store.applySteps(daily, now)
            }
        }
    }
}
