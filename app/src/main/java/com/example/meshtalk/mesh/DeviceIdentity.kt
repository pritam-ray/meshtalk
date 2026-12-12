package com.example.meshtalk.mesh

import android.content.Context
import android.util.Base64
import com.example.meshtalk.crypto.CryptoManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceIdentity @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cryptoManager: CryptoManager
) {
    private val prefs = context.getSharedPreferences("mesh_identity", Context.MODE_PRIVATE)

    val deviceId: String
        get() = prefs.getString("device_id", null) ?: generateDeviceId()

    var displayName: String
        get() = prefs.getString("display_name", null) ?: "User-${deviceId.take(4)}"
        set(value) = prefs.edit().putString("display_name", value).apply()

    val publicKeyBase64: String
        get() {
            ensureKeyPairGenerated()
            return prefs.getString("public_key", "")!!
        }

    val privateKey: PrivateKey
        get() {
            ensureKeyPairGenerated()
            val privStr = prefs.getString("private_key", "")!!
            val privBytes = Base64.decode(privStr, Base64.NO_WRAP)
            val keyFactory = KeyFactory.getInstance("EC")
            return keyFactory.generatePrivate(PKCS8EncodedKeySpec(privBytes))
        }

    val fingerprint: String
        get() = cryptoManager.getPublicKeyFingerprint(publicKeyBase64)

    private fun generateDeviceId(): String {
        val id = UUID.randomUUID().toString()
        prefs.edit().putString("device_id", id).apply()
        return id
    }

    private fun ensureKeyPairGenerated() {
        if (!prefs.contains("public_key") || !prefs.contains("private_key")) {
            val keyPair = cryptoManager.generateIdentityKeyPair()
            val pubStr = Base64.encodeToString(keyPair.public.encoded, Base64.NO_WRAP)
            val privStr = Base64.encodeToString(keyPair.private.encoded, Base64.NO_WRAP)
            prefs.edit()
                .putString("public_key", pubStr)
                .putString("private_key", privStr)
                .apply()
        }
    }
}
