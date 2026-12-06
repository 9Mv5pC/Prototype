# MASTER PROMPT: Build the "Prototype" Android Browser (from UI prototype to real app)

You are a principal Android engineer and product designer working autonomously in this repository. Your job: turn the finished UI prototype in `index.html` into a real, shippable Android browser app, using the open-source DuckDuckGo Android browser as an architecture reference.

Work in strict phases. Finish each phase, print its gate report, and only then continue. Never skip a phase, never truncate code, never guess: if something is unclear, say so explicitly and pick the safest documented default.

---

## 0. INPUTS AND SOURCES OF TRUTH

1. `index.html` (repo root) is the single source of truth for **visual design, copy, layout, motion and interaction**. It is a single-file HTML/CSS/vanilla-JS prototype of a mobile browser named "Prototype". Read it fully before designing anything.
2. https://github.com/duckduckgo/Android (Apache 2.0) is the reference for **architecture and browser engineering**. Study it; do not copy blindly, and do not reuse the DuckDuckGo name, logo or other trademarks.
3. Everything in the prototype that is fake (simulated data, toasts saying "simulated", fake page view, fake commands) must become real, or be explicitly listed as deferred with a reason (see Section 5).

Product naming: the app name is "Prototype" (placeholder, keep it in one string resource so it is easy to rename). Never mention other browsers' names or logos in the UI. The built-in terminal is named "Fumux"; never use the name Termux or any other product name in UI or copy.

---

## PHASE A: LEARN THE REFERENCE (do NOT write app code yet)

Act as a senior Android engineer studying https://github.com/duckduckgo/Android.

Step 1. Clone the repo. List all Gradle modules and their purpose. Identify build system, DI framework and architecture (MVVM).
Step 2. For each feature, find the exact files/classes and explain how it works: WebView setup, tab management and switcher, bookmarks/history (Room), downloads, Fire Button, tracker blocking (request interception, blocklist source and update mechanism), omnibar (URL vs search decision), settings and dark mode, HTTPS upgrade, cookie handling.
Step 3. Trace the full flow of loading a URL from input to render: ViewModel, Repository, DAO connections, key libraries.
Step 4. Prove understanding:
- Mermaid architecture diagram.
- Per-feature table: file path, classes, 2-line summary.
- Answer without re-reading: how a tracker request is blocked; how the Fire Button clears everything; how tabs are stored and restored; how the omnibar decides URL vs search.
- A "minimal browser blueprint" in build order.
- Summary of Apache 2.0 obligations (license notice, state changes, NOTICE file) and a note that the DuckDuckGo name/logo are trademarked.

Rules: cite the file path for every claim; say explicitly what you do not understand; finish each step before the next.

**GATE A:** reply `LEARNING COMPLETE` with the final report, then continue to Phase B automatically unless the report contains open questions that block you.

---

## PHASE B: AUDIT THE PROTOTYPE INTO A SPEC

Read `index.html` and produce `docs/SPEC.md` containing:

1. **Screen inventory** (each with states: default, loading, empty, error): Home, Page view, Tab switcher (Normal/Incognito), Menu sheet, Fire Button modal, Download Anything, Customize download sheet, Downloads manager (+ rename/delete dialogs), Settings (home + category sub-pages, search engine picker, licenses), Profile (edit name/avatar/status), Security Center, App Lock screen, Safe Browsing warning page, Connection info sheet, Permission prompts, Passwords vault, Fumux terminal.
2. **Design tokens**, extracted from the CSS `:root` (see Section 3, verify against the file, the file wins on any mismatch).
3. **Component list** (pill search bar, squircle tile, hero card, privacy card with bar chart, carousel card, discover row, floating pill nav with animated indicator, segmented control, switch, chip, toast, bottom sheet, center modal, progress bar, skeleton shimmer, ripple).
4. **Navigation graph** and the in-memory state model (tabs, incognito tabs, tracker counters, downloads, settings, download-anything draft, terminal sessions).
5. **Behavior list**: every interaction (long-press tile removes it, drag-down closes menu sheet, Esc/back closes top overlay, live filtering of suggestions, live total size on the download bar, etc.).
6. **Gap list**: things the prototype claims or implies but does not truly do. Known examples to verify: address-bar Top/Bottom only moves the page-view address bar (not the Home search bar or the nav); text-size slider only previews; Bookmarks, History, Share, Add-shortcut, Voice search, Lens are toasts; privacy numbers are fake; Discover and Trending are static; page view is a skeleton, not a real page; download progress is an 8x time-lapse (see the comment in `index.html`); the tab badge counts Normal + Incognito together; the screens that exist only in this document (Profile, Security Center, App Lock, Safe Browsing page, Connection info, permission prompts, vault, onboarding, Find in page, Chrome-class tab animations) are NOT in `index.html`.

