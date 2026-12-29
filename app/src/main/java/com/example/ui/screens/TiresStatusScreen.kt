package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Window
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.local.PressureUnit
import com.example.domain.TireInfo
import com.example.domain.TireStatus
import com.example.domain.formatPressure
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatNumber
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.TopDownStudioBg
import com.example.ui.viewmodel.TelemetryUiState

@Composable
fun TiresStatusScreen(
    state: TelemetryUiState,
    onSelectUnit: (PressureUnit) -> Unit,
    onSendCommand: (domain: String, service: String, entitySuffix: String, label: String) -> Unit,
    onGoToConnection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = state.latest
    val summary = state.summary
    val settings = state.settings
    val evColor = MaterialTheme.colorScheme.primary
    val fuelColor = MaterialTheme.colorScheme.secondary
    val warnColor = MaterialTheme.colorScheme.tertiary
    val commandsEnabled = settings.isBridgeConfigured && !settings.readOnlyMode

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tires_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TPMS & CABINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = evColor
                    )
                    Text(
                        text = "Pneus e Status",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                StatusPill(
                    label = "Alvo ${formatPressure(settings.recommendedTireKpa, settings.pressureUnit)}",
                    color = fuelColor
                )
            }
        }

        // Unit toggle
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PressureUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = settings.pressureUnit == unit,
                        onClick = { onSelectUnit(unit) },
                        label = { Text(unit.label) },
                        modifier = Modifier.testTag("unit_chip_${unit.name.lowercase()}")
                    )
                }
            }
        }

        // Top-down vehicle diagram with overlaid FL / FR / RL / RR badges
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge),
                shape = MaterialTheme.shapes.extraLarge,
                color = TopDownStudioBg
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 3.4f)
                        .background(TopDownStudioBg)
                        .padding(12.dp)
                ) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_ex5_black_topdown_1798555487164)
                    } else null

                    AsyncImage(
                        model = R.drawable.img_ex5_black_topdown_1798555487164,
                        contentDescription = stringResource(R.string.cd_vehicle_topdown),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 42.dp, vertical = 4.dp)
                    )

                    val tires = summary.tireInfos
                    if (tires.size == 4) {
                        TireOverlayBadge(
                            tire = tires[0],
                            unit = settings.pressureUnit,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(top = 56.dp)
                        )
                        TireOverlayBadge(
                            tire = tires[1],
                            unit = settings.pressureUnit,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 56.dp)
                        )
                        TireOverlayBadge(
                            tire = tires[2],
                            unit = settings.pressureUnit,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(bottom = 52.dp)
                        )
                        TireOverlayBadge(
                            tire = tires[3],
                            unit = settings.pressureUnit,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = 52.dp)
                        )
                    }
                }
            }
        }

        // Imbalance alert card
        summary.tireAlertMessage?.let { alert ->
            item {
                GlassCard(
                    containerColor = warnColor.copy(alpha = 0.12f),
                    borderColor = warnColor.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = warnColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Atenção na calibração (Δ ${summary.tireImbalanceKpa} kPa)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = alert,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Climate & Air Quality card
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Clima e cabine",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            label = if (latest?.climateOn == true) "Ligado" else "Desligado",
                            color = if (latest?.climateOn == true) evColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusBox(
                            label = "Interior",
                            value = formatNumber(latest?.interiorTempC, 1, "°C"),
                            icon = Icons.Rounded.Thermostat,
                            accent = fuelColor,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBox(
                            label = "Alvo",
                            value = formatNumber(latest?.targetTempC, 0, "°C"),
                            icon = Icons.Rounded.AcUnit,
                            accent = evColor,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBox(
                            label = "Qualidade do ar",
                            value = "${latest?.airQualityIndex ?: 0} · Bom",
                            icon = Icons.Rounded.Air,
                            accent = evColor,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }

        // Openings & 12V status
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Estado físico do veículo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusBox(
                            label = "Travas",
                            value = if (latest?.isLocked == true) "Travado" else "Aberto",
                            icon = if (latest?.isLocked == true) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            accent = if (latest?.isLocked == true) evColor else warnColor,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBox(
                            label = "Teto solar",
                            value = if (latest?.sunroofOpen == true) "Aberto" else "Fechado",
                            icon = Icons.Rounded.WbSunny,
                            accent = if (latest?.sunroofOpen == true) warnColor else evColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusBox(
                            label = "Vidros / Mala",
                            value = if (latest?.windowsClosed == true && latest.trunkOpen == false) "Fechados" else "Verificar",
                            icon = Icons.Rounded.Window,
                            accent = evColor,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBox(
                            label = "Bateria 12V",
                            value = latest?.battery12vVolts?.let { formatNumber(it, 2, " V") } ?: "Via ponte",
                            icon = Icons.Rounded.BatteryStd,
                            accent = fuelColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Remote controls (active only when Home Assistant bridge write-mode is enabled)
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Comandos remotos",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            label = if (commandsEnabled) "Ativo" else "Somente leitura",
                            color = if (commandsEnabled) evColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!commandsEnabled) {
                        Text(
                            text = "Por segurança e garantia, o app inicia em modo somente leitura. Conecte uma ponte Home Assistant com comandos liberados na aba Conexão para travar, climatizar ou buzinar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onGoToConnection,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Configurar ponte segura")
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onSendCommand("lock", "lock", "door_lock", "Travar portas") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Travar")
                            }
                            OutlinedButton(
                                onClick = { onSendCommand("lock", "unlock", "door_lock", "Destravar portas") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Abrir")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onSendCommand("climate", "turn_on", "climate", "Ligar A/C") },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.AcUnit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Ligar A/C")
                            }
                            OutlinedButton(
                                onClick = { onSendCommand("button", "press", "honk_flash", "Luz e buzina") },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = fuelColor),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Localizar")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TireOverlayBadge(
    tire: TireInfo,
    unit: PressureUnit,
    modifier: Modifier = Modifier
) {
    val accent = when (tire.status) {
        TireStatus.OK -> Color(0xFF16E08B)
        TireStatus.HIGH -> Color(0xFFFFB020)
        TireStatus.LOW -> Color(0xFFFF5A65)
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xDD0C1217))
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = tire.code,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
        Text(
            text = tire.formatted(unit),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1
        )
        Text(
            text = tire.secondary(unit),
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF9AB0BA),
            maxLines = 1
        )
        if (tire.status != TireStatus.OK) {
            val sign = if (tire.deltaFromAvgKpa > 0) "+" else ""
            Text(
                text = "${sign}${tire.deltaFromAvgKpa} Δ",
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

@Composable
private fun StatusBox(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
