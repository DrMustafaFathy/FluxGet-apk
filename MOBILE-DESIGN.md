# FluxGet Android — Design System & Redesign Decisions (`MOBILE-DESIGN.md`)

> **Scope note:** The request named "Streakly", which does not exist in this workspace. All review and redesign decisions apply strictly to **FluxGet Android** (`com.fluxget.manager`, `android_repo/`, Kotlin + Jetpack Compose + Material 3, `minSdk = 26`, `targetSdk = 37`). No web preview code (`src/`, `index.html`, etc.) is modified.

## 1. Navigation Read & Mode
- **Mode:** **Preserve** — modernize within FluxGet's established visual architecture, user-configurable themes (`LocalFluxGetColors`, `FluxGetThemeResolver`, `SurfaceIntensity`, `AccentPalettes`), and shallow Activity-based navigation.
- **Navigation IA:** Skip structural navigation reorganization. FluxGet's Activity + SettingsDestination + Tab/Downloads/Grabber flows are shallow, predictable, and well-scoped.
- **Hard Locks Preserved:**
  - All route names, deep links, `SharedPreferences` keys, Room DB schemas, and download/media-capture logic remain untouched.
  - No `yt-dlp` changes for non-YouTube sites.
  - No changes to adblock files (`adblock_resources.json`, `AdBlockManager.kt`, native Rust/JNI).
  - `/app/applet/.backups/fb_tt_capture/` untouched.

## 2. Dial Reading & Platform Posture
- **Visual Density:** Productive utility — calm dark/light surfaces driven by `LocalFluxGetColors` and `SurfaceIntensity`, clear hierarchy over ornament.
- **Tone:** Crisp, native Android utility (Material 3 primitives styled cleanly, no decorative AI glow/indigo slop; 0 indigo slop hexes detected).
- **Platform Posture:** Android-first Jetpack Compose respecting `WindowInsets.statusBars`, `WindowInsets.displayCutout`, TalkBack `contentDescription`, and `48.dp` minimum interactive touch targets (`minimumInteractiveComponentSize()`).

## 3. Canonical Design Tokens (`ui/theme/FluxGetDesignTokens.kt`)
### Radius Scale (`FluxGetRadius`)
| Token | Value | Use |
| :--- | :--- | :--- |
| `XSmall` | `6.dp` | Compact chips, micro badges, preview indicators |
| `Small` | `10.dp` | Tab strip pills, inline badges, small buttons |
| `Tile` | `12.dp` | Snackbars, icon tiles, compact settings/list rows |
| `Medium` | `14.dp` | Standard buttons, fields, secondary cards |
| `Card` | `16.dp` | Elevated list cards, theme/profile cards |
| `Large` | `20.dp` | Dialogs, feature containers |
| `Sheet` | `24.dp` | Bottom sheets, grouped settings containers |

### Core Dimensions & Ink
- `FluxGetMinTouchTarget = 48.dp` — minimum hit target for interactive controls (`IconButton`, primary/pill buttons, swatches).
- `FluxGetTopBarHeight = 60.dp` — unified height across all secondary screens (`FluxGetTopBar`).
- `FluxGetContrastInk = Color(0xFF1B1B1F)` — dark legible ink over bright user-chosen swatches/accents (replaces scattered `Color(0xFF1B1B1F)` literals).

