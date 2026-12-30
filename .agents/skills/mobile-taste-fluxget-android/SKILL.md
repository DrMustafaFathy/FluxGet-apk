---
name: mobile-taste-fluxget-android
description: Android Kotlin / Jetpack Compose adapter for draftbit/mobile-taste-skill tailored to FluxGet (/android_repo/). Maps all 6 mobile-taste skills, the 42 AI tells, review rubric, redesign protocol, and screen blocks to FluxGet's Compose + Material 3 design token system.
---

# mobile-taste-fluxget-android

Upstream `draftbit/mobile-taste-skill` targets React Native / Expo by default (Section 13 marks Kotlin/Compose out of scope). This adapter installs the upstream principles cleanly and maps every rule, tell, and pre-flight check to **FluxGet Android** (`android_repo/`, Kotlin + Jetpack Compose + Material 3, `minSdk = 26`, `targetSdk = 37`).

Read the relevant upstream skill alongside this file:
- Build new UI / features: `../mobile-taste/SKILL.md`
- Audit without editing: `../mobile-design-review/SKILL.md` + `../_shared/references/review-rubric.md`
- Redesign 1 screen (2-3 flow): `../mobile-redesign-screen/SKILL.md` + `../_shared/references/redesign-protocol.md`
- Redesign whole app: `../mobile-redesign-app/SKILL.md` + `../_shared/references/navigation.md`
- Tokens / theme: `../mobile-design-system/SKILL.md`
- Nav architecture: `../mobile-nav-plan/SKILL.md`
- Tells catalog (42 rules): `../_shared/references/tells.md`
- Proven blocks: `../_shared/blocks/` (especially `settings/grouped-settings.md`, `empty-states/composed-empty-state.md`, `onboarding/value-first-onboarding.md`)

## FluxGet Design System (Source of Truth)

Always use existing tokens from `android_repo/app/src/main/java/com/fluxget/manager/ui/theme/` instead of inline hex colors, raw radii, or ad-hoc animations:

- **Colors**: `LocalFluxGetColors.current` (`FluxGetComposeTheme.kt`) + `AccentPalettes.kt` + `SurfaceIntensity.kt` (supports Light / Dark + Material You + custom accents).
- **Radii & Shapes**: `FluxGetRadius` (`Small = 10.dp`, `Medium = 14.dp`, `Large = 20.dp`, `Sheet = 24.dp`) and `FluxGetShapes` (`FluxGetDesignTokens.kt`).
- **Typography**: `FluxGetTypography` (`FluxGetDesignTokens.kt`) — uses `TABULAR_NUMS_FEATURE = "tnum"` on numeric labels/displays (`TextStyle.tabular()`).
- **Motion**: `FluxGetMotion` (`PRESS_SCALE = 0.97f`, `PRESS_DURATION_MS = 80`, `MENU_ENTER_MS = 160`, `DIALOG_ENTER_MS = 180`, `BAR_REVEAL_MS = 160`, `HOLD_DELETE_MS = 850`, `layoutSpring()`, `tactileSpring()`, `fastEaseOut()`).
- **Press feedback**: `Modifier.fluxGetPressScale(interactionSource)` combined with Compose ripple where appropriate.
- **Icons**: Material Symbols / `Icons.Rounded.*` — stick to one family (never mix emojis as UI icons).

## Stack Translation (React Native -> Jetpack Compose)

| Upstream RN Concept | FluxGet Compose / Android Equivalent |
|---|---|
| `StyleSheet` / NativeWind tokens | `LocalFluxGetColors.current`, `FluxGetRadius`, `FluxGetTypography`, `FluxGetMotion` |
| `FlatList` / `FlashList` | `LazyColumn` / `LazyRow` with stable `key = { it.id }` |
| `ScrollView` wrapping `.map()` (Tell #13) | `Column(Modifier.verticalScroll(...))` wrapping `forEach` on unbounded data -> use `LazyColumn` |
| `useSafeAreaInsets` / magic `paddingTop: 50` (Tell #14, #23) | `WindowInsets` / `systemBarsPadding()` / `navigationBarsPadding()` / `imePadding()` / `LocalSystemBars.current` |
| `Alert.alert()` (Tell #32) | `AlertDialog` reserved for destructive confirmations; prefer inline states, snackbars, or bottom sheets |
| Hand-rolled modal (Tell #16) | `ModalBottomSheet` (`rememberFluxGetSheetState`) or `Dialog` with explicit close + predictive/hardware back support |
| `TouchableOpacity` opacity flash (Tell #35) | `Modifier.clickable` with bounded ripple + `Modifier.fluxGetPressScale()` |
| `Reanimated` / `useNativeDriver: false` (Tell #36) | `animate*AsState`, `graphicsLayer {}` (avoid driving layout recomposition on scroll via raw `State`) |
| `LinearGradient` / `#6366F1` indigo slop (Tell #2) | Use `LocalFluxGetColors.current.primary` / flat tonal surfaces (respect `SurfaceIntensity`) |
| `padding` / 44pt tap target (Tell #19) | `48.dp` minimum touch target on Android (`minimumInteractiveComponentSize()`) |
| `accessibilityLabel` / `accessibilityRole` | `contentDescription` on icons/images, `Modifier.semantics { role = Role.Button }` on custom clickables |
| Dynamic Type / `maxFontSizeMultiplier` | Respect system `sp` scaling; keep body unbounded and guard tight chrome/badges against overflow (`maxLines`, `TextOverflow.Ellipsis`) |
| `grouped-settings` block | `android_repo/.../settings/` panes — grouped sections, concise helper text, chevrons only on navigation rows (never on switches, Tell #15) |
| `composed-empty-state` block | Top-aligned data screens with concise empty state icon + clear title + single primary action |

## Running the Automated Tells Audit

Run from `/app/applet`:

```bash
bash .agents/skills/mobile-taste-fluxget-android/check_fluxget_tells.sh
```

The script is **read-only** and checks Kotlin Compose screens and Android `strings.xml` for common tells (em-dashes, indigo slop hexes, inline hex colors outside theme files, unbounded `verticalScroll` + `forEach`, magic top padding, emoji in visible strings, `AlertDialog` count, `Brush.*Gradient` count).

## Hard Project Guardrails

- **Never** apply `yt-dlp` to Facebook, TikTok, or any site other than YouTube.
- **Never** modify adblock files (`adblock_resources.json`, `AdBlockManager.kt`, native Rust/JNI).
- **Never** delete `/app/applet/.backups/fb_tt_capture/`.
- Gradle/APK compilation is not run inside this container; clearly report device/14.C checks that still need manual verification after rebuild.
- When redesigning existing screens, preserve route names, preference keys (`SharedPreferences`), deep links, and existing working features.