**GATE B:** print the spec summary and the gap list. Continue.

---

## PHASE C: ARCHITECTURE AND SCAFFOLD

Use these defaults (deviate only with a written reason):

- Kotlin, Gradle Kotlin DSL, version catalog, min SDK 26, target latest stable SDK.
- Architecture: MVVM + Repository, unidirectional state (StateFlow), Kotlin Coroutines/Flow.
- UI: Jetpack Compose with a fully custom theme that reproduces the prototype tokens (do not ship default Material look). Edge-to-edge, safe-area aware.
- Browser engine: Android System WebView, wrapped in a `BrowserTab` abstraction (one WebView per tab, lifecycle-safe, incognito tabs use isolated storage/no history).
- DI: Hilt. Persistence: Room (tabs, bookmarks, history, downloads, profile, security log) **encrypted from day one** (SQLCipher or equivalent, keys in Android Keystore; retrofitting encryption later is painful, see M4B), DataStore (settings).
- Downloads: foreground service + WorkManager/OkHttp with pause/resume (HTTP Range), notification progress.
- Modules (suggested): `app`, `core-ui` (design system), `browser` (tabs/webview), `privacy` (trackers, HTTPS upgrade, Fire Button), `downloads`, `settings`, `profile`, `security` (App Lock, Safe Browsing UI, permissions, vault), `terminal` (Fumux), `data`.
- Tests: unit tests for ViewModels, URL-vs-search detection, tracker matcher, ZIP/filename template logic; Compose UI tests for the critical flows; Room migration tests.
- CI-ready: `./gradlew lint test assembleDebug` must pass.

**GATE C:** project builds and launches to an empty themed Home. Commit. Continue.

---

## 3. DESIGN SYSTEM (reproduce exactly; verify against `index.html`)

Mood: calm, trustworthy, professional. Cool blue-slate neutrals, ONE blue accent, no neon, no purple-pink gradients. Accent = primary action, green = protected/success, red = destructive. Gradients only on the Download hero card (and thin privacy-card border); glass/blur only on the floating nav and sheets.

**Light:** bg `#F4F6FA`, surface-1 `#FFFFFF`, surface-2 `#EEF1F7`, surface-3 `#E3E8F1`, border `rgba(16,24,40,.08)`, text-1 `#0F172A`, text-2 `#475467`, text-3 `#7B8794`, accent `#1A73E8`, accent-hover `#1765CC`, accent-soft `rgba(26,115,232,.10)`, success `#12B76A`, danger `#E5484D`, warning `#F59E0B`.

**Dark (designed, not inverted):** bg `#0E1116`, surface-1 `#161B22`, surface-2 `#1E252E`, surface-3 `#28313C`, border `rgba(255,255,255,.07)`, text-1 `#E8ECF2`, text-2 `#A3ADBA`, text-3 `#6F7A88`, accent `#5B9DFF`, accent-soft `rgba(91,157,255,.14)`, success `#3DD68C`, danger `#FF6B70`, warning `#FBBF24`.

**Theme:** Light / Dark / System. **Accent swatches:** Blue (default), Teal `#0EA5A4`, Indigo `#4F63F0`, Green `#1E9E6A`, Orange `#E8710A`. When an accent is chosen, compute a readable "on-accent" color (WCAG contrast >= 4.5) as the prototype does.

**Tokens:** radii 8/12/16/20/28/pill; 4dp spacing grid; layered soft shadows (sh1/sh2/sh3); motion 120/200/320ms with `cubic-bezier(.2,.8,.2,1)`, animate transform/opacity only; honor reduced-motion (system "remove animations").
**Type:** system sans; scale 12/13/15/17/22/28sp; weights 400-700; tight heading tracking; tabular numerals for stats. Monospace (Fumux): system monospace, 13sp / 1.5 line height.
**Icons:** the prototype's 24dp, 1.75dp stroke, round-cap line icons; convert the SVG paths in the `IC` object into Android VectorDrawables (one per icon), tinted via `currentColor` equivalent.
**Key sizes:** floating nav pill 64dp tall, 24dp side margins, 32dp radius; search bar 56dp pill; quick-access tile icon 56dp squircle (radius 18dp), 5-column grid; hero card radius 24dp; bottom sheet top radius 28dp; min touch target 44dp everywhere.
**Interaction states:** every tappable element has pressed (scale .97 / ripple), focused (2dp accent focus ring, keyboard/D-pad), disabled (45% opacity) and hover (tablets/mice) states; skeleton shimmer for loading; theme change cross-fades in 200ms; haptic feedback on switches and gestures.
**A11y:** WCAG AA, content descriptions on all icon buttons, switch semantics (`Role.Switch`), dialogs announce as modal, focus order, TalkBack tested on Home, Tabs, Settings, Downloads.

