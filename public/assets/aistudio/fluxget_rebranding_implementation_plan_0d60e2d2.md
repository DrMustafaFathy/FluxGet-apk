# FluxGet — Complete Rebranding & Android Implementation Plan

> **Purpose:** Hand this specification—alongside the exported screen designs and `DESIGN.md`—directly to your AI coding assistant and Android repository to execute the full visual rebranding of **FluxGet** without breaking any existing download-manager or browser functionality.

---

## 1. Executive Summary & Brand Direction ("Cobalt Pulse")

FluxGet is an Android application combining a **high-speed download manager** and a **fully integrated web browser**. The rebrand replaces the legacy purple/navy UI with **Cobalt Pulse**—a **Precision Utility** visual language built around:

1. **Neutral Charcoal-Gray Dark Mode** (`#12131A` → `#34343C`) for comfortable, glare-free extended use (no navy/blue-tinted dark backgrounds, no pure `#000000` halation).
2. **Cobalt Blue (`#2563EB`) + Signal Emerald (`#4EDEA3` / `#006C49`) + Sky Cyan (`#89CEFF` / `#005A82`)** semantic accents.
3. **Clean Tonal Layering + 1px Hairline Outlines** (`outline-variant`: `#46464E` dark / `#C3C6D7` light). No glassmorphism (`backdrop-blur`), no heavy drop shadows, no decorative gradients.
4. **Uppercase Monospace File Extension Badges** (`ISO`, `PDF`, `TAR`, `ZST`, `MP4`, `MKV`, `ZIP`, `APK`, `EXE`) on all download, media-detection, and notification cards instead of generic file icons.
5. **Smooth Cubic-Bezier Speed Telemetry Curve** in the Live Speed card (no jagged polyline segments).
6. **Zero Functional Regressions:** Every existing button, menu, modal, toggle, torrent/link input, multi-select action, browser tab/grabber control, and notification action must be preserved.

---

## 2. Brand Mark & Android Adaptive App Icon

### 2.1 Primary Geometric Logo (Inline Vector / VectorDrawable)
Combines a browser viewport frame (`rect`) with a kinetic downward transfer arrow (`path`).

```xml
<!-- Android VectorDrawable / SVG Reference (32x32 viewport) -->
<svg width="38" height="38" viewBox="0 0 32 32" fill="none">
  <rect x="4" y="5" width="24" height="16" rx="4" stroke="#FFFFFF" stroke-width="2.5"/>
  <path d="M16 11V27M16 27L10.5 21.5M16 27L21.5 21.5"
        stroke="#4EDEA3" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
</svg>
```

### 2.2 Android Adaptive Icon (`ic_launcher`)
- **Primary Adaptive Squircle:**
  - Background layer: `#2563EB` (`brand-cobalt`)
  - Foreground layer: White `#FFFFFF` viewport frame + `#4EDEA3` (`dark.secondary`) download arrow
- **Monochrome / Dark-Surface Variant (Material You themed icon):**
  - Background layer: `#1A1B23` (`dark.surface-container-low`) with `#46464E` hairline border
  - Foreground layer: `#B4C5FF` viewport frame + `#4EDEA3` download arrow

---

## 3. Design System Tokens (`Color.kt` / `colors.xml`)

### 3.1 Brand Anchors
| Token | Hex | Usage |
| :--- | :--- | :--- |
| `brand-cobalt` | `#2563EB` | App icon ground, primary CTA container, active tab pill |
| `brand-emerald` | `#10B981` | Brand throughput accent |
| `brand-cyan` | `#0EA5E9` | Browser discovery accent |

