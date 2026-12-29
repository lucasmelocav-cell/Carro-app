package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DualTrendChart
import com.example.ui.components.EnergyProgressBar
import com.example.ui.components.GlassCard
import com.example.ui.components.MetricTile
import com.example.ui.components.StatusPill
import com.example.ui.components.formatNumber
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.TelemetryUiState

@Composable
fun EnergyScreen(
    state: TelemetryUiState,
    onOpenNewSnapshot: () -> Unit,
    onOpenLogCharge: () -> Unit,
    onOpenLogFuel: () -> Unit,
    onDeleteSnapshot: (Long) -> Unit,
    onDeleteCharge: (Long) -> Unit,
    onDeleteFuel: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = state.summary
    val latest = state.latest
    val settings = state.settings
    val evColor = MaterialTheme.colorScheme.primary
    val fuelColor = MaterialTheme.colorScheme.secondary
    val warnColor = MaterialTheme.colorScheme.tertiary

    var historyTab by remember { mutableIntStateOf(0) } // 0 = Leituras, 1 = Cargas, 2 = Abastecimentos

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("energy_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "EFICIÊNCIA & HISTÓRICO",
                    style = MaterialTheme.typography.labelSmall,
                    color = evColor
                )
                Text(
                    text = "Energia e Consumo",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Action Buttons row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenLogCharge,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("energy_add_charge")
                ) {
                    Icon(Icons.Rounded.EvStation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Carga", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenLogFuel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("energy_add_fuel")
                ) {
                    Icon(Icons.Rounded.LocalGasStation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Tanque", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenNewSnapshot,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("energy_add_snapshot")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(" Leitura", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Remaining energy breakdown
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Reserva atual (${settings.trim.displayName})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Bateria LFP (${formatNumber(settings.batteryCapacityKwh, 1, " kWh")})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${latest?.batterySocPct ?: 0}% · ${formatNumber(summary.batteryKwhRemaining, 1, " kWh")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = evColor
                            )
                        }
                        EnergyProgressBar((latest?.batterySocPct ?: 0) / 100f, evColor, heightDp = 10)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tanque flex (${formatNumber(settings.fuelTankLiters, 0, " L")})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${latest?.fuelPct ?: 0}% · ${formatNumber(summary.fuelLitersRemaining, 1, " L")}",
                                style = MaterialTheme.typography.labelMedium,
                                color = fuelColor
                            )
                        }
                        EnergyProgressBar((latest?.fuelPct ?: 0) / 100f, fuelColor, heightDp = 10)
                    }
                }
            }
        }

        // 2x2 Efficiency Metrics
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = "Média Combustível",
                    value = formatNumber(summary.fuelAvgKmPerL, 1, " km/L"),
                    subtitle = "Via odômetro e tanque",
                    accent = fuelColor,
                    icon = Icons.Rounded.LocalGasStation,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "Média Elétrica",
                    value = formatNumber(summary.electricAvgKmPerKwh, 1, " km/kWh"),
                    subtitle = summary.lastCharge.kwhPer100Km?.let {
                        formatNumber(it, 1, " kWh/100km")
                    } ?: "Registre carga + ODO",
                    accent = evColor,
                    icon = Icons.Rounded.Bolt,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(
                    title = "Equivalente Total",
                    value = formatNumber(summary.combinedEqKmPerL, 1, " km/L"),
                    subtitle = "Combustão + EV (8,9 kWh/L)",
                    accent = warnColor,
                    icon = Icons.Rounded.Speed,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    title = "Custo por km",
                    value = summary.costPerKmBrl?.let { "R$ ${formatNumber(it, 2)}" } ?: "—",
                    subtitle = summary.totalDistanceTrackedKm?.let {
                        "${formatNumber(it, 0, " km")} medidos"
                    } ?: "Add 2+ leituras com ODO",
                    accent = evColor,
                    icon = Icons.Rounded.Payments,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Trend chart card
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = null,
                            tint = evColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Evolução de bateria e tanque",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    DualTrendChart(
                        batteryPoints = state.batteryTrend,
                        fuelPoints = state.fuelTrend
                    )
                }
            }
        }

        // History selector tabs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = historyTab == 0,
                    onClick = { historyTab = 0 },
                    label = { Text("Leituras (${state.snapshots.size})") },
                    modifier = Modifier.testTag("history_tab_snapshots")
                )
                FilterChip(
                    selected = historyTab == 1,
                    onClick = { historyTab = 1 },
                    label = { Text("Cargas (${state.charges.size})") },
                    modifier = Modifier.testTag("history_tab_charges")
                )
                FilterChip(
                    selected = historyTab == 2,
                    onClick = { historyTab = 2 },
                    label = { Text("Tanque (${state.fuelLogs.size})") },
                    modifier = Modifier.testTag("history_tab_fuel")
                )
            }
        }

        when (historyTab) {
            0 -> {
                items(state.snapshots, key = { "snap_${it.id}" }) { snap ->
                    GlassCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${snap.combinedRangeKm} km total",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    StatusPill(label = snap.sourceLabel, color = evColor)
                                }
                                Text(
                                    text = "Bat ${snap.batterySocPct}% (${snap.electricRangeKm} km) · Comb ${snap.fuelPct}% · ${snap.odometerKm?.let { "ODO ${formatNumber(it, 0, " km")}" } ?: "Sem ODO"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatTimestamp(snap.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (state.snapshots.size > 1) {
                                IconButton(onClick = { onDeleteSnapshot(snap.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_entry),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (state.charges.isEmpty()) {
                    item {
                        EmptyLogHint(
                            title = "Nenhuma carga registrada",
                            subtitle = "Toque em \"Carga\" acima para salvar sua última recarga e medir exatamente quanto kWh já foi usado."
                        )
                    }
                } else {
                    items(state.charges, key = { "chg_${it.id}" }) { chg ->
                        GlassCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "${chg.startSocPct}% → ${chg.endSocPct}% (+${formatNumber(chg.energyAddedKwh, 1, " kWh")})",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = evColor
                                    )
                                    Text(
                                        text = "${chg.chargerType} · R$ ${formatNumber(chg.costBrl, 2)} · ${chg.odometerKm?.let { "ODO ${formatNumber(it, 0, " km")}" } ?: "Sem ODO"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatTimestamp(chg.timestampMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteCharge(chg.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_entry),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
            2 -> {
                if (state.fuelLogs.isEmpty()) {
                    item {
                        EmptyLogHint(
                            title = "Nenhum abastecimento registrado",
                            subtitle = "Adicione litros e odômetro para calcular a média exata em km/L de tanque cheio a tanque cheio."
                        )
                    }
                } else {
                    items(state.fuelLogs, key = { "fuel_${it.id}" }) { log ->
                        GlassCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "${log.fuelType} · ${formatNumber(log.litersAdded, 1, " L")} (R$ ${formatNumber(log.litersAdded * log.pricePerLiterBrl, 2)})",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = fuelColor
                                    )
                                    Text(
                                        text = "R$ ${formatNumber(log.pricePerLiterBrl, 2)}/L · ${if (log.fullTank) "Tanque cheio" else "Parcial"} · ${log.odometerKm?.let { "ODO ${formatNumber(it, 0, " km")}" } ?: "Sem ODO"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatTimestamp(log.timestampMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteFuel(log.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_entry),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLogHint(title: String, subtitle: String) {
    GlassCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
