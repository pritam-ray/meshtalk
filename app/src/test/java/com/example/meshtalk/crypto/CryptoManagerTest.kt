package com.example.meshtalk.crypto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CryptoManagerTest {

    private val crypto = CryptoManager()

    @Test
    fun ecdsaSignAndVerify_detectsTamperingAndWrongKey() {
        val alice = crypto.generateIdentityKeyPair()
        val bob = crypto.generateIdentityKeyPair()
        val alicePub = crypto.publicKeyToString(alice.public)
        val bobPub = crypto.publicKeyToString(bob.public)

        val payload = "hello mesh".toByteArray()
        val sig = crypto.signData(payload, alice.private)

        assertTrue(crypto.verifySignature(payload, sig, alicePub))
        assertFalse(crypto.verifySignature("tampered".toByteArray(), sig, alicePub))
        assertFalse(crypto.verifySignature(payload, sig, bobPub))
        assertEquals(4, crypto.getPublicKeyFingerprint(alicePub).length)
    }

    @Test
    fun aesGcm_roundtripAndKeyCaching() {
        val key1 = crypto.deriveKey("rally-passphrase")
        val key2 = crypto.deriveKey("rally-passphrase")
        assertSame(key1, key2)

        val encrypted = crypto.encryptWithKey("Meet at gate 3", key1)
        assertEquals(DecryptionResult.Success("Meet at gate 3"), crypto.decryptWithKey(encrypted, key1))

        val wrongKey = crypto.deriveKey("wrong-passphrase")
        assertTrue(crypto.decryptWithKey(encrypted, wrongKey) is DecryptionResult.Failed)
        assertTrue(crypto.decryptWithKey("abc", key1) is DecryptionResult.Failed)
    }
}
