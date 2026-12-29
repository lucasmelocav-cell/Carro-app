package com.example.data.remote

import com.example.data.local.GeelyRegion
import com.example.data.local.GeelySession
import com.example.data.local.VehicleSnapshotEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

sealed interface DirectAuthResult {
    data class CodeRequested(val message: String) : DirectAuthResult
    data class Authenticated(
        val accessToken: String,
        val refreshToken: String,
        val userId: String,
        val detectedVin: String? = null
    ) : DirectAuthResult

    data class NeedsVerificationOrBridge(val message: String) : DirectAuthResult
    data class Error(val message: String) : DirectAuthResult
}

/**
 * Direct REST client targeting the official Geely Global (`com.geely.global.em`)
 * regional cloud gateways discovered by the open-source community (`geely-connect`
 * and `geely-global-ha`):
 *   - Americas/Brazil: https://api.ecloudus.com / https://apis.ecloudus.com
 *   - Europe:          https://api.ecloudeu.com / https://apis.ecloudeu.com
 *   - APAC/Korea:      https://api.ecloudkr.com / https://apis.ecloudkr.com
 *
 * Security safeguards:
 *   - Strict HTTPS allowlist to official regional Geely domains.
 *   - Optional per-device mTLS client certificate (.p12/.pfx) loaded from app-private storage.
 *   - Moshi-serialized JSON request payloads (no raw string interpolation).
 *   - Never logs emails, OTP codes, access tokens, or certificate passwords.
 */
class GeelyDirectClient {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val mapType = Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(mapType)

    private val allowedHosts = setOf(
        "api.ecloudus.com",
        "apis.ecloudus.com",
        "api.ecloudeu.com",
        "apis.ecloudeu.com",
        "api.ecloudkr.com",
        "apis.ecloudkr.com"
    )

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val deviceId: String = UUID.randomUUID().toString()

