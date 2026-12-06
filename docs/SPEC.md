# Prototype Browser — Product & Design Specification (`docs/SPEC.md`)

> Derived from `index.html` (visual/interaction source of truth) and `MASTER_PROMPT.md` (real-app requirements).
> Where `index.html` and `MASTER_PROMPT.md` differ, `index.html` governs visual tokens and layout, while `MASTER_PROMPT.md` governs real functionality and missing screens.

---

## 1. Screen Inventory (States: Default, Loading, Empty, Error)

### A. Screens present in `index.html`

1. **Home (`#home`)**
   - **Default:** Top bar (`Good morning/afternoon/evening`, live date + time `#dt`, theme toggle `#tq`, initials avatar `.av` "AK"), Brand row (`.brand` logomark + `"Prototype"`), Search pill (`.sbar` with search/voice/lens buttons), 5-col quick-access grid (`.g5`, 8 default tiles + Add tile), Download Anything hero card (`.hero`), Privacy protection card (`.priv` with 7-day SVG bar chart `#bars` and 3 stats `#s1/#s2/#s3`), "Continue where you left off" horizontal carousel (`.car`), Discover feed (`.dis`), and floating pill nav (`#nav`). Focused search state (`#home.foc`) lifts `.sbar`, dims `.dm` to `0.3` opacity, and reveals `#sug` suggestions dropdown.
   - **Loading:** Discover rows show 3 `.sk` skeleton shimmer cards for 800ms before fading in (`.fade`); tracker count animates `0 -> trk` via `countUp()`, and bar chart animates `scaleY(0 -> 1)`.
   - **Empty:** If all quick-access tiles are removed, only the dashed `"Add"` tile remains; if no open/recent tabs exist (real app), "Continue where you left off" shows an empty prompt or hides; if search query matches no Recent/Trending items, `#sug` shows `"Press Enter to search"`.
   - **Error:** Discover provider offline/error state (real app) shows inline retry card; invalid shortcut URL in Add-shortcut modal shows inline validation.

2. **Page View (`#page`)**
   - **Default:** Address bar `.pbar` (lock/warning icon, registrable domain `.u`, `"Secure"` / `"Not secure"` pill `.sc`, close/page-menu action), 3px top/bottom progress bar `.prog`, full-screen WebView content area. Supports `#page.bot` bottom address bar layout.
   - **Loading:** `.prog.run` animates progress `0 -> 100%` (`onProgressChanged` in real app); skeleton shimmer shown only until first paint (`onPageCommitVisible` / first visual paint).
   - **Empty:** Blank new tab (`about:blank` / newtab) redirects or displays Home/NTP.
   - **Error:** Offline (`ERR_INTERNET_DISCONNECTED`), DNS failure (`ERR_NAME_NOT_RESOLVED`), or SSL/TLS certificate error page styled in design system tokens (`--bg`, `.card`, `.btn`) with Retry / Back to safety actions.

3. **Tab Switcher (`#tabs`)**
   - **Default:** Sticky header `.hd2` (back button, `"Tabs · N"`), Normal | Incognito segmented control (`seg('tv', ...)`), 2-column (portrait) / 3+ column (landscape/tablet) card grid (thumbnail preview `.th`, favicon/mask icon, title, close button `X`), sticky bottom bar `.bar` (`"New tab"`, `"Incognito"`). Incognito mode renders darker cards (`#1E252E`, thumbnail `#28313C`) + one-time explainer banner in real app. Active tab highlighted with accent border; overflow menu offers Close all / Close others / Duplicate / Share.
   - **Loading:** Thumbnail snapshots load asynchronously from memory/disk cache with skeleton placeholder `.th`.
   - **Empty:** Centered icon + `"No open tabs"` + `"Tap New tab to start browsing"`.
   - **Error:** Snapshot decode failure falls back cleanly to drawn placeholder `.th`.

4. **Menu Bottom Sheet (`#menu` / `.sheet`)**
   - **Default:** Translucent blurred backdrop `.bk`, rounded top sheet (`28px` radius), drag handle `.hdl`, 4-column action grid (`.mg`): `Download Anything` (`.mi.hl`), `New tab`, `New incognito tab`, `Bookmarks`, `History`, `Downloads`, `Fumux`, `Settings`, `Share`, `Fire Button` (`.mi.fire`); followed by Theme segmented control (Light / Dark / System) and 5 circular Accent color swatches (`.sws`).
   - **Loading / Empty / Error:** N/A (synchronous local state).

