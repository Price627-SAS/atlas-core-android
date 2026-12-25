package com.atlascore.android.core.data

import com.atlascore.android.core.model.StoreModuleSpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

@Serializable
data class StoreCatalogPayload(
    val schemaVersion: Int = 1,
    val catalogVersion: String = "4.2.2",
    val updatedAt: String = "2026-12-24T00:00:00Z",
    val publisher: String = "Price627-SAS",
    val sourceUrl: String = DefaultModuleCatalog.OFFICIAL_CATALOG_URL,
    val modules: List<StoreModuleSpec> = emptyList(),
    val signatureBase64: String? = null
)

data class ModuleValidationResult(
    val valid: Boolean,
    val computedSha256: String,
    val reason: String
)

/**
 * Atlas Core v4.0.0 Module Store catalog matching docs/modules.json 1:1.
 * Provides offline-ready curated modules, canonical SHA-256 verification,
 * and JSON import/export helpers.
 */
object DefaultModuleCatalog {

    const val OFFICIAL_CATALOG_URL =
        "https://raw.githubusercontent.com/Price627-SAS/atlas-core-android/main/docs/modules.json"

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    val curatedModules: List<StoreModuleSpec> = listOf(
        StoreModuleSpec(
            id = "store.magicos_gaming_unleashed",
            version = "4.0.0",
            title = "MagicOS / Honor Gaming Unleashed",
            category = "Juegos",
            description = "Perfil seguro UID 2000 para Honor/MagicOS: escalas 0.2x, peak_refresh_rate 120 Hz, desactiva escaneo Wi-Fi y aplica game_overlay compatible con fallback wm size.",
            preconditions = listOf("Shizuku UID 2000", "Honor / MagicOS o AOSP compatible"),
            snapshotKeys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale", "peak_refresh_rate", "wifi_scan_throttle_enabled"),
            rollbackStrategy = "Restaurar escalas previas, Hz y escaneo Wi-Fi vía P-S-E-V-J",
            commands = listOf(
                "settings put global window_animation_scale 0.2",
                "settings put global transition_animation_scale 0.2",
                "settings put global animator_duration_scale 0.2",
                "settings put global wifi_scan_throttle_enabled 0",
                "settings put system peak_refresh_rate 120"
            ),
            tags = listOf("honor", "magicos", "gaming", "120hz"),
            sha256 = "5a8d4ad0809bb471cc93650e9c4675cae186f3ab71c518a89e88ecaddd5a198f"
        ),
        StoreModuleSpec(
            id = "store.competitive_120hz_low_latency",
            version = "4.0.0",
            title = "Competitive 120Hz Low-Latency",
            category = "Pantalla y tacto",
            description = "Animaciones instantáneas 0.0x, panel a 120 Hz sostenido y prioridad Wi-Fi baja latencia para shooters competitivos.",
            preconditions = listOf("Panel ≥ 120 Hz", "Shizuku UID 2000"),
            snapshotKeys = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale", "peak_refresh_rate", "min_refresh_rate"),
            rollbackStrategy = "Restaurar valores de animación y frecuencia LTPO originales",
            commands = listOf(
                "settings put global window_animation_scale 0.0",
                "settings put global transition_animation_scale 0.0",
                "settings put global animator_duration_scale 0.0",
                "settings put system peak_refresh_rate 120",
                "settings put system min_refresh_rate 120"
            ),
            tags = listOf("fps", "120hz", "competitive", "touch"),
            sha256 = "c26ff0cc06cf8255416d32247abde9ad351c076315b442402893ea4e1e45b089"
        ),
        StoreModuleSpec(
            id = "store.thermal_shield_pro",
            version = "4.0.0",
            title = "Thermal Shield Pro",
            category = "Batería",
            description = "Protección térmica preventiva: activa ahorro adaptativo, baja a 60 Hz y habilita congelador de procesos en caché para enfriar sesiones largas.",
            preconditions = listOf("Shizuku UID 2000", "Temp ≥ 39 °C recomendada"),
            snapshotKeys = listOf("peak_refresh_rate", "adaptive_battery_management_enabled", "cached_apps_freezer"),
            rollbackStrategy = "Restaurar frecuencia previa y cached_apps_freezer a device_default",
            commands = listOf(
                "settings put system peak_refresh_rate 60",
                "settings put global adaptive_battery_management_enabled 1",
                "settings put global cached_apps_freezer enabled",
                "cmd power set-fixed-performance-mode-enabled false"
            ),
            tags = listOf("thermal", "cooling", "battery", "shield"),
            sha256 = "c5acf484c8c7a10fb293734376ab9265fbe105000676edd26d31e0b1cd238e4a"
        ),
        StoreModuleSpec(
            id = "store.aot_shader_precompiler",
            version = "4.0.0",
            title = "AOT Shader Pre-Compiler",
            category = "Optimización",
            description = "Pre-compila perfiles ART speed-profile y limpia cachés temporales del sistema para reducir micro-tirones al abrir juegos pesados.",
            readOnlyFallback = false,
            preconditions = listOf("Shizuku UID 2000", "Temp ≤ 38 °C y batería ≥ 30%"),
            snapshotKeys = listOf("art.last_compile_job"),
            rollbackStrategy = "Operación idempotente del runtime ART de Android",
            commands = listOf(
                "pm trim-caches 256M internal",
                "cmd package bg-dexopt-job"
            ),
            tags = listOf("art", "aot", "shaders", "stutter"),
            sha256 = "dbbf28f2e37eeebb10c957359d7c88bb868a94c28a635c3e2ca5a890f18658dc"
        ),
        StoreModuleSpec(
            id = "store.zero_ping_firewall_pack",
            version = "4.0.0",
            title = "Zero-Ping Firewall Pack",
            category = "Red",
            description = "Configura DNS sobre TLS rápido (Cloudflare 1.1.1.1) y desactiva escaneos Wi-Fi en segundo plano para estabilizar la latencia en partida.",
            preconditions = listOf("Confirmación previa de cambio DNS", "Shizuku UID 2000"),
            snapshotKeys = listOf("private_dns_mode", "private_dns_specifier", "wifi_scan_throttle_enabled"),
            rollbackStrategy = "Restaurar modo y servidor DNS previo más wifi_scan_throttle_enabled",
            commands = listOf(
                "settings put global private_dns_mode hostname",
                "settings put global private_dns_specifier one.one.one.one",
                "settings put global wifi_scan_throttle_enabled 0"
            ),
            tags = listOf("dns", "ping", "wifi", "firewall"),
            sha256 = "e84b5596815624f4eb0a8033aeee3594a131c5bf2cf1d6b19152e3a2782b3f06"
        ),
        StoreModuleSpec(
            id = "store.oled_safe_pro_hud",
            version = "4.0.0",
            title = "OLED Safe Pro HUD",
            category = "Pantalla y tacto",
            description = "Optimiza paneles OLED/AMOLED activando luz cálida nocturna opcional, desactivando AOD durante juego y preparando Pixel Shift ±2 px / 45 s.",
            preconditions = listOf("Panel OLED/AMOLED", "Shizuku UID 2000"),
            snapshotKeys = listOf("doze_always_on", "disable_window_blurs"),
            rollbackStrategy = "Restaurar AOD y blur de ventanas al salir del perfil",
            commands = listOf(
                "settings put secure doze_always_on 0",
                "settings put global disable_window_blurs 1"
            ),
            tags = listOf("oled", "burn-in", "hud", "amoled"),
            sha256 = "e6a8adec57353c2bc5b1e05ef82ada18b60275e9784327315ba80f1b79197769"
        )
    )