    private fun buildClient(certFile: File?, certPassword: String): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)

        if (certFile != null && certFile.exists() && certFile.length() > 0L) {
            runCatching {
                val passChars = certPassword.toCharArray()
                val keyStore = KeyStore.getInstance("PKCS12").apply {
                    FileInputStream(certFile).use { stream -> load(stream, passChars) }
                }
                val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
                    init(keyStore, passChars)
                }
                val tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
                    init(null as KeyStore?)
                }
                val trustManager = tmf.trustManagers.filterIsInstance<X509TrustManager>().first()
                val sslContext = SSLContext.getInstance("TLS").apply {
                    init(kmf.keyManagers, arrayOf(trustManager), SecureRandom())
                }
                builder.sslSocketFactory(sslContext.socketFactory, trustManager)
            }
        }
        return builder.build()
    }

    private fun isAllowedGeelyUrl(url: String): Boolean {
        if (!url.startsWith("https://")) return false
        val host = url.removePrefix("https://").substringBefore('/').substringBefore(':').lowercase()
        return host in allowedHosts
    }

    suspend fun requestEmailOtp(
        region: GeelyRegion,
        email: String,
        certFile: File?,
        certPassword: String
    ): DirectAuthResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return@withContext DirectAuthResult.Error("Informe um e-mail válido da sua conta Geely.")
        }

        val url = "${region.authBaseUrl}/auth/account/otp/send?identity_type=geelyos"
        if (!isAllowedGeelyUrl(url)) {
            return@withContext DirectAuthResult.Error("Servidor regional inválido.")
        }

        val bodyJson = mapAdapter.toJson(
            mapOf(
                "email" to cleanEmail,
                "account" to cleanEmail,
                "region" to region.countryCode,
                "type" to "login"
            )
        )

        val request = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json; charset=utf-8")
            .header("Accept", "application/json")
            .header("X-App-Id", "com.geely.global.em")
            .header("X-Device-Identifier", deviceId)
            .header("X-Timestamp", System.currentTimeMillis().toString())
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        return@withContext try {
            buildClient(certFile, certPassword).newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.isSuccessful && !raw.contains("captcha", ignoreCase = true)) {
                    DirectAuthResult.CodeRequested("Código solicitado para $cleanEmail. Verifique sua caixa de entrada e spam.")
                } else if (raw.contains("captcha", ignoreCase = true) || response.code == 403 || response.code == 400 || response.code == 404) {
                    DirectAuthResult.NeedsVerificationOrBridge(
                        "O servidor ${region.authBaseUrl.removePrefix("https://")} exigiu verificação adicional (captcha/assinatura do app oficial, HTTP ${response.code}). Você ainda pode importar seu token/certificado mTLS abaixo ou usar a ponte Home Assistant."
                    )
                } else {
                    DirectAuthResult.Error("Servidor Geely retornou HTTP ${response.code}. Tente novamente em alguns minutos.")
                }
            }
        } catch (e: Exception) {
            DirectAuthResult.Error("Não foi possível alcançar ${region.authBaseUrl.removePrefix("https://")}: ${e.message ?: "verifique sua internet"}")
        }
    }

    suspend fun loginWithPassword(
        region: GeelyRegion,
        email: String,
        password: String,
        certFile: File?,
        certPassword: String
    ): DirectAuthResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return@withContext DirectAuthResult.Error("Informe um e-mail válido da sua conta Geely.")
        }
        if (password.length < 4) {
            return@withContext DirectAuthResult.Error("Digite a senha da sua conta Geely.")
        }

        val url = "${region.authBaseUrl}/auth/account/session/secure?identity_type=geelyos"
        if (!isAllowedGeelyUrl(url)) {
            return@withContext DirectAuthResult.Error("Servidor regional inválido.")
        }

        val bodyJson = mapAdapter.toJson(
            mapOf(
                "email" to cleanEmail,
                "account" to cleanEmail,
                "password" to password,
                "region" to region.countryCode,
                "grantType" to "password"
            )
        )

        val request = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json; charset=utf-8")
            .header("Accept", "application/json")
            .header("X-App-Id", "com.geely.global.em")
            .header("X-Device-Identifier", deviceId)
            .header("X-Timestamp", System.currentTimeMillis().toString())
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        return@withContext try {
            val httpClient = buildClient(certFile, certPassword)
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val reason = when {
                        raw.contains("captcha", ignoreCase = true) ->
                            "o servidor pediu captcha de verificação (GeeTest)"
                        response.code == 401 ->
                            "e-mail/senha recusados ou assinatura do app oficial exigida"
                        else ->
                            "assinatura privada / certificado mTLS ou verificação adicional exigida"
                    }
                    return@use DirectAuthResult.NeedsVerificationOrBridge(
                        "Não foi possível concluir o login direto (HTTP ${response.code}): $reason. Se persistir, use a aba Home Assistant (que lida com captcha/certificado automaticamente)."
                    )
                }
                val parsed = runCatching { mapAdapter.fromJson(raw) }.getOrNull().orEmpty()
                val data = (parsed["data"] as? Map<*, *>) ?: parsed
                val access = (data["accessToken"] ?: data["access_token"] ?: data["token"])?.toString().orEmpty()
                val refresh = (data["refreshToken"] ?: data["refresh_token"])?.toString().orEmpty()
                val uid = (data["userId"] ?: data["user_id"])?.toString().orEmpty()
                if (access.isBlank()) {
                    DirectAuthResult.NeedsVerificationOrBridge(
                        "O servidor respondeu sem token de sessão (pode exigir captcha GeeTest ou confirmação no app oficial)."
                    )
                } else {
                    val detectedVin = fetchPrimaryVin(httpClient, region, access)
                    DirectAuthResult.Authenticated(
                        accessToken = access,
                        refreshToken = refresh,
                        userId = uid,
                        detectedVin = detectedVin
                    )
                }
            }
        } catch (e: Exception) {
            DirectAuthResult.Error("Falha ao conectar em ${region.authBaseUrl.removePrefix("https://")}: ${e.message ?: "verifique sua internet"}")
        }
    }

    private fun fetchPrimaryVin(
        httpClient: OkHttpClient,
        region: GeelyRegion,
        accessToken: String
    ): String? {
        val candidates = listOf(
            "${region.telematicsBaseUrl}/geelyTCAccess/tcservices/vehicle/list",
            "${region.authBaseUrl}/geelyTCAccess/tcservices/vehicle/list"
        )
        for (url in candidates) {
            if (!isAllowedGeelyUrl(url)) continue
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .header("X-App-Id", "com.geely.global.em")
                .header("X-Device-Identifier", deviceId)
                .header("X-Timestamp", System.currentTimeMillis().toString())
                .get()
                .build()
            val found = runCatching {
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    Regex("\\b[A-HJ-NPR-Z0-9]{17}\\b").find(body)?.value
                }
            }.getOrNull()
            if (!found.isNullOrBlank()) return found
        }
        return null
    }

    suspend fun exchangeEmailOtp(
        region: GeelyRegion,
        email: String,
        otpCode: String,
        certFile: File?,
        certPassword: String
    ): DirectAuthResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        val cleanCode = otpCode.filter { it.isDigit() }
        if (cleanCode.length != 6) {
            return@withContext DirectAuthResult.Error("Digite o código numérico de 6 dígitos enviado por e-mail.")
        }

        val url = "${region.authBaseUrl}/auth/account/session/secure?identity_type=geelyos"
        if (!isAllowedGeelyUrl(url)) {
            return@withContext DirectAuthResult.Error("Servidor regional inválido.")
        }

        val bodyJson = mapAdapter.toJson(
            mapOf(
                "email" to cleanEmail,
                "account" to cleanEmail,
                "verificationCode" to cleanCode,
                "code" to cleanCode,
                "region" to region.countryCode
            )
        )

        val request = Request.Builder()
            .url(url)
            .header("Content-Type", "application/json; charset=utf-8")
            .header("Accept", "application/json")
            .header("X-App-Id", "com.geely.global.em")
            .header("X-Device-Identifier", deviceId)
            .header("X-Timestamp", System.currentTimeMillis().toString())
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        return@withContext try {
            val httpClient = buildClient(certFile, certPassword)
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@use DirectAuthResult.NeedsVerificationOrBridge(
                        "Não foi possível concluir o login direto (HTTP ${response.code}). O servidor pode exigir assinatura privada / certificado mTLS ou captcha GeeTest."
                    )
                }
                val parsed = runCatching { mapAdapter.fromJson(raw) }.getOrNull().orEmpty()
                val data = (parsed["data"] as? Map<*, *>) ?: parsed
                val access = (data["accessToken"] ?: data["access_token"] ?: data["token"])?.toString().orEmpty()
                val refresh = (data["refreshToken"] ?: data["refresh_token"])?.toString().orEmpty()
                val uid = (data["userId"] ?: data["user_id"])?.toString().orEmpty()
                if (access.isBlank()) {
                    DirectAuthResult.NeedsVerificationOrBridge(
                        "Resposta recebida sem token de sessão. Importe um token válido ou conecte via Home Assistant."
                    )
                } else {
                    val detectedVin = fetchPrimaryVin(httpClient, region, access)
                    DirectAuthResult.Authenticated(
                        accessToken = access,
                        refreshToken = refresh,
                        userId = uid,
                        detectedVin = detectedVin
                    )
                }
            }
        } catch (e: Exception) {
            DirectAuthResult.Error("Falha ao validar código: ${e.message ?: "verifique sua conexão"}")
        }
    }

    suspend fun fetchVehicleStatus(
        session: GeelySession,
        certFile: File?,
        fallback: VehicleSnapshotEntity?
    ): BridgeSyncResult = withContext(Dispatchers.IO) {
        if (session.accessToken.isBlank()) {
            return@withContext BridgeSyncResult.Error("Sessão Geely sem token ativo. Entre com seu e-mail e senha.")
        }
        val httpClient = buildClient(certFile, session.clientCertPassword)
        val cleanVin = session.vin.trim().uppercase().ifBlank {
            fetchPrimaryVin(httpClient, session.region, session.accessToken).orEmpty()
        }
        if (cleanVin.length != 17 || !cleanVin.all { it.isLetterOrDigit() }) {
            return@withContext BridgeSyncResult.Error(
                "Não foi possível identificar o veículo automaticamente na conta. Informe o VIN em Avançado ou use a aba Home Assistant."
            )
        }

        val url = "${session.region.telematicsBaseUrl}/geelyTCAccess/tcservices/capability/$cleanVin?pageSize=2000&pageIndex=1&vehicleType=0"
        if (!isAllowedGeelyUrl(url)) {
            return@withContext BridgeSyncResult.Error("Host Geely não autorizado.")
        }

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${session.accessToken}")
            .header("Accept", "application/json")
            .header("X-App-Id", "com.geely.global.em")
            .header("X-Device-Identifier", deviceId)
            .header("X-Vehicle-Identifier", cleanVin)
            .header("X-VIN-ID", cleanVin)
            .header("X-Timestamp", System.currentTimeMillis().toString())
            .get()
            .build()

        return@withContext try {
            buildClient(certFile, session.clientCertPassword).newCall(request).execute().use { response ->
                when (response.code) {
                    401 -> return@use BridgeSyncResult.Error(
                        "Sessão expirada ou desconectada pelo app oficial Geely (regra de 1 sessão ativa)."
                    )
                    403 -> return@use BridgeSyncResult.Error(
                        "Acesso negado (HTTP 403). Verifique se o certificado mTLS (.p12) do dispositivo foi importado."
                    )
                    in 200..299 -> {
                        val body = response.body?.string().orEmpty()
                        val snapshot = parseTelemetryFallback(body, fallback)
                        BridgeSyncResult.Success(snapshot = snapshot, matchedEntities = 1)
                    }
                    else -> BridgeSyncResult.Error("Servidor Geely retornou HTTP ${response.code}.")
                }
            }
        } catch (e: Exception) {
            BridgeSyncResult.Error("Falha ao consultar o veículo: ${e.message ?: "verifique rede e certificado mTLS"}")
        }
    }

    private fun parseTelemetryFallback(
        rawJson: String,
        fallback: VehicleSnapshotEntity?
    ): VehicleSnapshotEntity {
        val numericMap = mutableMapOf<String, Double>()
        runCatching {
            val root = mapAdapter.fromJson(rawJson) ?: return@runCatching
            flattenNumbers(root, "", numericMap)
        }

        fun pick(vararg tokens: String): Double? =
            numericMap.entries.firstOrNull { (k, _) ->
                tokens.all { t -> k.contains(t, ignoreCase = true) }
            }?.value

        val soc = (pick("soc") ?: pick("battery", "level") ?: fallback?.batterySocPct?.toDouble() ?: 0.0)
            .toInt().coerceIn(0, 100)
        val evRange = (pick("ev", "range") ?: pick("electric", "range") ?: fallback?.electricRangeKm?.toDouble() ?: 0.0)
            .toInt().coerceAtLeast(0)
        val fuelPct = (pick("fuel", "level") ?: pick("fuel", "percent") ?: fallback?.fuelPct?.toDouble() ?: 0.0)
            .toInt().coerceIn(0, 100)
        val fuelRange = (pick("fuel", "range") ?: fallback?.fuelRangeKm?.toDouble() ?: 0.0)
            .toInt().coerceAtLeast(0)
        val totalRange = (pick("total", "range") ?: (evRange + fuelRange).takeIf { it > 0 }?.toDouble() ?: fallback?.combinedRangeKm?.toDouble() ?: 0.0)
            .toInt().coerceAtLeast(0)
        val odo = pick("odometer") ?: pick("mileage") ?: fallback?.odometerKm
        val interiorTemp = pick("interior", "temp") ?: fallback?.interiorTempC ?: 24.0

        return VehicleSnapshotEntity(
            timestampMs = System.currentTimeMillis(),
            odometerKm = odo,
            batterySocPct = soc,
            electricRangeKm = evRange,
            fuelPct = fuelPct,
            fuelRangeKm = fuelRange,
            combinedRangeKm = totalRange,
            tireFlKpa = pick("fl", "pressure")?.toInt() ?: fallback?.tireFlKpa ?: 250,
            tireFrKpa = pick("fr", "pressure")?.toInt() ?: fallback?.tireFrKpa ?: 250,
            tireRlKpa = pick("rl", "pressure")?.toInt() ?: fallback?.tireRlKpa ?: 250,
            tireRrKpa = pick("rr", "pressure")?.toInt() ?: fallback?.tireRrKpa ?: 250,
            interiorTempC = interiorTemp,
            targetTempC = fallback?.targetTempC ?: 22.0,
            airQualityIndex = fallback?.airQualityIndex ?: 0,
            isLocked = fallback?.isLocked ?: true,
            locationLabel = fallback?.locationLabel ?: "",
            sourceLabel = "Geely Direto"
        )
    }

    private fun flattenNumbers(node: Any?, prefix: String, out: MutableMap<String, Double>) {
        when (node) {
            is Map<*, *> -> node.forEach { (k, v) ->
                val key = if (prefix.isEmpty()) k.toString() else "${prefix}_${k}"
                flattenNumbers(v, key, out)
            }
            is List<*> -> node.forEachIndexed { i, item ->
                flattenNumbers(item, "${prefix}_$i", out)
            }
            is Number -> out[prefix] = node.toDouble()
            is String -> node.replace(',', '.').toDoubleOrNull()?.let { out[prefix] = it }
        }
    }
}
