package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VehicleRepository
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettings
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.ConnectionMode
import com.example.data.local.FuelLogEntity
import com.example.data.local.GeelyRegion
import com.example.data.local.GeelySession
import com.example.data.local.PressureUnit
import com.example.data.local.SecureTokenStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.VehicleSnapshotEntity
import com.example.data.local.VehicleTrim
import com.example.data.remote.BridgeSyncResult
import com.example.data.remote.DirectAuthResult
import com.example.domain.EfficiencyCalculator
import com.example.domain.EfficiencySummary
import com.example.domain.TrendPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    DASHBOARD("Painel"),
    ENERGY("Energia"),
    TIRES("Pneus"),
    CONNECTION("Conexão")
}

data class SyncFeedback(
    val message: String,
    val isError: Boolean = false
)

data class TelemetryUiState(
    val isLoading: Boolean = true,
    val isSyncing: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val geelySession: GeelySession = GeelySession(),
    val directAuthMessage: String? = null,
    val otpRequested: Boolean = false,
    val snapshots: List<VehicleSnapshotEntity> = emptyList(),
    val latest: VehicleSnapshotEntity? = null,
    val charges: List<ChargeSessionEntity> = emptyList(),
    val fuelLogs: List<FuelLogEntity> = emptyList(),
    val summary: EfficiencySummary = EfficiencyCalculator.compute(emptyList(), emptyList(), emptyList(), AppSettings()),
    val batteryTrend: List<TrendPoint> = emptyList(),
    val fuelTrend: List<TrendPoint> = emptyList(),
    val feedback: SyncFeedback? = null
) {
    val isLiveConfigured: Boolean
        get() = when (settings.connectionMode) {
            ConnectionMode.DIRECT_GEELY -> geelySession.hasActiveToken
            ConnectionMode.HOME_ASSISTANT -> settings.isBridgeConfigured
        }
}

class TelemetryViewModel(application: Application) : AndroidViewModel(application) {
    private val secureStore = SecureTokenStore(application)
    private val repository = VehicleRepository(
        dao = AppDatabase.getInstance(application).vehicleDao(),
        settingsStore = SettingsDataStore(application, secureStore),
        secureStore = secureStore
    )

    private val isSyncing = MutableStateFlow(false)
    private val feedback = MutableStateFlow<SyncFeedback?>(null)
    private val geelySessionFlow = MutableStateFlow(repository.readGeelySession())
    private val directAuthMessage = MutableStateFlow<String?>(null)
    private val otpRequested = MutableStateFlow(false)

    private data class CoreData(
        val snapshots: List<VehicleSnapshotEntity>,
        val charges: List<ChargeSessionEntity>,
        val fuelLogs: List<FuelLogEntity>,
        val settings: AppSettings
    )

    private data class AuthMeta(
        val session: GeelySession,
        val message: String?,
        val otpSent: Boolean
    )

    private val coreDataFlow = combine(
        repository.snapshots,
        repository.charges,
        repository.fuelLogs,
        repository.settings
    ) { snapshots, charges, fuelLogs, settings ->
        CoreData(snapshots, charges, fuelLogs, settings)
    }

    private val authMetaFlow = combine(
        geelySessionFlow,
        directAuthMessage,
        otpRequested
    ) { session, msg, otp ->
        AuthMeta(session, msg, otp)
    }

    val uiState: StateFlow<TelemetryUiState> = combine(
        coreDataFlow,
        authMetaFlow,
        isSyncing,
        feedback
    ) { core, auth, syncing, fb ->
        TelemetryUiState(
            isLoading = false,
            isSyncing = syncing,
            settings = core.settings,
            geelySession = auth.session,
            directAuthMessage = auth.message,
            otpRequested = auth.otpSent,
            snapshots = core.snapshots,
            latest = core.snapshots.firstOrNull(),
            charges = core.charges,
            fuelLogs = core.fuelLogs,
            summary = EfficiencyCalculator.compute(core.snapshots, core.charges, core.fuelLogs, core.settings),
            batteryTrend = EfficiencyCalculator.buildBatteryTrend(core.snapshots),
            fuelTrend = EfficiencyCalculator.buildFuelTrend(core.snapshots),
            feedback = fb
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TelemetryUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialSnapshot()
        }
    }

    fun clearFeedback() {
        feedback.value = null
    }