    fun computeCanonicalSha256(module: StoreModuleSpec): String {
        val cmds = module.commands.joinToString(",") { "\"${escapeJson(it)}\"" }
        val keys = module.snapshotKeys.joinToString(",") { "\"${escapeJson(it)}\"" }
        val canonical = "{\"commands\":[$cmds],\"id\":\"${escapeJson(module.id)}\",\"snapshotKeys\":[$keys],\"version\":\"${escapeJson(module.version)}\"}"
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(canonical.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyModuleIntegrity(module: StoreModuleSpec): ModuleValidationResult {
        if (module.id.isBlank() || module.version.isBlank()) {
            return ModuleValidationResult(false, "", "ID o versión vacíos en contrato del módulo.")
        }
        val computed = computeCanonicalSha256(module)
        if (module.sha256.isBlank()) {
            return ModuleValidationResult(false, computed, "Falta hash SHA-256 en el módulo.")
        }
        return if (computed.equals(module.sha256.trim(), ignoreCase = true)) {
            ModuleValidationResult(true, computed, "Integridad SHA-256 verificada.")
        } else {
            ModuleValidationResult(false, computed, "Hash SHA-256 no coincide (esperado ${module.sha256.take(12)}…, calculado ${computed.take(12)}…).")
        }
    }

    fun exportModuleJson(module: StoreModuleSpec): String {
        val signed = if (module.sha256.isBlank()) module.copy(sha256 = computeCanonicalSha256(module)) else module
        return json.encodeToString(signed)
    }

    fun importModuleJson(rawJson: String): Result<StoreModuleSpec> = runCatching {
        val spec = json.decodeFromString<StoreModuleSpec>(rawJson)
        val check = verifyModuleIntegrity(spec)
        if (!check.valid) throw IllegalArgumentException(check.reason)
        spec
    }

    fun parseCatalogJson(rawJson: String): Result<StoreCatalogPayload> = runCatching {
        json.decodeFromString<StoreCatalogPayload>(rawJson)
    }

    fun catalogSigningBytes(payload: StoreCatalogPayload): ByteArray {
        val canonicalJson = json.encodeToString(payload.copy(signatureBase64 = null))
        return canonicalJson.toByteArray(StandardCharsets.UTF_8)
    }

    fun isValidEd25519PublicKey(publicKeyBase64: String): Boolean {
        val trimmed = publicKeyBase64.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val bytes = Base64.getDecoder().decode(trimmed)
            KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(bytes))
            true
        }.getOrDefault(false)
    }

    fun verifyCatalogSignature(
        payload: StoreCatalogPayload,
        trustedPublicKeys: Set<String>
    ): Boolean {
        val sigB64 = payload.signatureBase64?.trim().orEmpty()
        if (sigB64.isEmpty() || trustedPublicKeys.isEmpty()) return false
        val sigBytes = runCatching { Base64.getDecoder().decode(sigB64) }.getOrNull() ?: return false
        val data = catalogSigningBytes(payload)
        return trustedPublicKeys.any { keyB64 ->
            runCatching {
                val keyBytes = Base64.getDecoder().decode(keyB64.trim())
                val pub = KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(keyBytes))
                val verifier = Signature.getInstance("Ed25519")
                verifier.initVerify(pub)
                verifier.update(data)
                verifier.verify(sigBytes)
            }.getOrDefault(false)
        }
    }

    private fun escapeJson(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
}