### 3.2 Dark Theme (Neutral Charcoal-Gray — Default)
| Role | Hex | Usage |
| :--- | :--- | :--- |
| `background` / `surface` | `#12131A` | Root screen canvas |
| `surface-container-lowest` | `#0D0E15` | Deepest recessed well / code / URL field |
| `surface-container-low` | `#1A1B23` | Telemetry panel, section cards, secondary containers |
| `surface-container` | `#1E1F27` | Standard download/library/settings cards |
| `surface-container-high` | `#292931` | Floating bottom dock, pills, modals, action buttons |
| `surface-container-highest` | `#34343C` | Progress bar tracks, pressed/hover states |
| `primary` | `#B4C5FF` | Active icons, links, curve stroke, selected borders |
| `on-primary` | `#002A78` | Content on `primary` |
| `primary-container` | `#2563EB` | Primary buttons, active `Queue`/`Library` pill, FAB `+` |
| `on-primary-container` | `#EEEFFF` | Text/icons on `primary-container` |
| `secondary` | `#4EDEA3` | Live speed dot, speed pill text, completion accents |
| `tertiary` | `#89CEFF` | Browser media grabber & discovery highlights |
| `on-surface` | `#E3E1EC` | Primary headings & body text |
| `on-surface-variant` | `#C6C5CF` | Secondary metadata, labels, inactive nav icons |
| `outline` | `#909099` | Idle indicators, subtle icons |
| `outline-variant` | `#46464E` | 1px hairline card/input/divider borders |
| `success` / `success-container` | `#68DBA9` / `#005137` | Completed state, live speed badge |
| `warning` / `warning-container` | `#FFB77D` / `#6E3900` | Paused state progress & indicator |
| `error` / `error-container` | `#FFB4AB` / `#93000B` | Failed downloads, destructive Delete actions |
| `info` / `info-container` | `#93CCFF` / `#004B73` | Informational notices |

### 3.3 Light Theme
| Role | Hex | Usage |
| :--- | :--- | :--- |
| `background` / `surface` | `#F8F9FF` | Root screen canvas |
| `surface-container-lowest` | `#FFFFFF` | Primary cards & elevated sheets |
| `surface-container-low` | `#EFF4FF` | Telemetry & grouped sections |
| `surface-container` | `#E5EEFF` | Search fields & secondary containers |
| `surface-container-high` | `#DCE9FF` | Floating dock & pills |
| `surface-container-highest` | `#D3E4FE` | Progress bar tracks |
| `primary` / `primary-container` | `#004AC6` / `#2563EB` | Primary actions & active pills |
| `secondary` / `tertiary` | `#006C49` / `#005A82` | Speed indicators & browser accents |
| `on-surface` / `on-surface-variant` | `#0B1C30` / `#434655` | Primary & secondary text |
| `outline` / `outline-variant` | `#737686` / `#C3C6D7` | Borders & dividers |

---

## 4. Typography & Shapes (`Type.kt` & `Shape.kt`)

### 4.1 Font Families
- **Display / Headlines:** `Outfit` (600 SemiBold, 700 Bold)
- **UI Body & Labels:** `Geist` (400 Regular, 500 Medium, 600 SemiBold)
- **Technical Telemetry & Badges:** `Geist Mono` (500 Medium) — **always enable `fontFeatureSettings = "tnum"` (`tabular-nums`)** for speeds, sizes, percentages, timestamps, and URLs so live numbers never jitter.

### 4.2 Type Scale
- `display-lg-mobile`: Outfit 28sp / 34sp line-height / Bold (`637.1` live speed readout)
- `headline-lg` / `headline-md`: Outfit 24sp / 20sp SemiBold (Section & modal headers)
- `title-lg` / `title-md`: Geist 17sp / 15sp SemiBold (Card filenames, group titles)
- `body-lg` / `body-md`: Geist 15sp / 13sp Regular (Descriptions, helper text)
- `label-lg` / `label-md` / `label-sm`: Geist 14sp / 12sp Medium (Buttons, tabs, dock labels)
- `mono-md` / `mono-sm`: Geist Mono 13sp / 12sp Medium (Speeds, sizes, extension badges)

### 4.3 Spacing & Corner Radii
- **4dp Base Grid:** `xs = 4dp`, `sm = 8dp`, `md = 12dp`, `lg = 16dp`, `xl = 24dp`, `page-margin = 16dp`
- **Radii:**
  - `sm = 6dp` (compact chips)
  - `md = 12dp` (file extension badges, inputs, inner rows)
  - `lg = 16dp` (download cards, notification cards, list containers)
  - `xl = 24dp` (telemetry panel, bottom sheets, modals)
  - `full = 9999dp` (floating dock, segmented tabs, action pills, buttons)

