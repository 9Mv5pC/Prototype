# Security Architecture & Threat Model (`docs/SECURITY.md`)

## 1. Assets & Attacker Model (STRIDE)

**Protected Assets:**
- Browsing state (open tabs, history, bookmarks, downloads metadata, local profile & avatar)
- Passwords Vault credentials and Keystore wrapping keys
- Incognito session privacy (in-memory only, zero history/snapshots)
- System permissions (camera, microphone, geolocation)

**Attacker Types:**
1. Malicious / phishing websites & third-party ad/tracker scripts
2. On-path network attackers (public Wi-Fi / unencrypted HTTP downgrade)
3. Malicious local Android apps / physical device access when unlocked
4. Compromised external `intent://` or `file://` links from web pages

### STRIDE Mitigations
| Threat | Mitigation |
|---|---|
| **Spoofing** | IDN homograph & mixed-script detector (`HomographDetector`), URL userinfo stripping (`@`), registrable domain (eTLD+1) emphasis in Connection Info & address bar, committed-URL display only |
| **Tampering** | Encrypted Room DB (`SQLCipher` + Android Keystore AES-256-GCM), `networkSecurityConfig` (`cleartextTrafficPermitted=false`), Ed25519 signature check on remote blocklist updates, strict `DownloadRiskClassifier` |
| **Repudiation** | Local-only 7-day `security_log` table recording tracker/ad blocks, Safe Browsing hits, and risky download warnings |
| **Information Disclosure** | `FLAG_SECURE` on Incognito, Passwords Vault, and Security Center; `allowBackup="false"` & `dataExtractionRules`; 30s clipboard auto-clear; `allowFileAccess=false` & `allowUniversalAccessFromFileURLs=false` in WebView; k-anonymity 5-char SHA-1 prefix for opt-in breach checks |
| **Denial of Service** | JS dialog-spam suppression after 2 consecutive dialogs; WebView LRU pool cap (`N=5`) |
| **Elevation of Privilege** | `ExternalIntentValidator` blocks `file://`, `content://`, `javascript:` and strips targeted component/extras on `intent://`; `PermissionFirewall` defaults to Ask with one-time grants |

---

## 2. WebView Capability & Honesty Matrix

| Defense | Status on Android System WebView | Implementation Details |
|---|---|---|
| Tracker & ad request blocking | **Full** | `WebViewClient.shouldInterceptRequest` + `TrackerBlocklistEngine` (eTLD+1 matching) |
| Third-party cookie blocking | **Full** | `CookieManager.setAcceptThirdPartyCookies(webView, false)` |
| Mixed content blocking | **Full** | `WebSettings.MIXED_CONTENT_NEVER_ALLOW` |
| Safe Browsing & SSL error enforcement | **Full** | `safeBrowsingEnabled = true`, `onSafeBrowsingHit` (`backToSafety`), `onReceivedSslError` (`handler.cancel()`) |
| Tracking parameter stripping | **Full** | `DomainUtils.stripTrackingParameters` strips `utm_*`, `fbclid`, `gclid`, etc. on navigation |
| Popup blocking | **Full** | `javaScriptCanOpenWindowsAutomatically = false`; `onCreateWindow` requires `isUserGesture` |
| Global Privacy Control (GPC) | **Partial** | `Sec-GPC: 1` header sent on top-level `loadUrl` requests + `navigator.globalPrivacyControl = true` evaluated via JS; subresource headers cannot be injected by WebView |
| System Private DNS display | **Full** | `DnsStatusInspector` reads real `LinkProperties.isPrivateDnsActive` / `privateDnsServerName` |
| In-app DNS-over-HTTPS (DoH) | **Deferred** | System WebView resolves DNS inside Chromium C++ stack without a per-app DoH hook unless routed through a local VPN (`VpnService`) |
| WebRTC local-IP leak isolation | **Deferred** | System WebView does not expose Chromium's `webrtc.ip_handling_policy` pref to embedders |

---

## 3. Allowed Network Endpoints
No analytics, crash upload, or telemetry SDKs exist in the app. Network traffic is strictly limited to:
1. User-initiated web browsing & searches
2. Android WebView Safe Browsing lookups (when Safe Browsing toggle is enabled)
3. User-initiated Download Anything / media resolution requests
4. Optional signed blocklist update checks (only when configured)
5. Optional user-triggered Passwords Vault k-anonymity breach check (`https://api.pwnedpasswords.com/range/{5-char-sha1-prefix}`)

---

## 4. OWASP MASVS Checklist (v2)
- [x] **MASVS-STORAGE-1/2:** SQLCipher encrypted Room DB; hardware-backed Android Keystore AES-256-GCM keys; `allowBackup="false"`, `dataExtractionRules` excluding DB/prefs; Incognito excluded from disk.
- [x] **MASVS-CRYPTO-1/2:** Standard AES-256-GCM, `SecureRandom`, SHA-1 only for HIBP k-anonymity API compatibility, Ed25519 for blocklist signature verification.
- [x] **MASVS-AUTH-1/2:** `BiometricPrompt` (`BIOMETRIC_STRONG | DEVICE_CREDENTIAL`) with timeout & 5-attempt 30s lockout.
- [x] **MASVS-NETWORK-1/2:** `network_security_config` disables cleartext; strict SSL error cancellation; HTTPS-first & HTTPS-only support.
- [x] **MASVS-PLATFORM-1/2/3:** WebView file/content/universal access disabled; `ExternalIntentValidator` sanitizes `intent://`; `FLAG_SECURE` on sensitive screens.
- [x] **MASVS-CODE-1/4:** R8 obfuscation enabled on release builds; no secrets in logs.