5. **Fire Button Modal (`#modal` via `A.fire` / `A.burn`)**
   - **Default:** Center modal (`.bk.mid`, `326px` wide, `24px` radius), circular red icon `.mic`, title `"Clear all browsing data?"`, subtitle, 5 checkboxes (`Tabs`, `History`, `Cookies`, `Site data`, `Downloads list`), `"Cancel"` (`.btn.sec`) + `"Burn"` (`.btn.dng`) buttons.
   - **Loading (Burning):** `.mic.burn` flame animation (`fl` keyframes, 900ms) + `"Burning…"` while clearing WebView cache/cookies/storage/tabs/history.
   - **Empty / Error:** If no checkboxes checked, `"Burn"` disabled (`[disabled]`); clearing failure displays toast/inline error without crashing.

6. **Download Anything (`#dl`)**
   - **Default:** Sticky `.hd2` (Back, `"Download Anything"`, Downloads icon + active count badge), URL input card (multiline `.inp` `#du`, auto-detected chip `#det`, `Paste` / `Clear` / `Analyze` buttons). After analysis: preview card `.pv`, 4-way segmented control (`Video`, `Audio`, `Images`, `Everything`), segment-specific options (quality radios + switches; format/bitrate chips + cover switch; 3-col `.igr` image grid + filter chips + select-all; collapsible `<details>` groups), `"Customize download"` button, and sticky bottom bar `#dbar` `"Download (N items · X MB)"`.
   - **Loading:** 1s+ `.sk` preview skeleton while `MediaResolver` fetches HTTP HEAD / HTML metadata.
   - **Empty:** Before analysis `#dres` is empty; bottom button disabled until analyzed and `N > 0`.
   - **Error:** Invalid/unreachable URL, DRM-protected notice, or zero resolvable media shows clear error card with retry.

7. **Customize Download Sheet (`#modal` via `A.cust`)**
   - **Default:** Center/bottom dialog with File name template `#tpl` + live sanitized preview `#tpv`, Format chips, Quality chips, Trim `mm:ss` inputs (`#ts`, `#te`, shown only if transcoding available), `"Save to"` folder picker row, `"Pack as ZIP"` switch, `"Download separately"` / `"One ZIP file"` radios, ZIP filename input `#zn`, `"Reset"` + `"Done"` buttons.
   - **Loading / Empty:** N/A.
   - **Error:** Invalid trim range (`start >= end` or malformed `mm:ss`) shows toast/error `"Trim: start must be before end (mm:ss)"`.

8. **Downloads Manager (`#dm`)**
   - **Default:** Sticky `.hd2`, filter chips (`All`, `Video`, `Audio`, `Images`, `ZIP`), `"Active"` section (speed, ETA, pause/resume, cancel, progress bar `.pg`), `"Completed"` section (grouped card `.srow` with type icon, size, date, overflow `...` opening Open/Share/Rename/Delete modal + Rename `#rn` and Delete confirm modals).
   - **Loading:** Active items show indeterminate bar while connecting, then real byte progress.
   - **Empty:** Centered download icon + `"No downloads yet"`.
   - **Error:** Failed downloads show error reason + Retry button.

9. **Settings (`#set` — Home + Category Sub-pages)**
   - **Default:** Sticky `.hd2`, Profile header card at top (real app), sticky search input `#ss` (`.ssw`), grouped cards (`.grp`) across categories: `General`, `Privacy & Security`, `Downloads`, `Appearance` (Theme, Accent swatches, Text size slider `#ts` + live preview `#tp`, Address bar Top/Bottom), `Advanced` (`Fumux` highlighted `.srow.hl` + `NEW` pill, Developer options, Reset settings), `About` (Version, Open source licenses modal, Privacy policy, Terms). Plus category sub-pages, Search Engine picker modal, and Licenses modal.
   - **Loading:** Settings search filters rows synchronously and hides empty `.sg` groups.
   - **Empty:** Search query with no matches shows `"No matching settings"`.
   - **Error:** Import/export failure or invalid custom homepage URL shows inline/toast feedback.

10. **Fumux Terminal (`#term`)**
    - **Default:** Always-dark (`#0B0F14`) full-screen layout: top bar `.tbar` (Back, `"Fumux"`, scrollable session tabs `.ses`, `+` new session, `X` close session), toolbar `.tools` (`A-`, `A+`, `Copy`, `Paste`, `Clear`), scrollable monospace output `#tout` with colored prompt `user@fumux:~$ ` and blinking block cursor `.cur`, extra-keys row `.xk` (`ESC`, `TAB`, sticky `CTRL`/`ALT`, arrows, `-`, `/`, `|`), footer note `.fnote` (`"Simulated commands"` when `SimulatedBackend` active).
    - **Loading:** Async commands (`pkg`, `ping`, `curl` / real PTY stream) stream lines progressively.
    - **Empty:** After `clear`, only active prompt + blinking cursor remain.
    - **Error:** Non-zero exit code / unknown command renders in `#FF7B72` (`.er`).