---

## 5. Core UI Components to Refactor

### 5.1 Floating 3-Slot Bottom Pill Dock (Downloads Group)
- Centered floating pill (`width ≈ 236dp`, `RoundedCornerShape(50)`, `surface-container-high`, `1dp` `outline-variant` border, `16dp` bottom margin).
- **3 Slots:**
  1. **Browser** (`public` icon) — switches to integrated browser.
  2. **Add** (`+` icon inside `primary-container` `#2563EB` circle) — opens FAB Speed Dial (`Add Link`, `Add Torrent`, `Open Browser`).
  3. **Settings** (`settings` icon) — opens Settings.
- Ensure scrollable lists have `96dp` bottom content padding so items clear the floating dock.

### 5.2 Uppercase Monospace File Extension Badges
- Replace all generic file-type icons on download cards, library rows, detected media items, and notifications with a `40dp × 40dp` (`RoundedCornerShape(12dp)`) container (`surface-container-high`, `1dp` `outline-variant` border) displaying the uppercase extension (`ISO`, `PDF`, `TAR`, `ZST`, `MP4`, `MKV`, `ZIP`, `APK`, `EXE`) in `Geist Mono` `12sp` Medium (`on-surface`).
- In **Multi-Select Mode**, the selected item's extension badge morphs into a `primary-container` (`#2563EB`) checkmark box.

### 5.3 Live Speed Telemetry Card & Smooth Curve
- **Header:** Status dot (`#4EDEA3` active / `#909099` idle) + status label + `84.7 GB free` pill (`whitespace-nowrap` on a single line) + collapse chevron.
- **Metrics Row:** Large `Outfit` `28sp` speed readout + `KB/s` mono unit on left; `Peak ...` mono label + Pause/Resume circular button on right.
- **Sparkline Graph (Canvas / Path):**
  - Render using **cubic Bezier curves (`cubicTo`)**—never `lineTo` jagged segments.
  - Stroke: `2.5dp` `#B4C5FF` with rounded caps; Area fill: `#2563EB` at `22%` alpha (`14%` when idle); Endpoint dot: `3.5dp` `#4EDEA3` (active) or `#B4C5FF` (idle).
- **3-Column Summary Footer:** `X active / Y queued` | `X.X GB left in total` | `Xh Xm until all done` separated by `1dp` vertical `outline-variant` dividers.

### 5.4 Multi-Select Contextual Bar
- Top bar replaces header with `X` close, `N selected` count, `Select All`, and `Invert Selection` icon buttons.
- Bottom floating pill (`width ≈ 358dp`) replaces the 3-slot dock with 5 evenly spaced icon+label actions: `Retry`, `Copy link`, `Copy name`, `Delete` (`error` tint), `More`.

### 5.5 Integrated Browser Chrome
- Compact top bar: FluxGet quick-switch icon, pill address/search bar (`surface-container`), Detected Media grabber button with count badge, Tab Switcher counter (`2`), and overflow menu (`more_vert`).
- **Detected Media Bottom Sheet:** Lists sniffed video/audio/file streams with extension badges (`MP4`, `MKV`), resolution/size mono metadata, and one-tap download trigger.

### 5.6 Android System Notifications (Collapsed & Expanded)
- **Collapsed:** FluxGet small app icon + title, `Just now` + expand chevron, `ISO` badge, filename, `Paused` / speed status, `%`, and circular Play/Pause button above a `4dp` progress bar.
- **Expanded:** Adds transferred/total mono readout (`6.3 MB` / `6.0 GB`) and bottom action row (`Cancel` `×` + primary pill `Resume` / `Pause`).

---

## 6. Screen-by-Screen Implementation Checklist

Use the exported Stitch HTML/Figma screens as visual reference for each target screen:

