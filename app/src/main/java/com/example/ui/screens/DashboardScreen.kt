package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.TireStatus
import com.example.ui.components.EnergyProgressBar
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatNumber
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.HeroStudioBg
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.viewmodel.TelemetryUiState

@Composable
fun DashboardScreen(
    state: TelemetryUiState,
    onRefresh: () -> Unit,
    onOpenNewSnapshot: () -> Unit,
    onOpenLogCharge: () -> Unit,
    onOpenLogFuel: () -> Unit,
    onOpenTires: () -> Unit,
    onOpenEnergy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = state.latest
    val summary = state.summary
    val settings = state.settings
    val evColor = MaterialTheme.colorScheme.primary
    val fuelColor = MaterialTheme.colorScheme.secondary
    val warnColor = MaterialTheme.colorScheme.tertiary

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EX5 EM-i",
                        style = MaterialTheme.typography.labelSmall,
                        color = evColor
                    )
                    Text(
                        text = "GEELY",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val connLabel = when {
                        !state.isLiveConfigured -> "Local"
                        settings.connectionMode == com.example.data.local.ConnectionMode.DIRECT_GEELY -> "Geely"
                        else -> "Ponte"
                    }
                    StatusPill(
                        label = connLabel,
                        color = if (state.isLiveConfigured) evColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        icon = if (state.isLiveConfigured) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff
                    )
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("dashboard_refresh_button")
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = evColor
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }

        // Hero Vehicle + Combined Range + Dual Energy Bars
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge),
                shape = MaterialTheme.shapes.extraLarge,
                color = HeroStudioBg
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(HeroStudioBg)
                    ) {
                        val previewPainter = if (LocalInspectionMode.current) {
                            painterResource(R.drawable.img_ex5_black_hero_1798555486806)
                        } else null

                        AsyncImage(
                            model = R.drawable.img_ex5_black_hero_1798555486806,
                            contentDescription = "Geely EX5 EM-i preto em estúdio",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle bottom fade into card content
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Transparent,
                                            HeroStudioBg.copy(alpha = 0.85f),
                                            HeroStudioBg
                                        )
                                    )
                                )
                        )
                        // Top-left live range readout overlaid cleanly
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "AUTONOMIA TOTAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFA8BAC3)
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${latest?.combinedRangeKm ?: 0}",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = SpaceGroteskFamily
                                    ),
                                    color = Color.White
                                )
                                Text(
                                    text = "km",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = evColor,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        }

                        // Top-right snapshot badge
                        latest?.let { snap ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xAA0A0F13),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(14.dp)
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(50))
                            ) {
                                Text(
                                    text = snap.sourceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD6E3E9),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Dual energy readout strip (EV Battery + Fuel Tank)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Battery block
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (latest?.isCharging == true) Icons.Rounded.BatteryChargingFull else Icons.Rounded.Bolt,
                                            contentDescription = null,
                                            tint = evColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "Bateria",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFA8BAC3)
                                        )
                                    }
                                    Text(
                                        text = "${latest?.batterySocPct ?: 0}%",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                }
                                EnergyProgressBar(
                                    fraction = (latest?.batterySocPct ?: 0) / 100f,
                                    color = evColor,
                                    trackColor = Color(0xFF1F2D33),
                                    heightDp = 9
                                )
                                Text(
                                    text = "${latest?.electricRangeKm ?: 0} km · ${formatNumber(summary.batteryKwhRemaining, 1, " kWh")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF8EA2AD),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Fuel block
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalGasStation,
                                            contentDescription = null,
                                            tint = fuelColor,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Combustível",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFA8BAC3)
                                        )
                                    }
                                    Text(
                                        text = "${latest?.fuelPct ?: 0}%",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                }
                                EnergyProgressBar(
                                    fraction = (latest?.fuelPct ?: 0) / 100f,
                                    color = fuelColor,
                                    trackColor = Color(0xFF1F2D33),
                                    heightDp = 9
                                )
                                Text(
                                    text = "${summary.estimatedFuelRangeKm} km · ${formatNumber(summary.fuelLitersRemaining, 1, " L")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF8EA2AD),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Last updated + odometer meta
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = latest?.let {
                                    "Salvo em ${formatTimestamp(it.timestampMs)}"
                                } ?: "Sem leitura",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF7D929E)
                            )
                            Text(
                                text = latest?.odometerKm?.let {
                                    "ODO ${formatNumber(it, 0, " km")}"
                                } ?: "ODO não informado",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (latest?.odometerKm != null) evColor else warnColor
                            )
                        }
                    }
                }
            }
        }

        // Quick action pills (register reading, charge, refuel)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = "Leitura",
                    icon = Icons.Rounded.AddCircleOutline,
                    accent = MaterialTheme.colorScheme.onSurface,
                    onClick = onOpenNewSnapshot,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_new_snapshot")
                )
                QuickActionTile(
                    label = "Carga EV",
                    icon = Icons.Rounded.EvStation,
                    accent = evColor,
                    onClick = onOpenLogCharge,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_log_charge")
                )
                QuickActionTile(
                    label = "Tanque",
                    icon = Icons.Rounded.LocalGasStation,
                    accent = fuelColor,
                    onClick = onOpenLogFuel,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_log_fuel")
                )
            }
        }

        // Last Charge & Usage Card (explicit user request)
        item {
            val lc = summary.lastCharge
            GlassCard(
                modifier = Modifier
                    .clickable(onClick = onOpenLogCharge)
                    .testTag("last_charge_card"),
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(evColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EvStation,
                                    contentDescription = null,
                                    tint = evColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Última carga e consumo",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = lc.session?.let {
                                        "${formatTimestamp(it.timestampMs)} · ${it.chargerType}"
                                    } ?: if (latest?.isCharging == true) "Carregando agora" else "Desconectado · toque para registrar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (lc.session != null) {
                            StatusPill(
                                label = "${lc.session.startSocPct}% → ${lc.session.endSocPct}%",
                                color = evColor
                            )
                        }
                    }

                    if (lc.session != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MiniStat(
                                label = "Adicionado",
                                value = formatNumber(lc.session.energyAddedKwh, 1, " kWh"),
                                modifier = Modifier.weight(1f)
                            )
                            MiniStat(
                                label = "Usado desde então",
                                value = lc.usedSocPct?.let { "$it% (${formatNumber(lc.usedKwh, 1, " kWh")})" } ?: "—",
                                modifier = Modifier.weight(1.3f)
                            )
                            MiniStat(
                                label = "Média EV",
                                value = lc.kmPerKwh?.let { formatNumber(it, 1, " km/kWh") } ?: "Add ODO",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Text(
                            text = "Registre sua última recarga (%, kWh e km total) para acompanhar automaticamente quanto já usou e a eficiência real em km/kWh.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Averages Strip: km/L, km/kWh, combined eq km/L
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Médias pela km total",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = summary.totalDistanceTrackedKm?.let {
                            "${formatNumber(it, 0, " km")} rastreados"
                        } ?: "Ver energia →",
                        style = MaterialTheme.typography.labelSmall,
                        color = evColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenEnergy)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AvgChipCard(
                        title = "Comb.",
                        value = formatNumber(summary.fuelAvgKmPerL, 1),
                        unit = "km/L",
                        accent = fuelColor,
                        modifier = Modifier.weight(1f)
                    )
                    AvgChipCard(
                        title = "Bateria",
                        value = formatNumber(summary.electricAvgKmPerKwh, 1),
                        unit = "km/kWh",
                        accent = evColor,
                        modifier = Modifier.weight(1f)
                    )
                    AvgChipCard(
                        title = "Combinado",
                        value = formatNumber(summary.combinedEqKmPerL, 1),
                        unit = "km/L eq",
                        accent = warnColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Tire pressure compact 2x2 grid (explicit user request)
        item {
            GlassCard(
                modifier = Modifier
                    .clickable(onClick = onOpenTires)
                    .testTag("dashboard_tires_card"),
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TireRepair,
                                contentDescription = null,
                                tint = if (summary.tireAlertMessage != null) warnColor else evColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Pressão dos pneus",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusPill(
                            label = if (summary.tireAlertMessage != null) "Δ ${summary.tireImbalanceKpa} kPa" else "Equilibrado",
                            color = if (summary.tireAlertMessage != null) warnColor else evColor,
                            icon = if (summary.tireAlertMessage != null) Icons.Rounded.WarningAmber else null
                        )
                    }

                    val tires = summary.tireInfos
                    if (tires.size == 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TireMiniCell(tires[0], settings.pressureUnit, Modifier.weight(1f))
                            TireMiniCell(tires[1], settings.pressureUnit, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TireMiniCell(tires[2], settings.pressureUnit, Modifier.weight(1f))
                            TireMiniCell(tires[3], settings.pressureUnit, Modifier.weight(1f))
                        }
                    }

                    summary.tireAlertMessage?.let { alert ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(warnColor.copy(alpha = 0.12f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = warnColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = alert,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Quick Cabin, Lock & Location Card
        item {
            GlassCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            label = if (latest?.isLocked == true) "Travado" else "Destravado",
                            color = if (latest?.isLocked == true) evColor else warnColor,
                            icon = if (latest?.isLocked == true) Icons.Rounded.Lock else Icons.Rounded.LockOpen
                        )
                        StatusPill(
                            label = "Int. ${formatNumber(latest?.interiorTempC, 1, "°C")}",
                            color = fuelColor,
                            icon = Icons.Rounded.Thermostat
                        )
                        StatusPill(
                            label = if ((latest?.airQualityIndex ?: 0) <= 50) "Ar Bom" else "Ar Mod.",
                            color = evColor,
                            icon = Icons.Rounded.Air
                        )
                    }
                    if (!latest?.locationLabel.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = latest?.locationLabel.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(54.dp)
            .clip(MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AvgChipCard(
    title: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (value == "—") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

@Composable
private fun TireMiniCell(
    tire: com.example.domain.TireInfo,
    unit: com.example.data.local.PressureUnit,
    modifier: Modifier = Modifier
) {
    val accent = when (tire.status) {
        TireStatus.OK -> MaterialTheme.colorScheme.primary
        TireStatus.HIGH -> MaterialTheme.colorScheme.tertiary
        TireStatus.LOW -> MaterialTheme.colorScheme.error
    }
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(
                width = 1.dp,
                color = if (tire.status == TireStatus.OK) MaterialTheme.colorScheme.outlineVariant else accent.copy(alpha = 0.6f),
                shape = MaterialTheme.shapes.medium
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tire.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = tire.formatted(unit),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = tire.secondary(unit),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(accent)
        )
    }
}
