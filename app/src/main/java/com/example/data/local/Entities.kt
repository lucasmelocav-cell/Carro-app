package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vehicle_snapshots")
data class VehicleSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val odometerKm: Double? = null,
    val batterySocPct: Int,
    val electricRangeKm: Int,
    val fuelPct: Int,
    val fuelRangeKm: Int,
    val combinedRangeKm: Int,
    val tireFlKpa: Int,
    val tireFrKpa: Int,
    val tireRlKpa: Int,
    val tireRrKpa: Int,
    val interiorTempC: Double,
    val targetTempC: Double,
    val airQualityIndex: Int,
    val isCharging: Boolean = false,
    val isPluggedIn: Boolean = false,
    val isLocked: Boolean = true,
    val climateOn: Boolean = false,
    val sunroofOpen: Boolean = false,
    val trunkOpen: Boolean = false,
    val windowsClosed: Boolean = true,
    val battery12vVolts: Double? = null,
    val chargingPowerKw: Double? = null,
    val locationLabel: String = "",
    val sourceLabel: String = "Manual"
)

@Entity(tableName = "charge_sessions")
data class ChargeSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val startSocPct: Int,
    val endSocPct: Int,
    val energyAddedKwh: Double,
    val odometerKm: Double? = null,
    val costBrl: Double,
    val chargerType: String = "AC 7 kW",
    val durationMinutes: Int = 0,
    val notes: String = ""
)

@Entity(tableName = "fuel_logs")
data class FuelLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long = System.currentTimeMillis(),
    val litersAdded: Double,
    val pricePerLiterBrl: Double,
    val fuelType: String = "Gasolina",
    val odometerKm: Double? = null,
    val fuelPctAfter: Int? = null,
    val fullTank: Boolean = true,
    val notes: String = ""
)
