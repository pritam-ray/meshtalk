package com.example.meshtalk.crypto

import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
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

    private val salt = "MeshTalkProtestSecuritySalt2026".toByteArray(Charsets.UTF_8)

    // ==========================================
    // 1. Digital Signatures & Cryptographic Identity (ECDSA)
    // ==========================================

    /**
     * Generate an ECDSA P-256 KeyPair for unforgeable digital identity
     */
    fun generateIdentityKeyPair(): KeyPair {
        val keyPairGen = KeyPairGenerator.getInstance("EC")
        keyPairGen.initialize(ECGenParameterSpec("secp256r1"))
        return keyPairGen.generateKeyPair()
    }

    /**
     * Convert Public Key to Base64 String
     */
    fun publicKeyToString(publicKey: PublicKey): String {
        return Base64.encodeToString(publicKey.encoded, Base64.NO_WRAP)
    }

    /**
     * Reconstruct Public Key from Base64 String
     */
    fun stringToPublicKey(publicKeyStr: String): PublicKey {
        val keyBytes = Base64.decode(publicKeyStr, Base64.NO_WRAP)
        val spec = X509EncodedKeySpec(keyBytes)
        val keyFactory = KeyFactory.getInstance("EC")
        return keyFactory.generatePublic(spec)
    }

    /**
     * Compute short 4-character hex fingerprint from Public Key (e.g., "A7F2").
     * Users verify this fingerprint to ensure the sender is authentic.
     */
    fun getPublicKeyFingerprint(publicKeyStr: String): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(publicKeyStr.toByteArray(Charsets.UTF_8))
            val hex = hash.joinToString("") { "%02X".format(it) }
            hex.take(4)
        } catch (e: Exception) {
            "????"
        }
    }

    /**
     * Sign message content with the sender's Private Key using SHA256withECDSA
     */
    fun signData(data: ByteArray, privateKey: PrivateKey): String {
        val dsa = Signature.getInstance("SHA256withECDSA")
        dsa.initSign(privateKey)
        dsa.update(data)
        val sigBytes = dsa.sign()
        return Base64.encodeToString(sigBytes, Base64.NO_WRAP)
    }

    /**
     * Verify that a signature matches the data and the sender's Public Key.
     * Returns true if signature is valid; false if forged/tampered!
     */
    fun verifySignature(data: ByteArray, signatureStr: String, publicKeyStr: String): Boolean {
        return try {
            val publicKey = stringToPublicKey(publicKeyStr)
            val sigBytes = Base64.decode(signatureStr, Base64.NO_WRAP)
            val dsa = Signature.getInstance("SHA256withECDSA")
            dsa.initVerify(publicKey)
            dsa.update(data)
            dsa.verify(sigBytes)
        } catch (e: Exception) {
            false
        }
    }

    // ==========================================
    // 2. Pre-Shared Key (PSK) Symmetric Encryption
    // ==========================================

    fun deriveKey(passphrase: String): SecretKey {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(
            passphrase.toCharArray(),
            salt,
            100_000,
            256
        )
        val tmp = factory.generateSecret(spec)
        return SecretKeySpec(tmp.encoded, "AES")
    }

    fun encryptWithKey(plaintext: String, key: SecretKey): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)

        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    fun decryptWithKey(encryptedBase64: String, key: SecretKey): DecryptionResult {
        return try {
            val combined = Base64.decode(encryptedBase64, Base64.NO_WRAP)
            if (combined.size < 13) return DecryptionResult.Failed("Invalid payload format")

            val iv = ByteArray(12)
            val ciphertext = ByteArray(combined.size - 12)
            System.arraycopy(combined, 0, iv, 0, 12)
            System.arraycopy(combined, 12, ciphertext, 0, ciphertext.size)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            val decryptedBytes = cipher.doFinal(ciphertext)
            DecryptionResult.Success(String(decryptedBytes, Charsets.UTF_8))
        } catch (e: Exception) {
            DecryptionResult.Failed("Decryption failed: Incorrect secret key")
        }
    }
}

sealed class DecryptionResult {
    data class Success(val plaintext: String) : DecryptionResult()
    data class Failed(val reason: String) : DecryptionResult()
}
