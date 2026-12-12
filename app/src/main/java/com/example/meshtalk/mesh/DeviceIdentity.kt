package com.example.meshtalk.mesh

import android.content.Context
import com.example.meshtalk.crypto.CryptoManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceIdentity @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cryptoManager: CryptoManager
) {
    private val prefs = context.getSharedPreferences("mesh_identity", Context.MODE_PRIVATE)

    val deviceId: String by lazy {
        prefs.getString("device_id", null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString("device_id", it).apply() }
    }

    var displayName: String
        get() = prefs.getString("display_name", null) ?: "User-${deviceId.take(4)}"
        set(value) {
            val clean = value.trim().take(32)
            if (clean.isNotEmpty()) prefs.edit().putString("display_name", clean).apply()
        }

    private val keyPairData: Pair<String, PrivateKey> by lazy {
        val savedPub = prefs.getString("public_key", null)
        val savedPriv = prefs.getString("private_key", null)
        if (!savedPub.isNullOrBlank() && !savedPriv.isNullOrBlank()) {
            try {
                val privBytes = Base64.getDecoder().decode(savedPriv)
                val privateKey = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(privBytes))
                return@lazy savedPub to privateKey
            } catch (_: Exception) {
                // Regenerate if stored key material is corrupt
            }
        }
        val keyPair = cryptoManager.generateIdentityKeyPair()
        val pubStr = cryptoManager.publicKeyToString(keyPair.public)
        val privStr = Base64.getEncoder().encodeToString(keyPair.private.encoded)
        prefs.edit()
            .putString("public_key", pubStr)
            .putString("private_key", privStr)
            .apply()
        pubStr to keyPair.private
    }

    val publicKeyBase64: String
        get() = keyPairData.first

    val privateKey: PrivateKey
        get() = keyPairData.second

    val fingerprint: String by lazy {
        cryptoManager.getPublicKeyFingerprint(publicKeyBase64)
    }
}
