<div align="center">

# 💸 Safwan Exp

**A minimal, offline-first expense tracker and budget planner for Android & iPhone.**

<img alt="Platform" src="https://img.shields.io/badge/platform-Android%20%26%20iOS%20(PWA)-3DDC84?style=flat-square&logo=android&logoColor=white">
<img alt="min SDK" src="https://img.shields.io/badge/min%20SDK-24%20(Android%207.0)-2FC48D?style=flat-square">
<img alt="target SDK" src="https://img.shields.io/badge/target%20SDK-37%20(Android%2017)-2FC48D?style=flat-square">
<img alt="Offline" src="https://img.shields.io/badge/works-100%25%20offline-8C8371?style=flat-square">
<img alt="License" src="https://img.shields.io/badge/license-MIT-2FC48D?style=flat-square">
<img alt="Latest release" src="https://img.shields.io/github/v/release/sayedmdsafwan/SafwanExp?style=flat-square&color=2FC48D">

<br><br>

<a href="https://sayedmdsafwan.github.io/SafwanExp/">
  <img alt="Open Web App (iPhone & Android)" src="https://img.shields.io/badge/%F0%9F%8C%90%20Open%20Web%20App%20(iPhone%20%26%20Android)-1F4E89?style=for-the-badge" height="40">
</a>
&nbsp;&nbsp;
<a href="https://github.com/sayedmdsafwan/SafwanExp/releases/latest/download/SafwanExp-release.apk">
  <img alt="Download APK" src="https://img.shields.io/badge/%E2%AC%87%20Download%20APK-2FC48D?style=for-the-badge&logo=android&logoColor=white" height="40">
</a>

<br>

[🏠 Safwan Apps Homepage](https://sayedmdsafwan.github.io/) · [🌐 Direct App Page (PWA)](https://sayedmdsafwan.github.io/SafwanExp/) · [Releases](https://github.com/sayedmdsafwan/SafwanExp/releases) · [Report Issue](https://github.com/sayedmdsafwan/SafwanExp/issues)

</div>

---

Safwan Exp keeps your daily spending, weekly pocket money, and monthly budget in one clean, private place. Everything stays on your device — no account, no ads, and no internet permission.

## ✨ Features

- **Multiple Expense Tabs** — Create separate ledgers (e.g., *Main Budget*, *Trip*, *Business*) with optional spending limits and live remaining balances.
- **Pocket Money Tracker** — Track weekly pocket money with a dedicated weekly budget, day filter, and **Fuel / Others** category split summary.
- **Monthly Budget Planner** — Set monthly income and organize **fixed** and **variable** costs with live balance calculation.
- **Drag to Reorder** — Reorder expenses and budget items effortlessly.
- **JSON Backup & Restore** — Export all data to a single `.json` file via the system file picker and restore safely with full input validation.
- **Light & Dark Themes** — Zero-flash startup theme restoration across launches, with responsive phone and desktop layouts.
- **100% Offline & Private** — Zero network permissions; data never leaves your device.

## 🚀 What's New in v1.5.2

- **Native Android Stability & Predictive Back** — Off-main-thread SAF backup/restore with 5 MB restore cap, double-picker guard, clean WebView teardown, and native Android 17 (API 37) predictive back support via `setBackIntercept`.
- **Precision & Data Safety** — Exact 2-decimal rounding across all totals, remainders, and inputs (eliminating floating-point drift), hoisted/flushed input debouncing, hardened backup schema & size validation, monotonic Pocket Money entry IDs, and week-rate freezing accuracy.
- **Smoother UI & PWA Polish** — GPU-composited drag-to-reorder & progress shimmer, split stats/summary updates without list teardown, `DocumentFragment` + `content-visibility: auto` list rendering, zero-FOUC theme startup, non-blocking web fonts, safe-area inset polish, and hardened offline Service Worker (`v1.5.4`).

## 📲 Install

Browse all apps on the **[Safwan Apps Homepage](https://sayedmdsafwan.github.io/)**, or open Safwan Exp directly below:

### Option 1: Installable Web App — iPhone & Android (Zero Warnings)
- **Direct link:** [https://sayedmdsafwan.github.io/SafwanExp/](https://sayedmdsafwan.github.io/SafwanExp/)
- **Android (Chrome):** Open the link and tap **Install App** at the bottom for a 1-tap offline home-screen install.
- **iPhone / iPad (Safari):** Open the link, tap **Share → Add to Home Screen** — runs full-screen and offline with native iOS Share Sheet JSON backups.

### Option 2: Native Android APK (Signed Release)
1. Download the [latest signed release APK](https://github.com/sayedmdsafwan/SafwanExp/releases/latest/download/SafwanExp-release.apk) on your Android device (Android 7.0+).
2. Allow **Install unknown apps** if prompted, then tap **Install**.

## 🛠 Build from Source

Requires JDK 17 and Android SDK (API 37).

```bash
git clone https://github.com/sayedmdsafwan/SafwanExp.git
cd SafwanExp
./gradlew assembleDebug   # Windows: gradlew.bat assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

> **For Developers & AI Agents:** See [`AGENTS.md`](./AGENTS.md) for the complete architecture map, `assets/ ↔ docs/` PWA mirroring rules, unified `SafwanApps` release signing workflow, and verification checklist.

## 📄 License

[MIT](LICENSE)

---

<div align="center">
<sub>Made by <strong>Md. Safwan</strong> · <a href="https://sayedmdsafwan.github.io/"><strong>Safwan Apps Hub</strong></a> · <a href="https://github.com/sayedmdsafwan/HifzQuran">Hafezi Quran</a> · <a href="https://github.com/sayedmdsafwan/SalatTime">Salat Time</a> · <a href="https://github.com/sayedmdsafwan/QuranKPI">Quran KPI</a> · <a href="https://github.com/sayedmdsafwan/Fuel-Metrics">Fuel Metrics</a></sub>
</div>
