package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ex5_pulse_prefs")

enum class PressureUnit(val label: String) {
    KPA("kPa"),
    PSI("PSI"),
    BAR("Bar");

    companion object {
        fun fromName(name: String?): PressureUnit =
            entries.firstOrNull { it.name == name } ?: KPA
    }
}

enum class VehicleTrim(
    val displayName: String,
    val batteryKwh: Double,
    val tankLiters: Double
) {
    PRO_MAX("EX5 EM-i Pro / Max", 18.4, 51.0),
    ULTRA("EX5 EM-i Ultra", 29.8, 51.0),
    CUSTOM("Personalizado", 29.8, 60.0);

    companion object {
        fun fromName(name: String?): VehicleTrim =
            entries.firstOrNull { it.name == name } ?: ULTRA
    }
}

data class AppSettings(
    val darkTheme: Boolean = true,
    val pressureUnit: PressureUnit = PressureUnit.KPA,
    val trim: VehicleTrim = VehicleTrim.ULTRA,
    val batteryCapacityKwh: Double = 29.8,
    val fuelTankLiters: Double = 51.0,
    val recommendedTireKpa: Int = 250,
    val electricityTariffBrl: Double = 0.95,
    val fuelPriceBrl: Double = 6.19,
    val connectionMode: ConnectionMode = ConnectionMode.DIRECT_GEELY,
    val bridgeUrl: String = "",
    val bridgeToken: String = "",
    val entityPrefix: String = "ex5",
    val readOnlyMode: Boolean = true
) {
    val isBridgeConfigured: Boolean
        get() = bridgeUrl.isNotBlank() && bridgeToken.isNotBlank()
}

class SettingsDataStore(
    private val context: Context,
    private val secureStore: SecureTokenStore = SecureTokenStore(context)
) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val PRESSURE_UNIT = stringPreferencesKey("pressure_unit")
        val TRIM = stringPreferencesKey("trim")
        val BATTERY_KWH = doublePreferencesKey("battery_kwh")
        val TANK_LITERS = doublePreferencesKey("tank_liters")
        val RECOMMENDED_TIRE_KPA = intPreferencesKey("recommended_tire_kpa")
        val ELECTRICITY_TARIFF = doublePreferencesKey("electricity_tariff")
        val FUEL_PRICE = doublePreferencesKey("fuel_price")
        val CONNECTION_MODE = stringPreferencesKey("connection_mode")
        val BRIDGE_URL = stringPreferencesKey("bridge_url")
        val LEGACY_BRIDGE_TOKEN = stringPreferencesKey("bridge_token")
        val ENTITY_PREFIX = stringPreferencesKey("entity_prefix")
        val READ_ONLY_MODE = booleanPreferencesKey("read_only_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val trim = VehicleTrim.fromName(prefs[Keys.TRIM])
        val encryptedToken = secureStore.readBridgeToken()
        val legacyToken = prefs[Keys.LEGACY_BRIDGE_TOKEN].orEmpty()
        AppSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            pressureUnit = PressureUnit.fromName(prefs[Keys.PRESSURE_UNIT]),
            trim = trim,
            batteryCapacityKwh = prefs[Keys.BATTERY_KWH] ?: trim.batteryKwh,
            fuelTankLiters = prefs[Keys.TANK_LITERS] ?: trim.tankLiters,
            recommendedTireKpa = prefs[Keys.RECOMMENDED_TIRE_KPA] ?: 250,
            electricityTariffBrl = prefs[Keys.ELECTRICITY_TARIFF] ?: 0.95,
            fuelPriceBrl = prefs[Keys.FUEL_PRICE] ?: 6.19,
            connectionMode = ConnectionMode.fromName(prefs[Keys.CONNECTION_MODE]),
            bridgeUrl = prefs[Keys.BRIDGE_URL] ?: "",
            bridgeToken = encryptedToken.ifBlank { legacyToken },
            entityPrefix = prefs[Keys.ENTITY_PREFIX] ?: "ex5",
            readOnlyMode = prefs[Keys.READ_ONLY_MODE] ?: true
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setPressureUnit(unit: PressureUnit) {
        context.dataStore.edit { it[Keys.PRESSURE_UNIT] = unit.name }
    }

    suspend fun setConnectionMode(mode: ConnectionMode) {
        context.dataStore.edit { it[Keys.CONNECTION_MODE] = mode.name }
    }

    suspend fun updateVehicleProfile(
        trim: VehicleTrim,
        batteryKwh: Double,
        tankLiters: Double,
        recommendedTireKpa: Int,
        electricityTariffBrl: Double,
        fuelPriceBrl: Double
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TRIM] = trim.name
            prefs[Keys.BATTERY_KWH] = batteryKwh.coerceIn(5.0, 120.0)
            prefs[Keys.TANK_LITERS] = tankLiters.coerceIn(15.0, 120.0)
            prefs[Keys.RECOMMENDED_TIRE_KPA] = recommendedTireKpa.coerceIn(150, 400)
            prefs[Keys.ELECTRICITY_TARIFF] = electricityTariffBrl.coerceIn(0.0, 20.0)
            prefs[Keys.FUEL_PRICE] = fuelPriceBrl.coerceIn(0.0, 30.0)
        }
    }

    suspend fun updateBridgeConfig(
        url: String,
        token: String,
        entityPrefix: String,
        readOnlyMode: Boolean
    ) {
        secureStore.saveBridgeToken(token)
        context.dataStore.edit { prefs ->
            prefs[Keys.BRIDGE_URL] = url.trim().trimEnd('/')
            prefs.remove(Keys.LEGACY_BRIDGE_TOKEN)
            prefs[Keys.ENTITY_PREFIX] = entityPrefix.trim().lowercase().ifBlank { "ex5" }
            prefs[Keys.READ_ONLY_MODE] = readOnlyMode
        }
    }
}
