package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.ChargeSessionEntity
import com.example.data.local.FuelLogEntity
import com.example.data.local.VehicleSnapshotEntity
import java.util.Locale

@Composable
fun NewSnapshotDialog(
    latest: VehicleSnapshotEntity?,
    onDismiss: () -> Unit,
    onSave: (VehicleSnapshotEntity) -> Unit
) {
    var odo by remember { mutableStateOf(latest?.odometerKm?.let { String.format(Locale.US, "%.0f", it) } ?: "") }
    var soc by remember { mutableStateOf((latest?.batterySocPct ?: 90).toString()) }
    var evRange by remember { mutableStateOf((latest?.electricRangeKm ?: 150).toString()) }
    var fuelPct by remember { mutableStateOf((latest?.fuelPct ?: 45).toString()) }
    var totalRange by remember { mutableStateOf((latest?.combinedRangeKm ?: 639).toString()) }
    var fl by remember { mutableStateOf((latest?.tireFlKpa ?: 259).toString()) }
    var fr by remember { mutableStateOf((latest?.tireFrKpa ?: 261).toString()) }
    var rl by remember { mutableStateOf((latest?.tireRlKpa ?: 264).toString()) }
    var rr by remember { mutableStateOf((latest?.tireRrKpa ?: 283).toString()) }
    var tempInt by remember { mutableStateOf(String.format(Locale.US, "%.1f", latest?.interiorTempC ?: 28.0)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova leitura rápida") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Informe a km total (odômetro) para o app calcular km/L e km/kWh automaticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = odo,
                    onValueChange = { odo = it },
                    label = { Text("Odômetro total (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("snapshot_odo_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = soc,
                        onValueChange = { soc = it },
                        label = { Text("Bateria %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = evRange,
                        onValueChange = { evRange = it },
                        label = { Text("EV (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fuelPct,
                        onValueChange = { fuelPct = it },
                        label = { Text("Tanque %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = totalRange,
                        onValueChange = { totalRange = it },
                        label = { Text("Total (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "Pressão dos pneus (kPa)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fl,
                        onValueChange = { fl = it },
                        label = { Text("DE") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fr,
                        onValueChange = { fr = it },
                        label = { Text("DD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rl,
                        onValueChange = { rl = it },
                        label = { Text("TE") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rr,
                        onValueChange = { rr = it },
                        label = { Text("TD") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = tempInt,
                    onValueChange = { tempInt = it },
                    label = { Text("Temperatura interna (°C)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val socVal = (soc.toIntOrNull() ?: latest?.batterySocPct ?: 0).coerceIn(0, 100)
                    val evKm = (evRange.toIntOrNull() ?: latest?.electricRangeKm ?: 0).coerceAtLeast(0)
                    val fuelVal = (fuelPct.toIntOrNull() ?: latest?.fuelPct ?: 0).coerceIn(0, 100)
                    val totKm = (totalRange.toIntOrNull() ?: latest?.combinedRangeKm ?: evKm).coerceAtLeast(evKm)
                    onSave(
                        VehicleSnapshotEntity(
                            timestampMs = System.currentTimeMillis(),
                            odometerKm = odo.replace(',', '.').toDoubleOrNull(),
                            batterySocPct = socVal,
                            electricRangeKm = evKm,
                            fuelPct = fuelVal,
                            fuelRangeKm = (totKm - evKm).coerceAtLeast(0),
                            combinedRangeKm = totKm,
                            tireFlKpa = fl.toIntOrNull() ?: latest?.tireFlKpa ?: 250,
                            tireFrKpa = fr.toIntOrNull() ?: latest?.tireFrKpa ?: 250,
                            tireRlKpa = rl.toIntOrNull() ?: latest?.tireRlKpa ?: 250,
                            tireRrKpa = rr.toIntOrNull() ?: latest?.tireRrKpa ?: 250,
                            interiorTempC = tempInt.replace(',', '.').toDoubleOrNull() ?: latest?.interiorTempC ?: 25.0,
                            targetTempC = latest?.targetTempC ?: 22.0,
                            airQualityIndex = latest?.airQualityIndex ?: 0,
                            isLocked = latest?.isLocked ?: true,
                            locationLabel = latest?.locationLabel ?: "",
                            sourceLabel = "Manual"
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("save_snapshot_button")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun LogChargeDialog(
    latest: VehicleSnapshotEntity?,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (ChargeSessionEntity) -> Unit
) {
    var startSoc by remember { mutableStateOf("25") }
    var endSoc by remember { mutableStateOf((latest?.batterySocPct ?: 100).toString()) }
    var odo by remember { mutableStateOf(latest?.odometerKm?.let { String.format(Locale.US, "%.0f", it) } ?: "") }
    var chargerType by remember { mutableStateOf("AC 7 kW") }
    val types = listOf("220V", "AC 7 kW", "DC Rápida")

    val startInt = startSoc.toIntOrNull()?.coerceIn(0, 100) ?: 0
    val endInt = endSoc.toIntOrNull()?.coerceIn(0, 100) ?: 0
    val estKwh = ((endInt - startInt).coerceAtLeast(0) / 100.0) * settings.batteryCapacityKwh
    val estCost = estKwh * settings.electricityTariffBrl

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar carga EV") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startSoc,
                        onValueChange = { startSoc = it },
                        label = { Text("Início (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endSoc,
                        onValueChange = { endSoc = it },
                        label = { Text("Fim (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { t ->
                        FilterChip(
                            selected = chargerType == t,
                            onClick = { chargerType = t },
                            label = { Text(t) }
                        )
                    }
                }
                OutlinedTextField(
                    value = odo,
                    onValueChange = { odo = it },
                    label = { Text("Odômetro na carga (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Estimativa: +${formatNumber(estKwh, 1, " kWh")} · R$ ${formatNumber(estCost, 2)} (bateria ${formatNumber(settings.batteryCapacityKwh, 1, " kWh")})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        ChargeSessionEntity(
                            timestampMs = System.currentTimeMillis(),
                            startSocPct = startInt,
                            endSocPct = endInt.coerceAtLeast(startInt),
                            energyAddedKwh = estKwh,
                            odometerKm = odo.replace(',', '.').toDoubleOrNull(),
                            costBrl = estCost,
                            chargerType = chargerType
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("save_charge_button")
            ) {
                Text("Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
fun LogFuelDialog(
    latest: VehicleSnapshotEntity?,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (FuelLogEntity) -> Unit
) {
    var fuelType by remember { mutableStateOf("Gasolina") }
    var liters by remember { mutableStateOf("") }
    var price by remember { mutableStateOf(String.format(Locale.US, "%.2f", settings.fuelPriceBrl)) }
    var odo by remember { mutableStateOf(latest?.odometerKm?.let { String.format(Locale.US, "%.0f", it) } ?: "") }
    var fullTank by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar abastecimento") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Gasolina", "Etanol").forEach { type ->
                        FilterChip(
                            selected = fuelType == type,
                            onClick = { fuelType = type },
                            label = { Text(type) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = liters,
                        onValueChange = { liters = it },
                        label = { Text("Litros") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("R$/L") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = odo,
                    onValueChange = { odo = it },
                    label = { Text("Odômetro atual (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Encheu o tanque?", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = fullTank, onCheckedChange = { fullTank = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lVal = liters.replace(',', '.').toDoubleOrNull() ?: 0.0
                    if (lVal > 0.0) {
                        onSave(
                            FuelLogEntity(
                                timestampMs = System.currentTimeMillis(),
                                litersAdded = lVal,
                                pricePerLiterBrl = price.replace(',', '.').toDoubleOrNull() ?: settings.fuelPriceBrl,
                                fuelType = fuelType,
                                odometerKm = odo.replace(',', '.').toDoubleOrNull(),
                                fullTank = fullTank
                            )
                        )
                    }
                    onDismiss()
                },
                modifier = Modifier.testTag("save_fuel_button")
            ) {
                Text("Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