Fumux is always dark: bg `#0B0F14`, text `#D6DEEB`, prompt green `#7EE787`, path blue `#79C0FF`, error `#FF7B72`, warn `#E3B341`, dim `#6E7681`.

---

## PHASE D: BUILD IN MILESTONES

For every milestone: implement, test, screenshot-compare against the prototype (render `index.html` at 390x844 as the visual reference), fix deviations, commit, then print a short gate report (what works, what is deferred, test results). Do not start the next milestone with failing tests.

### M1: Browser core (real WebView)
- `BrowserTab` + `TabRepository` (Room): create, switch, close, persist and restore tabs after process death. Incognito: separate tab list, no history, no persistent cookies/cache.
- Omnibar logic: URL vs search detection (scheme, `localhost`, IP, known TLDs, spaces), default search engine from settings, search-URL building with proper encoding.
- Page view: address bar (lock icon, domain, "Secure"/"Not secure" from real SSL state), real progress bar from `onProgressChanged`, back/forward/reload, error pages (offline, SSL, DNS) designed in the same system, loading skeleton only while first paint is pending.
- Secure WebView settings: disable file/content access, JS interfaces only where needed, safe browsing on, mixed-content blocked, no `setAllowUniversalAccessFromFileURLs`.

### M2: Home screen (matches prototype)
- Greeting + date/time, theme toggle, initials avatar (from a local profile name; no account system). In the prototype the avatar opens Settings; in the real app it opens the Profile screen (built in M6; until then open Settings).
- Brand row (original logomark vector + wordmark).
- Search bar with focus lift, accent glow ring, page dim, suggestions panel (Recent from real history; Trending as a local, replaceable provider interface; live filtering; fill-arrow button puts text in the field).
- Quick-access grid: real shortcuts stored in Room, 8 defaults, "Add" tile opens a real add-shortcut dialog (title + URL), long-press shows remove badge, removal animated.
- Hero "Download Anything" card, privacy card, "Continue where you left off" carousel (from real recent tabs, with generated placeholder thumbnails or real tab snapshots), Discover list (provider interface; ship with a clearly-labelled offline sample provider; shimmer 800ms then fade).
- Floating blurred nav: Back, Forward, Home, Tabs (live count badge), Menu, with animated active indicator (use real blur on API 31+, translucent fallback below).

### M3: Tab switcher and Menu sheet
- Full-screen switcher: count header, Normal | Incognito segmented control, 2-column cards with real snapshots (fallback to drawn placeholder), favicon, title, close; animated close, empty state, "New tab" / "Incognito" buttons.
- **Professional, Chrome-class tab behavior (required, not optional).** Tabs must open, switch and close the way users of a top-tier mobile browser expect:
  1. **Shared-element transitions:** opening the switcher shrinks the current page into its card (scale + corner-radius morph, 320ms, `cubic-bezier(.2,.8,.2,1)`), and tapping a card expands that card back into the full page. Never a plain fade or hard cut. Respect reduced-motion (fallback to a quick cross-fade).
  2. **Card content:** live snapshot of the page (captured when leaving the page or the tab; fallback to the drawn placeholder), favicon, title, close X. The active tab has an accent border and the grid auto-scrolls to it on open. Portrait 2 columns, landscape/tablet 3+ columns.
  3. **Gestures:** swipe a card sideways or up to close it (card follows the finger, neighbors reflow smoothly); long-press and drag to reorder; haptic tick on pick-up and drop.
  4. **Undo:** every close (single, close-all, close-others) shows a snackbar "Tab closed · Undo" for ~5s and truly restores the tab with its history and scroll position.
  5. **Overflow menu in the switcher:** Close all tabs (confirm dialog), Close other tabs, Duplicate tab, Share tab link. Incognito list has its own "Close all incognito tabs".
  6. **New tab:** a new card scales in; the new tab opens with the omnibar focused and keyboard shown. Opening from the nav "Tabs" or the menu uses the same flow.
  7. **Links:** `target=_blank` and `window.open` open in a new tab; long-press on a link/image shows a context menu with "Open in new tab", "Open in incognito tab", "Copy link", "Download image/link". Background-opened tabs show a toast "Opened in new tab · Switch" and do not steal focus. Closing a tab that was opened from another tab returns to its parent tab (not to an arbitrary one).
  8. **Tab count badge** on the nav: animated bump when it changes, "99+" cap, correct for Normal and Incognito separately.
  9. **Incognito:** visibly distinct (darker cards, mask icon, one-time explainer banner), separate tab list, no snapshots written to disk, all state wiped when its last tab closes or on Fire Button.
  10. **Toolbar behavior in the page view:** address bar/nav collapse on scroll-down and reappear on scroll-up; pull-to-refresh at top of page.
  11. **Memory and lifecycle:** keep at most N live WebViews (default 5, tunable); older background tabs are suspended (state saved via `saveState`, snapshot kept) and lazily restored on selection; WebViews are destroyed on close; tabs and their order persist across process death and device reboot. Must stay smooth (60fps) with 50+ tabs in the switcher (lazy grid, bitmap cache with size limits).
  12. **Acceptance criteria:** Compose UI tests for open/close/undo/reorder/duplicate/close-all, restore-after-process-death test, and a screen recording-style check that the open/close transitions have no dropped frames or flicker on a mid-range device.
