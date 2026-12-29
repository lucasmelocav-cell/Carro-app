package com.example.data

import com.example.data.local.AppSettings
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.ConnectionMode
import com.example.data.local.FuelLogEntity
import com.example.data.local.GeelyRegion
import com.example.data.local.GeelySession
import com.example.data.local.PressureUnit
import com.example.data.local.SecureTokenStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.VehicleDao
import com.example.data.local.VehicleSnapshotEntity
import com.example.data.local.VehicleTrim
import com.example.data.remote.BridgeSyncResult
import com.example.data.remote.DirectAuthResult
import com.example.data.remote.GeelyDirectClient
import com.example.data.remote.HomeAssistantBridgeClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class VehicleRepository(
    private val dao: VehicleDao,
    private val settingsStore: SettingsDataStore,
    private val secureStore: SecureTokenStore,
    private val bridgeClient: HomeAssistantBridgeClient = HomeAssistantBridgeClient(),
    private val geelyClient: GeelyDirectClient = GeelyDirectClient()
) {
    val snapshots: Flow<List<VehicleSnapshotEntity>> = dao.observeSnapshots()
    val charges: Flow<List<ChargeSessionEntity>> = dao.observeCharges()
    val fuelLogs: Flow<List<FuelLogEntity>> = dao.observeFuelLogs()
    val settings: Flow<AppSettings> = settingsStore.settingsFlow

    fun readGeelySession(): GeelySession = secureStore.readGeelySession()

    fun saveGeelySession(session: GeelySession) = secureStore.saveGeelySession(session)

    fun saveClientCertificate(bytes: ByteArray, password: String) {
        secureStore.saveClientCertificate(bytes, password)
    }

    fun logoutGeely() = secureStore.clearGeelySession()

    /**
     * Seeds the single initial telemetry snapshot captured directly from the user's
     * uploaded My Geely screenshots (11:33), so the dashboard opens instantly with their
     * actual EX5 EM-i values while waiting for future readings or live cloud sync.
     */
    suspend fun ensureInitialSnapshot() {
        if (dao.countSnapshots() == 0) {
            dao.insertSnapshot(
                VehicleSnapshotEntity(
                    timestampMs = System.currentTimeMillis(),
                    odometerKm = null,
                    batterySocPct = 91,
                    electricRangeKm = 150,
                    fuelPct = 45,
                    fuelRangeKm = 489,
                    combinedRangeKm = 639,
                    tireFlKpa = 259,
                    tireFrKpa = 261,
                    tireRlKpa = 264,
                    tireRrKpa = 283,
                    interiorTempC = 32.8,
                    targetTempC = 22.0,
                    airQualityIndex = 0,
                    isCharging = false,
                    isPluggedIn = false,
                    isLocked = true,
                    climateOn = false,
                    sunroofOpen = false,
                    trunkOpen = false,
                    windowsClosed = true,
                    battery12vVolts = null,
                    chargingPowerKw = null,
                    locationLabel = "Rua João Cajazeira de Almeida, 246",
                    sourceLabel = "Print My Geely (18:31)"
                )
            )
        }
    }

    suspend fun addSnapshot(snapshot: VehicleSnapshotEntity) = dao.insertSnapshot(snapshot)
    suspend fun deleteSnapshot(id: Long) = dao.deleteSnapshot(id)

    suspend fun addCharge(charge: ChargeSessionEntity) = dao.insertCharge(charge)
    suspend fun deleteCharge(id: Long) = dao.deleteCharge(id)

    suspend fun addFuelLog(log: FuelLogEntity) = dao.insertFuelLog(log)
    suspend fun deleteFuelLog(id: Long) = dao.deleteFuelLog(id)

    suspend fun setDarkTheme(enabled: Boolean) = settingsStore.setDarkTheme(enabled)
    suspend fun setPressureUnit(unit: PressureUnit) = settingsStore.setPressureUnit(unit)
    suspend fun setConnectionMode(mode: ConnectionMode) = settingsStore.setConnectionMode(mode)

    suspend fun updateProfile(
        trim: VehicleTrim,
        batteryKwh: Double,
        tankLiters: Double,
        recommendedTireKpa: Int,
        electricityTariffBrl: Double,
        fuelPriceBrl: Double
    ) = settingsStore.updateVehicleProfile(
        trim, batteryKwh, tankLiters, recommendedTireKpa, electricityTariffBrl, fuelPriceBrl
    )

    suspend fun updateBridgeConfig(
        url: String,
        token: String,
        entityPrefix: String,
        readOnlyMode: Boolean
    ) = settingsStore.updateBridgeConfig(url, token, entityPrefix, readOnlyMode)

    suspend fun loginGeelyWithPassword(
        region: GeelyRegion,
        email: String,
        password: String
    ): DirectAuthResult {
        val current = secureStore.readGeelySession()
        val result = geelyClient.loginWithPassword(
            region = region,
            email = email,
            password = password,
            certFile = secureStore.getClientCertificateFile(),
            certPassword = current.clientCertPassword
        )
        if (result is DirectAuthResult.Authenticated) {
            secureStore.saveGeelySession(
                current.copy(
                    region = region,
                    email = email,
                    vin = result.detectedVin.orEmpty().ifBlank { current.vin },
                    userId = result.userId,
                    accessToken = result.accessToken,
                    refreshToken = result.refreshToken
                )
            )
            settingsStore.setConnectionMode(ConnectionMode.DIRECT_GEELY)
        }
        return result
    }

    suspend fun requestGeelyOtp(region: GeelyRegion, email: String): DirectAuthResult {
        val current = secureStore.readGeelySession()
        secureStore.saveGeelySession(current.copy(region = region, email = email))
        return geelyClient.requestEmailOtp(
            region = region,
            email = email,
            certFile = secureStore.getClientCertificateFile(),
            certPassword = current.clientCertPassword
        )
    }

    suspend fun verifyGeelyOtp(
        region: GeelyRegion,
        email: String,
        otpCode: String,
        vin: String = ""
    ): DirectAuthResult {
        val current = secureStore.readGeelySession()
        val result = geelyClient.exchangeEmailOtp(
            region = region,
            email = email,
            otpCode = otpCode,
            certFile = secureStore.getClientCertificateFile(),
            certPassword = current.clientCertPassword
        )
        if (result is DirectAuthResult.Authenticated) {
            secureStore.saveGeelySession(
                current.copy(
                    region = region,
                    email = email,
                    vin = result.detectedVin.orEmpty().ifBlank { vin.ifBlank { current.vin } },
                    userId = result.userId,
                    accessToken = result.accessToken,
                    refreshToken = result.refreshToken
                )
            )
            settingsStore.setConnectionMode(ConnectionMode.DIRECT_GEELY)
        }
        return result
    }

    suspend fun syncActiveConnection(): BridgeSyncResult {
        val currentSettings = settingsStore.settingsFlow.first()
        val latest = dao.observeSnapshots().first().firstOrNull()
        val result = when (currentSettings.connectionMode) {
            ConnectionMode.DIRECT_GEELY -> {
                val session = secureStore.readGeelySession()
                geelyClient.fetchVehicleStatus(
                    session = session,
                    certFile = secureStore.getClientCertificateFile(),
                    fallback = latest
                )
            }
            ConnectionMode.HOME_ASSISTANT -> {
                bridgeClient.fetchTelemetry(
                    baseUrl = currentSettings.bridgeUrl,
                    bearerToken = currentSettings.bridgeToken,
                    entityPrefix = currentSettings.entityPrefix,
                    fallback = latest
                )
            }
        }
        if (result is BridgeSyncResult.Success) {
            dao.insertSnapshot(result.snapshot)
        }
        return result
    }

    suspend fun sendBridgeCommand(domain: String, service: String, entitySuffix: String): Result<Unit> {
        val currentSettings = settingsStore.settingsFlow.first()
        if (!currentSettings.isBridgeConfigured) {
            return Result.failure(IllegalStateException("Configure a ponte Home Assistant primeiro."))
        }
        if (currentSettings.readOnlyMode) {
            return Result.failure(IllegalStateException("Modo somente leitura ativo. Desative na aba Conexão para enviar comandos."))
        }
        val cleanDomain = domain.lowercase().filter { it.isLetterOrDigit() || it == '_' }
        val cleanService = service.lowercase().filter { it.isLetterOrDigit() || it == '_' }
        val cleanSuffix = entitySuffix.lowercase().filter { it.isLetterOrDigit() || it == '_' }
        val entityId = "$cleanDomain.${currentSettings.entityPrefix}_$cleanSuffix"
        return bridgeClient.sendCommand(
            baseUrl = currentSettings.bridgeUrl,
            bearerToken = currentSettings.bridgeToken,
            domain = cleanDomain,
            service = cleanService,
            entityId = entityId
        )
    }

    suspend fun resetAllData() {
        dao.clearSnapshots()
        dao.clearCharges()
        dao.clearFuelLogs()
        ensureInitialSnapshot()
    }
}
