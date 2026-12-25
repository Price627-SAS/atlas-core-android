package com.atlascore.android.core.data

import com.atlascore.android.core.model.StoreModuleSpec
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

enum class SignedModuleStatus(val beginnerLabel: String, val advancedLabel: String) {
    AVAILABLE("Disponible", "Disponible (sin comprobar)"),
    VERIFIED("Comprobado", "Verificado (ECDSA P-256 + SHA-256)"),
    INSTALLED("Instalado", "Instalado y verificado"),
    UPDATE_AVAILABLE("Actualización", "Actualización disponible"),
    REJECTED_SIGNATURE("Rechazado por seguridad", "Rechazado por firma inválida"),
    REVOKED_SECURITY("Revocado por seguridad", "Revocado en lista oficial firmada"),
    OFFLINE("Sin conexión", "Sin conexión al catálogo")
}

data class SignedVerificationOutcome(
    val valid: Boolean,
    val status: SignedModuleStatus,
    val computedSha256: String,
    val reasonBeginner: String,
    val reasonAdvanced: String
)

/**
 * Module I — Real cryptographic verification for online signed module manifests
 * and signed revocation lists.
 * Uses a pinned ECDSA P-256 public key (no private key in APK).
 * Refuses to install/activate any module whose signature or canonical SHA-256 does not match,
 * or whose ID appears in a validly signed revocation list.
 */
object SignedModuleVerifier {

    const val PINNED_KEY_ID = "atlas-catalog-p256-2026"
    const val PINNED_MANIFEST_CATALOG_VERSION = "4.2.3"

    const val PINNED_PUBLIC_KEY_SPKI_B64 =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEQX4PDaQoxw1tz7MROFxhUlcqsKaCYonb+gec3uuoFLPH50Al3POWLKXSxcwoMldOm4Ty6QcQJcJdn1d+Vf4wsQ=="

    const val PINNED_MANIFEST_SIGNATURE_DER_B64 =
        "MEQCIDdsDVauCPUHqKuRLrlypW1XNExzb7HEnYbErwpNe3QPAiByIWC80QC7ufTJ5zVLo42/9Q3KIjGe9JRfnhlzXgRu1A=="

    const val PINNED_REVOCATION_SIGNATURE_DER_B64 =
        "MEYCIQDbIxbhkgY2rt4iQv7pQjnbhy0nrZ2WCnUlPAJNokDxswIhANoSqv6XLVizzX/aJpfeTVgk7eZ21mDND7tdBf1WKlll"

    fun buildCanonicalManifest(
        schemaVersion: Int,
        catalogVersion: String,
        publisher: String,
        modules: List<StoreModuleSpec>
    ): String {
        val modJson = modules.joinToString(",") { m ->
            val sha = m.sha256.ifBlank { DefaultModuleCatalog.computeCanonicalSha256(m) }
            "{\"id\":\"${escapeJson(m.id)}\",\"version\":\"${escapeJson(m.version)}\",\"sha256\":\"${escapeJson(sha)}\"}"
        }
        return "{\"schemaVersion\":$schemaVersion,\"catalogVersion\":\"${escapeJson(catalogVersion)}\",\"publisher\":\"${escapeJson(publisher)}\",\"modules\":[$modJson]}"
    }

