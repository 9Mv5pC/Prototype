# Architecture & Technical Decisions (`docs/DECISIONS.md`)

## 1. Core Stack & Build System
- **Build System:** Gradle Kotlin DSL (`settings.gradle.kts`, `build.gradle.kts`) with centralized version catalog (`gradle/libs.versions.toml`).
- **SDK Levels:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (Android 16, latest stable SDK).
- **DI Framework:** **Hilt** with KSP (`com.google.dagger.hilt.android`) per `MASTER_PROMPT.md` Phase C defaults (no KAPT).
- **UI Framework:** **Jetpack Compose** with a fully custom `PrototypeTheme` (`:core-ui`) mapping exact light/dark/accent tokens from `index.html` instead of default Material 3 look.

## 2. Encrypted Persistence from Day One
- **SQLCipher (`net.zetetic:sqlcipher-android`):** Room's `SupportOpenHelperFactory` is backed by SQLCipher from the first schema (`v1`).
- **Key Management:** A 256-bit random database passphrase is generated on first launch, encrypted using an **Android Keystore** AES-256-GCM key (`KeyProperties.PURPOSE_ENCRYPT or PURPOSE_DECRYPT`, hardware-backed / StrongBox when available), and stored as ciphertext+IV in app-private storage (replacing deprecated `androidx.security:security-crypto`).
- **Backup & Extraction Rules:** `android:allowBackup="false"` and explicit `dataExtractionRules` / `fullBackupContent` excluding databases, preferences, and private avatars.

## 3. Modularization (`10` Gradle Modules)
- `:core-ui` — Design tokens, theme, typography, motion, 43 `IC` VectorDrawables, reusable UI primitives.
- `:data` — Encrypted `PrototypeDatabase` (Room), Keystore crypto helper, DataStore settings, domain models & repositories.
- `:browser` — `BrowserTab` WebView abstraction, `TabManager` (max N=5 live WebViews), `OmnibarUrlClassifier`, Home screen, Page view, Chrome-class Tab Switcher, Bookmarks, History.
- `:privacy` — `TrackerBlocker` (`shouldInterceptRequest`), `HttpsUpgrader`, `CookieCleaner`, `FireButtonAction`.
- `:security` — `AppLockManager` (`BiometricPrompt`), Safe Browsing & IDN homograph detector, Connection Info inspector, Permission Firewall, Encrypted Passwords Vault, Security Center.
- `:downloads` — `MediaResolver`, Download Anything UI, Customize sheet, Foreground Service + OkHttp Range downloader, Downloads Manager.
- `:settings` — Settings home + category sub-pages + live search + JSON export/import.
- `:profile` — Local device profile, avatar/photo picker, status chips, security summary card.
- `:terminal` — Fumux terminal UI & `ShellBackend` abstraction (`SimulatedBackend`).
- `:app` — Application class (`@HiltAndroidApp`), `MainActivity`, navigation graph, splash screen, intent filters, launcher shortcuts, Legal/Notices.

## 4. Third-Party Library & Data Licensing Ledger
| Dependency / Asset | Purpose | License | Notes |
|---|---|---|---|
| Jetpack / AndroidX (Compose, Room, WorkManager, Biometric, Webkit, Credential, Core-Splashscreen, Navigation) | Android platform & UI | Apache 2.0 | Standard AndroidX |
| Kotlin, Coroutines, Serialization | Language & async | Apache 2.0 | Standard JetBrains |
| Hilt (`com.google.dagger:hilt-android`) | Dependency Injection | Apache 2.0 | Standard Google DI |
| SQLCipher (`net.zetetic:sqlcipher-android`) | Encrypted Room SQLite | BSD-style (Zetetic) | Compatible; include notice |
| OkHttp / Jsoup (for MediaResolver HTML scraping) | Networking & HTML parsing | Apache 2.0 / MIT | Compatible; include notices |
| DuckDuckGo Android architecture patterns & selected URL/tracker concepts | Reference architecture | Apache 2.0 | Retain NOTICE & attribution where applicable; no DDG trademarks/fonts |
| Bundled Tracker Blocklist | Tracker blocking | Apache 2.0 | Curated built-in rule set (`privacy/src/main/res/raw/tracker_blocklist.json`); signed remote updates use Ed25519 + ETag |

## 5. Google Play Policy & Legal Compliance Checklist
- **Browser & WebView:** Safe Browsing enabled, cleartext blocked by default via `network_security_config` (except explicit user-entered HTTP when HTTPS-only is off), no silent SSL bypass.
- **Download Anything:** Strictly direct links, page media (`<video>/<audio>/<img>/<a href>`), and user-permitted media. Never bypass DRM/EME/paywalls. One-time user-responsibility notice shown before first download. Site-specific extractors OFF by default behind feature flag.
- **Permissions & Privacy:** No analytics/ad SDKs, no background telemetry, photo picker used without `READ_MEDIA_IMAGES`, `FLAG_SECURE` on Incognito/Vault/Security Center.