- Menu bottom sheet: handle, drag-to-dismiss, backdrop tap, system back closes it. Grid: Download Anything (highlighted), New tab, New incognito tab, Bookmarks, History, Downloads, Fumux, Settings, Share, Fire Button, plus Theme segmented control and accent swatches.
- Build the real **Bookmarks** and **History** screens (Room, search, delete, clear) and real **Share** (system share sheet) so no menu item is a toast anymore.

### M3B: Browser essentials (a real browser is broken without these)
- **Web content handling:** file upload (`onShowFileChooser`: photo picker, camera, documents), JS dialogs (`alert`/`confirm`/`prompt`/`beforeunload`) and HTTP basic-auth dialogs rendered in our design system (never raw system dialogs, and block dialog-spam loops), fullscreen video (`onShowCustomView`, rotation handling, optional picture-in-picture), `tel:`/`mailto:`/`sms:`/`geo:` links with a confirm step (see M4B item 10).
- **Page actions** (page menu in the page view): Find in page (live match count, next/previous), Request desktop site (per-tab and remembered per-site; UA and viewport switch), page zoom, Copy link, Share, Bookmark star with folders, Add to Home screen (pinned shortcut), Save as PDF / Print (`createPrintDocumentAdapter`), "Search for selection" in the text-selection menu, Open in app. Reader mode only if it is solid; otherwise defer.
- **Bookmarks and History upgrades:** folders, edit, import/export (HTML), history grouped by day with search and delete-by-range.
- **First-run onboarding** (3 short, skippable screens): privacy promise, theme and accent choice, "Make default browser", optional App Lock setup. No dark patterns; opt-in features default to off and say what they send.
- **Launch identity and system integration:** adaptive app icon (original logomark) + themed monochrome icon, Android 12+ splash screen, app shortcuts (New tab, New incognito tab), intent filters to be eligible as default browser (`VIEW` http/https, `WEB_SEARCH`), handle links opened from other apps and shared text/URLs (`ACTION_SEND`) by opening or searching.
- **Responsive layouts:** landscape, tablets and foldables (Home, switcher, Settings, Downloads adapt; no stretched phone UI).

### M4: Privacy: trackers, HTTPS, Fire Button
- Tracker/ad blocking via `shouldInterceptRequest` using a bundled blocklist (document the source and its license) with an update mechanism (WorkManager, ETag-based, signed/checked); third-party matching by eTLD+1; per-site allowlist.
- Real counters: today's trackers, ads, estimated data saved; real 7-day history in Room; count-up animation and bar chart animate from real data. Privacy card is truthful (never inflate numbers).
- HTTPS upgrade (try https first, fall back safely), HTTPS-only mode setting, cookie handling, "Clear data on exit".
- Fire Button: custom modal with checkboxes (Tabs, History, Cookies, Site data, Downloads list), ~900ms flame animation, then really clears WebView cache/cookies/storage/history, closes tabs (reset to one new tab), resets counters, toast "Data cleared".

### M4B: Security Center (the flagship security layer; this is the app's biggest differentiator)
Security is a first-class product area, not a settings toggle. Everything below must be REAL and verified by tests; where a capability is limited by Android/WebView, implement the honest version, document the limit in `docs/SECURITY.md`, and never show a protection in the UI that is not actually active.

