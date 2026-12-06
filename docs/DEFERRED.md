# Deferred Features & Limitations (`docs/DEFERRED.md`)

> Every feature explicitly deferred or scoped down is documented here with a technical or policy rationale. Never silently drop a feature.

1. **Reader Mode (M3B):** Deferred. Extracting clean article content reliably across arbitrary dynamic SPAs without Readability.js bundle bloat or broken layouts requires a dedicated DOM extraction test suite; deferred to v2 per `MASTER_PROMPT.md` ("Reader mode only if it is solid; otherwise defer").
2. **Visual Lens Search (M2/Section 5):** Removed the simulated Lens button rather than shipping a fake stub. Can be added in v2 backed by an explicit user-selected image-search provider.
3. **In-App DNS-over-HTTPS (DoH) Proxy (M4B):** Deferred. Android System WebView resolves DNS internally without a per-app DoH callback; routing WebView DNS through an in-app DoH resolver requires a `VpnService` packet tunnel. System Private DNS status is read and displayed honestly via `DnsStatusInspector`.
4. **WebRTC Local-IP Leak Policy Override (M4B):** Deferred. Android System WebView does not expose Chromium's `webrtc.ip_handling_policy` setting to embedders.
5. **On-Device Audio/Video Transcoding & Trim (M5):** Deferred. Bundling FFmpeg introduces GPL/LGPL licensing complexity and large native binary size; Prototype resolves and downloads native media streams directly without faking transcoding options.
