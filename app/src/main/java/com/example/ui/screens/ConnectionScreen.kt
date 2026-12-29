package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ConnectionMode
import com.example.data.local.GeelyRegion
import com.example.data.local.VehicleTrim
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.TelemetryUiState

@Composable
fun ConnectionScreen(
    state: TelemetryUiState,
    onSelectMode: (ConnectionMode) -> Unit,
    onLoginPassword: (GeelyRegion, String, String) -> Unit,
    onRequestGeelyOtp: (GeelyRegion, String) -> Unit,
    onVerifyGeelyOtp: (GeelyRegion, String, String) -> Unit,
    onSaveDirectToken: (GeelyRegion, String, String, String) -> Unit,
    onImportCert: (ByteArray, String) -> Unit,
    onLogoutGeely: () -> Unit,
    onToggleTheme: () -> Unit,
    onSaveBridge: (url: String, token: String, prefix: String, readOnly: Boolean) -> Unit,
    onTestSync: () -> Unit,
    onSaveProfile: (
        trim: VehicleTrim,
        batteryKwh: Double,
        tankLiters: Double,
        recommendedTireKpa: Int,
        electricityTariff: Double,
        fuelPrice: Double
    ) -> Unit,
    onResetHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = state.settings
    val session = state.geelySession
    val evColor = MaterialTheme.colorScheme.primary
    val warnColor = MaterialTheme.colorScheme.tertiary

    // Direct Geely state
    var region by remember(session.region) { mutableStateOf(session.region) }
    var usePasswordLogin by remember { mutableStateOf(true) }
    var email by remember(session.email) { mutableStateOf(session.email) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var vin by remember(session.vin) { mutableStateOf(session.vin) }
    var showAdvancedDirect by remember { mutableStateOf(false) }
    var manualToken by remember(session.accessToken) { mutableStateOf(session.accessToken) }
    var showManualToken by remember { mutableStateOf(false) }
    var certPassword by remember { mutableStateOf("") }

    val certPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val buffer = java.io.ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    var total = 0
                    while (total <= 512_000) {
                        val read = stream.read(chunk)
                        if (read <= 0) break
                        buffer.write(chunk, 0, read)
                        total += read
                    }
                    buffer.toByteArray()
                }
            }.getOrNull()?.let { bytes ->
                onImportCert(bytes, certPassword)
            }
        }
    }

    // Home Assistant bridge state
    var bridgeUrl by remember(settings.bridgeUrl) { mutableStateOf(settings.bridgeUrl) }
    var bridgeToken by remember(settings.bridgeToken) { mutableStateOf(settings.bridgeToken) }
    var entityPrefix by remember(settings.entityPrefix) { mutableStateOf(settings.entityPrefix) }
    var readOnly by remember(settings.readOnlyMode) { mutableStateOf(settings.readOnlyMode) }
    var showToken by remember { mutableStateOf(false) }

    // Profile state
    var selectedTrim by remember(settings.trim) { mutableStateOf(settings.trim) }
    var batteryKwh by remember(settings.batteryCapacityKwh) { mutableStateOf(settings.batteryCapacityKwh.toString()) }
    var tankLiters by remember(settings.fuelTankLiters) { mutableStateOf(settings.fuelTankLiters.toString()) }
    var tireTarget by remember(settings.recommendedTireKpa) { mutableStateOf(settings.recommendedTireKpa.toString()) }
    var tariffBrl by remember(settings.electricityTariffBrl) { mutableStateOf(settings.electricityTariffBrl.toString()) }
    var fuelPrice by remember(settings.fuelPriceBrl) { mutableStateOf(settings.fuelPriceBrl.toString()) }

    var showResetConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("connection_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "INTEGRAÇÃO & SEGURANÇA",
                    style = MaterialTheme.typography.labelSmall,
                    color = evColor
                )
                Text(
                    text = "Conexão e Perfil",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Mode switcher (Direct Geely vs Home Assistant)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConnectionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.connectionMode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.label, maxLines = 1) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mode_${mode.name.lowercase()}")
                    )
                }
            }
        }

        // Security & 1-Session Notice
        item {
            GlassCard(
                containerColor = evColor.copy(alpha = 0.08f),
                borderColor = evColor.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = evColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Seguro para garantia e criptografado",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Todos os tokens e certificados ficam criptografados no Android Keystore (AES-256). A leitura via nuvem não mexe em OBD2/CAN. Lembrete: a Geely aceita 1 sessão ativa por e-mail — usar um 2º e-mail compartilhado evita desconectar o app oficial.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Direct Geely Cloud Login Card
        if (settings.connectionMode == ConnectionMode.DIRECT_GEELY) {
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Login Direto Geely",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = region.authBaseUrl.removePrefix("https://"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = if (session.hasActiveToken) "Sessão ativa" else "Desconectado",
                                color = if (session.hasActiveToken) evColor else warnColor
                            )
                        }

                        // Region selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            GeelyRegion.entries.forEach { reg ->
                                FilterChip(
                                    selected = region == reg,
                                    onClick = { region = reg },
                                    label = {
                                        Text(
                                            when (reg) {
                                                GeelyRegion.AMERICAS -> "BR / Amér."
                                                GeelyRegion.EUROPE -> "Europa"
                                                GeelyRegion.APAC -> "Ásia"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }

                        // Login method toggle: Password (default) vs Email OTP
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = usePasswordLogin,
                                onClick = { usePasswordLogin = true },
                                label = { Text("E-mail e senha", maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("login_method_password")
                            )
                            FilterChip(
                                selected = !usePasswordLogin,
                                onClick = { usePasswordLogin = false },
                                label = { Text("Código por e-mail", maxLines = 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("login_method_otp")
                            )
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("E-mail da conta Geely") },
                            placeholder = { Text("voce@email.com") },
                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("geely_email_input")
                        )

                        if (usePasswordLogin) {
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Senha da conta Geely") },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showPassword) "Ocultar senha" else "Mostrar senha"
                                        )
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("geely_password_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val pw = password
                                        password = ""
                                        onLoginPassword(region, email, pw)
                                    },
                                    enabled = !state.isSyncing && email.isNotBlank() && password.isNotBlank(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("geely_login_button")
                                ) {
                                    if (state.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Entrar", maxLines = 1)
                                    }
                                }
                                if (session.hasActiveToken) {
                                    OutlinedButton(
                                        onClick = onTestSync,
                                        enabled = !state.isSyncing,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Atualizar", maxLines = 1)
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onRequestGeelyOtp(region, email) },
                                    enabled = !state.isSyncing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("request_otp_button")
                                ) {
                                    if (state.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Text("Enviar código", maxLines = 1)
                                    }
                                }
                                if (session.hasActiveToken) {
                                    OutlinedButton(
                                        onClick = onTestSync,
                                        enabled = !state.isSyncing,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" Atualizar", maxLines = 1)
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = otpCode,
                                onValueChange = { otpCode = it.filter(Char::isDigit).take(6) },
                                label = { Text("Código de 6 dígitos (e-mail)") },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("geely_otp_input")
                            )

                            Button(
                                onClick = { onVerifyGeelyOtp(region, email, otpCode) },
                                enabled = !state.isSyncing && otpCode.length == 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("verify_otp_button")
                            ) {
                                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Validar código e conectar")
                            }
                        }

                        if (session.vin.isNotBlank()) {
                            Text(
                                text = "Veículo vinculado: ${session.vin}",
                                style = MaterialTheme.typography.labelSmall,
                                color = evColor
                            )
                        }

                        Text(
                            text = "Sobre o QR code do carro: ele serve para vincular o veículo à sua conta no app oficial. Depois disso, não precisa informar chassi/VIN — basta entrar aqui com seu e-mail e senha.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Transparent real server feedback
                        state.directAuthMessage?.let { msg ->
                            GlassCard(
                                containerColor = warnColor.copy(alpha = 0.12f),
                                borderColor = warnColor.copy(alpha = 0.45f)
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Advanced: import token / mTLS certificate (.p12) / optional VIN override
                        TextButton(
                            onClick = { showAdvancedDirect = !showAdvancedDirect },
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Text(if (showAdvancedDirect) "Ocultar avançado" else "Avançado: Token, certificado mTLS ou VIN")
                        }

                        AnimatedVisibility(visible = showAdvancedDirect) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = vin,
                                    onValueChange = { vin = it.uppercase().take(17) },
                                    label = { Text("VIN manual (opcional — detectado após login)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("geely_vin_input")
                                )
                                OutlinedTextField(
                                    value = manualToken,
                                    onValueChange = { manualToken = it },
                                    label = { Text("Access Token (Bearer)") },
                                    singleLine = true,
                                    visualTransformation = if (showManualToken) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showManualToken = !showManualToken }) {
                                            Icon(
                                                imageVector = if (showManualToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (showManualToken) "Ocultar token" else "Mostrar token"
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = { onSaveDirectToken(region, email, vin, manualToken) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Salvar token manual")
                                }

                                OutlinedTextField(
                                    value = certPassword,
                                    onValueChange = { certPassword = it },
                                    label = { Text("Senha do certificado .p12 (opcional)") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedButton(
                                    onClick = {
                                        certPickerLauncher.launch(
                                            arrayOf("application/x-pkcs12", "application/octet-stream", "*/*")
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(
                                        if (session.hasClientCert) " Certificado mTLS salvo (trocar)" else " Importar certificado .p12"
                                    )
                                }
                            }
                        }

                        if (session.hasActiveToken || session.hasClientCert) {
                            OutlinedButton(
                                onClick = onLogoutGeely,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Desconectar e apagar credenciais")
                            }
                        }
                    }
                }
            }
        } else {
            // Home Assistant / Geely Bridge REST Connection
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
                                text = "Ponte Geely / Home Assistant",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusPill(
                                label = if (settings.isBridgeConfigured) "Salva" else "Offline",
                                color = if (settings.isBridgeConfigured) evColor else warnColor
                            )
                        }
                        OutlinedTextField(
                            value = bridgeUrl,
                            onValueChange = { bridgeUrl = it },
                            label = { Text("URL do servidor") },
                            placeholder = { Text("https://seu-ha.duckdns.org") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bridge_url_input")
                        )
                        OutlinedTextField(
                            value = bridgeToken,
                            onValueChange = { bridgeToken = it },
                            label = { Text("Token de longa duração (Bearer)") },
                            singleLine = true,
                            visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showToken = !showToken }) {
                                    Icon(
                                        imageVector = if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showToken) "Ocultar token" else "Mostrar token"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bridge_token_input")
                        )
                        OutlinedTextField(
                            value = entityPrefix,
                            onValueChange = { entityPrefix = it },
                            label = { Text("Prefixo das entidades") },
                            placeholder = { Text("ex5") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Modo somente leitura",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Bloqueia comandos remotos acidentais",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = readOnly,
                                onCheckedChange = { readOnly = it },
                                modifier = Modifier.testTag("read_only_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onSaveBridge(bridgeUrl, bridgeToken, entityPrefix, readOnly) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_bridge_button")
                            ) {
                                Text("Salvar ponte")
                            }
                            OutlinedButton(
                                onClick = {
                                    onSaveBridge(bridgeUrl, bridgeToken, entityPrefix, readOnly)
                                    onTestSync()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_bridge_button")
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" Sincronizar")
                            }
                        }
                    }
                }
            }
        }

        // Vehicle Trim & Tariffs
        item {
            GlassCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Perfil do Geely EX5 EM-i",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VehicleTrim.entries.forEach { trim ->
                            FilterChip(
                                selected = selectedTrim == trim,
                                onClick = {
                                    selectedTrim = trim
                                    if (trim != VehicleTrim.CUSTOM) {
                                        batteryKwh = trim.batteryKwh.toString()
                                        tankLiters = trim.tankLiters.toString()
                                    }
                                },
                                label = {
                                    Text(
                                        when (trim) {
                                            VehicleTrim.PRO_MAX -> "Pro/Max"
                                            VehicleTrim.ULTRA -> "Ultra"
                                            VehicleTrim.CUSTOM -> "Manual"
                                        }
                                    )
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = batteryKwh,
                            onValueChange = { batteryKwh = it },
                            label = { Text("Bateria (kWh)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tankLiters,
                            onValueChange = { tankLiters = it },
                            label = { Text("Tanque (L)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = tireTarget,
                            onValueChange = { tireTarget = it },
                            label = { Text("Pneu alvo (kPa)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = tariffBrl,
                            onValueChange = { tariffBrl = it },
                            label = { Text("Luz (R$/kWh)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = fuelPrice,
                        onValueChange = { fuelPrice = it },
                        label = { Text("Combustível (R$/L)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveProfile(
                                selectedTrim,
                                batteryKwh.replace(',', '.').toDoubleOrNull() ?: settings.batteryCapacityKwh,
                                tankLiters.replace(',', '.').toDoubleOrNull() ?: settings.fuelTankLiters,
                                tireTarget.toIntOrNull() ?: settings.recommendedTireKpa,
                                tariffBrl.replace(',', '.').toDoubleOrNull() ?: settings.electricityTariffBrl,
                                fuelPrice.replace(',', '.').toDoubleOrNull() ?: settings.fuelPriceBrl
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_profile_button")
                    ) {
                        Text("Salvar perfil e recálculos")
                    }
                }
            }
        }

        // Theme & Reset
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (settings.darkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = evColor
                            )
                            Column {
                                Text(
                                    text = "Tema Cockpit Escuro",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (settings.darkTheme) "Alto contraste noturno" else "Modo claro estilo My Geely",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.darkTheme,
                            onCheckedChange = { onToggleTheme() },
                            modifier = Modifier.testTag("theme_switch")
                        )
                    }
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(" Redefinir histórico local")
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Redefinir histórico?") },
            text = { Text("Todas as leituras extras, cargas e abastecimentos serão apagados, mantendo apenas o snapshot inicial do seu print.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetHistory()
                        showResetConfirm = false
                    }
                ) { Text("Redefinir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancelar") }
            }
        )
    }
}