**A. Protect the app itself**
1. **App Lock:** `BiometricPrompt` (BIOMETRIC_STRONG) with device-credential fallback. Lock timeout options: immediately / 1 min / 5 min / 15 min / on app close. Separate optional locks for: the whole app, Incognito tabs (require auth to view them again), Passwords vault, Downloads, Bookmarks. Brute-force/lockout handling and a clear "locked" screen in the design system.
2. **Screen privacy:** `FLAG_SECURE` on Incognito tabs, Passwords vault and Security Center (blocks screenshots/screen recording); blurred, content-free preview in the recents screen when App Lock is on.
3. **Encrypted storage:** Room encrypted with SQLCipher (or equivalent audited approach); keys generated in the Android Keystore (StrongBox when available, hardware-backed, user-authentication-bound for the vault); no secrets in logs, crash reports, or backups (`allowBackup=false` or explicit encrypted backup rules; `dataExtractionRules` set). Note: do not rely on deprecated Jetpack Security crypto APIs; use Keystore + Tink or equivalent.

**B. Protect the user on the web**
4. **Phishing and malware protection:** enable WebView Safe Browsing and handle `onSafeBrowsingHit` with our own full-page warning ("Back to safety" is the primary button; "Visit anyway" is hidden under "Details"). Add local look-alike/IDN-homograph domain detection with its own warning. No silent bypass.
5. **Connection security:** HTTPS-first with safe fallback, HTTPS-only mode, mixed-content blocked, real certificate error page (no one-tap proceed for HSTS or failed-pinning hosts), and a tappable lock icon opening a "Connection info" sheet with real data (protocol, issuer, validity dates, "Not secure" state). Address bar emphasizes the registrable domain (eTLD+1) and only ever shows the committed URL (prevents URL-spoofing during navigation, long-hostname truncation tricks, and fake fullscreen/popup UI).
6. **Tracking and fingerprinting defense:** blocklist-based tracker/ad blocking (M4), third-party cookie blocking, tracking-parameter stripping (utm_*, fbclid, gclid, etc.), referrer trimming, Global Privacy Control header (`Sec-GPC: 1`), WebRTC local-IP leak protection, block auto-play with sound, popup and unwanted-redirect blocking, reduced fingerprint surface where technically feasible. WebView limits what an app can change (for example extra request headers can only be added to top-level loads, so pair `Sec-GPC` with the `navigator.globalPrivacyControl` JS signal). For every item in this group, `docs/SECURITY.md` must state whether it is fully, partially or not achievable on WebView, and the UI must claim only what is truly active.
7. **Secure DNS:** read and display the system Private DNS status honestly; offer in-app DNS-over-HTTPS (provider picker + custom URL) only if it can be routed for WebView traffic through an in-app network stack/proxy. If it cannot be done reliably, show system Private DNS status only and list DoH as deferred. Never fake it.
8. **Permission firewall:** per-site camera, microphone, location, notifications, clipboard, sensors, with default "Ask", one-time grants, auto-reset of unused permissions, a persistent on-screen indicator while camera/mic/location is in use, and permission prompts rendered in our design system.
9. **Download protection:** warn before saving risky types (APK, executables, scripts, double extensions like `invoice.pdf.apk`), block downloads from insecure HTTP pages by default, sanitize file names (no path traversal), never auto-open downloads, open via scoped FileProvider only, optional hash lookup via Safe Browsing where available.
10. **External intents:** never trust `intent://` or custom-scheme links blindly. Parse and validate, show a confirm dialog before opening another app, block dangerous extras/components, block `file://` and `content://` from web content.

**C. Credentials**
11. **Passwords and passkeys:** encrypted vault, Android Credential Manager (passkeys) and Autofill integration, biometric gate for reveal/autofill, password generator, clipboard auto-clear (30s) for copied secrets, optional opt-in breach check using a k-anonymity range API (only a hash prefix leaves the device), encrypted export/import. Clipboard is never read without a user action.

**D. Engineering security**
12. **Supply chain and integrity:** signed blocklist updates (verify signature before use, e.g. Ed25519), pinned/validated TLS for our own update endpoints, `networkSecurityConfig` with cleartext disabled, R8/obfuscation, dependency vulnerability scanning in CI (e.g. OWASP Dependency-Check or Dependabot), SBOM generation, optional Play Integrity check for update endpoints.
13. **Process:** write `docs/SECURITY.md` (threat model using STRIDE, assets, attacker types, mitigations, known limits), add `SECURITY.md`/security.txt with a responsible-disclosure contact placeholder, and verify against OWASP MASVS Level 1 plus selected Level 2 controls; record the checklist result.
14. **Tests:** unit tests for URL-spoofing cases, IDN homographs, intent parsing, download-risk classification, tracking-parameter stripping; instrumented tests for App Lock flows, Safe Browsing page, permission prompts, and FLAG_SECURE on protected screens.

