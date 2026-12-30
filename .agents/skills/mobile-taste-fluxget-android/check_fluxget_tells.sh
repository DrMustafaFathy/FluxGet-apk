#!/usr/bin/env bash
set -euo pipefail

ROOT="android_repo/app/src/main"
KT_DIR="$ROOT/java/com/fluxget/manager"
RES_STRINGS="$ROOT/res/values/strings.xml"

echo "=== FluxGet Android (Jetpack Compose) Mobile-Taste Tells Audit ==="
echo "(Read-only mechanical checks adapted from draftbit/mobile-taste-skill)"
echo

echo "[Tell #33] Em-dashes / En-dashes in values/strings.xml:"
grep -n "—\|–" "$RES_STRINGS" 2>/dev/null | head -n 30 || echo "  OK (none)"
echo

echo "[Tell #2] Indigo slop hex (#6366F1 / #7C3AED / #8B5CF6) in Kotlin:"
grep -rnEi "0xFF(6366F1|7C3AED|8B5CF6)|#(6366F1|7C3AED|8B5CF6)" "$KT_DIR" --include="*.kt" 2>/dev/null | head -n 30 || echo "  OK (none)"
echo

echo "[Tell #2] Brush gradient count in Kotlin:"
GRAD_COUNT=$(grep -rnE "Brush\.(linear|vertical|horizontal|radial)Gradient" "$KT_DIR" --include="*.kt" 2>/dev/null | wc -l || true)
echo "  Total gradient declarations: $GRAD_COUNT"
grep -rnE "Brush\.(linear|vertical|horizontal|radial)Gradient" "$KT_DIR" --include="*.kt" 2>/dev/null | head -n 20 || true
echo

echo "[Tell #6] Inline Color(0x...) outside ui/theme & customtheme:"
grep -rnE "Color\(0x[0-9A-Fa-f]{6,8}\)" "$KT_DIR" --include="*.kt" 2>/dev/null \
  | grep -v "/ui/theme/" \
  | grep -v "/customtheme/" \
  | head -n 30 || echo "  OK (none)"
echo

echo "[Tell #13] Files combining verticalScroll + forEach (triage for LazyColumn):"
grep -rl "verticalScroll(" "$KT_DIR" --include="*.kt" 2>/dev/null \
  | xargs -r grep -l "\.forEach" 2>/dev/null \
  | head -n 25 || echo "  OK (none)"
echo

echo "[Tell #14] Potential magic status-bar top padding (padding(top = 40..69.dp)):"
grep -rnE "padding\([^)]*top\s*=\s*[4-6][0-9]\.dp" "$KT_DIR" --include="*.kt" 2>/dev/null | head -n 20 || echo "  OK (none)"
echo

echo "[Tell #32] AlertDialog usage count (review: reserve for destructive/critical confirms):"
ALERT_COUNT=$(grep -rn "AlertDialog(" "$KT_DIR" --include="*.kt" 2>/dev/null | wc -l || true)
echo "  Total AlertDialog calls: $ALERT_COUNT"
echo

echo "[Tell #1] Emoji characters in values/strings.xml:"
grep -nP '[\x{1F300}-\x{1FAFF}\x{2600}-\x{27BF}]' "$RES_STRINGS" 2>/dev/null | head -n 20 || echo "  OK (none)"
echo

echo "=== Audit Complete ==="
