package com.atlascore.android.core.data

import com.atlascore.android.core.model.StoreModuleSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.io.File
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

data class ManifestModuleEntry(
    val id: String,
    val version: String,
    val sha256: String
)

data class ParsedCanonicalManifest(
    val schemaVersion: Int,
    val catalogVersion: String,
    val publisher: String,
    val entriesById: Map<String, ManifestModuleEntry>
)

/**
 * SEC-01 — Cryptographic verification for online signed module manifests
 * and signed revocation lists.
 * Uses a pinned ECDSA P-256 public key (no private key in APK).
 * Strictly enforces:
 *  - valid ECDSA P-256 manifest signature (no missing/malformed signatures),
 *  - strict manifest JSON structure (no missing/blank fields, no duplicate IDs, valid 64-hex SHA-256),
 *  - exact binding between module.id, module.version, module.sha256, computed canonical SHA-256, and signed manifest entry,
 *  - constant-time hash comparisons (MessageDigest.isEqual),
 *  - anti-rollback on module version and catalog version,
 *  - ID and versioned revocation checks even when the manifest signature is valid,
 *  - path traversal guards for safe module extraction/storage paths.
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

    private val sha256HexRegex = Regex("^[0-9a-fA-F]{64}$")
    private val versionRegex = Regex("^\\d+(?:\\.\\d+)*$")
    private val windowsDriveRegex = Regex("^[a-zA-Z]:")
    private val strictJson = Json { ignoreUnknownKeys = false }

    fun isValidSha256Hex(value: String): Boolean = sha256HexRegex.matches(value.trim())

    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean = MessageDigest.isEqual(a, b)

    fun constantTimeEqualsHex(a: String, b: String): Boolean {
        val normA = a.trim().lowercase()
        val normB = b.trim().lowercase()
        if (!sha256HexRegex.matches(normA) || !sha256HexRegex.matches(normB)) return false
        return MessageDigest.isEqual(
            normA.toByteArray(StandardCharsets.US_ASCII),
            normB.toByteArray(StandardCharsets.US_ASCII)
        )
    }

    /**
     * Parses strictly numeric dotted versions (e.g. "4.2.9" vs "4.2.10").
     * Returns negative if a < b, 0 if equal, positive if a > b, or null if either is malformed.
     */
    fun compareVersions(a: String, b: String): Int? {
        val cleanA = a.trim()
        val cleanB = b.trim()
        if (!versionRegex.matches(cleanA) || !versionRegex.matches(cleanB)) return null
        val partsA = cleanA.split('.').map { it.toLongOrNull() ?: return null }
        val partsB = cleanB.split('.').map { it.toLongOrNull() ?: return null }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0L }
            val vb = partsB.getOrElse(i) { 0L }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun isRevoked(
        moduleId: String,
        moduleVersion: String,
        revokedIds: Set<String>,
        revokedVersions: Set<String> = emptySet()
    ): Boolean {
        val id = moduleId.trim()
        val ver = moduleVersion.trim()
        if (id.isEmpty()) return true
        val versionedAt = "$id@$ver"
        val versionedColon = "$id:$ver"
        return id in revokedIds ||
            versionedAt in revokedIds ||
            versionedColon in revokedIds ||
            id in revokedVersions ||
            versionedAt in revokedVersions ||
            versionedColon in revokedVersions
    }

    /**
     * Strictly parses a canonical manifest JSON string.
     * Rejects missing/blank fields, invalid schemaVersion, malformed versions, malformed SHA-256 hashes,
     * empty modules list, and duplicate module IDs.
     */
    fun parseManifestModulesStrict(canonicalManifest: String): Result<ParsedCanonicalManifest> = runCatching {
        require(canonicalManifest.isNotBlank()) { "El manifiesto está vacío." }
        val root = strictJson.parseToJsonElement(canonicalManifest) as? JsonObject
            ?: throw IllegalArgumentException("El manifiesto no es un objeto JSON válido.")

        val schemaVersion = (root["schemaVersion"] as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
            ?: throw IllegalArgumentException("Falta schemaVersion válido en el manifiesto.")
        require(schemaVersion > 0) { "schemaVersion inválido en el manifiesto." }

        val catalogVersion = (root["catalogVersion"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
            ?.takeIf { versionRegex.matches(it) }
            ?: throw IllegalArgumentException("Falta catalogVersion válido en el manifiesto.")

        val publisher = (root["publisher"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("Falta publisher en el manifiesto.")

        val modulesArr = root["modules"] as? JsonArray
            ?: throw IllegalArgumentException("Falta lista modules en el manifiesto.")
        require(modulesArr.isNotEmpty()) { "La lista de módulos del manifiesto está vacía." }

        val entries = linkedMapOf<String, ManifestModuleEntry>()
        for (elem in modulesArr) {
            val obj = elem as? JsonObject
                ?: throw IllegalArgumentException("Entrada de módulo mal formada en el manifiesto.")
            val id = (obj["id"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: throw IllegalArgumentException("Módulo sin id en el manifiesto.")
            val version = (obj["version"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
                ?.takeIf { versionRegex.matches(it) }
                ?: throw IllegalArgumentException("Módulo '$id' con versión inválida en el manifiesto.")
            val sha = (obj["sha256"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
                ?.takeIf { isValidSha256Hex(it) }
                ?: throw IllegalArgumentException("Módulo '$id' con SHA-256 inválido o ausente en el manifiesto.")
            if (entries.containsKey(id)) {
                throw IllegalArgumentException("ID de módulo duplicado en el manifiesto: $id")
            }
            entries[id] = ManifestModuleEntry(id = id, version = version, sha256 = sha.lowercase())
        }

        ParsedCanonicalManifest(
            schemaVersion = schemaVersion,
            catalogVersion = catalogVersion,
            publisher = publisher,
            entriesById = entries
        )
    }

    /**
     * Guards module extraction/storage against path traversal attacks.
     * Rejects absolute paths, null bytes, backslashes, encoded traversal sequences, "."/"..",
     * empty segments, Windows drive prefixes, and canonical escapes outside baseDir.
     */
    fun resolveSafeModulePath(baseDir: File, relativePath: String): Result<File> = runCatching {
        val raw = relativePath
        require(raw.isNotBlank()) { "Ruta vacía." }
        require('\u0000' !in raw) { "Ruta con byte nulo rechazada." }
        require('\\' !in raw) { "Separador inválido en la ruta." }
        require(!raw.startsWith('/')) { "No se permiten rutas absolutas." }
        require(!windowsDriveRegex.containsMatchIn(raw)) { "Prefijo de unidad no permitido." }
        val lower = raw.lowercase()
        require(!lower.contains("%2e") && !lower.contains("%2f") && !lower.contains("%5c")) {
            "Secuencia codificada no permitida en la ruta."
        }
        val segments = raw.split('/')
        require(segments.all { it.isNotEmpty() && it != "." && it != ".." }) {
            "Segmento de ruta no permitido."
        }

        val canonicalBase = baseDir.canonicalFile
        val candidate = File(canonicalBase, raw).canonicalFile
        val basePrefix = canonicalBase.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        require(candidate.path.startsWith(basePrefix)) {
            "La ruta intenta salir del directorio seguro de módulos."
        }
        candidate
    }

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
        if (canonicalManifest.isBlank() || signatureDerB64.isBlank()) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedHash,
                reasonBeginner = "Este complemento no tiene comprobante de seguridad y fue bloqueado.",
                reasonAdvanced = "Rechazado: falta manifiesto o firma ECDSA P-256."
            )
        }
        return runCatching {
            val keyBytes = Base64.getDecoder().decode(publicKeySpkiB64.trim())
            val sigBytes = Base64.getDecoder().decode(signatureDerB64.trim())
            require(sigBytes.isNotEmpty()) { "Firma vacía" }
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
        revokedIds: Set<String> = emptySet(),
        installedVersion: String? = null,
        revokedVersions: Set<String> = emptySet(),
        minimumCatalogVersion: String? = null,
        expectedPublisher: String? = null
    ): SignedVerificationOutcome {
        val computedModuleHash = if (module.id.isNotBlank() && module.version.isNotBlank()) {
            DefaultModuleCatalog.computeCanonicalSha256(module)
        } else {
            ""
        }

        // 1. Validate required module fields & SHA-256 format (fail closed)
        if (module.id.isBlank() || module.version.isBlank() || compareVersions(module.version, "0") == null) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedModuleHash,
                reasonBeginner = "Faltan datos válidos del complemento; no se instaló nada.",
                reasonAdvanced = "Rechazado: id o versión ausente/mal formada en el módulo."
            )
        }
        if (!isValidSha256Hex(module.sha256)) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedModuleHash,
                reasonBeginner = "El código de seguridad del complemento no es válido; quedó bloqueado.",
                reasonAdvanced = "Rechazado: SHA-256 del módulo ausente o mal formado (se exigen 64 caracteres hex)."
            )
        }

        // 2. Reject revoked module ID or revoked specific version even if signature is valid
        if (isRevoked(module.id, module.version, revokedIds, revokedVersions)) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REVOKED_SECURITY,
                computedSha256 = computedModuleHash,
                reasonBeginner = "Este complemento o versión fue retirado por seguridad y no se puede activar.",
                reasonAdvanced = "Módulo revocado en lista oficial firmada (${module.id}@${module.version})."
            )
        }

        // 3. Reject unsigned/invalid manifest signature first
        val sigOutcome = verifyManifestSignature(canonicalManifest, signatureDerB64, publicKeySpkiB64)
        if (!sigOutcome.valid) {
            return sigOutcome
        }

        // 4. Parse manifest strictly (no missing fields, malformed hashes, or duplicate IDs)
        val parsed = parseManifestModulesStrict(canonicalManifest).getOrElse { err ->
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedModuleHash,
                reasonBeginner = "La lista oficial está incompleta o dañada; no se instaló nada.",
                reasonAdvanced = "Manifiesto firmado rechazado: ${err.message}"
            )
        }

        // 5. Optional publisher binding
        if (!expectedPublisher.isNullOrBlank() && parsed.publisher != expectedPublisher.trim()) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedModuleHash,
                reasonBeginner = "El origen de la lista oficial no coincide; se bloqueó la instalación.",
                reasonAdvanced = "Publisher no coincide (esperado='$expectedPublisher', recibido='${parsed.publisher}')."
            )
        }

        // 6. Anti-rollback on catalog version
        if (!minimumCatalogVersion.isNullOrBlank()) {
            val catCmp = compareVersions(parsed.catalogVersion, minimumCatalogVersion)
            if (catCmp == null || catCmp < 0) {
                return SignedVerificationOutcome(
                    valid = false,
                    status = SignedModuleStatus.REJECTED_SIGNATURE,
                    computedSha256 = computedModuleHash,
                    reasonBeginner = "Se bloqueó una lista antigua para evitar volver a una versión insegura.",
                    reasonAdvanced = "Anti-rollback catálogo: ${parsed.catalogVersion} < $minimumCatalogVersion."
                )
            }
        }

        // 7. Exact binding: module.id, module.version and constant-time module.sha256 in signed manifest
        val manifestEntry = parsed.entriesById[module.id]
            ?: return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedModuleHash,
                reasonBeginner = "Este complemento no aparece en la lista oficial comprobada y fue bloqueado.",
                reasonAdvanced = "Rechazado: module.id '${module.id}' no existe en el manifiesto firmado."
            )

        if (module.version.trim() != manifestEntry.version) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedModuleHash,
                reasonBeginner = "La versión del complemento no coincide con la lista oficial; fue bloqueado.",
                reasonAdvanced = "Rechazado: versión '${module.version}' != manifiesto '${manifestEntry.version}' para ${module.id}."
            )
        }

        if (!constantTimeEqualsHex(module.sha256, manifestEntry.sha256)) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = computedModuleHash,
                reasonBeginner = "El código de seguridad del complemento no coincide con el oficial; fue bloqueado.",
                reasonAdvanced = "Rechazado: sha256 del módulo no coincide con el sha256 firmado en el manifiesto (${module.id})."
            )
        }

        // 8. Constant-time integrity check against computed canonical module SHA-256
        val hashCheck = DefaultModuleCatalog.verifyModuleIntegrity(module)
        if (!hashCheck.valid || !constantTimeEqualsHex(hashCheck.computedSha256, manifestEntry.sha256)) {
            return SignedVerificationOutcome(
                valid = false,
                status = SignedModuleStatus.REJECTED_SIGNATURE,
                computedSha256 = hashCheck.computedSha256,
                reasonBeginner = "El archivo del complemento cambió y fue rechazado por seguridad.",
                reasonAdvanced = hashCheck.reason
            )
        }

        // 9. Anti-rollback on module version against currently installed/accepted version
        if (!installedVersion.isNullOrBlank()) {
            val modCmp = compareVersions(module.version, installedVersion)
            if (modCmp == null || modCmp < 0) {
                return SignedVerificationOutcome(
                    valid = false,
                    status = SignedModuleStatus.REJECTED_SIGNATURE,
                    computedSha256 = hashCheck.computedSha256,
                    reasonBeginner = "No se permite volver a una versión anterior de este complemento por seguridad.",
                    reasonAdvanced = "Anti-rollback módulo (${module.id}): ${module.version} < $installedVersion."
                )
            }
        }

        return sigOutcome.copy(computedSha256 = hashCheck.computedSha256)
    }

    private fun escapeJson(value: String): String = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
}