    fun setConnectionMode(mode: ConnectionMode) {
        viewModelScope.launch {
            repository.setConnectionMode(mode)
        }
    }

    fun loginGeelyWithPassword(region: GeelyRegion, email: String, password: String) {
        viewModelScope.launch {
            isSyncing.value = true
            directAuthMessage.value = null
            when (val res = repository.loginGeelyWithPassword(region, email, password)) {
                is DirectAuthResult.Authenticated -> {
                    directAuthMessage.value = if (!res.detectedVin.isNullOrBlank()) {
                        "Conectado! Veículo identificado automaticamente (${res.detectedVin})."
                    } else {
                        "Sessão autenticada e criptografada. Toque em Atualizar para buscar os dados."
                    }
                    feedback.value = SyncFeedback("Conectado diretamente à Geely!")
                }
                is DirectAuthResult.NeedsVerificationOrBridge -> {
                    directAuthMessage.value = res.message
                    feedback.value = SyncFeedback("Verificação adicional exigida.", isError = true)
                }
                is DirectAuthResult.Error -> {
                    directAuthMessage.value = res.message
                    feedback.value = SyncFeedback(res.message, isError = true)
                }
                is DirectAuthResult.CodeRequested -> Unit
            }
            geelySessionFlow.value = repository.readGeelySession()
            isSyncing.value = false
        }
    }

    fun requestGeelyOtp(region: GeelyRegion, email: String) {
        viewModelScope.launch {
            isSyncing.value = true
            directAuthMessage.value = null
            when (val res = repository.requestGeelyOtp(region, email)) {
                is DirectAuthResult.CodeRequested -> {
                    otpRequested.value = true
                    directAuthMessage.value = res.message
                    feedback.value = SyncFeedback("Código solicitado por e-mail.")
                }
                is DirectAuthResult.NeedsVerificationOrBridge -> {
                    directAuthMessage.value = res.message
                    feedback.value = SyncFeedback("Servidor pediu verificação adicional.", isError = true)
                }
                is DirectAuthResult.Error -> {
                    directAuthMessage.value = res.message
                    feedback.value = SyncFeedback(res.message, isError = true)
                }
                is DirectAuthResult.Authenticated -> Unit
            }
            geelySessionFlow.value = repository.readGeelySession()
            isSyncing.value = false
        }
    }

    fun verifyGeelyOtp(region: GeelyRegion, email: String, otpCode: String) {
        viewModelScope.launch {
            isSyncing.value = true
            directAuthMessage.value = null
            when (val res = repository.verifyGeelyOtp(region, email, otpCode)) {
                is DirectAuthResult.Authenticated -> {
                    otpRequested.value = false
                    directAuthMessage.value = if (!res.detectedVin.isNullOrBlank()) {
                        "Conectado! Veículo identificado (${res.detectedVin})."
                    } else {
                        "Sessão Geely autenticada e salva com criptografia."
                    }
                    feedback.value = SyncFeedback("Conectado diretamente à Geely!")
                }
                is DirectAuthResult.NeedsVerificationOrBridge -> {
                    directAuthMessage.value = res.message
                    feedback.value = SyncFeedback("Verificação adicional exigida.", isError = true)
                }
                is DirectAuthResult.Error -> {
                    directAuthMessage.value = res.message
                    feedback.value = SyncFeedback(res.message, isError = true)
                }
                is DirectAuthResult.CodeRequested -> Unit
            }
            geelySessionFlow.value = repository.readGeelySession()
            isSyncing.value = false
        }
    }

    fun saveDirectTokenSession(
        region: GeelyRegion,
        email: String,
        vin: String,
        accessToken: String
    ) {
        val current = repository.readGeelySession()
        val updated = current.copy(
            region = region,
            email = email.trim(),
            vin = vin.trim().uppercase(),
            accessToken = accessToken.trim()
        )
        repository.saveGeelySession(updated)
        geelySessionFlow.value = repository.readGeelySession()
        viewModelScope.launch {
            repository.setConnectionMode(ConnectionMode.DIRECT_GEELY)
            feedback.value = SyncFeedback("Sessão direta salva com criptografia.")
        }
    }

    fun importClientCertificate(bytes: ByteArray, password: String) {
        if (bytes.isEmpty() || bytes.size > 512_000) {
            feedback.value = SyncFeedback("Arquivo de certificado inválido (máx. 500 KB).", isError = true)
            return
        }
        repository.saveClientCertificate(bytes, password)
        geelySessionFlow.value = repository.readGeelySession()
        feedback.value = SyncFeedback("Certificado mTLS (.p12) importado com segurança.")
    }

