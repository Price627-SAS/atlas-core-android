package com.atlascore.android

import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.data.SignedModuleStatus
import com.atlascore.android.core.data.SignedModuleVerifier
import com.atlascore.android.core.model.StoreModuleSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/**
 * SEC-01 unit tests for SignedModuleVerifier:
 * - valid signed manifest + matching module.id / version / sha256
 * - different module.id (not present in signed manifest)
 * - different module.sha256 (even if module self-hash is internally consistent)
 * - invalid / missing / wrong-key ECDSA P-256 signature
 * - malformed hash / missing manifest field / duplicate manifest ID
 * - anti-rollback (module version and catalog version)
 * - revocation by ID and by specific version even when signature is valid
 * - constant-time hex equality and path traversal guards
 */
class Sec01SignedModuleVerifierTest {

    private fun generateP256KeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        return kpg.generateKeyPair()
    }

    private fun signDerB64(keyPair: KeyPair, data: String): String {
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(keyPair.private)
        signer.update(data.toByteArray(StandardCharsets.UTF_8))
        return Base64.getEncoder().encodeToString(signer.sign())
    }

    private fun publicKeySpkiB64(keyPair: KeyPair): String =
        Base64.getEncoder().encodeToString(keyPair.public.encoded)

    private fun buildSignedModule(
        id: String = "store.test_sec01",
        version: String = "1.2.0",
        commands: List<String> = listOf("settings put global window_animation_scale 0.5")
    ): StoreModuleSpec {
        val base = StoreModuleSpec(
            id = id,
            version = version,
            title = "Test Module",
            category = "Seguridad",
            description = "Prueba SEC-01",
            requiresUid2000 = false,
            readOnlyFallback = true,
            reversible = true,
            thermalLevel = "normal",
            experimental = false,
            preconditions = emptyList(),
            snapshotKeys = listOf("window_animation_scale"),
            rollbackStrategy = "Restaurar valor previo",
            commands = commands,
            tags = emptyList(),
            sha256 = "",
            actionKey = "",
            riskLevel = "Seguro",
            requiredBridge = "Ninguno",
            beginnerSummary = "Prueba de seguridad",
            advancedDetail = "SEC-01"
        )
        return base.copy(sha256 = DefaultModuleCatalog.computeCanonicalSha256(base))
    }

    @Test
    fun validModuleMatchingSignedManifestPasses() {
        val kp = generateP256KeyPair()
        val module = buildSignedModule(id = "store.good", version = "1.2.0")
        val manifest = SignedModuleVerifier.buildCanonicalManifest(
            schemaVersion = 1,
            catalogVersion = "2.0.0",
            publisher = "Price627-SAS",
            modules = listOf(module)
        )
        val sig = signDerB64(kp, manifest)

        val outcome = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = module,
            canonicalManifest = manifest,
            signatureDerB64 = sig,
            publicKeySpkiB64 = publicKeySpkiB64(kp),
            installedVersion = "1.1.0",
            minimumCatalogVersion = "2.0.0",
            expectedPublisher = "Price627-SAS"
        )
        assertTrue(outcome.valid)
        assertEquals(SignedModuleStatus.VERIFIED, outcome.status)
    }

    @Test
    fun pinnedCatalogModulePassesHardenedVerifier() {
        val module = DefaultModuleCatalog.curatedModules.first()
        val manifest = SignedModuleVerifier.buildCanonicalManifest(
            schemaVersion = 1,
            catalogVersion = SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION,
            publisher = "Price627-SAS",
            modules = DefaultModuleCatalog.curatedModules
        )
        val outcome = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = module,
            canonicalManifest = manifest,
            signatureDerB64 = SignedModuleVerifier.PINNED_MANIFEST_SIGNATURE_DER_B64,
            minimumCatalogVersion = SignedModuleVerifier.PINNED_MANIFEST_CATALOG_VERSION,
            expectedPublisher = "Price627-SAS"
        )
        assertTrue(outcome.valid)
        assertEquals(SignedModuleStatus.VERIFIED, outcome.status)
    }

    @Test
    fun rejectsModuleWithDifferentIdNotInSignedManifest() {
        val kp = generateP256KeyPair()
        val official = buildSignedModule(id = "store.official", version = "1.2.0")
        val impostor = buildSignedModule(id = "store.impostor", version = "1.2.0")
        val manifest = SignedModuleVerifier.buildCanonicalManifest(1, "2.0.0", "Price627-SAS", listOf(official))
        val sig = signDerB64(kp, manifest)

        val outcome = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = impostor,
            canonicalManifest = manifest,
            signatureDerB64 = sig,
            publicKeySpkiB64 = publicKeySpkiB64(kp)
        )
        assertFalse(outcome.valid)
        assertEquals(SignedModuleStatus.REJECTED_SIGNATURE, outcome.status)
    }

    @Test
    fun rejectsModuleWithDifferentSha256EvenWhenSelfHashIsValid() {
        val kp = generateP256KeyPair()
        val official = buildSignedModule(
            id = "store.same_id",
            version = "1.2.0",
            commands = listOf("settings put global window_animation_scale 0.5")
        )
        // Attacker supplies a module with the same ID/version and a matching self-computed SHA-256,
        // but different commands (so its hash differs from the hash inside the signed manifest).
        val swapped = buildSignedModule(
            id = "store.same_id",
            version = "1.2.0",
            commands = listOf("settings put global window_animation_scale 9.9")
        )
        val manifest = SignedModuleVerifier.buildCanonicalManifest(1, "2.0.0", "Price627-SAS", listOf(official))
        val sig = signDerB64(kp, manifest)

        val outcome = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = swapped,
            canonicalManifest = manifest,
            signatureDerB64 = sig,
            publicKeySpkiB64 = publicKeySpkiB64(kp)
        )
        assertFalse(outcome.valid)
        assertEquals(SignedModuleStatus.REJECTED_SIGNATURE, outcome.status)
    }

    @Test
    fun rejectsInvalidMissingAndWrongKeySignatures() {
        val kp = generateP256KeyPair()
        val wrongKp = generateP256KeyPair()
        val module = buildSignedModule()
        val manifest = SignedModuleVerifier.buildCanonicalManifest(1, "2.0.0", "Price627-SAS", listOf(module))
        val validSig = signDerB64(kp, manifest)
        val wrongSig = signDerB64(wrongKp, manifest)

        assertFalse(
            SignedModuleVerifier.verifyModuleBeforeInstall(module, manifest, wrongSig, publicKeySpkiB64(kp)).valid
        )
        assertFalse(
            SignedModuleVerifier.verifyModuleBeforeInstall(module, manifest, "", publicKeySpkiB64(kp)).valid
        )
        val corrupted = validSig.dropLast(2) + if (validSig.endsWith("AA")) "BB" else "AA"
        assertFalse(
            SignedModuleVerifier.verifyModuleBeforeInstall(module, manifest, corrupted, publicKeySpkiB64(kp)).valid
        )
    }

    @Test
    fun rejectsMalformedHashMissingFieldsAndDuplicateManifestIds() {
        val kp = generateP256KeyPair()
        val module = buildSignedModule()

        val badHashMod = module.copy(sha256 = "not-a-valid-sha256")
        val manifest = SignedModuleVerifier.buildCanonicalManifest(1, "2.0.0", "Price627-SAS", listOf(module))
        val sig = signDerB64(kp, manifest)
        assertFalse(
            SignedModuleVerifier.verifyModuleBeforeInstall(badHashMod, manifest, sig, publicKeySpkiB64(kp)).valid
        )

        val missingPublisher = "{\"schemaVersion\":1,\"catalogVersion\":\"2.0.0\",\"modules\":[{\"id\":\"store.test_sec01\",\"version\":\"1.2.0\",\"sha256\":\"${module.sha256}\"}]}"
        val missingSig = signDerB64(kp, missingPublisher)
        assertFalse(
            SignedModuleVerifier.verifyModuleBeforeInstall(module, missingPublisher, missingSig, publicKeySpkiB64(kp)).valid
        )

        val duplicateIds = SignedModuleVerifier.buildCanonicalManifest(1, "2.0.0", "Price627-SAS", listOf(module, module))
        val dupSig = signDerB64(kp, duplicateIds)
        assertFalse(
            SignedModuleVerifier.verifyModuleBeforeInstall(module, duplicateIds, dupSig, publicKeySpkiB64(kp)).valid
        )
    }

    @Test
    fun rejectsRollbackOnModuleAndCatalogVersions() {
        val kp = generateP256KeyPair()
        val olderModule = buildSignedModule(id = "store.rollback_test", version = "1.0.0")
        val manifest = SignedModuleVerifier.buildCanonicalManifest(1, "1.5.0", "Price627-SAS", listOf(olderModule))
        val sig = signDerB64(kp, manifest)

        // Module rollback (1.0.0 < installed 1.2.0)
        val modRollback = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = olderModule,
            canonicalManifest = manifest,
            signatureDerB64 = sig,
            publicKeySpkiB64 = publicKeySpkiB64(kp),
            installedVersion = "1.2.0"
        )
        assertFalse(modRollback.valid)
        assertEquals(SignedModuleStatus.REJECTED_SIGNATURE, modRollback.status)

        // Catalog rollback (1.5.0 < minimum 2.0.0)
        val catRollback = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = olderModule,
            canonicalManifest = manifest,
            signatureDerB64 = sig,
            publicKeySpkiB64 = publicKeySpkiB64(kp),
            minimumCatalogVersion = "2.0.0"
        )
        assertFalse(catRollback.valid)
        assertEquals(SignedModuleStatus.REJECTED_SIGNATURE, catRollback.status)
    }

    @Test
    fun rejectsRevokedModuleIdAndRevokedVersionEvenWithValidSignature() {
        val kp = generateP256KeyPair()
        val module = buildSignedModule(id = "store.revoked_test", version = "1.2.0")
        val manifest = SignedModuleVerifier.buildCanonicalManifest(1, "2.0.0", "Price627-SAS", listOf(module))
        val sig = signDerB64(kp, manifest)

        val byId = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = module,
            canonicalManifest = manifest,
            signatureDerB64 = sig,
            publicKeySpkiB64 = publicKeySpkiB64(kp),
            revokedIds = setOf("store.revoked_test")
        )
        assertFalse(byId.valid)
        assertEquals(SignedModuleStatus.REVOKED_SECURITY, byId.status)

        val byVersion = SignedModuleVerifier.verifyModuleBeforeInstall(
            module = module,
            canonicalManifest = manifest,
            signatureDerB64 = sig,
            publicKeySpkiB64 = publicKeySpkiB64(kp),
            revokedVersions = setOf("store.revoked_test@1.2.0")
        )
        assertFalse(byVersion.valid)
        assertEquals(SignedModuleStatus.REVOKED_SECURITY, byVersion.status)
    }

    @Test
    fun pathTraversalGuardAndConstantTimeHexWorkCorrectly() {
        val baseDir: File = Files.createTempDirectory("atlas-sec01-test").toFile()
        try {
            assertTrue(SignedModuleVerifier.resolveSafeModulePath(baseDir, "mods/safe-module.json").isSuccess)
            assertTrue(SignedModuleVerifier.resolveSafeModulePath(baseDir, "../escape.json").isFailure)
            assertTrue(SignedModuleVerifier.resolveSafeModulePath(baseDir, "mods/../../escape.json").isFailure)
            assertTrue(SignedModuleVerifier.resolveSafeModulePath(baseDir, "/etc/passwd").isFailure)
            assertTrue(SignedModuleVerifier.resolveSafeModulePath(baseDir, "mods\\evil.json").isFailure)
            assertTrue(SignedModuleVerifier.resolveSafeModulePath(baseDir, "mods/%2e%2e/evil.json").isFailure)
            assertTrue(SignedModuleVerifier.resolveSafeModulePath(baseDir, "mods/bad\u0000.json").isFailure)
            assertTrue(SignedModuleVerifier.resolveSafeModulePath(baseDir, "C:/Windows/win.ini").isFailure)

            val h = "a".repeat(64)
            assertTrue(SignedModuleVerifier.constantTimeEqualsHex(h, h.uppercase()))
            assertFalse(SignedModuleVerifier.constantTimeEqualsHex(h, "b".repeat(64)))
            assertFalse(SignedModuleVerifier.constantTimeEqualsHex("short", "short"))
        } finally {
            baseDir.deleteRecursively()
        }
    }
}
