package com.example.domain

import com.example.data.local.AppSettings
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.FuelLogEntity
import com.example.data.local.PressureUnit
import com.example.data.local.VehicleSnapshotEntity
import kotlin.math.abs
import kotlin.math.roundToInt

enum class TireStatus { OK, LOW, HIGH }

data class TireInfo(
    val code: String,
    val label: String,
    val kpa: Int,
    val deltaFromAvgKpa: Int,
    val deltaFromTargetKpa: Int,
    val status: TireStatus
) {
    fun formatted(unit: PressureUnit): String = formatPressure(kpa, unit)
    fun secondary(unit: PressureUnit): String = when (unit) {
        PressureUnit.KPA -> formatPressure(kpa, PressureUnit.PSI)
        PressureUnit.PSI -> formatPressure(kpa, PressureUnit.KPA)
        PressureUnit.BAR -> formatPressure(kpa, PressureUnit.PSI)
    }
}

data class LastChargeSummary(
    val session: ChargeSessionEntity?,
    val usedSocPct: Int?,
    val usedKwh: Double?,
    val kmSinceCharge: Double?,
    val kmPerKwh: Double?,
    val kwhPer100Km: Double?,
    val estimatedCostPerKmBrl: Double?
)

data class EfficiencySummary(
    val totalDistanceTrackedKm: Double?,
    val fuelAvgKmPerL: Double?,
    val electricAvgKmPerKwh: Double?,
    val combinedEqKmPerL: Double?,
    val fuelLitersRemaining: Double,
    val batteryKwhRemaining: Double,
    val costPerKmBrl: Double?,
    val estimatedFuelRangeKm: Int,
    val lastCharge: LastChargeSummary,
    val tireInfos: List<TireInfo>,
    val tireImbalanceKpa: Int,
    val tireAlertMessage: String?
)

data class TrendPoint(
    val label: String,
    val value: Float
)

fun formatPressure(kpa: Int, unit: PressureUnit): String = when (unit) {
    PressureUnit.KPA -> "$kpa kPa"
    PressureUnit.PSI -> String.format(java.util.Locale.US, "%.1f PSI", kpa * 0.1450377377)
    PressureUnit.BAR -> String.format(java.util.Locale.US, "%.2f bar", kpa / 100.0)
}

object EfficiencyCalculator {

    private const val GASOLINE_KWH_PER_LITER = 8.9

