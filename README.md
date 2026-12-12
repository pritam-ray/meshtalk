# MeshTalk

**Offline Multi-Layer Encrypted Mesh Messenger for Android**

MeshTalk is an Android peer-to-peer mesh messaging app that enables group chats and broadcast announcements without internet access, cellular data, or Wi-Fi routers. Devices discover nearby peers automatically over Bluetooth LE and Wi-Fi Direct using Google Play Services **Nearby Connections** (`Strategy.P2P_CLUSTER`), store-and-forward messages across multiple hops, and sign payloads cryptographically.

---

## Features

- **Offline Peer-to-Peer Mesh (`MeshService`, `MessageRouter`)**
  - Automatic advertising and discovery via Nearby Connections (`com.meshtalk.mesh`, up to `6` concurrent connections).
  - Multi-hop message relaying with Time-To-Live (`DEFAULT_TTL = 3`), hop counters, in-memory/Room deduplication, and randomized relay jitter (`50–350 ms`).
  - Persistent store-and-forward `relay_queue` in Room (`24h` retention) to sync queued messages when new peers come into range.
- **Cryptographic Identity & Signatures (`DeviceIdentity`, `CryptoManager`)**
  - Generates a local ECDSA P-256 (`secp256r1`) keypair and 4-character SHA-256 public key fingerprint.
  - Signs outgoing messages using `SHA256withECDSA` and verifies signatures on incoming messages.
- **Optional Channel Encryption (PSK)**
  - Supports an optional per-group pre-shared passphrase.
  - Derives a 256-bit AES key using `PBKDF2WithHmacSHA256` (`100,000` iterations) and encrypts payloads with `AES/GCM/NoPadding` (12-byte random IV, 128-bit authentication tag).
- **Groups, Broadcasts & Join Codes**
  - Create **Chat** groups or **Broadcast** channels with 6-character join codes and 1-click clipboard copy.
  - Highlighted **Announcement** mode inside chats.
  - Local Room persistence (`groups`, `messages`, `peers`, `relay_queue`).

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| Language | Kotlin (`2.3.20`), JVM Toolchain 17 |
| Android SDK | Min SDK `28` (Android 9), Compile / Target SDK `36` |
| UI | Jetpack Compose (BOM `2026.03.01`), Material 3 |
| Navigation | AndroidX Navigation 3 (`1.0.1`) |
| Dependency Injection | Hilt (`2.59.2`) + KSP |
| Local Storage | Room (`2.7.1`) |
| Mesh Transport | Google Play Services Nearby Connections (`19.3.0`) |
| Serialization | `kotlinx-serialization-json` (`1.8.1`) |

---

## Project Structure

```text
app/src/main/java/com/example/meshtalk/
├── MainActivity.kt              # Hosts Compose UI and binds to MeshService
├── MeshTalkApplication.kt       # Hilt Application entry point
├── Navigation.kt                # Navigation 3 back-stack & screen wiring
├── NavigationKeys.kt            # Serializable NavKey route definitions
├── crypto/
│   └── CryptoManager.kt         # ECDSA signing/verification, PBKDF2, AES-GCM
├── database/
│   ├── MeshTalkDatabase.kt      # Room database definition
│   ├── dao/                     # GroupDao, MessageDao, PeerDao, RelayQueueDao
│   └── entity/                  # GroupEntity, MessageEntity, PeerEntity, RelayQueueEntity
├── di/
│   └── AppModule.kt             # Hilt database & DAO providers
├── mesh/
│   ├── DeviceIdentity.kt        # Local UUID, display name, ECDSA keypair storage
│   ├── MeshConfig.kt            # TTL, cache size, connection, jitter constants
│   ├── MeshService.kt           # Foreground service driving Nearby Connections & relay
│   ├── protocol/
│   │   └── MeshMessage.kt       # JSON wire envelope & signable byte layout
│   └── routing/
│       └── MessageRouter.kt     # Seen-message LRU cache, TTL & loop filtering
├── repository/
│   └── ChatRepository.kt        # Group/message/peer access & payload helpers
├── theme/                       # Material 3 dark color palette & typography
└── ui/
    ├── components/              # Message bubbles, announcement cards, status dot
    ├── screens/                 # Permission, Home, Chat, CreateGroup, Settings
    └── viewmodels/              # Home, Chat, CreateGroup, Settings ViewModels
```

---

## Permissions

Declared in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml):

- **Bluetooth:** `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE` (Android 12+), and legacy `BLUETOOTH` / `BLUETOOTH_ADMIN` (`maxSdkVersion="30"`).
- **Location:** `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`.
- **Wi-Fi / Nearby:** `NEARBY_WIFI_DEVICES`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`.
- **Background Execution:** `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `POST_NOTIFICATIONS`, `WAKE_LOCK`.

---

## Getting Started

### Prerequisites

- Android Studio (with JDK 17 and Android SDK 36 installed)
- Two or more physical Android devices running Android 9 (API 28+) with Bluetooth and Location enabled (Nearby Connections peer discovery cannot be tested on standard emulators alone)

### Build

```bash
# Linux / macOS
./gradlew assembleDebug

# Windows
.\gradlew.bat assembleDebug
```

Install the generated debug APK from `app/build/outputs/apk/debug/` onto your test devices.

---

## Current Prototype Status & Known Limitations

MeshTalk is currently an early prototype with several known gaps to address before production use:

- **Foreground Service Timing (Android 14+):** `MainActivity` starts `MeshService` (`connectedDevice`) before runtime Bluetooth permissions are granted on `PermissionScreen`, which can raise a `SecurityException` on API 34+.
- **Identity & Key Management:** Incoming signatures verify against the self-reported `senderPublicKey` inside each message without key pinning per `deviceId`, private keys and group passphrases are stored in unencrypted `SharedPreferences` / Room with `allowBackup="true"`, PBKDF2 uses a static salt, and 4-hex-char fingerprints have a 16-bit collision space.
- **Performance & Routing Edge Cases:** `ChatViewModel` currently runs PBKDF2 decryption across message lists on the main thread; `MeshService` uses ephemeral Nearby `endpointId` values for `PeerEntity` rows, does not enforce Nearby's 32 KB payload limit before sending, and does not yet transition outgoing messages from `PENDING`/`SENT` to `DELIVERED`.
- **Incomplete Features & Tests:** The `GroupInfo` screen is unimplemented (`TODO`), `MainScreenViewModelTest.kt` and `MainScreenTest.kt` are leftover template placeholders that do not compile against the current packages, and `themes.xml` uses a light window theme before Compose renders dark mode.
