package com.example.meshtalk.mesh

object MeshConfig {
    const val SERVICE_ID = "com.meshtalk.mesh"
    const val MAX_TTL = 5
    const val DEFAULT_TTL = 3
    const val MESSAGE_CACHE_SIZE = 10_000
    const val MESSAGE_EXPIRY_HOURS = 48L
    const val RELAY_QUEUE_EXPIRY_HOURS = 24L
    const val MAX_RELAY_RETRIES = 5
    const val SCAN_INTERVAL_MS = 15_000L
    const val MAX_CONCURRENT_CONNECTIONS = 6
    const val MAX_PAYLOAD_SIZE_BYTES = 32_768
    const val JOIN_CODE_LENGTH = 6
    const val MIN_RELAY_JITTER_MS = 50L
    const val MAX_RELAY_JITTER_MS = 350L
}