### B. Real-App Screens Specified in `MASTER_PROMPT.md` (absent from `index.html`)

11. **Profile Screen** (opens from Home avatar & Settings profile header): Local-only notice (`"Everything stays on this device"`), circular avatar (initials / accent color / system photo picker + crop / remove), inline editable Name (1–40 chars), Status line (max 60 chars + preset chips: Focus, Working, Studying, Traveling, Off), live Security Status card (score ring + top 3 issues), Export/Delete profile data + App Lock shortcut. States: default, loading (export), empty (no photo/status), error (validation / App Lock auth failed).
12. **Security Center** (opens from Profile card & Settings > Privacy & Security): Live score ring (`Protected` / `Needs attention` / `At risk`) computed strictly from active protections, checklist with one-tap fixes, `"Run security checkup"` button + animation + last-checked timestamp, local-only 7-day activity log (clear/export). States: default, checking (loading), empty log, error (checkup interrupted).
13. **App Lock Screen**: Full-screen privacy shield with app logo, lock icon, `"Unlock Prototype"`, `BiometricPrompt` trigger + device-credential fallback, lockout countdown on repeated failures. Also guards Incognito, Vault, Downloads, Bookmarks when configured.
14. **Safe Browsing & Homograph Warning Page**: Full-screen warning in design system danger tokens (`--no`, `--nos`), primary `"Back to safety"` button, secondary `"Visit anyway"` nested under collapsible `"Details"`.
15. **Connection Info Sheet**: Bottom sheet triggered by tapping the Page View lock/warning icon; displays real URL registrable domain emphasis, TLS protocol/issuer/validity or `"Not secure"` HTTP state, tracker count for current page, site permissions shortcut.
16. **Permission Prompts**: In-app modal/sheet matching design system for per-origin Camera, Microphone, Location, Notifications, Clipboard, Sensors (`Allow once`, `Allow for site`, `Deny`), plus persistent active-use indicator pill.
17. **Passwords Vault**: Biometric-gated list of encrypted credentials, search, add/edit/reveal/copy (30s clipboard auto-clear), password generator, k-anonymity breach check (opt-in), encrypted export/import. States: locked, default, empty, error.
18. **Bookmarks Screen**: Room-backed folders + bookmarks list, search, add/edit/move/delete, HTML import/export. States: default, empty, search-empty, error.
19. **History Screen**: Room-backed visits grouped by day (Today, Yesterday, Older), search, delete single entry, delete by time range / clear all. States: default, empty, search-empty, error.
20. **First-Run Onboarding**: 3 short skippable screens (Privacy promise, Theme & Accent choice, Make default browser + optional App Lock).
21. **Find in Page Bar**: Inline Page View bar with query input, live `M / N` match counter, Next / Previous / Close buttons.

---

## 2. Design Tokens (Extracted from `index.html` CSS `:root`)

| Category | Token | Light Value | Dark Value (`[data-theme=dark]`) |
|---|---|---|---|
| Background | `--bg` | `#F4F6FA` | `#0E1116` |
| Surfaces | `--s1`, `--s2`, `--s3` | `#FFFFFF`, `#EEF1F7`, `#E3E8F1` | `#161B22`, `#1E252E`, `#28313C` |
| Borders | `--bd`, `--bd2` | `rgba(16,24,40,.08)`, `rgba(16,24,40,.14)` | `rgba(255,255,255,.07)`, `rgba(255,255,255,.13)` |
| Text | `--t1`, `--t2`, `--t3` | `#0F172A`, `#475467`, `#7B8794` | `#E8ECF2`, `#A3ADBA`, `#6F7A88` |
| Accent | `--ac`, `--ach`, `--acs`, `--on` | `#1A73E8`, `#1765CC`, `rgba(26,115,232,.10)`, `#FFFFFF` | `#5B9DFF`, `#7AB0FF`, `rgba(91,157,255,.14)`, `#08111F` |
| Semantic | `--ok`, `--oks`, `--no`, `--nos`, `--warn` | `#12B76A`, `rgba(18,183,106,.12)`, `#E5484D`, `rgba(229,72,77,.12)`, `#F59E0B` | `#3DD68C`, `rgba(18,183,106,.12)`, `#FF6B70`, `rgba(229,72,77,.12)`, `#FBBF24` |
| Shadows | `--sh1`, `--sh2`, `--sh3` | `0 1px 2px rgba(16,24,40,.06)`, `0 4px 12px rgba(16,24,40,.08)`, `0 12px 32px rgba(16,24,40,.14)` | `none`, `0 4px 12px rgba(0,0,0,.3)`, `0 12px 32px rgba(0,0,0,.45)` |
| Motion | `--fast`, `--dur`, `--slow`, `--ease` | `120ms`, `200ms`, `320ms`, `cubic-bezier(.2,.8,.2,1)` | Same |
| Fumux | `#term` palette | Always dark: bg `#0B0F14`, text `#D6DEEB`, prompt green `#7EE787`, path blue `#79C0FF`, error `#FF7B72`, warn `#E3B341`, dim `#6E7681` | Always dark |

