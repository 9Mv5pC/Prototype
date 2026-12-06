# Deferred Features & Limitations (`docs/DEFERRED.md`)

> Every feature explicitly deferred or scoped down is documented here with a technical or policy rationale. Never silently drop a feature.

1. **Reader Mode (M3B):** Deferred. Extracting clean article content reliably across arbitrary dynamic SPAs without Readability.js bundle bloat or broken layouts requires a dedicated DOM extraction test suite; deferred to v2 per `MASTER_PROMPT.md` ("Reader mode only if it is solid; otherwise defer").
2. **Visual Lens Search (M2/Section 5):** Removed the simulated Lens button rather than shipping a fake stub. Can be added in v2 backed by an explicit user-selected image-search provider.