    fun buildCanonicalRevocationList(
        schemaVersion: Int,
        revocationVersion: String,
        updatedAt: String,
        publisher: String,
        revokedIds: List<String>
    ): String {
        val ids = revokedIds.joinToString(",") { "\"${escapeJson(it)}\"" }
        return "{\"schemaVersion\":$schemaVersion,\"revocationVersion\":\"${escapeJson(revocationVersion)}\",\"updatedAt\":\"${escapeJson(updatedAt)}\",\"publisher\":\"${escapeJson(publisher)}\",\"revokedIds\":[$ids]}"
    }

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(text.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyManifestSignature(
        canonicalManifest: String,
        signatureDerB64: String,
        publicKeySpkiB64: String = PINNED_PUBLIC_KEY_SPKI_B64
    ): SignedVerificationOutcome {
        val computedHash = sha256Hex(canonicalManifest)
        if (signatureDerB64.isBlank()) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedHash,
                reasonBeginner = "Este complemento no tiene comprobante de seguridad y fue bloqueado.",
                reasonAdvanced = "Rechazado: falta firma ECDSA P-256."
            )
        }
        return runCatching {
            val keyBytes = Base64.getDecoder().decode(publicKeySpkiB64.trim())
            val sigBytes = Base64.getDecoder().decode(signatureDerB64.trim())
            val pubKey: PublicKey = KeyFactory.getInstance("EC")
                .generatePublic(X509EncodedKeySpec(keyBytes))
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(pubKey)
            verifier.update(canonicalManifest.toByteArray(StandardCharsets.UTF_8))
            val ok = verifier.verify(sigBytes)
            if (ok) {
                SignedVerificationOutcome(
                    valid = true,
                    status = SignedModuleStatus.VERIFIED,
                    computedSha256 = computedHash,
                    reasonBeginner = "Complemento comprobado antes de instalarse.",
                    reasonAdvanced = "Firma ECDSA P-256 válida · keyId=$PINNED_KEY_ID · sha256=${computedHash.take(16)}…"
                )
            } else {
                SignedVerificationOutcome(
                    valid = false,
                    status = SignedModuleStatus.REJECTED_SIGNATURE,
                    computedSha256 = computedHash,
                    reasonBeginner = "La comprobación de seguridad falló. No se instaló nada.",
                    reasonAdvanced = "Firma ECDSA P-256 inválida (sha256=${computedHash.take(12)}…)."
                )
            }
        }.getOrElse { err ->
            SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedHash,
                reasonBeginner = "No se pudo comprobar la seguridad del complemento; quedó bloqueado.",
                reasonAdvanced = "Error verificando firma ECDSA: ${err.javaClass.simpleName}"
            )
        }
    }

    fun verifyRevocationListSignature(
        revocation: SignedRevocationPayload,
        publicKeySpkiB64: String = PINNED_PUBLIC_KEY_SPKI_B64
    ): SignedVerificationOutcome {
        val canonical = buildCanonicalRevocationList(
            schemaVersion = revocation.schemaVersion,
            revocationVersion = revocation.revocationVersion,
            updatedAt = revocation.updatedAt,
            publisher = revocation.publisher,
            revokedIds = revocation.revokedIds
        )
        return verifyManifestSignature(
            canonicalManifest = canonical,
            signatureDerB64 = revocation.signatureDerB64.orEmpty(),
            publicKeySpkiB64 = publicKeySpkiB64
        )
    }

    fun verifyModuleBeforeInstall(
        module: StoreModuleSpec,
        canonicalManifest: String,
        signatureDerB64: String,
        publicKeySpkiB64: String = PINNED_PUBLIC_KEY_SPKI_B64,
        revokedIds: Set<String> = emptySet()
    ): SignedVerificationOutcome {
        if (module.id in revokedIds) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REVOKED_SECURITY,
                computedSha256 = DefaultModuleCatalog.computeCanonicalSha256(module),
                reasonBeginner = "Este complemento fue retirado por seguridad y ya no se puede activar.",
                reasonAdvanced = "Módulo revocado en lista oficial firmada (${module.id})."
            )
        }
        val hashCheck = DefaultModuleCatalog.verifyModuleIntegrity(module)
        if (!hashCheck.valid) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = hashCheck.computedSha256,
                reasonBeginner = "El archivo del complemento cambió y fue rechazado por seguridad.",
                reasonAdvanced = hashCheck.reason
            )
        }
        return verifyManifestSignature(canonicalManifest, signatureDerB64, publicKeySpkiB64)
    }

    private fun escapeJson(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
}