    fun logoutGeely() {
        repository.logoutGeely()
        geelySessionFlow.value = repository.readGeelySession()
        otpRequested.value = false
        directAuthMessage.value = null
        feedback.value = SyncFeedback("Sessão Geely e certificado removidos deste aparelho.")
    }

    fun refreshFromBridge() {
        viewModelScope.launch {
            val state = uiState.value
            if (!state.isLiveConfigured) {
                val hint = if (state.settings.connectionMode == ConnectionMode.DIRECT_GEELY) {
                    "Entre com seu e-mail e código na aba Conexão (ou use Home Assistant)."
                } else {
                    "Configure a URL e o token do Home Assistant na aba Conexão."
                }
                feedback.value = SyncFeedback(hint, isError = false)
                return@launch
            }
            isSyncing.value = true
            when (val result = repository.syncActiveConnection()) {
                is BridgeSyncResult.Success -> {
                    feedback.value = SyncFeedback("Telemetria atualizada (${result.snapshot.sourceLabel}).")
                }
                is BridgeSyncResult.Error -> {
                    feedback.value = SyncFeedback(result.message, isError = true)
                }
            }
            isSyncing.value = false
        }
    }

    fun sendRemoteCommand(domain: String, service: String, entitySuffix: String, label: String) {
        viewModelScope.launch {
            isSyncing.value = true
            val result = repository.sendBridgeCommand(domain, service, entitySuffix)
            feedback.value = result.fold(
                onSuccess = { SyncFeedback("Comando enviado: $label") },
                onFailure = { SyncFeedback(it.message ?: "Não foi possível enviar comando", isError = true) }
            )
            isSyncing.value = false
        }
    }

    fun saveSnapshot(snapshot: VehicleSnapshotEntity) {
        viewModelScope.launch {
            repository.addSnapshot(snapshot)
            feedback.value = SyncFeedback("Nova leitura salva e médias recalculadas.")
        }
    }

    fun deleteSnapshot(id: Long) {
        viewModelScope.launch {
            repository.deleteSnapshot(id)
        }
    }

    fun saveCharge(charge: ChargeSessionEntity) {
        viewModelScope.launch {
            repository.addCharge(charge)
            feedback.value = SyncFeedback("Carga registrada (${String.format(java.util.Locale.US, "%.1f", charge.energyAddedKwh)} kWh).")
        }
    }

    fun deleteCharge(id: Long) {
        viewModelScope.launch {
            repository.deleteCharge(id)
        }
    }

    fun saveFuelLog(log: FuelLogEntity) {
        viewModelScope.launch {
            repository.addFuelLog(log)
            feedback.value = SyncFeedback("Abastecimento registrado (${String.format(java.util.Locale.US, "%.1f", log.litersAdded)} L).")
        }
    }

    fun deleteFuelLog(id: Long) {
        viewModelScope.launch {
            repository.deleteFuelLog(id)
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            repository.setDarkTheme(!uiState.value.settings.darkTheme)
        }
    }

    fun setPressureUnit(unit: PressureUnit) {
        viewModelScope.launch {
            repository.setPressureUnit(unit)
        }
    }

    fun saveVehicleProfile(
        trim: VehicleTrim,
        batteryKwh: Double,
        tankLiters: Double,
        recommendedTireKpa: Int,
        electricityTariffBrl: Double,
        fuelPriceBrl: Double
    ) {
        viewModelScope.launch {
            repository.updateProfile(
                trim, batteryKwh, tankLiters, recommendedTireKpa, electricityTariffBrl, fuelPriceBrl
            )
            feedback.value = SyncFeedback("Perfil do EX5 EM-i salvo.")
        }
    }

    fun saveBridgeConfig(url: String, token: String, prefix: String, readOnly: Boolean) {
        viewModelScope.launch {
            repository.updateBridgeConfig(url, token, prefix, readOnly)
            repository.setConnectionMode(ConnectionMode.HOME_ASSISTANT)
            feedback.value = SyncFeedback("Ponte Home Assistant salva com criptografia.")
        }
    }

    fun resetHistory() {
        viewModelScope.launch {
            repository.resetAllData()
            feedback.value = SyncFeedback("Histórico redefinido para o snapshot inicial.")
        }
    }
}
