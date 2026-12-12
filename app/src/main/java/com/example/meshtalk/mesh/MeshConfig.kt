package com.example.meshtalk.mesh

object MeshConfig {
    const val SERVICE_ID = "com.meshtalk.mesh"
    const val MAX_TTL = 5                               // Reduced for high-density crowds
    const val DEFAULT_TTL = 3                           // 3 hops in a dense 100k crowd covers thousands of devices
    const val MESSAGE_CACHE_SIZE = 10000                // Expanded cache for high message volume
    const val MESSAGE_EXPIRY_HOURS = 48L
    const val RELAY_QUEUE_EXPIRY_HOURS = 24L
    const val MAX_RELAY_RETRIES = 5
    const val SCAN_INTERVAL_MS = 10_000L
    const val RECONNECT_DELAY_MS = 3_000L
    const val MAX_CONCURRENT_CONNECTIONS = 6            // Balance connection stability vs mesh branching
    const val MAX_PAYLOAD_SIZE_BYTES = 32_768
    const val JOIN_CODE_LENGTH = 6

    // Congestion control for high-density crowds (100,000+ people)
    const val MIN_RELAY_JITTER_MS = 50L                // Minimum delay before forwarding payload
    const val MAX_RELAY_JITTER_MS = 350L               // Prevents simultaneous BLE radio packet collisions
}
