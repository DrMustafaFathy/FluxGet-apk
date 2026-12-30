# Complete Engineering Execution Plan — **FluxGet · Flux Indigo** (Code-Ready Handoff)

A fully specified design and implementation blueprint written so any coding model or developer given `android_repo/` can execute the **FluxGet Android** UI rebuild (`com.fluxget.manager` · Kotlin + Jetpack Compose · `minSdk 26` / `compileSdk & targetSdk 37` · `compose-bom:2026.12.00`) with 100% fidelity and zero guesswork.

---

## 0. Mandatory Workflow & Skills

| Stage | Skill / Reference | Required Role |
| :--- | :--- | :--- |
| **1) Build & Implement** | [`expo/skills`](https://github.com/expo/skills) | Reference for UI construction, component hierarchy, layout architecture, navigation fluidity, and motion (translated into native Jetpack Compose equivalents inside `android_repo/`). |
| **2) Review & Refine** | [`draftbit/mobile-taste-skill`](https://github.com/draftbit/mobile-taste-skill) + `./.agents/skills/mobile-taste-fluxget-android/check_fluxget_tells.sh` | Mandatory critique pass after every stage: contrast, spacing, `48.dp` touch targets, `tabular` numerals, GPU-only motion, `WindowInsets` & RTL handling, eliminating "AI tells" and hardcoded hex literals. |

> **Environment Note:** If running in a container without Gradle/Android SDK, verify via static checks (`check_fluxget_tells.sh` + import/hex-literal/EN-AR XML audits) and build the final APK via the GitHub workflow.

---

## 1. Hard Guardrails (Do Not Break)

1. **Scope:** Make edits inside `android_repo/` only (never touch web preview files).
2. **Preserve Existing Logic & Data:**
   - Do NOT rename or remove any `SharedPreferences` key (e.g., `"accent_color"`).
   - Do NOT modify Room DB schemas, route names, deep links, or working download/torrent/media-capture logic.
   - Do NOT modify any `adblock` files (`adblock_resources.json`, `AdBlockManager.kt`, native Rust/JNI).
   - Do NOT apply `yt-dlp` to non-YouTube sites.
   - Do NOT delete `.backups/fb_tt_capture/`.
3. **Dependencies:** `androidx.compose.material:material-icons-extended` is already installed in `app/build.gradle*` — use it directly and do not add external icon dependencies.

---

## 2. Final Color System (`Flux Indigo` — **Zero Cyan**)

| Token / Role | Dark Mode | Light Mode | Exclusive Usage |
| :--- | :---: | :---: | :--- |
| `background` | `#0E0F14` | `#F4F5F9` | Main screen background |
| `cardBackground` | `#171922` | `#FFFFFF` | Cards, sheets, dialogs |
| `surfaceVariant` / `addressBar` | `#222533` | `#E9EBF2` | Inputs, secondary buttons, floating bar surface base |
| `divider` / `popupStroke` | `#333748` | `#DADDE8` | `1.dp` hairline borders and internal dividers |
| `onSurface` | `#F1F2F7` | `#161821` | Headings and primary body text |
| `secondaryText` | `#9CA1B3` | `#5B6072` | Helper copy, metadata, inactive labels |
| **`primary`** (Action Fill) | **`#4F46E5`** | **`#4F46E5`** | Primary buttons, active tab segment, dock `+` button, badges, enabled switches |
| **`onPrimary`** | **`#F8FAFC`** | **`#F8FAFC`** | Text and icons rendered on top of `#4F46E5` |
| **`accentStroke`** *(new)* | **`#6366F1`** | **`#6366F1`** | `SpeedGraph`, progress bars, page-load line, active border on tabs and shortcuts |
| **`liveEmerald`** *(new)* | **`#34D399`** | **`#059669`** | **Strictly** for the active **`LIVE`** dot in `PulseCard` and the active download indicator dot in `SectionSwitch` (**NO permanent checkmark on `Library` cards, and NO cyan `#22D3EE` / `#0891B2` anywhere**) |
| `error` | `#F0645A` | `#DC2626` | Delete actions, download failures, warnings |

### Files to Update for Colors & Default Theme
- `ui/theme/AccentPalettes.kt`: Update the `"default"` (`DEFAULT_ACCENT`) entry with the exact values above (keep `material_you` and all other palettes available in Settings for users who choose them).
- `ui/theme/AppearancePrefs.kt`: Change the default value to `ACCENT = StringPref("accent_color", DEFAULT_ACCENT)` instead of `"material_you"` **(keeping the `"accent_color"` key unchanged)**.
- `setup/SetupUiState.kt`: Change `var accent by mutableStateOf("default")` instead of `"material_you"`.
- `ui/theme/FluxGetThemeResolver.kt`:
  - Update `ON_DARK = Color(0xFFF1F2F7)`, `ON_DARK_MEDIUM = Color(0xFF9CA1B3)`, `ON_LIGHT = Color(0xFF161821)`, `ON_LIGHT_MEDIUM = Color(0xFF5B6072)`.
  - Add these semantic fields to `FluxGetResolvedTheme` (and expose them via `FluxGetColors` / `LocalFluxGetColors`):
    - `accentStroke: Color` (`#6366F1`)
    - `liveEmerald: Color` (`#34D399` dark / `#059669` light)
    - `capsuleBackground: Color` (`#222533` alpha `0.90f` dark / `#E9EBF2` alpha `0.92f` light)
    - `capsuleBorder: Color` (`#333748` alpha `0.90f` dark / `#DADDE8` alpha `0.95f` light)
    - `capsuleAmbientGlow: Color` (`#4F46E5` alpha `0.24f` dark / `0.16f` light)
    - `onPrimaryFixed: Color` (`#F8FAFC`)
  - Note: For users on `"default"`, `buttonBackground = #4F46E5` and `buttonTextColor = #F8FAFC` in **both** light and dark modes (do not fall back to gray `darkButton`).
- `ui/theme/FluxGetDesignTokens.kt`: Verify `FluxGetContrastInk`, `FluxGetRadius`, `FluxGetTypography`, `FluxGetMotion` (`layoutSpring`, `tactileSpring`, `fastEaseOut`, `fluxGetPressScale`).

---

## 3. Unified Floating Capsule Specification (`FluxGetFloatingCapsule`)

Build every floating bar in the app as a **unified translucent floating capsule** matching the approved browser bottom dock style: soft translucent surface (no blur over scrolling lists), crisp `1.dp` border, subtle bottom Indigo ambient halo, and zero heavy black drop shadows.

### Shared Component Anatomy (Create in `ui/FluxGetUiComponents.kt`)
```kotlin
@Composable
fun FluxGetFloatingCapsule(
    modifier: Modifier = Modifier,
    glowColor: Color = LocalFluxGetColors.current.capsuleAmbientGlow,
    backgroundColor: Color = LocalFluxGetColors.current.capsuleBackground,
    borderColor: Color = LocalFluxGetColors.current.capsuleBorder,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    content: @Composable RowScope.() -> Unit
)
```
- **Shape:** `CircleShape` (full pill rounding).
- **Surface:** Soft translucent fill with no blur over scrolling lists:
  - Light: `#E9EBF2` at `alpha = 0.92f`
  - Dark: `#222533` at `alpha = 0.90f`
- **Hairline Border:** `BorderStroke(1.dp, borderColor)` (optional subtle top highlight `Brush.verticalGradient` from white `0.06f` to transparent — no loud color gradients).
- **Ambient Floating Halo:** Draw via `Modifier.drawBehind` using `drawRoundRect` / soft `Brush.radialGradient` underneath the capsule tinted with `glowColor` (GPU-only; never apply `RenderEffect` blur over `LazyColumn`), paired with `shadow(elevation = 10.dp, shape = CircleShape, ambientColor = primary.copy(0.18f), spotColor = primary.copy(0.22f))`.
- **Touch Feedback:** Every internal button uses `Modifier.fluxGetPressScale()` (`0.97f` over `80ms`) and a minimum `48.dp` touch target.

### The 6 Bars That **Must** Use `FluxGetFloatingCapsule`
1. **Browser Bottom Dock** (`browser/AddressBarComposables.kt`) — 4 buttons (`Home`, `New tab`, `Tabs [N]`, `Menu`) with sliding active indicator via `animateDpAsState(layoutSpring())`.
2. **Browser Split Top Address Bar** (`browser/AddressBarComposables.kt`) — address capsule + detached circular Downloads button with `#4F46E5` count badge.
3. **Top `Queue | Library` Switch** (`downloads/DownloadsScreen.kt` → `SectionSwitch`) — centered alone at the top, with sliding `#4F46E5` active pill and `#F8FAFC` text.
4. **Compact Centered Downloads Floating Dock** (`downloads/DownloadsScreen.kt` → `FloatingDownloadsDock`) — **icons only, NOT full-width** (`Globe | wider #4F46E5 + | Gear`).
5. **Multi-Select Action Bar** (`downloads/DownloadsScreen.kt` → `SelectionActionBar`) — swaps with `FloatingDownloadsDock` via `AnimatedContent`.
6. **Tabs Quick Action Toolbar** (`Back`, `Forward`, `Reload`, `Bookmark`, `Share`).

---

## 4. Unified Icon System

- Standardize on **one icon family across every screen, card, dialog, and bar**: **`Icons.Rounded.*` / `Icons.Outlined.*`** from `material-icons-extended` with consistent rounded line weight matching the browser bottom bar icons (`Home`, `+`, `Tabs`, `Menu`).
- **Standard Sizes:** `22.dp` inside floating capsules, `20.dp` inside rows and secondary buttons, `18.dp` inside small badges.
- **Forbidden:** Mixing chunky filled icons with thin outlined icons in the same bar or card.
- **Accessibility:** Provide localized `contentDescription` (`values/strings.xml` + `values-ar/strings.xml`) on **every** icon button (especially the icon-only `FloatingDownloadsDock`).

---

## 5. Motion Choreography

| Element | Compose Implementation | Parameters |
| :--- | :--- | :--- |
| **`Pulse Card 2.0` (`SpeedGraph` + `LIVE` dot)** | `animateFloatAsState` for curve points + `rememberInfiniteTransition` **only** when `transferring == true` to pulse the `liveEmerald` dot + `AnimatedVisibility` for collapse/expand | `layoutSpring()`, pulse `900ms` alpha `0.55f ↔ 1.0f` |
| **Queue & `ItemSheet` Progress Bar** | `4.dp` track colored `accentStroke (#6366F1)` with a solid `8.dp` terminal dot at actual `progress` | `animateFloatAsState(fastEaseOut(220))` |
| **`Queue | Library` Switch** | Sliding `#4F46E5` capsule + `liveEmerald` dot when transfers are active | `animateDpAsState(layoutSpring())` |
| **Dock ↔ Selection Bar Swap** | `AnimatedContent` (subtle vertical slide + fade + scale) | `fastEaseOut(180)` |
| **Press Feedback** | `Modifier.fluxGetPressScale(interactionSource)` on cards, buttons, pills | `0.97f`, `80ms` |
| **Live Numerals** | `TextStyle.tabular()` (`fontFeatureSettings = "tnum"`) | Mandatory on speed, percentage, counters, size, ETA |

---

## 6. Screen-by-Screen & Dialog Specifications (Mapped to Real Repo Files)

### 6.1 `Downloads — Queue` (`downloads/DownloadsScreen.kt`, `downloads/DownloadsQueue.kt`)

Mandatory top-to-bottom vertical order:
1. **Top Bar:**
   - **Remove** the `Downloads` title.
   - **Remove** the top search icon and top settings icon.
   - **Keep** **`Queue · N | Library`** (`SectionSwitch`) **alone, horizontally centered at the top** inside `FluxGetFloatingCapsule`.
2. **`PulseCard` (Pulse Card 2.0):**
   - Top row: `liveEmerald` (`#34D399` / `#059669`) dot + `LIVE` label (or neutral `IDLE` when stopped) on the start; `freeBytes` badge (`64 GB free`) + collapse chevron on the end.
   - Main row: Large `.tabular()` live speed (`24.6 MB/s`) on the start; `Peak` readout + compact circular `Pause All / Resume All` button (`48.dp` touch target) on the end (removing the oversized bottom button row).
   - `SpeedGraph`: Smooth `accentStroke (#6366F1)` line with subtle fade-to-transparent fill underneath.
   - Bottom 3-column strip separated by `1.dp` vertical hairlines: `active / queued | Remaining (Left) | ETA`.
   - Collapsed state: Single compact line (`dot + speed + active count + pause/resume + chevron`).
3. **Search & Sort Bar (Directly Below `PulseCard`, Above Cards):**
   - Single row: capsule search input (`Search queue...`) with `Modifier.weight(1f)` + adjacent `Sort` button (`48.dp` rounded square/capsule).
   - **Forbidden:** Any second search box or search icon anywhere on this screen.
4. **Queue Cards List (`LazyColumn` with `key = { it.id }`):**
   - Each card uses `cardBackground`, `1.dp divider` border, `FluxGetRadius.Large`:
   - Rounded line file-type icon (`MP4`, `ZIP`, `PDF`, etc.) inside a `surfaceVariant` rounded container (no cluttered thumbnails in Queue).
   - Filename + circular `Pause/Resume` button (`48.dp` touch target).
   - Single `.tabular()` metadata line (`72%` emphasized + `715 MB · 1m left · 12.4 MB/s` muted).
   - `4.dp` progress bar in `#6366F1` with a solid dot at the current progress tip.
5. **Bottom Floating Dock (`FloatingDownloadsDock`):**
   - **Compact, horizontally centered** `FluxGetFloatingCapsule` (do NOT stretch full width!).
   - **Icons only — ZERO text labels**, in this order:
     1. **Browser** — globe icon (`Icons.Rounded.Language`, `contentDescription = R.string.downloads_dock_browser`).
     2. **Add download** — **wider** `#4F46E5` capsule button with `#F8FAFC` **`+`** icon (`contentDescription = R.string.downloads_dock_add`).
     3. **Settings** — gear icon (`Icons.Outlined.Settings`, `contentDescription = R.string.settings_title`).
   - *(RTL note: logical `Start → Center → End` order mirrors naturally in Arabic or stays consistent per navigation preference.)*

---

### 6.2 `Downloads — Library` (`downloads/DownloadsScreen.kt`, `downloads/DownloadsLibrary.kt`)

1. **Top Bar:** Same centered **`Queue | Library`** `FluxGetFloatingCapsule` alone (no title, no top action icons).
2. **Search & Sort Bar:** **ONE** search input (`Search files...`) + adjacent `Sort` button **above the filter chips and file list** — no duplicate search anywhere.
3. **Category Filter Chips (`LazyRow`):** `All` (active `#4F46E5` with `#F8FAFC` text) · `Video` · `Audio` · `Docs` · `Archives`.
4. **Completed File Cards:** Smart image/video preview with rounded line icon fallback, filename, real metadata row (actual extension like `PDF` / `MP4` / `ZIP` · size · date), and `More` button (`Icons.Rounded.MoreVert` / `MoreHoriz`). **NO permanent checkmark** because every item in `Library` is already completed (show selection checkbox only during multi-select mode).
5. **Bottom Floating Dock:** Same compact icon-only `FloatingDownloadsDock` (`Globe | wider #4F46E5 + | Gear`).

---

### 6.3 `Download Item Sheet` (`downloads/DownloadItemSheet.kt`)

- Circular top actions (`Back`, `Share`, `More`) using unified rounded line icons.
- Clean `16:9` preview with quality badge, followed by status badge (`Downloading` in subtle `#4F46E5` tint with crisp text) + host domain + filename.
- **3-column spec strip with `1.dp` vertical hairlines:** `Size | Speed | Remaining` (`.tabular()`).
- `Live progress` card with `#6366F1` progress bar and terminal dot.
- 4 quick-action buttons row: `Pause` (`#6366F1`) · `Copy link` (**neutral `onSurface`**) · `Open folder` (**neutral `onSurface`**) · `Delete` (**semantic `error` `#F0645A` / `#DC2626`**).
- Collapsible `More options` section.
- Fixed bottom bar: `Share` (`1.dp` border) + **`Open`** (`#4F46E5` with `#F8FAFC` text).

---

### 6.4 Add Download, Torrent, Media Capture & Utility Dialogs

| Card / Dialog | Repo Files | Core Elements |
| :--- | :--- | :--- |
| **Add Download — Empty** | `downloads/DownloadManualDialog.kt`, `DownloadManualDialogCompact.kt` | Empty URL field + paste-from-clipboard button + format badges (`HTTP`, `HLS / M3U8`, `Magnet`, `.torrent`) + local `.torrent` picker option + `Cancel` and `Continue` (activates in `#4F46E5` when input is non-empty) |
| **Add Download — Direct Link** | `downloads/DownloadRequestDialog.kt`, `DownloadRequestDialogCompact.kt` | URL preview, editable filename + size & link type, destination folder picker, connection-count slider (`#6366F1`), start-immediately switch, and **`Download`** button (`#4F46E5`) |
| **Add Download — Torrent / Magnet** | `downloads/torrent/TorrentFilesDialog.kt`, `TorrentPreviewDialog.kt` | `MAGNET` badge (`#4F46E5`), total size & `seeds/peers`, selectable file list with `#4F46E5` checkboxes, folder picker, and **`Start torrent`** button (`#4F46E5`) |
| **Media Capture** | `mediacapture/MediaCaptureDialog.kt`, `MediaCapturePanels.kt`, `MediaCaptureRow.kt` | Detected video preview + quality-count badge + selectable quality list with `#4F46E5` radio buttons & estimated size + folder picker + **`Download`** button (`#4F46E5`) |
| **Sort / Rename / Conflict / Retry** | `downloads/DownloadsMenus.kt`, `DownloadRenameDialog.kt`, `DownloadConflictDialog.kt`, `DownloadUpdateLinkDialog.kt`, `DownloadPropertiesDialog.kt` | Sort & filter sheet (date/size/name/status + asc/desc), rounded-field rename dialog, name-conflict prompt (`Replace / Keep both / Cancel`), and error state card with `Retry` (`#4F46E5`) and `Update link` |

> **Shared rules for all sheets & dialogs above:** `FluxGetRadius.Sheet (24.dp)` corners, `cardBackground` fill, `surfaceVariant` inputs, `1.dp divider` borders, `#4F46E5` primary CTA with `#F8FAFC` text, switches with zero chevrons, and unified rounded line icons.

---

### 6.5 Browser (`Home / New Tab`, `Active Browsing`, `Tabs & Quick Menu`)
- **Files:** `browser/home/FluxGetHome.kt`, `HomeSections.kt`, `HomeTileGrid.kt`, `HomeWidgets.kt`, `browser/AddressBarComposables.kt`, `browser/menu/MenuComposables.kt`, `MainMenuDelegate.kt`, `browser/toolbar/ToolbarCustomization.kt`.
- **Home:** `FluxGet•` wordmark, live `Active queue` card (`72%` `#6366F1` ring + `Open queue →` `#4F46E5` button), search capsule, circular shortcuts with `#6366F1` active ring, and bottom `FluxGetFloatingCapsule` with 4 items (`Home`, `New tab`, `Tabs [N]`, `Menu`).
- **Active Browsing:** Split top `FluxGetFloatingCapsule` address bar with a `2.dp` `#6366F1` page-load bar docked flush to its bottom edge (**no duplicate second progress line!**), detached circular Downloads button with `#4F46E5` badge, floating `#4F46E5` `Media Capture` (`↓ 4K`) pill **cleanly aligned above the bottom capsule without overlapping important page controls**, and the canonical bottom `FluxGetFloatingCapsule`.
- **Tabs & Quick Menu:** 2×2 tab grid with `#6366F1` active border and `#4F46E5` label/badge, `FluxGetFloatingCapsule` quick toolbar (5 rounded line icons), and clean quick menu (`Desktop site` uses a plain switch with no chevron).

---

### 6.6 Main Settings Screen (`settings/main/MainSettingsScreen.kt` & `MainSettingsPane.kt`)

- Grouped `24.dp` cards (`APPEARANCE`, `BROWSER`, `DOWNLOADS`, `NOTIFICATIONS`, `ABOUT`) with `1.dp divider` borders and thin internal hairlines.
- All toggles use `ui/FluxGetSwitch.kt` tinted `#4F46E5` when active with **zero chevrons beside any toggle**.
- `Accent color` row displays a `#4F46E5` swatch with the new default theme name while keeping `Material You` and all other accents selectable.

---

## 7. Implementation Order (6 Sequential Stages) & Verification Checklist

1. **Stage 1 — Palette, Default Theme & Core Capsule:**
   - Update `AccentPalettes.kt`, `AppearancePrefs.kt`, `SetupUiState.kt`, `FluxGetThemeResolver.kt`, `FluxGetDesignTokens.kt`.
   - Create `FluxGetFloatingCapsule` inside `ui/FluxGetUiComponents.kt` matching the browser bottom dock reference.
   - Update `MOBILE-DESIGN.md` with the new rules.
2. **Stage 2 — `Downloads — Queue` & `Library`:**
   - Remove the `Downloads` title and top search/settings icons; center `SectionSwitch` inside `FluxGetFloatingCapsule`.
   - Upgrade `PulseCard` (Pulse Card 2.0) with `liveEmerald` dot, `#6366F1` `SpeedGraph`, `Peak` + compact `Pause All`, and 3-column stat strip.
   - Add one Search + Sort row (below `PulseCard` in `Queue`, above files in `Library`).
   - Convert `FloatingDownloadsDock` into the compact icon-only `FluxGetFloatingCapsule` (`Globe | wider #4F46E5 + | Gear`) with `contentDescription`.
   - Remove permanent checkmarks from `Library` cards (keep `liveEmerald` strictly for the active `LIVE` indicator).
3. **Stage 3 — `DownloadItemSheet`, Add/Torrent/Media Capture & Dialogs:**
   - Standardize rounded line icons and button semantics (neutral `Copy link`/`Open folder`, semantic red `Delete`, `#4F46E5` `Open`).
   - Update `DownloadManualDialog`, `DownloadRequestDialog`, `TorrentFilesDialog`, `TorrentPreviewDialog`, `MediaCaptureDialog`, `DownloadsMenus`, `Rename/Conflict/UpdateLink/Properties`.
4. **Stage 4 — Browser (`Home`, `Active Browsing`, `Tabs & Quick Menu`):**
   - Apply `FluxGetFloatingCapsule` to the split address bar, bottom dock, and tabs quick toolbar.
   - Cleanly position the `Media Capture` (`↓ 4K`) pill and eliminate any duplicate page-load line.
5. **Stage 5 — Settings (`MainSettingsScreen` & sub-screens):**
   - Standardize `24.dp` cards, `#4F46E5` switches without chevrons, and unified rounded line icons.
6. **Stage 6 — Final Audit (using `draftbit/mobile-taste-skill`):**
   - Run `./.agents/skills/mobile-taste-fluxget-android/check_fluxget_tells.sh`.
   - Confirm:
     - Zero new `Color(0xFF...)` literals outside `ui/theme/`.
     - Zero text labels inside `FloatingDownloadsDock`, and every icon has a localized `contentDescription`.
     - Zero duplicate search inputs or buttons on `Queue` and `Library`.
     - Zero permanent checkmarks on `Library` cards.
     - Zero edits to `SharedPreferences` keys, `adblock`, `yt-dlp`, or `.backups/`.
     - 100% key parity for all new strings across `values/strings.xml` and `values-ar/strings.xml`.

---

### Approval Before Starting
- This plan is now completely in English and ready for direct handoff to any coding model with `android_repo/`. Would you like to start **Stage 1 (Flux Indigo palette + `FluxGetFloatingCapsule`)** now?
