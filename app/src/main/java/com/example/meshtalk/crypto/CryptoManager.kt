package com.example.meshtalk.crypto

import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CryptoManager @Inject constructor() {

    // shortcut: static global salt for passphrase key derivation; add per-group/random salt when protocol v2 is introduced.
    private val salt = "MeshTalkProtestSecuritySalt2026".toByteArray(Charsets.UTF_8)
    private val secureRandom = SecureRandom()
    private val keyCache = ConcurrentHashMap<String, SecretKey>()

    fun generateIdentityKeyPair(): KeyPair {
        val keyPairGen = KeyPairGenerator.getInstance("EC")
        keyPairGen.initialize(ECGenParameterSpec("secp256r1"))
        return keyPairGen.generateKeyPair()
    }

    fun publicKeyToString(publicKey: PublicKey): String =
        Base64.getEncoder().encodeToString(publicKey.encoded)

    fun stringToPublicKey(publicKeyStr: String): PublicKey {
        val keyBytes = Base64.getDecoder().decode(publicKeyStr)
        val spec = X509EncodedKeySpec(keyBytes)
        return KeyFactory.getInstance("EC").generatePublic(spec)
    }

    // shortcut: 4-hex-char fingerprint (16 bits) kept for compact UI verification; expand with TOFU key pinning later.
    fun getPublicKeyFingerprint(publicKeyStr: String): String {
        return try {
            val hash = MessageDigest.getInstance("SHA-256")
                .digest(publicKeyStr.toByteArray(Charsets.UTF_8))
            hash.take(2).joinToString("") { "%02X".format(it) }
        } catch (_: Exception) {
            "????"
        }
    }

    fun signData(data: ByteArray, privateKey: PrivateKey): String {
        val dsa = Signature.getInstance("SHA256withECDSA")
        dsa.initSign(privateKey)
        dsa.update(data)
        return Base64.getEncoder().encodeToString(dsa.sign())
    }

    fun verifySignature(data: ByteArray, signatureStr: String, publicKeyStr: String): Boolean {
        return try {
            val publicKey = stringToPublicKey(publicKeyStr)
            val sigBytes = Base64.getDecoder().decode(signatureStr)
            val dsa = Signature.getInstance("SHA256withECDSA")
            dsa.initVerify(publicKey)
            dsa.update(data)
            dsa.verify(sigBytes)
        } catch (_: Exception) {
            false
        }
    }

    fun deriveKey(passphrase: String): SecretKey {
        keyCache[passphrase]?.let { return it }
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 100_000, 256)
        return try {
            val encoded = factory.generateSecret(spec).encoded
            SecretKeySpec(encoded, "AES").also { key ->
                if (keyCache.size >= 64) keyCache.clear()
                keyCache[passphrase] = key
            }
        } finally {
            spec.clearPassword()
        }
    }

    fun encryptWithKey(plaintext: String, key: SecretKey): String {
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(iv + ciphertext)
    }

    fun decryptWithKey(encryptedBase64: String, key: SecretKey): DecryptionResult {
        return try {
            val combined = Base64.getDecoder().decode(encryptedBase64)
            if (combined.size < 13) return DecryptionResult.Failed("Invalid payload format")

            val iv = combined.copyOfRange(0, 12)
            val ciphertext = combined.copyOfRange(12, combined.size)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val decryptedBytes = cipher.doFinal(ciphertext)
            DecryptionResult.Success(String(decryptedBytes, Charsets.UTF_8))
        } catch (_: Exception) {
            DecryptionResult.Failed("Decryption failed: Incorrect secret key")
        }
    }
}

sealed class DecryptionResult {
    data class Success(val plaintext: String) : DecryptionResult()
    data class Failed(val reason: String) : DecryptionResult()
}