- **Accent Swatches (`ACC`):** Blue (default `#1A73E8` light / `#5B9DFF` dark), Teal `#0EA5A4`, Indigo `#4F63F0`, Green `#1E9E6A`, Orange `#E8710A`. On-accent (`onc`) computes WCAG contrast `>= 4.5` (`#FFFFFF` vs `#08111F`).
- **Radii & Dimensions:** `8dp` (`.sk`), `12dp` (`.row`, `.ico`, `.th`, `.im`), `16dp` (`.mi`, `.tb`), `18dp` (`.sq` 56dp), `20dp` (`.card`, `.sug`, `.priv`), `24dp` (`.hero`, `.pbar`, center `.sheet`), `28dp` (`.sbar`, bottom `.sheet` top corners), `32dp` (`.nav`), pill `999px` (`.btn`, `.seg`, `.chip`, `.toast`). Nav height `64dp`, side margins `24dp`; search bar `56dp`; min touch target `44dp`.
- **Typography:** Sans system (`15px/1.4`, `-0.01em` tracking; `.h1` `22px/700`, `.h2` `17px/600`, `.s` `13px`, `.cap` `12px/600` uppercase `0.04em`, `.pill` `11px/700`); tabular numerals (`font-variant-numeric: tabular-nums`) on `.n` and `.st3 b`; monospace (`13px / 1.5`) in Fumux.
- **Icons (`IC` object, 24dp viewport, 1.75dp stroke, round cap/join):** `search`, `mic`, `cam`, `back`, `fwd`, `home`, `tabs`, `menu`, `dl`, `plus`, `x`, `shield`, `flame`, `term`, `gear`, `sun`, `moon`, `mark`, `hist`, `share`, `lock`, `globe`, `trend`, `clock`, `fill`, `check`, `mask`, `chev`, `play`, `pause`, `more`, `goog`, `yt`, `fb`, `wiki`, `news`, `maps`, `mail`, `file`, `music`, `img`, `zip`, `trash`.

---

## 3. Component List

1. **Pill Search Bar (`.sbar` + `.sug`)** — 56dp pill, 2dp lift + 4dp `--acs` focus ring, live suggestion dropdown.
2. **Squircle Tile (`.tile` / `.sq`)** — 56dp squircle (`18dp` radius), 14% tinted icon bg, dashed `"Add"` variant, long-press red remove badge `.bdg`.
3. **Hero Card (`.hero`)** — 24dp radius, accent-to-dark linear gradient, circular icon container `.fc`, inverted white CTA `.btn`.
4. **Privacy Card (`.priv` / `#bars` / `.st3`)** — 20dp card with gradient border, green shield badge `.sh`, 7-bar animated SVG chart, 3 tabular stat boxes.
5. **Carousel Card (`.car > .card`)** — 260dp horizontal snap card with skeleton/snapshot thumbnail `.th`, title, domain/age subtitle.
6. **Discover Row (`.dis`)** — Full-width 104dp min-height card with 80dp square thumbnail `.tn`, source, 2-line clamped title, age.
7. **Floating Pill Nav (`.nav` / `.ind` / `.cnt`)** — 64dp frosted glass pill, 5 equal buttons, animated sliding active indicator `.ind`, live count badge `.cnt`.
8. **Segmented Control (`.seg`)** — Pill track `--s2`, active segment `--s1` with `--sh1` shadow.
9. **Switch (`.sw2`)** — 48x28dp pill track, 22dp sliding thumb, `Role.Switch` semantics.
10. **Chip (`.chip`)** — 36dp min-height pill, `--s2` inactive / `--acs` + `--ac` active.
11. **Toast (`.toast`)** — Inverted dark-on-light pill (`--t1` bg, `--bg` text), icon + message, max 2 stacked, 2.4s auto-dismiss.
12. **Bottom Sheet (`.bk` + `.sheet` + `.hdl`)** — Scrimmed backdrop (`rgba(8,12,20,.45)` + blur), 28dp top corners, drag handle, drag-to-dismiss (`dy > 100px`).
13. **Center Modal (`.bk.mid .sheet`)** — 326dp width, 24dp radius, scale `.94 -> 1` + fade transition.
14. **Progress Bar (`.prog`, `.pg`)** — 3dp WebView page progress bar; 6dp rounded download item progress bar.
15. **Skeleton Shimmer (`.sk`)** — Linear gradient `--s2 -> --s3 -> --s2` animated over `1.2s`.
16. **Ripple (`.rp` / `.rip`)** — Touch-origin circular press ripple + `.97`/`.94` press scale.

