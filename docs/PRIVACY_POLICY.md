# Prototype Browser Privacy Policy & Play Data Safety

**Effective Date:** December 2026  
**Local-First Commitment:** Prototype is an offline-capable, local-first Android browser. There are no Prototype cloud accounts, analytics SDKs, advertising SDKs, or remote crash telemetry pipelines.

## 1. Data Stored Locally on Your Device
All browser state stays strictly on your device in encrypted app storage (Room + SQLCipher + Android Keystore AES-256-GCM + DataStore, with `android:allowBackup="false"`):
- Tabs, browsing history, bookmarks, and Home shortcuts (all clearable at any time via the Fire Button).
- Passwords Vault entries (encrypted with a Keystore-backed key; revealed or autofilled behind Biometric/Device Credential when App Lock is active).
- Local profile metadata (display name, optional status line, optional local avatar photo).
- 7-day local Security Center event log (never uploaded; user may manually export/clear).
- Per-site permission grants (camera, mic, location, notifications, sensors, clipboard).

## 2. Permitted Network Requests
Prototype only initiates network traffic in direct response to explicit user actions or enabled security features:
1. **User-initiated browsing & search queries** via Android System WebView (with `Sec-GPC: 1`, third-party cookies disabled, and tracking-parameter stripping).
2. **User-initiated Download Anything requests** (`HEAD`/`GET` to fetch media metadata and download chosen files).
3. **Android WebView Safe Browsing checks** (only when Safe Browsing is enabled; managed by Android WebView).
4. **Opt-in Password Breach Check** (only when manually triggered and enabled by the user: sends a 5-character SHA-1 hash prefix via k-anonymity range lookup; plaintext passwords never leave the device).
5. **Signed Blocklist Updates** (when scheduled/triggered; verified locally before applying).

## 3. Google Play Data Safety Summary
- **Does this app collect or share user data?** **No.** Prototype collects 0 user data fields for developer servers and shares 0 data with third parties.
- **Is all data encrypted in transit?** Yes (`usesCleartextTraffic="false"`, HTTPS-first + optional HTTPS-only mode).
- **Can users request data deletion?** Yes — all data is stored locally and can be burned immediately via the Fire Button, Profile deletion, or app uninstall.
