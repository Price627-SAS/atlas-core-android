package com.atlascore.android.core.security

import com.atlascore.android.core.model.CustomThemeSpec
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class EncryptedBackupBundle(
    val format: String = "atlas-core-backup-v2.4",
    val saltBase64: String,
    val ivBase64: String,
    val ciphertextBase64: String,
    val integritySha256: String,
    val createdAtIso: String
)

data class BackupPreview(
    val valid: Boolean,
    val format: String,
    val createdAtIso: String,
    val summary: String,
    val payloadJson: String? = null
)

/**
 * Pure JVM password-based AES-256-GCM + PBKDF2 backup codec
 * and compact QR-ready custom theme encoder/decoder.
 * Works identically inside JUnit tests and Android runtime (java.util.Base64 API 26+).
 */
object BackupCrypto {
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val THEME_QR_PREFIX = "atlascore-theme://v1/"

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    fun encryptBackup(plaintextJson: String, password: String, createdAtIso: String): String {
        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val key = deriveKey(password, salt)

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plaintextJson.toByteArray(StandardCharsets.UTF_8))

        val b64 = Base64.getEncoder()
        val bundle = EncryptedBackupBundle(
            saltBase64 = b64.encodeToString(salt),
            ivBase64 = b64.encodeToString(iv),
            ciphertextBase64 = b64.encodeToString(ct),
            integritySha256 = Sha256ChainVerifier.sha256Hex(plaintextJson),
            createdAtIso = createdAtIso
        )
        return json.encodeToString(bundle)
    }

    fun previewAndDecryptBackup(rawContent: String, password: String): BackupPreview {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            return BackupPreview(false, "desconocido", "", "Archivo vacío.")
        }
        // Check if it's an encrypted v2.4 bundle
        val bundle = runCatching { json.decodeFromString<EncryptedBackupBundle>(trimmed) }.getOrNull()
        if (bundle != null && bundle.format.startsWith("atlas-core-backup")) {
            return try {
                val dec = Base64.getDecoder()
                val key = deriveKey(password, dec.decode(bundle.saltBase64))
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, dec.decode(bundle.ivBase64)))
                val plainBytes = cipher.doFinal(dec.decode(bundle.ciphertextBase64))
                val plain = String(plainBytes, StandardCharsets.UTF_8)
                val checkHash = Sha256ChainVerifier.sha256Hex(plain)
                if (checkHash != bundle.integritySha256) {
                    BackupPreview(false, bundle.format, bundle.createdAtIso, "Integridad SHA-256 inválida.")
                } else {
                    BackupPreview(
                        valid = true,
                        format = bundle.format,
                        createdAtIso = bundle.createdAtIso,
                        summary = "Respaldo cifrado verificado (${plain.length} bytes · SHA-256 OK).",
                        payloadJson = plain
                    )
                }
            } catch (_: Exception) {
                BackupPreview(false, bundle.format, bundle.createdAtIso, "Contraseña incorrecta o respaldo dañado.")
            }
        }
        // Plain JSON legacy fallback preview
        return if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            BackupPreview(
                valid = true,
                format = "legacy-json",
                createdAtIso = "no especificado",
                summary = "Respaldo JSON sin cifrar (${trimmed.length} bytes). Compatible con migración.",
                payloadJson = trimmed
            )
        } else {
            BackupPreview(false, "desconocido", "", "Formato de respaldo no reconocido.")
        }
    }

    fun encodeThemeQrPayload(theme: CustomThemeSpec): String {
        val raw = json.encodeToString(theme)
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray(StandardCharsets.UTF_8))
        return "$THEME_QR_PREFIX$encoded"
    }

    fun decodeThemeQrPayload(payload: String): CustomThemeSpec? {
        val clean = payload.trim()
        if (!clean.startsWith(THEME_QR_PREFIX)) return null
        return runCatching {
            val b64 = clean.removePrefix(THEME_QR_PREFIX)
            val decoded = String(Base64.getUrlDecoder().decode(b64), StandardCharsets.UTF_8)
            json.decodeFromString<CustomThemeSpec>(decoded)
        }.getOrNull()
    }
}
