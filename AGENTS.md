# AGENTS.md — Safwan Exp

> **Repository:** `https://github.com/sayedmdsafwan/SafwanExp`  
> **Live PWA:** `https://sayedmdsafwan.github.io/SafwanExp/` (GitHub Pages from `main` branch `/docs`)  
> **Safwan Apps Hub:** `https://sayedmdsafwan.github.io/`  
> **Owner:** Md. Safwan (`@sayedmdsafwan`)

---

## 1. Architecture & Core Invariants

Safwan Exp is a **100% offline, zero-permission** personal expense ledger & monthly budget planner delivered as both a native Android APK and an installable Cross-Platform PWA (Android Chrome & iOS Safari).

- **Android Shell:** Kotlin, single `AppCompatActivity` (`MainActivity.kt`) hosting a cold-start-hardened `WebView`. `minSdk 24`, `compileSdk 37`, `targetSdk 37`.
- **Single-File SPA:** All HTML, CSS, and Vanilla JS live in `app/src/main/assets/index.html` (zero frameworks, zero external CDNs, zero build step).
- **Zero-Permission SAF Bridge (`window.AndroidBridge`):**
  - `saveFile(base64Data, filename)` → off-main-thread Base64 decode & SAF `CreateDocument("application/json")` write → calls `window.onAndroidSaveResult(status, msg)` (via `JSONObject.quote`).
  - `openFilePicker()` → Android `GetContent("*/*")` (wildcard MIME intentionally used because file managers mis-tag `.json`; Kotlin validates normalized `.json` extension or `application/json` MIME when extension is missing, enforces a 5 MB read cap, and encodes Base64 off the main thread before calling `window.onAndroidFileContent(base64)`).
  - `setStatusBarStyle(isDark)` → syncs native background color and light/dark system bar icons with the in-app theme toggle.
  - `setBackIntercept(enabled)` → toggles native back interception (`false` by default on root `main` so Android 17 / API 37 predictive back works natively; `true` when modals, menus, or sub-pages are open, routing back to `window.onAndroidBack()`).
- **Strict Restore Validation:** Restored JSON payloads are strictly schema-, type-, and length-validated in JS before writing to `localStorage`.
- **Cold-Start Zoom Guard:** `useWideViewPort = true`, `loadWithOverviewMode = true`, `textZoom = 100`, plus `setInitialScale(0)` in `onPageFinished` prevent first-install WebView zoom glitches.
- **PWA Install Pill Invariant:** Shown **only on mobile** (Android Chrome 1-tap `beforeinstallprompt` / iOS Safari *Share → Add to Home Screen*), never on desktop, never in standalone/installed mode, dismissible per session via `×`.

---

## 2. File Map & Mirroring Contract

| Path | Role |
| :--- | :--- |
| `app/src/main/java/com/safwan/exp/MainActivity.kt` | Edge-to-Edge WebView host, SAF JSON backup/restore bridge, dynamic status bar tinting |
| `app/src/main/assets/index.html` | Authoritative single-file SPA bundled inside the Android APK |
| `docs/index.html` | **Mirrored GitHub Pages PWA** (adds manifest, SW registration, iOS Share Sheet fallback, mobile install pill) |
| `docs/sw.js` | Offline Service Worker (Network-First navigate, Cache-First static) |
| `app/build.gradle` | SDK levels, versionCode/versionName, release signing loader |

**Mandatory Editing & Mirroring Rules:**
1. **Surgical edits only:** `index.html` is a large self-contained SPA — use targeted edits, never rewrite the entire file blindly.
2. **Keep `assets/index.html` and `docs/index.html` in sync** for all app features/UI changes (preserving PWA tags/install pill in `docs/index.html`).
3. **Bump `CACHE_NAME` in `docs/sw.js`** whenever any file in `docs/` is modified.

---

## 3. Universal Release Signing (`SafwanApps`)

**NEVER generate a new keystore.** All Safwan Android apps share the single `SafwanApps` release keystore:

- **Alias:** `safwanapps`
- **Owner DN:** `CN=Md. Safwan, OU=Mobile, O=SafwanApps, L=Dhaka, ST=Dhaka, C=BD`
- **SHA-256 (Colon):** `48:D4:5C:C0:30:BC:54:83:F2:E1:08:C6:C1:C6:42:8D:2B:CE:56:AF:E3:63:4A:86:3D:6C:C1:92:3E:7F:64:E2`
- **SHA-256 (Hex):** `48d45cc030bc5483f2e108c6c1c6428d2bce56afe3634a863d6cc1923e7f64e2`
- **Local Path:** `..\release.keystore` (referenced by git-ignored `keystore.properties`).
- **Recovery:** If missing on a new machine, download from Google Drive (`sayedmdsafwan@gmail.com`) folder `SafwanApps-Keystore-Backup` (`release.keystore` + `KEYSTORE_BACKUP_INFO.txt`) and verify SHA-256 before building.
- **Security:** NEVER commit `release.keystore`, `*.jks`, `keystore.properties`, or `local.properties`.

---

## 4. Build, Verification & Release Checklist

> **JDK Note:** Use Android Studio's embedded JBR (JDK 17/21) as `JAVA_HOME` if system Java is JDK 25+.

```powershell
# 1. Service worker syntax check
node --check docs/sw.js

# 2. Clean release build
.\gradlew.bat clean assembleRelease

# 3. Verify APK signature (must match SafwanApps SHA-256 above)
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk

# 4. Verify GitHub Pages deployment after pushing `main`
gh api repos/sayedmdsafwan/SafwanExp/pages --jq "{status, html_url}"
```

**Release & Hub Sync Rules:**
1. Bump `versionCode` (+1) and `versionName` incrementally in `app/build.gradle` only when shipping an APK release.
2. Upload signed APK to GitHub Releases as `SafwanExp-release.apk`.
3. Update `sayedmdsafwan.github.io` (`app.js` fallback version/URL if changed) and visually verify the live PWA & Hub after push.