    fun compute(
        snapshots: List<VehicleSnapshotEntity>,
        charges: List<ChargeSessionEntity>,
        fuelLogs: List<FuelLogEntity>,
        settings: AppSettings
    ): EfficiencySummary {
        val latest = snapshots.firstOrNull()
        val batteryKwhRemaining = latest?.let {
            (it.batterySocPct / 100.0) * settings.batteryCapacityKwh
        } ?: 0.0
        val fuelLitersRemaining = latest?.let {
            (it.fuelPct / 100.0) * settings.fuelTankLiters
        } ?: 0.0
        val estimatedFuelRange = latest?.let {
            if (it.fuelRangeKm > 0) it.fuelRangeKm else (it.combinedRangeKm - it.electricRangeKm).coerceAtLeast(0)
        } ?: 0

        // Tire diagnostics
        val tires = if (latest != null) {
            val raw = listOf(
                Triple("DE", "Diant. Esq.", latest.tireFlKpa),
                Triple("DD", "Diant. Dir.", latest.tireFrKpa),
                Triple("TE", "Tras. Esq.", latest.tireRlKpa),
                Triple("TD", "Tras. Dir.", latest.tireRrKpa)
            )
            val avg = raw.map { it.third }.average()
            raw.map { (code, label, kpa) ->
                val dAvg = (kpa - avg).roundToInt()
                val dTarget = kpa - settings.recommendedTireKpa
                val status = when {
                    kpa < settings.recommendedTireKpa - 20 -> TireStatus.LOW
                    dAvg <= -15 -> TireStatus.LOW
                    kpa > settings.recommendedTireKpa + 25 || dAvg >= 15 -> TireStatus.HIGH
                    else -> TireStatus.OK
                }
                TireInfo(code, label, kpa, dAvg, dTarget, status)
            }
        } else {
            emptyList()
        }

        val spread = if (tires.size == 4) {
            (tires.maxOf { it.kpa } - tires.minOf { it.kpa })
        } else 0

        val alertTire = tires.maxByOrNull { abs(it.deltaFromAvgKpa) }
        val tireAlert = when {
            alertTire == null -> null
            alertTire.status == TireStatus.HIGH ->
                "${alertTire.label} está +${alertTire.deltaFromAvgKpa} kPa acima da média (${alertTire.formatted(settings.pressureUnit)})."
            alertTire.status == TireStatus.LOW ->
                "${alertTire.label} está ${alertTire.deltaFromAvgKpa} kPa abaixo da média (${alertTire.formatted(settings.pressureUnit)})."
            spread >= 18 -> "Diferença de $spread kPa entre os pneus. Recomendado calibrar."
            else -> null
        }

        // Last charge & energy used since charge
        val latestCharge = charges.firstOrNull()
        val lastChargeSummary = if (latestCharge != null && latest != null) {
            val usedSoc = (latestCharge.endSocPct - latest.batterySocPct).coerceAtLeast(0)
            val usedKwh = (usedSoc / 100.0) * settings.batteryCapacityKwh
            val kmSince = if (latest.odometerKm != null && latestCharge.odometerKm != null && latest.odometerKm >= latestCharge.odometerKm) {
                latest.odometerKm - latestCharge.odometerKm
            } else null
            val kmPerKwh = if (kmSince != null && kmSince > 1.0 && usedKwh > 0.2) kmSince / usedKwh else null
            val kwhPer100 = if (kmSince != null && kmSince > 1.0 && usedKwh > 0.2) (usedKwh / kmSince) * 100.0 else null
            val costPerKm = if (kmPerKwh != null && kmPerKwh > 0) settings.electricityTariffBrl / kmPerKwh else null
            LastChargeSummary(latestCharge, usedSoc, usedKwh, kmSince, kmPerKwh, kwhPer100, costPerKm)
        } else {
            LastChargeSummary(latestCharge, null, null, null, null, null, null)
        }

        // Real distance tracked from odometer snapshots (chronological oldest -> newest)
        val odoSnapshots = snapshots.filter { it.odometerKm != null }.sortedBy { it.timestampMs }
        val totalDistance = if (odoSnapshots.size >= 2) {
            val delta = (odoSnapshots.last().odometerKm!! - odoSnapshots.first().odometerKm!!)
            delta.takeIf { it > 0.5 }
        } else null

        // Fuel km/L from full-tank logs first, fallback to odometer + fuel% delta
        val fullLogs = fuelLogs.filter { it.fullTank && it.odometerKm != null }.sortedBy { it.timestampMs }
        var fuelKmPerL: Double? = null
        if (fullLogs.size >= 2) {
            val dist = fullLogs.last().odometerKm!! - fullLogs.first().odometerKm!!
            val liters = fullLogs.drop(1).sumOf { it.litersAdded }
            if (dist > 5.0 && liters > 0.5) fuelKmPerL = dist / liters
        }

        if (fuelKmPerL == null && odoSnapshots.size >= 2) {
            var totalKm = 0.0
            var totalLitersUsed = 0.0
            for (i in 1 until odoSnapshots.size) {
                val prev = odoSnapshots[i - 1]
                val curr = odoSnapshots[i]
                val dk = curr.odometerKm!! - prev.odometerKm!!
                val dFuelPct = prev.fuelPct - curr.fuelPct
                if (dk > 0.5 && dFuelPct > 0) {
                    totalKm += dk
                    totalLitersUsed += (dFuelPct / 100.0) * settings.fuelTankLiters
                }
            }
            if (totalKm > 5.0 && totalLitersUsed > 0.3) {
                fuelKmPerL = totalKm / totalLitersUsed
            }
        }

        // Electric efficiency from odometer + SoC delta + recorded charges
        var evKmPerKwh: Double? = lastChargeSummary.kmPerKwh
        if (evKmPerKwh == null && odoSnapshots.size >= 2) {
            val first = odoSnapshots.first()
            val last = odoSnapshots.last()
            val dist = last.odometerKm!! - first.odometerKm!!
            val addedKwh = charges.filter { it.timestampMs in first.timestampMs..last.timestampMs }
                .sumOf { it.energyAddedKwh }
            val startKwh = (first.batterySocPct / 100.0) * settings.batteryCapacityKwh
            val endKwh = (last.batterySocPct / 100.0) * settings.batteryCapacityKwh
            val usedKwh = (startKwh + addedKwh - endKwh).coerceAtLeast(0.0)
            val fuelDeltaL = ((first.fuelPct - last.fuelPct).coerceAtLeast(0) / 100.0) * settings.fuelTankLiters
            // Only attribute pure EV efficiency when fuel drop was minimal
            if (dist > 3.0 && usedKwh > 0.5 && fuelDeltaL < 0.8) {
                evKmPerKwh = dist / usedKwh
            }
        }

        // Combined equivalent km/L
        var combinedEqKmPerL: Double? = null
        var costPerKm: Double? = null
        if (odoSnapshots.size >= 2) {
            val first = odoSnapshots.first()
            val last = odoSnapshots.last()
            val dist = last.odometerKm!! - first.odometerKm!!
            if (dist > 3.0) {
                val fuelRefilled = fuelLogs.filter { it.timestampMs in first.timestampMs..last.timestampMs }
                    .sumOf { it.litersAdded }
                val fuelStart = (first.fuelPct / 100.0) * settings.fuelTankLiters
                val fuelEnd = (last.fuelPct / 100.0) * settings.fuelTankLiters
                val fuelUsed = (fuelStart + fuelRefilled - fuelEnd).coerceAtLeast(0.0)

                val kwhAdded = charges.filter { it.timestampMs in first.timestampMs..last.timestampMs }
                    .sumOf { it.energyAddedKwh }
                val kwhStart = (first.batterySocPct / 100.0) * settings.batteryCapacityKwh
                val kwhEnd = (last.batterySocPct / 100.0) * settings.batteryCapacityKwh
                val kwhUsed = (kwhStart + kwhAdded - kwhEnd).coerceAtLeast(0.0)

                val eqLiters = fuelUsed + (kwhUsed / GASOLINE_KWH_PER_LITER)
                if (eqLiters > 0.1) {
                    combinedEqKmPerL = dist / eqLiters
                }
                val totalCost = (fuelUsed * settings.fuelPriceBrl) + (kwhUsed * settings.electricityTariffBrl)
                if (totalCost > 0.1) {
                    costPerKm = totalCost / dist
                }
            }
        }

        return EfficiencySummary(
            totalDistanceTrackedKm = totalDistance,
            fuelAvgKmPerL = fuelKmPerL,
            electricAvgKmPerKwh = evKmPerKwh,
            combinedEqKmPerL = combinedEqKmPerL,
            fuelLitersRemaining = fuelLitersRemaining,
            batteryKwhRemaining = batteryKwhRemaining,
            costPerKmBrl = costPerKm,
            estimatedFuelRangeKm = estimatedFuelRange,
            lastCharge = lastChargeSummary,
            tireInfos = tires,
            tireImbalanceKpa = spread,
            tireAlertMessage = tireAlert
        )
    }

    fun buildBatteryTrend(snapshots: List<VehicleSnapshotEntity>): List<TrendPoint> {
        val sorted = snapshots.sortedBy { it.timestampMs }.takeLast(12)
        val fmt = java.text.SimpleDateFormat("dd/MM", java.util.Locale("pt", "BR"))
        return sorted.map {
            TrendPoint(
                label = fmt.format(java.util.Date(it.timestampMs)),
                value = it.batterySocPct.toFloat()
            )
        }
    }

    fun buildFuelTrend(snapshots: List<VehicleSnapshotEntity>): List<TrendPoint> {
        val sorted = snapshots.sortedBy { it.timestampMs }.takeLast(12)
        val fmt = java.text.SimpleDateFormat("dd/MM", java.util.Locale("pt", "BR"))
        return sorted.map {
            TrendPoint(
                label = fmt.format(java.util.Date(it.timestampMs)),
                value = it.fuelPct.toFloat()
            )
        }
    }
}