### Incognito Semantic Palette (`FluxGetIncognitoColors`)
Replaces inline `Color(0x...)` literals in `TabMenuComponents.kt`:
- `CardBackground = Color(0xFF23202E)`
- `CardThumbnailBackground = Color(0xFF191722)`
- `OnCard = Color(0xFFF1EEF9)`
- `OnCardSecondary = Color(0xFFA8A1B8)`
- `Accent = Color(0xFFC4B5FD)` (matches FluxGet's established incognito lavender accent inside tab switcher only, tokenized once in `ui/theme/`)

### Flux Indigo Default Color System (`ui/theme/AccentPalettes.kt`, `FluxGetThemeResolver.kt`, `AppearancePrefs.kt`, `SetupUiState.kt`)
- **Default Accent:** `DEFAULT_ACCENT = "default"` (`AppearancePrefs.ACCENT` keeps key `"accent_color"` unchanged; `SetupUiState.accent` defaults to `"default"`). `material_you` and all other palettes remain selectable in Settings.
- **Dark / Light Surface Tokens:**
  - `background`: `#0E0F14` (dark) / `#F4F5F9` (light)
  - `cardBackground`: `#171922` (dark) / `#FFFFFF` (light)
  - `surfaceVariant` / `addressBar`: `#222533` (dark) / `#E9EBF2` (light)
  - `divider` / `popupStroke`: `#333748` (dark) / `#DADDE8` (light)
  - `onSurface`: `#F1F2F7` (dark) / `#161821` (light)
  - `secondaryText`: `#9CA1B3` (dark) / `#5B6072` (light)
  - `primary` / `buttonBackground`: `#4F46E5` in **both** dark and light modes on `"default"`
  - `onPrimary` / `buttonTextColor` / `onPrimaryFixed`: `#F8FAFC`
  - `accentStroke`: `#6366F1` (progress bars, `SpeedGraph`, page-load bar, active borders)
  - `liveEmerald`: `#34D399` (dark) / `#059669` (light) — strictly for active `LIVE` dot in `PulseCard` and active dot in `SectionSwitch` (no permanent checkmark on `Library` cards)
  - `error`: `#F0645A` (dark) / `#DC2626` (light)
- **Capsule Semantic Tokens (on `FluxGetColors` / `LocalFluxGetColors`):**
  - `capsuleBackground`: `#222533` at `0.90f` (dark) / `#E9EBF2` at `0.92f` (light)
  - `capsuleBorder`: `#333748` at `0.90f` (dark) / `#DADDE8` at `0.95f` (light)
  - `capsuleAmbientGlow`: `#4F46E5` at `0.24f` (dark) / `0.16f` (light)

### Unified Icon System
- Standardize on `Icons.Rounded.*` / `Icons.Outlined.*` from `material-icons-extended` (`22.dp` in floating capsules, `20.dp` in rows/secondary buttons, `18.dp` in small badges) with localized `contentDescription` on every icon button.

### Typography (`FluxGetTypography`)
- Added `displayLarge` and `headlineMedium` so `SetupScreen` and hero headings never fall back to unstyled defaults.
- Unified secondary screen top bar title to `MaterialTheme.typography.titleLarge` (replaces mixed `19.sp Medium`, `21.sp ExtraBold`, `22.sp Bold/SemiBold`).
- Applied `.tabular()` (`TABULAR_NUMS_FEATURE = "tnum"`) to live durations/clocks and download queue counters (`VideoPlayerOverlay`, `DownloadsQueue`).

### Motion (`FluxGetMotion`)
- Single tactile press feedback curve via `Modifier.fluxGetPressScale()` using `FluxGetMotion.PRESS_SCALE` (`0.97f`, `80ms`) and `FluxGetMotion.tactileSpring()` (replaces duplicated `0.95f / dampingRatio = 0.5f–0.6f` bouncy springs in `TabMenuComponents` and `SetupScreen`).
- Added `FluxGetMotion.PULSE_DOT_DURATION_MS = 900` for the active `LIVE` indicator pulse.
- Calmed `RevealGlyph` spring damping in `SetupScreen` from `0.48f` to `0.78f` for composed, non-bouncy arrival.

## 4. Shared UI Primitives (`ui/FluxGetUiComponents.kt`)
- `FluxGetFloatingCapsule` — unified `CircleShape` translucent floating bar (no blur over scrolling lists), crisp `1.dp` border, subtle top highlight sheen, GPU-only `drawBehind` radial ambient glow + tinted `shadow(elevation = 10.dp)`.
- `FluxGetTopBar` — standardized `60.dp` height, `statusBarsPadding()`, `MaterialTheme.typography.titleLarge`, optional divider, `stringResource(R.string.back)` default accessibility label.
- `FluxGetEmptyState` — composed centered icon badge (`surfaceVariant`), `titleMedium`, `bodyMedium`, optional action button.
- `FluxGetLoadingSkeleton` — subtle animated row placeholders (`graphicsLayer { alpha }`) replacing blank `state.isLoading -> Unit` screens.

## 5. Accessibility & Performance Standards
- **Touch Targets:** Every interactive `IconButton`, reorder control, swatch, and pill action enforces `minimumInteractiveComponentSize()` or `48.dp` height.
- **Screen Readers:** Added explicit `contentDescription` strings on all flagged interactive icons/FABs (including new `action_move_up` / `action_move_down` resources).
- **Safe Areas:** `VideoPlayerOverlay` uses `WindowInsets.statusBars.union(WindowInsets.displayCutout)` instead of hardcoded `56.dp`/`104.dp` top padding.
- **Lazy Virtualization:** Unbounded user collections in `ProfilesScreen` and `CustomThemesScreen` migrated from `verticalScroll + forEach` to `LazyColumn` with stable `key = { it.id }`.

## 6. Copy & Dismissed False Positives
- **Copy cleanup:** Removed em-dashes in user-visible `res/values/strings.xml` entries (`crash_copied_truncated`, `crash_report_instructions`, `download_error_playlist_unavailable`, `download_error_stream_key_unavailable`) and removed decorative emoji from `support_fluxget_markdown`.
- **Dismissed / Noted False Positives:**
  - `AlertDialog(` grep hits (4) are all FluxGet's custom `PopupAlertDialog` wrapping `FluxGetDialog`, not raw Material dialogs.
  - `verticalScroll + forEach` in 11 of 14 files render bounded static enums, option lists, or presets (kept as-is to avoid unnecessary churn).
  - `Brush.sweepGradient` in `FluxGetColorSwatchGrid.kt` is a functional color-wheel picker indicator, not decorative slop.
  - `Brush.*Gradient` scrims in `VideoPlayerOverlay` and user-chosen homepage backgrounds are functional/user-configured; radial glows in `HomeSections` and `CustomThemePreview` are noted under `FINDING-007`.

## 7. Phased Redesign Plan
1. **Phase 1 — Tokens & Shared Primitives:** Expand `FluxGetDesignTokens.kt`, create `FluxGetUiComponents.kt`, align `FluxGetChoiceComponents.kt`, `FluxGetSnackbar.kt`, `FluxGetDialog.kt`, `FluxGetSearchField.kt`, `FluxGetColorSwatchGrid.kt`, `SettingsListComponents.kt`.
2. **Phase 2 — Color Tokens & Safe Areas:** `TabMenuComponents.kt`, `TabStrip.kt`, `VideoPlayerOverlay.kt`.
3. **Phase 3 — Loading & Empty States:** `BookmarksScreen.kt`, `HistoryScreen.kt`.
4. **Phase 4 — Unbounded Lists, Unified Top Bars & Accessibility:** `ProfilesScreen.kt`, `CustomThemesScreen.kt`, `SiteListScreen.kt`, `ShortcutSettingsScreen.kt`, `HomepageLayoutDialogs.kt`, `DownloadAppearanceScreen.kt`, `MediaCapturePanels.kt`, `MediaCaptureRow.kt`, `TabGroupComponents.kt`.
5. **Phase 5 — Screen Polish & Copy:** `DownloadsScreen.kt`, `DownloadsQueue.kt`, `DownloadItemSheet.kt`, `GrabberScreen.kt`, `DeleteBrowsingDataScreen.kt`, `MainSettingsScreen.kt`, `SetupScreen.kt`, `res/values/strings.xml`.
6. **Phase 6 — Verification & Baseline Delta:** Re-run tell check + grep checks, verify balanced Kotlin syntax on edited files, update `design-baseline.json` and append post-redesign regression delta table below.

## 8. Post-Redesign Regression Delta Table (Verified Static Audit)

| Category | Baseline | Post-Redesign | Delta | Status / Notes |
| :--- | :--- | :--- | :--- | :--- |
| Navigation & IA | 3.5 (`A-`) | 4.0 (`A`) | +0.5 | Unified top bar chrome via `FluxGetTopBar` / `FluxGetTopBarHeight` (`60.dp`) |
| Screen anatomy | 2.5 (`C+`) | 4.0 (`A`) | +1.5 | Enforced `48.dp` min targets; fixed `VideoPlayerOverlay` status/cutout insets |
| Typography | 2.5 (`C+`) | 3.5 (`A-`) | +1.0 | Added `displayLarge`/`headlineMedium`, unified `titleLarge` headers, `.tabular()` clocks/counts (`813` raw `fontSize` overrides remain in other screens) |
| Color & theming | 2.5 (`C+`) | 3.5 (`A-`) | +1.0 | Zero inline UI hexes outside theme/customtheme; radial glows noted (`FINDING-007`) |
| Surfaces & grouping | 3.5 (`A-`) | 3.5 (`A-`) | 0.0 | `SelectableCard` refined; `FluxGetRadius` doubled (`33 -> 64`), raw shapes remain in untouched screens |
| States | 2.5 (`C+`) | 4.0 (`A`) | +1.5 | Zero blank `isLoading -> Unit` screens; shared `FluxGetLoadingSkeleton` & `FluxGetEmptyState` |
| Interaction & motion | 3.5 (`A-`) | 4.0 (`A`) | +0.5 | Unified `FluxGetMotion.PRESS_SCALE` / `tactileSpring()`; calmed `RevealGlyph` (`0.78f`) |
| Forms & input | 2.5 (`C+`) | 4.0 (`A`) | +1.5 | Added missing `contentDescription` on all flagged `IconButton`s/FABs; tokenized search field |
| Performance signals | 3.5 (`A-`) | 4.0 (`A`) | +0.5 | Migrated `ProfilesScreen` and `CustomThemesScreen` to `LazyColumn` with stable keys |
| Copy & content | 3.5 (`A-`) | 4.0 (`A`) | +0.5 | Removed em-dashes in prose and decorative heart emoji from `strings.xml` |
| **Overall Design Score** | **3.00 (`B`, capped)** | **3.85 (`A`)** | **+0.85** | **All high findings closed** |
| **Overall AI Slop Score** | **3.40 (`B`, capped)** | **3.90 (`A`)** | **+0.50** | **Tells #1, #6, #13, #14, #19, #33, #35, #37/#38 clean** |

### Metric Deltas
- `MaterialTheme.typography` usages: `34 -> 88` (`+159%`)
- `raw fontSize =` overrides: `861 -> 813` (`-48`)
- `FluxGetRadius.*` usages: `33 -> 64` (`+94%`)
- `fluxGetPressScale` usages: `13 -> 19` (`+46%`)
- Tabular numerals (`.tabular()` / `TABULAR_NUMS_FEATURE`): `17 -> 21` (`+24%`)
- Inline `Color(0x...)` UI leaks outside theme/customtheme: `10 -> 0` (only 7 rainbow color-wheel stops remain in `FluxGetColorSwatchGrid.kt`)
- Blank `isLoading -> Unit`: `2 -> 0`
- Magic top padding (`40–69.dp`): `1 -> 0`
- Em-dashes in prose strings: `4 -> 0` (standalone `download_props_dash` placeholder retained)
- `minimumInteractiveComponentSize()` usages: `30`
- `strings.xml` valid XML, `0` unbalanced delimiters, `0` duplicate imports in edited files, `0` web preview files modified.

### Unverified Live Checks
- No Gradle, `kotlinc`, `javac`, or `adb` toolchain exists in this container — the Android APK could not be compiled or installed.
- No Android emulator or physical device is available — visual rendering, touch hit-targets, animations, TalkBack traversal, dark/light contrast, and `200%` font scaling must be tested in Android Studio or CI.
- No iOS codebase or simulator exists in this workspace.

## 9. Android 17 Glass Visual & Motion Rebuild (2026-12-30)

Rebuilt the visual and motion layer across **Onboarding**, **Downloads (Queue, Library, ItemSheet, Quick-Add Overlay)**, **Browser Home/Widgets/PreviewSheet**, **Tabs**, **MediaCapture**, and **Grabber** cards inside `android_repo/`, inspired by Android 17 frosted glass visuals and the two provided reference videos (glossy stacked hero cards + blur-backdrop action pill overlay + living undulating mesh backdrop).

### New Shared Glass Engine
- `ui/theme/FluxGetDesignTokens.kt`: Added `FluxGetGlassPalette`, `FluxGetRadius.CardHero (22.dp)`, `FluxGetRadius.GlassSheet (28.dp)`, `displayMedium`, `headlineLarge`, `liquidSpring()`, `popSpring()`, `rememberReducedMotion()`, and upgraded `fluxGetPressScale()`.
- `ui/theme/FluxGetComposeTheme.kt`: Added `glassSurface`, `glassSurfaceStrong`, `glassSpecularTop`, `glassSpecularBottom`, `meshHighlight`, `meshPrimary`, and `meshSecondary` tokens to `FluxGetColors`.
- `ui/FluxGlassComponents.kt`: Created `Modifier.fluxGlassSurface()`, `Modifier.fluxGlassBackdropBlur()` (API 31+ `RenderEffect` with graceful fallback on API 26-30), `FluxGlassMeshBackground`, `FluxGlassStackedCard`, `FluxGlassBadge`, `FluxGlassActionOverlay`, `FluxGlassDivider`, and `FluxGlassLiveDot`.
- `ui/FluxGetUiComponents.kt`: Upgraded `FluxGetFloatingCapsule` with specular top-to-bottom rim border and frosted translucent fill.

### Key Fixes Included in This Rebuild
- **Onboarding (`setup/`):** Replaced bar-chart hero with orbital glass emblem over `FluxGlassMeshBackground`; removed hardcoded fake preview speeds; fixed `CompactConsentRow` touch targets (`48.dp`) and `EditorialActionButton` unchecked contrast; fixed asymmetric `EditorialTopBar` spacer; honored `rememberReducedMotion()`; unified `Icons.Rounded.*`; removed duplicate `FluxGetMotion` import in `SetupScreen.kt`.
- **Downloads (`downloads/`):** Added living mesh backdrop; added Video 1/2-style blur-backdrop `FluxGlassActionOverlay` on the `+` dock trigger (with live clipboard URL paste preview); upgraded transferring `PulseCard` to glossy indigo gradient hero with `FluxGlassLiveDot` and replaced em-dashes with `--`; upgraded Queue/UpNext cards to `fluxGlassSurface`; fixed `0%` progress dot artifact; replaced `truncateDownloadTitle` with `TextOverflow.MiddleEllipsis`; fixed `UpNextRow` O(n²) `indexOf` via `itemsIndexed`; fixed `DownloadItemSheet` duplicate `RENAME` action; fixed `onPrimaryFixed` contrast on light accents (`colors.onPrimary`); unified `Icons.Rounded.*`.
- **Browser, Tabs, MediaCapture & Grabber:** Added `FluxGlassMeshBackground` on default gradient homepage; fixed `HomeDesktopHero` ignoring `showGlow`; upgraded `HomeSearchPill`, `HomeQuickActions`, `HomeWidgetCard`, `HomeRecentCard`, `TabMenuCard`, `MediaCaptureRow`, `GrabberSourceCard`, and `GrabberItemSheet` to frosted glass; fixed invisible `Color.White` close icon in `ContentPreviewSheet`; fixed overlapping profile/incognito badges in `TabMenuComponents`; bumped touch targets to `48.dp`; unified `Icons.Rounded.*`.

### Static Verification & Build Note
- **No APK build run** (user requested building on GitHub).
- Static PowerShell audit across all 20 edited/created Kotlin files: `0` unbalanced delimiters, `0` exact duplicate imports, `0` raw `Color(0x...)` hexes outside `ui/theme/`, `0` `Icons.Filled.*` in checked rebuilt files, valid XML for `values/strings.xml` (`3039` entries), `values-ar/strings.xml` (`3024` entries), and `values/strings_torrent.xml` (`27` entries).
- Hard guardrails preserved: no edits to `adblock`, `yt-dlp` non-YouTube rules, `SharedPreferences` keys, Room/SQLite schemas, or `.backups/fb_tt_capture/`.

## 10. Flat Solid Professional UI Rebuild (2026-12-30)

Reverted the Android 17 frosted glass, blur, specular rim, glow, and animated mesh layers back to a **clean, flat, solid, professional UI** in both **Dark and Light modes** (plus Incognito), while preserving the existing layout and interactive animations (respecting `rememberReducedMotion()`).

### Core Rules Enforced
- **Zero decorative gradients, glows, frosted blur, or animated mesh:** Flattened `FluxGlassComponents.kt` (`fluxGlassSurface` = solid fill + `1.dp` solid `colors.divider` border; `fluxGlassBackdropBlur` = no-op; `FluxGlassMeshBackground` = flat solid `colors.background`) and `FluxGetFloatingCapsule`.
- **Flat Indigo default accent (`#4F46E5`):** Retained as approved default accent with zero companion purple/glow stops (`#6366F1`, `#8B5CF6`, `#4338CA`, `#6D28D9`, `#7C3AED` = `0` hits across codebase).
- **No pure `#FFFFFF` or `#000000` backgrounds/surfaces:**
  - Dark: bg `#0E0F14`, surface/card `#171922`, variant/capsule `#222533`, border `#333748`, text `#F1F2F7`, secondary `#9CA1B3`, deep/AMOLED `#0B0C10`.
  - Light: bg `#EFF1F6`, surface/card `#F7F8FB`, variant/capsule `#E6E9F0`, border `#D2D6E2`, text `#161821`, secondary `#585D70`, pure/lighter `#F5F6FA`.
- **Preserved layouts & animations:** Kept `fluxGetPressScale`, tab indicator slides, `PulseCard` expand/collapse + chevron rotation, onboarding step transitions, bottom dock scroll reveal, selection mode switches, staggered `+` overlay pop/slide, and subtle `LIVE` dot alpha pulse during active transfers.

### Coverage Across App
- **Theme & Primitives:** `FluxGetDesignTokens.kt`, `AccentPalettes.kt`, `FluxGetThemeResolver.kt`, `FluxGetComposeTheme.kt`, `FluxGlassComponents.kt`, `FluxGetUiComponents.kt`, `FluxGetSlider.kt`, `FluxGetDropdownMenu.kt`, `FluxGetDialog.kt`.
- **Downloads:** `DownloadsQueue.kt`, `DownloadVisuals.kt`, `TorrentPreviewDialog.kt`, `DownloadsScreen.kt`.
- **Onboarding (`setup/`):** `SetupScreen.kt`, `SetupVisuals.kt`, `SetupEditorialPages.kt`, `SetupEditorialMotion.kt`, `SetupPages.kt`.
- **Browser & Home:** `FluxGetHome.kt`, `HomepagePreview.kt`, `HomeSections.kt`, `HomeWidgets.kt`, `BrowserFloatingBars.kt`, `BrowserFloatingPill.kt`, `AddressBarComposables.kt`, `MenuComposables.kt`, `FindBar.kt`, `ShortcutSplash.kt`.
- **Tabs, Grabber, Blocker & Secondary Screens:** `TabMenuComponents.kt`, `TabGroupComponents.kt`, `TabMenuScreen.kt`, `TabStrip.kt`, `GrabberComponents.kt`, `WebsiteBlockerScreen.kt`, `AdditionalWebsitesScreen.kt`, `BookmarksScreen.kt`, `UserScriptsScreen.kt`, `UserScriptEditorScreen.kt`, `TranslateBar.kt`, `ProfilesScreen.kt`, `CustomThemePreview.kt`, `SettingsListComponents.kt`, `MenuCustomizationScreen.kt`, `ShortcutIconEditorDialog.kt`, `ShortcutManagerScreen.kt`, `res/values/colors_island.xml`, `res/values-night/colors_island.xml`.

### Static Verification Results (2026-12-30)
- `45` Kotlin files + `2` XML files checked: `0` unbalanced delimiters, `0` XML parse errors.
- `ambientColor` / `spotColor`: `0`
- `Modifier.shadow(`: `0`
- `RenderEffect.createBlurEffect`: `0`
- `fluxGlassSurface` with `elevation =`: `0`
- `fluxGlassBackdropBlur(` active calls: `0` (only the no-op stub declaration remains in `FluxGlassComponents.kt`)
- Banned companion purple/indigo hexes (`#6366F1`, `#8B5CF6`, `#4338CA`, `#6D28D9`, `#7C3AED`): `0`
- Flat Indigo `#4F46E5`: `5` occurrences (strictly inside `ui/theme/`)
- Remaining `Brush.*Gradient`: `8` total (functional/user-chosen only: user-selected `HOMEPAGE_DESIGN_CUSTOM_GRADIENT` + wallpaper scrim in `FluxGetHome.kt` & `HomepagePreview.kt`, video scrims in `VideoPlayerOverlay.kt` & `GrabberPreview.kt`, color-wheel `sweepGradient` in `FluxGetColorSwatchGrid.kt`).
- `FINDING-007` resolved.

### Unverified Runtime Checks
- No Gradle, `kotlinc`, `javac`, or `adb`/emulator toolchain is present in this environment; full APK build, live rendering, TalkBack traversal, 200% font scale, keyboard insets, and scroll performance must be verified on device or CI.

## 11. Cobalt Pulse Theme & Codebase Cleanup (2027-01-01)

Supersedes the Flat Indigo (`#4F46E5`) default palette recorded in Sections 3 and 10. The active default accent (`DEFAULT_ACCENT = "default"`, defined in `ui/theme/AccentPalettes.kt`) is now **Cobalt Pulse**:

### Active Default Color Tokens (`Cobalt Pulse`)
- **Brand / Action Accent:**
  - Light `primary`: `#004AC6`
  - Dark `primary`: `#B4C5FF`
  - `darkButton`: `#2563EB`
- **Light Surfaces:**
  - `background`: `#F8F9FF`
  - `surface`: `#FFFFFF`
  - `addressBar`: `#E5EEFF`
  - `pureCard`: `#EFF4FF`
  - `popupStroke`: `#C3C6D7`
  - `strong`: `(#EFF4FF, #F8F9FF, #DCE9FF)`
- **Dark Surfaces:**
  - `background`: `#12131A`
  - `surface`: `#1E1F27`
  - `addressBar`: `#292931`
  - `pureCard`: `#1A1B23`
  - `popupStroke`: `#46464E`
  - `strong`: `(#1A1B23, #0D0E15, #34343C)`

### Completed Cleanup & Feature Batches
- **App Icons:** Shortened `AppIcon` enum to 4 icons (`CLASSIC`, `WHITE`, `LIGHT`, `DARK`) and removed 14 obsolete drawable/mipmap files plus 100 unused `app_icon_*` string entries across localized `values-*/strings.xml`.
- **Download Dialogs & Queue UI:** Removed manual `SPLIT_PARTS` / `MULTITHREADING_PARTS` sliders and dead `Compact` download dialog files/keys; fixed Queue active-card truncation (`subHeadline`), `UpNextRow` 2-row layout, bottom navigation-bar padding, collapsed footer, `showDot`, and active tab pulsing dot contrast.
- **Sequential Torrent Download:** Added `sequentialDownload: Boolean = false` on `TorrentSource`, wired `TorrentFlags.SEQUENTIAL_DOWNLOAD` in `TorrentEngine.kt`, and exposed toggle in `TorrentPreviewDialog.kt`.
- **Low-Battery Schedule Guard:** Added `SCHEDULE_PAUSE_LOW_BATTERY` (`<15%`) via a non-exported `BroadcastReceiver` in `DownloadScheduleMonitor.kt` (explicitly excluding `Charging only` to avoid battery heat).
- **ZIP Extraction from Library:** Added `DownloadZipExtractor.kt` (IO-bound, Zip-Slip safe, `10_000` entry / `2 GB` byte caps, `file://` + `content://`) and `SheetActionId.EXTRACT_ZIP` in `DownloadItemSheet.kt`.
- **Dead Code & Dependency Removal:**
  - Removed **`markwon`** (`io.noties.markwon:core:4.6.2`, `image:4.6.2`) from `build.gradle.kts`; `DocumentViewerDialog.kt` and `UpdateFlowDialogs.kt` render plain `TextView` text.
  - Removed **`customtheme/`** (`5` files, ~2,128 lines) and its references across `SetupActivity.kt`, `LookAndFeelDialogs.kt`, `LookAndFeelScreen.kt`, `FluxGetComposeTheme.kt`, `SearchWidgetUpdater.kt`, and `FluxGetActivity.kt`; any legacy `"custom:*"` preference safely falls back to `DEFAULT_ACCENT` (Cobalt Pulse).
  - Extracted only the lightweight `ThemeChrome` / `resolveThemeChrome` helper into `ui/theme/ThemeChrome.kt` for the 5 core activity/browser callers.
  - Removed unused `custom_theme*` / `custom_themes*` / `accent_section_presets` string resources across `res/values*/strings.xml`.
  - Retained **`colorpicker-compose`** (still actively used by `FluxGetColorPicker.kt`, `HomepageSettingsScreen.kt`, and `FluxGetColorSwatchGrid.kt`).

### Unverified Runtime Checks
- No Gradle, `kotlinc`, `javac`, or `adb`/emulator exists in this container; only static checks (delimiter balance, XML parsing, dangling-reference grep) were performed. APK compilation and live runtime verification must be run in Android Studio or CI.