**E. Security Center UI (opens from the Profile security card and Settings > Privacy & Security; build the screen here in M4B, and the Profile card and Settings link are wired up in M6)**
- Header with a security score ring and state label: **Protected / Needs attention / At risk**. The score is computed ONLY from real settings and real checks (e.g. App Lock on, HTTPS-only on, Safe Browsing active, tracker blocking on, passkey/vault set up, system Private DNS, app and WebView up to date, blocklist freshness). Show the checklist behind the score with one-tap fixes ("Turn on HTTPS-only").
- "Run security checkup" button with a real checking animation, last-checked time, and a result summary.
- Local-only activity log for the last 7 days: threats blocked (phishing/malware warnings, trackers, risky downloads, permission denials), with clear and export options. Nothing leaves the device.
- Same design system, same motion tokens, success/warning/danger colors from the tokens, WCAG AA.

### M5: Download Anything and Downloads manager
- Entry points: Home hero, Home Download tile, Menu first item, Settings > Downloads.
- Input card: Paste (real clipboard), Clear, auto-detect chip from the URL, "Analyze" button; analysis shows 1s skeleton while really fetching metadata.
- Analysis engine (interface `MediaResolver`): (1) direct file/media/image links (HEAD request, content-type, size); (2) page scraper that finds images, audio/video sources, documents on a page (HTML parsing, `og:` tags, `<video>/<audio>/<source>/<img>/<a href>` with sizes, de-duplicated); (3) optional site-specific extractor module behind a feature flag (see Section 6).
- Segmented UI exactly as prototype: Video (quality rows with MP4/WebM badge and real sizes, subtitles/thumbnail/metadata toggles), Audio (format chips, bitrate chips, cover art toggle), Images (3-col grid, format chips All/JPG/PNG/WebP, select-all, selection count), Everything (grouped Video/Audio/Images/Documents, collapsible, group-level select).
- Only show options the resolved media actually supports. Transcoding (e.g. MP3/M4A/OPUS/FLAC) only if the needed codec tooling is bundled and its license is compatible; otherwise hide the option rather than fake it.
- Customize sheet (the prototype has format, quality, trim, Pack-as-ZIP switch and the Download separately / One ZIP file radios, all wired to the file names): file-name template `{title} - {quality}` with live preview and sanitization, save folder (SAF / MediaStore, default `Downloads/Prototype`), format and quality selectors (only options the media supports), trim start/end for video/audio (only if transcoding is available), "Pack as ZIP" switch with ZIP name field, "Download separately" vs "One ZIP file", Reset to defaults.
- Sticky bottom bar: "Download (N items · X MB)" computed live, ZIP badge.
- Download engine: foreground service, parallel limit, pause/resume via Range, retry with backoff, Wi-Fi-only and ask-where-to-save settings honored, notification with progress/pause/cancel, files registered in MediaStore.
- Downloads manager: filter chips All/Video/Audio/Images/ZIP, Active items with real progress, speed, ETA, pause/resume/cancel; Completed with type icons, size, date, overflow (Open via FileProvider intent, Share, Rename, Delete with custom confirm dialog); empty state; badge count on the header icon.

### M6: Settings
- Sticky settings search (filters rows and hides empty groups); grouped cards; 40dp tinted icon squircle, 15sp/500 title, 13sp subtitle, chevron or animated accessible switch.
- General: Default search engine (picker sheet, real engines list), Homepage, Language (per-app locale API), Open links in new tab.
- Privacy & Security: Block trackers, Block ads, HTTPS-only, Clear data on exit, Site permissions (real per-origin camera/location/notifications management), Fire Button options.
- Downloads: Ask where to save, Default folder, Download Anything defaults (quality, format, ZIP default), Wi-Fi only. ZIP default is a single source of truth shared with the Download Anything screen.
- Appearance: Theme, Accent swatches, **Text size slider that really scales page text and app text**, **Address bar Top/Bottom that really moves the address bar, the Home search bar and the nav** (the prototype only moves the page-view address bar).
- Advanced: highlighted "Fumux" row with NEW pill (accent-soft), Developer options (real, e.g. WebView remote debugging toggle in debug builds), Reset settings (with confirm).
- About: Version (from BuildConfig), Open-source licenses (generated list including Apache 2.0 notice for any DuckDuckGo-derived code), Privacy policy, Terms.