| # | Screen / Component | Reference Node Title | Key Rebrand Requirements |
| :--- | :--- | :--- | :--- |
| 1 | **Downloads Queue (Dark & Light)** | `Downloads Queue (Dark)` / `(Light)` | Neutral charcoal dark surfaces, `Queue \| Library` pill tabs, extension badges, 3-slot floating dock |
| 2 | **Queue — Live Telemetry** | `Queue — Live Speed Telemetry` | Smooth cubic-Bezier curve, `tabular-nums` speed & 3-col summary, `84.7 GB free` single-line pill |
| 3 | **Queue — Multi-Select** | `Queue — Multi-Select Mode` | Top selection bar (`Select All` / `Invert`), checkmark badge swap, 5-action floating bottom pill |
| 4 | **Queue — Empty State** | `Downloads Queue — Empty` | Clean empty illustration/icon, clear CTA to add link or open browser |
| 5 | **Library** | `Library (Dark)` | Filter chips (`All`, `Video`, `Archives`, `Docs`), extension badges, search & sort |
| 6 | **File Detail & Actions** | `File Detail & Actions` | Expanded metadata (URL, path, hash, segments), speed/chunk telemetry, Open/Share/Delete actions |
| 7 | **FAB Speed Dial** | `FAB Quick Actions` | Floating action menu (`Add Link`, `Add Torrent`, `Browser`) with high-contrast scrim |
| 8 | **Add Download / Link Modal** | `Add Download` / `Add Link Modal` | URL paste + clipboard detect, fetching state, clean hairline inputs |
| 9 | **Download Configuration** | `Download Configuration` | Filename, save path, thread/segment slider, Wi-Fi-only & scheduler toggles |
| 10 | **Add Torrent Modal** | `Add Torrent Modal` | Magnet/torrent file picker, tracker/file selection list |
| 11 | **Browser Home (Dark & Light)** | `Browser Home (Dark)` / `(Light)` | Compact address bar, quick-access bookmarks grid, search engine pill |
| 12 | **Browser Webpage & Prompt** | `Browser Webpage & Download Prompt` | Unobstructed viewport, bottom download confirmation sheet with extension badge |
| 13 | **Detected Media Sheet** | `Detected Media Sheet` | Sniffed media list (`MP4`, `MKV`, `MP3`), quality/size pills, batch or single download |
| 14 | **Browser Tab Switcher** | `Browser Tab Switcher` | Card grid of open tabs, incognito/new tab FAB, close buttons |
| 15 | **Settings** | `Settings` | Grouped `surface-container` cards, Theme (`System / Charcoal Dark / Light`), Engine & Storage |
| 16 | **Android Notifications** | `Android Download Notifications` | Collapsed & expanded notification layouts with extension badge & Resume/Cancel actions |
| 17 | **Home Screen App Icon** | `App Icon on Home Screen` | Adaptive Cobalt Pulse icon + Material You monochrome dark variant |

---

## 7. Instructions for the AI Coding Assistant

When applying this rebrand to the Android repository, follow these rules strictly:

1. **Audit Theme & Tokens First:** Update `Color.kt`, `Theme.kt`, `Type.kt`, `Shape.kt` (or `colors.xml` / `themes.xml` / `styles.xml`) with the exact hex values in Section 3 and typography in Section 4. Remove all legacy purple/navy hex codes.
2. **Preserve All Business Logic & ViewModels:** Do **not** remove, rename, or break existing download engine hooks, torrent handlers, browser WebView callbacks, intent filters, or permission flows. Only refactor UI composables/layouts, styling, and iconography.
3. **Standardize Components:** Build reusable composables/views for `ExtensionBadge(ext)`, `FloatingBottomDock`, `TelemetrySparklineCard` (using smooth `cubicTo` paths), and `FluxGetSegmentedTabs` before updating individual screens.
4. **Enforce `tabular-nums`:** Apply `fontFeatureSettings = "tnum"` to all speed, size, ETA, percentage, and count text elements.
5. **Verify Contrast & Overflow:** Ensure all pills (e.g., `84.7 GB free`) use `maxLines = 1` with `softWrap = false`, list containers include bottom padding for the floating dock, and both Dark (`#12131A`) and Light (`#F8F9FF`) themes pass WCAG AA contrast.