---

## 4. Navigation Graph & State Model

```
Home (#home)
 ├── Search Focus (#home.foc) ──► Page View (#page)
 ├── Quick-Access Tile ─────────► Page View (#page) | Download Anything (#dl)
 ├── Hero CTA ──────────────────► Download Anything (#dl)
 ├── Avatar (.av) ──────────────► Profile (real app; Settings in prototype)
 ├── Nav: Back / Fwd / Home ────► Page View history / close Page View
 ├── Nav: Tabs ─────────────────► Tab Switcher (#tabs) ──► Page View (#page)
 └── Nav: Menu ─────────────────► Menu Sheet (#menu)
                                    ├── Download Anything (#dl) ──► Customize (#modal) / Downloads (#dm)
                                    ├── New Tab / New Incognito ──► Page View / Home
                                    ├── Bookmarks / History ──────► Bookmarks / History (real app)
                                    ├── Downloads (#dm) ──────────► Rename / Delete (#modal)
                                    ├── Fumux (#term) ────────────► Terminal sessions
                                    ├── Settings (#set) ──────────► Sub-pages / Profile / Security Center / Picker / Licenses
                                    ├── Share ────────────────────► Android Share Sheet
                                    └── Fire Button (#modal) ─────► Burn & reset
```

**Prototype State Model (`index.html`):**
- `S`: `{ theme: 'system'|'light'|'dark', acc: 0..4, abp: 'top'|'bottom', tabs: Tab[], inc: Tab[], inc_: 0|1, trk: Int, stack: ScreenId[], set: { newtab, trk, ads, https, exit, ask, wifi, zip }, dls: DownloadItem[], did: Int }`
- `da`: `{ on, seg, q, af, br, img: Set<Int>, ff, ev: Set<String>, zip, url, tpl, vf, imf, ts, te, zn }`
- `T`: `{ ses: Session[], cur: Int, fs: 11..18, ctrl, alt }`

---

## 5. Behavior List (Verified from `index.html`)