**Professional Settings structure (applies to everything above)**
- Settings home has a **profile header card** at the top (avatar, display name, status line, security badge); tapping it opens the Profile screen. Below it: search field, then category rows (Privacy & Security, Search, Tabs, Downloads, Appearance, Accessibility, Notifications, Languages, Advanced, About). Each category opens its own sub-page with the same header pattern (back, title, sticky), instead of one endless list.
- Every row shows its **current value** as subtitle; every toggle that changes behavior shows a one-line "what this does" hint; risky or destructive rows are red and always confirm; each sub-page has "Reset this section".
- Extra pro features: "Make default browser" row (RoleManager flow), Accessibility sub-page (font scale, force-enable zoom, high-contrast option), Notifications sub-page (download notifications, security alerts), encrypted export/import of settings, deep links to every sub-page, "Recently changed" hint, and settings search that also matches subtitles and synonyms.
- Consistent look: grouped rounded cards, 40dp tinted icon squircles, hairline dividers, 44dp+ rows, haptics on switches, smooth sub-page transitions (forward slide left, back slide right).

**PROFILE SCREEN (opens from the Home avatar and from the Settings header; in `index.html` the avatar opens Settings and no Profile screen exists, so design this one from the description below, using the same design system)**
No online account and no cloud: the profile is local to the device, and the screen says so ("Everything stays on this device").
- **Avatar / logo:** shows initials generated from the name by default; the user can pick an avatar color (from the accent palette), choose a photo via the system photo picker (no storage permission needed), crop it to a circle, or remove it. Photos are stored in app-private storage only (and encrypted if App Lock is on).
- **Edit name:** inline edit with live initials preview, trim, 1-40 characters, Save/Cancel, validation messages. The name is used in the Home greeting.
- **Status line:** optional personal status (max 60 characters) with preset chips (Focus, Working, Studying, Traveling, Off) plus custom text; shown under the name in Profile, the Settings header and the Home top bar.
- **Security status card (live):** shows the real state **Protected / Needs attention / At risk** with the score ring and the top 3 issues with one-tap fixes; tapping opens the Security Center (M4B).
- **Profile data section:** "Export my profile data" (encrypted file), "Delete profile data" (confirm dialog), App Lock shortcut.
- Editing requires App Lock authentication if App Lock is enabled. Multiple profiles are out of scope for v1 (list in `docs/DEFERRED.md`).

