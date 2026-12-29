package com.example.data.remote

import com.example.data.local.VehicleSnapshotEntity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = false)
data class HaStateResponse(
    val entity_id: String,
    val state: String,
    val attributes: Map<String, Any?>? = null
)

sealed interface BridgeSyncResult {
    data class Success(
        val snapshot: VehicleSnapshotEntity,
        val matchedEntities: Int
    ) : BridgeSyncResult

    data class Error(val message: String) : BridgeSyncResult
}

/**
 * Real read-only REST client for Home Assistant instances running `geely-connect`
 * or `geely-global-ha` (which bridge the official `com.geely.global.em` cloud).
 * Using a bridge keeps the official Geely app signed in and avoids touching OBD/CAN.
 */
class HomeAssistantBridgeClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listType = Types.newParameterizedType(List::class.java, HaStateResponse::class.java)
    private val listAdapter = moshi.adapter<List<HaStateResponse>>(listType)

    suspend fun fetchTelemetry(
        baseUrl: String,
        bearerToken: String,
        entityPrefix: String,
        fallback: VehicleSnapshotEntity?
    ): BridgeSyncResult = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        if (cleanUrl.isBlank() || bearerToken.isBlank()) {
            return@withContext BridgeSyncResult.Error("Configure a URL e o token da ponte na aba Conexão.")
        }
        if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
            return@withContext BridgeSyncResult.Error("Use uma URL iniciando com https:// ou http://")
        }

        val request = try {
            Request.Builder()
                .url("$cleanUrl/api/states")
                .header("Authorization", "Bearer ${bearerToken.trim()}")
                .header("Accept", "application/json")
                .get()
                .build()
        } catch (e: IllegalArgumentException) {
            return@withContext BridgeSyncResult.Error("URL da ponte inválida.")
        }

        return@withContext try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val codeMsg = when (response.code) {
                        401, 403 -> "Token inválido ou sem permissão (HTTP ${response.code})."
                        404 -> "Endpoint /api/states não encontrado (HTTP 404)."
                        else -> "Servidor retornou HTTP ${response.code}."
                    }
                    return@use BridgeSyncResult.Error(codeMsg)
                }

                val body = response.body?.string().orEmpty()
                val states = listAdapter.fromJson(body) ?: emptyList()
                val prefix = entityPrefix.trim().lowercase().ifBlank { "ex5" }
                val relevant = states.filter {
                    val id = it.entity_id.lowercase()
                    id.contains(prefix) || id.contains("geely") || id.contains("starray")
                }

                if (relevant.isEmpty()) {
                    return@use BridgeSyncResult.Error(
                        "Conectado, mas nenhuma entidade com prefixo \"$prefix\" ou \"geely\" foi encontrada."
                    )
                }

                val snapshot = mapStatesToSnapshot(relevant, fallback)
                BridgeSyncResult.Success(snapshot = snapshot, matchedEntities = relevant.size)
            }
        } catch (e: Exception) {
            BridgeSyncResult.Error("Falha de conexão: ${e.message ?: "verifique rede e endereço"}")
        }
    }

    suspend fun sendCommand(
        baseUrl: String,
        bearerToken: String,
        domain: String,
        service: String,
        entityId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val bodyAdapter = moshi.adapter<Map<String, String>>(
            Types.newParameterizedType(Map::class.java, String::class.java, String::class.java)
        )
        val payload = bodyAdapter.toJson(mapOf("entity_id" to entityId))
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = try {
            Request.Builder()
                .url("$cleanUrl/api/services/$domain/$service")
                .header("Authorization", "Bearer ${bearerToken.trim()}")
                .post(payload)
                .build()
        } catch (e: IllegalArgumentException) {
            return@withContext Result.failure(e)
        }

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Erro HTTP ${response.code} ao enviar comando"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun mapStatesToSnapshot(
        states: List<HaStateResponse>,
        fallback: VehicleSnapshotEntity?
    ): VehicleSnapshotEntity {
        fun findDouble(vararg keywords: String): Double? {
            return states.firstOrNull { st ->
                val id = st.entity_id.lowercase()
                keywords.all { kw -> id.contains(kw) }
            }?.state?.replace(',', '.')?.toDoubleOrNull()
        }

        fun findBool(vararg keywords: String): Boolean? {
            val raw = states.firstOrNull { st ->
                val id = st.entity_id.lowercase()
                keywords.all { kw -> id.contains(kw) }
            }?.state?.lowercase() ?: return null
            return when (raw) {
                "on", "true", "open", "unlocked", "charging", "connected" -> true
                "off", "false", "closed", "locked", "discharging", "disconnected" -> false
                else -> null
            }
        }

        val soc = (findDouble("battery", "level")
            ?: findDouble("battery", "soc")
            ?: findDouble("soc")
            ?: fallback?.batterySocPct?.toDouble()
            ?: 0.0).toInt().coerceIn(0, 100)

        val evRange = (findDouble("electric", "range")
            ?: findDouble("ev", "range")
            ?: findDouble("battery", "range")
            ?: fallback?.electricRangeKm?.toDouble()
            ?: 0.0).toInt().coerceAtLeast(0)

        val fuelPct = (findDouble("fuel", "level")
            ?: findDouble("fuel", "percent")
            ?: fallback?.fuelPct?.toDouble()
            ?: 0.0).toInt().coerceIn(0, 100)

        val fuelRange = (findDouble("fuel", "range")
            ?: fallback?.fuelRangeKm?.toDouble()
            ?: 0.0).toInt().coerceAtLeast(0)

        val totalRange = (findDouble("total", "range")
            ?: findDouble("combined", "range")
            ?: (evRange + fuelRange).takeIf { it > 0 }?.toDouble()
            ?: fallback?.combinedRangeKm?.toDouble()
            ?: 0.0).toInt().coerceAtLeast(0)

        val odometer = findDouble("odometer") ?: findDouble("mileage") ?: fallback?.odometerKm

        fun parseTire(vararg keywords: String, fallbackVal: Int): Int {
            val raw = findDouble(*keywords) ?: return fallbackVal
            return when {
                raw < 10.0 -> (raw * 100.0).toInt() // bar -> kPa
                raw in 10.0..80.0 -> (raw * 6.89476).toInt() // psi -> kPa
                else -> raw.toInt() // kPa
            }
        }

        val fl = parseTire("tire", "front", "left", fallbackVal = fallback?.tireFlKpa ?: 250)
        val fr = parseTire("tire", "front", "right", fallbackVal = fallback?.tireFrKpa ?: 250)
        val rl = parseTire("tire", "rear", "left", fallbackVal = fallback?.tireRlKpa ?: 250)
        val rr = parseTire("tire", "rear", "right", fallbackVal = fallback?.tireRrKpa ?: 250)

        val interiorTemp = findDouble("interior", "temp")
            ?: findDouble("cabin", "temp")
            ?: fallback?.interiorTempC
            ?: 24.0

        val targetTemp = findDouble("target", "temp")
            ?: fallback?.targetTempC
            ?: 22.0

        val aq = (findDouble("air", "quality")
            ?: findDouble("pm25")
            ?: fallback?.airQualityIndex?.toDouble()
            ?: 0.0).toInt()

        val battery12v = findDouble("12v") ?: findDouble("aux", "battery") ?: fallback?.battery12vVolts
        val chargingPower = findDouble("charg", "power") ?: fallback?.chargingPowerKw

        val lockState = states.firstOrNull { it.entity_id.startsWith("lock.") }?.state?.lowercase()
        val isLocked = when (lockState) {
            "locked" -> true
            "unlocked" -> false
            else -> fallback?.isLocked ?: true
        }

        val isCharging = findBool("charging") ?: fallback?.isCharging ?: false
        val isPlugged = findBool("plug") ?: findBool("charger", "connect") ?: fallback?.isPluggedIn ?: false
        val climateOn = states.firstOrNull { it.entity_id.startsWith("climate.") }?.state?.lowercase()
            ?.let { it != "off" && it != "unavailable" } ?: fallback?.climateOn ?: false
        val sunroofOpen = findBool("sunroof") ?: fallback?.sunroofOpen ?: false
        val trunkOpen = findBool("trunk") ?: findBool("boot") ?: fallback?.trunkOpen ?: false

        val location = states.firstOrNull { it.entity_id.startsWith("device_tracker.") }
            ?.attributes?.get("friendly_name")?.toString()
            ?: fallback?.locationLabel
            ?: ""

        return VehicleSnapshotEntity(
            timestampMs = System.currentTimeMillis(),
            odometerKm = odometer,
            batterySocPct = soc,
            electricRangeKm = evRange,
            fuelPct = fuelPct,
            fuelRangeKm = fuelRange,
            combinedRangeKm = totalRange,
            tireFlKpa = fl,
            tireFrKpa = fr,
            tireRlKpa = rl,
            tireRrKpa = rr,
            interiorTempC = interiorTemp,
            targetTempC = targetTemp,
            airQualityIndex = aq,
            isCharging = isCharging,
            isPluggedIn = isPlugged,
            isLocked = isLocked,
            climateOn = climateOn,
            sunroofOpen = sunroofOpen,
            trunkOpen = trunkOpen,
            windowsClosed = fallback?.windowsClosed ?: true,
            battery12vVolts = battery12v,
            chargingPowerKw = chargingPower,
            locationLabel = location,
            sourceLabel = "Home Assistant"
        )
    }
}
