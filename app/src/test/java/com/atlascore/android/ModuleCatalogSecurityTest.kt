package com.atlascore.android

import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.data.StoreCatalogPayload
import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleCatalogSecurityTest {

    @Test
    fun signedCatalogRequiresTrustedEd25519KeyAndRejectsTampering() {
        val keyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val publicKey = Base64.getEncoder().encodeToString(keyPair.public.encoded)
        val payload = StoreCatalogPayload(
            publisher = "Test publisher",
            modules = listOf(DefaultModuleCatalog.curatedModules.first())
        )
        val signer = Signature.getInstance("Ed25519")
        signer.initSign(keyPair.private)
        signer.update(DefaultModuleCatalog.catalogSigningBytes(payload))
        val signed = payload.copy(signatureBase64 = Base64.getEncoder().encodeToString(signer.sign()))

        assertTrue(DefaultModuleCatalog.isValidEd25519PublicKey(publicKey))
        assertTrue(DefaultModuleCatalog.verifyCatalogSignature(signed, setOf(publicKey)))
        assertFalse(DefaultModuleCatalog.verifyCatalogSignature(signed, emptySet()))
        assertFalse(
            DefaultModuleCatalog.verifyCatalogSignature(
                signed.copy(publisher = "Tampered publisher"),
                setOf(publicKey)
            )
        )
    }
}