- **Overlay dismissal (`keydown` line 321, `.bk` click line 318):** `Escape` / system Back and backdrop tap dismiss in strict order: `#modal` -> `#menu` -> top screen in `S.stack`.
- **Menu drag-to-dismiss (`drag()` line 205):** Dragging down `> 100px` on non-button area closes `#menu`; otherwise snaps back.
- **Search focus & suggestions (`bindHome()` line 184, `sugH()` line 182):** Focusing `#q` adds `.foc` (dims `.dm`), live-filters `RECENT` and `TREND` case-insensitively, fill-arrow (`A.fillq`) copies text into `#q` without submitting, Enter (`A.go`) navigates or searches.
- **Quick-access tiles (`bindHome()` line 186, `A.tile` line 189, `A.rm` line 190):** 600ms long-press or context-menu enters `.edit` mode (`LP=1` suppresses click) revealing red `X` badge; tap outside exits `.edit`; removing animates `.tile.rm` scale/opacity before DOM removal.
- **Theme & contrast (`applyTheme()` line 158, `onc()` line 157):** Computes WCAG-AA `--on` text color (`#fff` vs `#08111F`) dynamically for any accent swatch; updates theme toggle icon (`sun` vs `moon`) and system listener.
- **Tab switcher (`renderTabs()`, `A.ct`, `A.nt` lines 197-200):** Segmented toggle switches Normal vs Incognito; closing a tab scales/fades card (`200ms`) before removing; nav badge updates immediately.
- **Fire Button (`A.fire`, `A.burn` lines 211-212):** Shows selectable checkboxes; Burn runs 900ms `.burn` flame animation before resetting tabs, counters, and optional completed downloads.
- **Download Anything (`dsel()`, `tname()`, `A.zipmode`, `A.cdone` lines 218-245):** Live item count and MB total in `#dbar`; `{title}` and `{quality}` template expansion with live `#tpv` preview; `"Pack as ZIP"` toggle syncs bidirectionally with `S.set.zip` in Settings (`A.sw` line 277) and toggles `#zn` input; `t2s` validates `mm:ss` trim (`start < end`).
- **Downloads manager (`renderDM()`, `A.dpause`, `A.dcancel`, `A.dren`, `A.ddo` lines 258-267):** Filter chips filter both Active and Completed lists; pause/resume toggles speed/ETA vs `"Paused"`; rename updates item title; delete asks confirmation.
- **Settings search & preview (`renderSet()` lines 275-279):** `#ss` input filters `.srow` items and hides empty `.sg` groups; `#ts` slider live-updates `#tp` sample text; `A.abp` toggles `#page.bot`.
- **Fumux terminal (`renderT()`, `exec()`, `tab()`, `hist()`, `ctrlc()`, `A.xk` lines 289-316):** Multiple isolated sessions (`cwd`, `hist`, `out`); Up/Down command history; Tab command & path completion; sticky `CTRL`/`ALT` modifiers; `Ctrl+C` aborts input; `A-`/`A+` clamps font size `11..18`.

---

## 6. Gap List (Simulated / Missing in `index.html` vs Real App)

| Item | Prototype (`index.html`) | Real Android App Target |
|---|---|---|
| **Web browsing (`#page`)** | Skeleton placeholder lines + fake 1s `.prog.run` (`openPage` line 193) | Real `WebView` with `onProgressChanged`, real TLS/SSL state, error pages, first-paint skeleton only |
| **Omnibar URL vs Search** | Simple regex `/^(https?:\|\|localhost).../` (`A.go` line 188) | Full URL/scheme/IP/localhost/TLD detector + configured default search engine |
| **Tracker & ad stats** | Hardcoded `trk: 127`, static SVG bars `[38..100]`, `+3` per page (`openPage`) | Real `shouldInterceptRequest` blocker + Room 7-day history + truthful counters |
| **Suggestions & Discover** | Static `RECENT`, `TREND`, 3 hardcoded Discover items (`lines 166, 180`) | History-backed Recent; provider interfaces for Trending & offline-labelled sample Discover |
| **Continue where you left off** | Static 3 cards (`line 176`) | Real recent tabs from Room + captured/placeholder snapshots |
| **Add shortcut / Bookmarks / History / Share / Voice / Lens** | Toasts (`"simulated"`, lines 170, 191, 202, 206) | Real Add-shortcut dialog, Room Bookmarks/History screens, Android Share sheet, `SpeechRecognizer` (Lens omitted/real intent) |
| **Tab badge count** | Counts `S.tabs.length + S.inc.length` together (`navSync` line 152) | Counts tabs of the active browsing mode separately, capped at `"99+"` |
| **Chrome-class tab mechanics** | Simple fade/scale card removal (`A.ct`), no shared element, no drag reorder, no swipe-to-close, no undo | Shared-element scale+radius morph, swipe-to-close, drag-reorder + haptics, Undo snackbar, WebView pool (max N=5) + `saveState` |
| **Address bar position** | Only moves `#page .pbar` (`#page.bot`) | Moves page address bar, Home search bar, and navigation layout consistently |
| **Text size slider** | Previews `#tp` paragraph only (`line 276`) | Scales WebView `textZoom` and app UI text scale |
| **Download Anything & Manager** | Canned `QL`/`IM`/`EVG` data + 8x time-lapse `setInterval` (`lines 214-216, 255`) | Real `MediaResolver` (HEAD + HTML scraper), foreground service + OkHttp Range pause/resume + MediaStore + `FileProvider` |
| **Fumux commands** | In-memory JS object `FS` + canned command outputs (`lines 282-312`) | `ShellBackend` abstraction (`SimulatedBackend` + `PtyBackend` if safely feasible, or clearly labelled simulated) |
| **Missing screens** | Not in `index.html` (`line 118` note) | Profile, Security Center, App Lock, Safe Browsing page, Connection info sheet, Permission prompts, Passwords vault, First-run onboarding, Find in page |