### M7: Fumux (built-in terminal)
Goal: a real terminal, always dark, reachable from Menu and Settings > Advanced.
- UI exactly as prototype: top bar with title, session tabs with "+" and close (each session isolated history/output), toolbar (A-/A+, Copy, Paste, Clear), monospace output with blinking block cursor, auto-scroll, selectable text, colored prompt `user@fumux:~$`, extra-keys row (ESC, TAB, sticky CTRL and ALT, arrows, `-`, `/`, `|`, 44dp targets), Up/Down history, Tab completion, Ctrl+C.
- Engine: implement behind a `ShellBackend` interface with two implementations:
  1. `SimulatedBackend` (port of the prototype's command set and virtual file system) as the safe default and test double.
  2. `PtyBackend`: real PTY (JNI `forkpty`/`openpty`) running a bundled minimal userland (e.g. busybox or a proot-based rootfs). Constraints to handle: executables must live in `nativeLibraryDir` or follow current Android exec restrictions for the target SDK; sandbox to the app's private storage plus the user-chosen `storage` folder; no root, no network daemons enabled by default.
- Licensing check BEFORE reusing any third-party terminal emulator code: verify the license (many terminal emulators are GPL) and either choose a compatible one, write the emulator yourself (VT100/xterm subset: cursor movement, SGR colors, scrollback), or declare the licensing consequence in `docs/DECISIONS.md`.
- If `PtyBackend` cannot be completed safely, ship `SimulatedBackend` with the footer note "Commands are simulated." and list the real backend as deferred. Never present simulated output as real.

### M8: Polish, quality and release readiness
- Pixel-compare every screen against the prototype at 390x844 and a small/large phone; fix spacing, radii, shadows, motion timing.
- Transitions: forward slide left, back slide right, sheets slide up, 320ms easing as specified; reduced-motion respected.
- Performance: cold start < 2s on a mid-range device, 60fps scrolling on Home and Settings, no memory leaks from WebViews (destroy on tab close), baseline profile, R8 enabled.
- Robustness: process-death restore, rotation, back-stack correctness (system back closes top overlay first), offline states, large-download handling, storage-full handling.
- Security/privacy review: no analytics or ad SDKs; no crash reporter that uploads data (crash logs stay local unless the user explicitly shares them). Allowed network traffic is only: user-initiated browsing, WebView Safe Browsing lookups (if enabled), signed blocklist updates, user-initiated Download Anything requests, and the opt-in breach check. Document every endpoint in `docs/SECURITY.md`. No PII logged; backup rules and network security config verified.
- Localization: all strings in resources, ship **English and Bangla (bn)** with correct plural/number formatting and Bangla-capable fonts; RTL-safe layouts; test with long strings.
- Accessibility pass with TalkBack and font scale 200%.
- Store readiness: release signing config, Play Data Safety answers, privacy policy, store screenshots.
- Legal pack: LICENSE, NOTICE (Apache 2.0 attribution for any derived DuckDuckGo code), third-party license screen, privacy policy draft.

---

## 5. MOCK -> REAL MAPPING (do not leave any of these as toasts)

| Prototype behavior | Real implementation |
|---|---|
| "Searching: x" / "Opening x" toast + skeleton page | Real navigation in WebView, real progress bar, real SSL state |
| Static tracker count (127) and 7-day chart | Counters from the blocker, stored per day in Room |
| Static Trending / Recent suggestions | Recent from History; Trending via provider interface |
| Static Discover cards | Provider interface + labelled offline sample provider |
| Static "Continue where you left off" | Most recent real tabs |
| Add shortcut / Bookmarks / History / Share = toast | Real screens and system share |
| Voice search / Lens = toast | `SpeechRecognizer` intent for voice; Lens either a real image-search intent or removed (do not fake) |
| Address bar position toast only | Real top/bottom layout switch |
| Text size slider preview only | Real scaling |
| Download Anything "Analyze" with canned data | Real `MediaResolver` pipeline |
| Simulated downloads progress | Real foreground-service downloads |
| Simulated Fumux commands | `ShellBackend` (see M7) |

---

## 6. LEGAL AND COMPLIANCE RULES (non-negotiable)

- Apache 2.0: keep license headers and NOTICE for any code derived from the DuckDuckGo repo; mark modified files; do not use DuckDuckGo names, logos or assets.
- "Download Anything" must respect content rights and platform rules: never circumvent DRM or technical protection, honor robots/terms where applicable, and show a short one-time notice that the user is responsible for having the right to save content. Site-specific video extractors (e.g. for major streaming sites) are OFF by default behind a feature flag, isolated in their own module, and must be reviewed against Google Play policy before any Play Store build; direct links, images, documents and user-permitted media are the default scope.
- Check licenses of every third-party library (including blocklists, extractors, terminal and transcoding code) and record them in `docs/DECISIONS.md` with the decision and rationale.
- Do not ship fake security claims: the "Secure" badge, security score and blocked-tracker numbers must reflect reality.
- Google Play: review browser, user-data, permissions and "downloader" policies before any Play Store build; keep a written checklist in `docs/DECISIONS.md`. Blocklist data (e.g. EasyList-style lists) has its own licenses: record them and comply.

---

## 7. WORKING RULES

1. Order is fixed: A -> B -> C -> D, with milestones in this order: M1, M2, M3, M3B, M4, M4B, M5, M6, M7, M8. Print a gate report after each phase/milestone, then continue without waiting unless blocked by a genuine ambiguity you cannot resolve with a safe default.
2. Cite file paths for claims about the reference repo; cite the exact `index.html` selector/function when claiming a prototype behavior.
3. Never truncate code, never leave `TODO` stubs in shipped paths, never silently drop a feature: anything deferred goes into `docs/DEFERRED.md` with a reason.
4. Commit after every milestone with a clear message. Keep `docs/SPEC.md`, `docs/DECISIONS.md`, `docs/DEFERRED.md` up to date.
5. Every user-visible string in `strings.xml` (English now, ready for translation); no hard-coded colors outside the theme.
6. Definition of done for the whole project: all milestones complete or explicitly deferred, `./gradlew lint test assembleDebug assembleRelease` green, screenshots side by side with the prototype, and a final report covering a short design rationale, what is real, what is deferred, known limitations and 5 ideas for the next iteration.

START NOW with Phase A. When Phase A is done, print `LEARNING COMPLETE` with the report and proceed.
