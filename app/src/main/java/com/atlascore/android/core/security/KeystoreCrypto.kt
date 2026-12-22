package com.atlascore.android.core.security

import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.EncryptedEnvelope
import com.atlascore.android.core.model.JournalEntry
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object Sha256ChainVerifier {
    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(input.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun computeEntryHash(
        prevHash: String,
        id: String,
        timestampIso: String,
        command: String,
        status: String,
        ciphertextBase64: String
    ): String {
        return sha256Hex("$prevHash|$id|$timestampIso|$command|$status|$ciphertextBase64")
    }

    data class ChainCheckResult(val valid: Boolean, val checked: Int, val brokenAtId: String? = null)

    fun verify(entries: List<JournalEntry>): ChainCheckResult {
        val ordered = entries.sortedBy { it.seq }
        var expectedPrev = AtlasDefaults.GENESIS_HASH
        for (entry in ordered) {
            if (entry.prevHash != expectedPrev) {
                return ChainCheckResult(false, ordered.size, entry.id)
            }
            val ct = entry.encrypted?.ciphertextBase64 ?: ""
            val recomputed = computeEntryHash(
                prevHash = entry.prevHash,
                id = entry.id,
                timestampIso = entry.timestampIso,
                command = entry.command,
                status = entry.status.name,
                ciphertextBase64 = ct
            )
            if (recomputed != entry.hash) {
                return ChainCheckResult(false, ordered.size, entry.id)
            }
            expectedPrev = entry.hash
        }
        return ChainCheckResult(true, ordered.size, null)
    }
}

/**
 * Hardware-backed AES-256-GCM using Android Keystore.
 * Uses StrongBox when available on device; falls back cleanly to TEE.
 */
class KeystoreCrypto(
    private val keyAlias: String = "atlas_core_journal_aes256_v2",
    private val packageManager: PackageManager? = null
) {
    private val provider = "AndroidKeyStore"
    private val transformation = "AES/GCM/NoPadding"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(provider).apply { load(null) }
        val existing = ks.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val useStrongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            packageManager?.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE) == true

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, provider)
        val builder = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }

        return try {
            keyGenerator.init(builder.build())
            keyGenerator.generateKey()
        } catch (_: Exception) {
            // Clean TEE fallback if StrongBox rejects key generation
            val teeBuilder = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
            keyGenerator.init(teeBuilder.build())
            keyGenerator.generateKey()
        }
    }

    fun encrypt(plaintext: String, id: String, timestampIso: String): EncryptedEnvelope {
        val cipher = Cipher.getInstance(transformation)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val aad = "$id|$timestampIso"
        cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
        val ct = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return EncryptedEnvelope(
            ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP),
            ciphertextBase64 = Base64.encodeToString(ct, Base64.NO_WRAP),
            aad = aad
        )
    }

    fun decrypt(envelope: EncryptedEnvelope): String {
        val cipher = Cipher.getInstance(transformation)
        val iv = Base64.decode(envelope.ivBase64, Base64.NO_WRAP)
        val ct = Base64.decode(envelope.ciphertextBase64, Base64.NO_WRAP)
        val spec = GCMParameterSpec(128, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), spec)
        cipher.updateAAD(envelope.aad.toByteArray(StandardCharsets.UTF_8))
        val plain = cipher.doFinal(ct)
        return String(plain, StandardCharsets.UTF_8)
    }
}
