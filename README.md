# MONO//ASCII

```text
 __  __  ___  _   _  ___    ____  ____    _    ____   ____ ___ ___
|  \/  |/ _ \| \ | |/ _ \  / / / / ___|  / \  / ___| / ___|_ _|_ _|
| |\/| | | | |  \| | | | |/ / /  \___ \ / _ \ \___ \| |    | | | |
| |  | | |_| | |\  | |_| / / /    ___) / ___ \ ___) | |___ | | | |
|_|  |_|\___/|_| \_|\___/_/_/    |____/_/   \_\____/ \____|___|___|
```

![Vibecoded](https://img.shields.io/badge/100%25-Vibecoded-09090B?style=flat-square)
![Platform](https://img.shields.io/badge/Android-8.0%2B%20(All%20ROMs)-18181B?style=flat-square)
![Widgets](https://img.shields.io/badge/Widgets-30-27272A?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-09090B?style=flat-square)

**Modern monochrome & ASCII widgets for Android** (OneUI, HyperOS/MIUI, ColorOS, Pixel, AOSP).  
Pure **vibecode** experiment — built directly on-device with zero external libraries or Gradle bloat (`aapt2` + `javac` + `d8` + `apksigner`).

---

## Previews

<p align="center">
  <img src="screenshots/Screenshot_20261210_115021_MONOASCII.png" width="120" alt="Studio & Config" />
  <img src="screenshots/Screenshot_20261210_115026_MONOASCII.png" width="120" alt="Fastfetch, System 5x & Weather" />
  <img src="screenshots/Screenshot_20261210_115037_MONOASCII.png" width="120" alt="GitHub & Chronos" />
  <img src="screenshots/Screenshot_20261210_115043_MONOASCII.png" width="120" alt="World, Year Dots & Moon" />
  <img src="screenshots/Screenshot_20261210_115049_MONOASCII.png" width="120" alt="Counter, Habits, Calendar & Notes" />
</p>

---

## Widgets (30)

- **ASCII Donut & 3D Shapes** (`2×2`, animated) — classic `donut.c` torus, 3D shaded cube & pyramid (`.,-~:;=!*#$@` + z-buffer, tap to cycle)
- **Crypto / Currency Ticker** (`2×1` & `4×2`) — live `BTC`, `TON`, `ETH` & `USD/RUB` rates with 24h ASCII sparkline & `%` change (CoinGecko + Binance/CBR, keyless)
- **Btop / Htop Monitor** (`4×2`, `2×2`) — tap to cycle 3 live modes: **Per-core CPU & Net**, **Top Processes (`/proc` + RSS)** & **Battery Power (`mA` / `W` draw)**
- **Anime Dance** (`2×2`, animated) — 5 tap-cycled pure-text ASCII styles: **Idol Twin-Tail**, **Cyber Diva**, **Cafe Maid**, **Kitsune Shrine** & **Neko**
- **Meme Cats** (`2×2`, animated) — spinning/vibing ASCII meme cats (`OIIA`, `Maxwell`, `Pop Cat`, `Bongo Cat`, tap to switch)
- **Mini Fastfetch** (`4×2`, `2×2`) — minimalist layout with compact ASCII logos (`Android`, `Arch`, `Nix`, `Void`, `Gentoo`)
- **Distro Logo** (`2×2`, resizable) — standalone Linux/OS ASCII logo with tap-to-toggle **fastfetch colors / monochrome**
- **Cava Bars** (`4×2`, `2×1`, resizable) — crisp Linux-style audio bars with reusable buffer, screen-off pause & 2.6s silence auto-sleep
- **ASCII Bonsai** (`2×2`, animated) — `cbonsai`-style animated bonsai tree with swaying leaves & blossoms
- **Netstat & Ping** (`4×2`, `2×2`) — local IPv4, network type, VPN/proxy status & tap-to-ping `1.1.1.1`
- **Action Toggle** (`2×2`) — `[ON/OFF]` switch for Torch, Wi-Fi Panel or launching Termux
- **Game of Life** (`2×2`) & **Entropy RNG** (`2×2`) — interactive Conway automaton (`[STEP] [SEED]`) & `D20 / COIN / HEX32`
- **GitHub Contributions** (`2×1`, `4×2`, `4×3`) — live commit heatmap, streak & monthly cadence (no API key)
- **Weather** (`2×1` mini & `4×2` full) — Open-Meteo ASCII sky art, telemetry & 12h sparkline
- **System Telemetry** (`4×2`, resizable) — 5 live bars: `BAT`, `RAM`, `DSK`, `CPU`, `VOL`
- **Clock & Chronos** (`4×2`), **World Zones** (`4×2`), **Year Dot-Matrix** (`4×2`), **Calendar & Countdown** (`2×2`), **Moon & Solar** (`2×2`)
- **Focus Pomodoro** (`2×2`), **Habit Matrix** (`4×2`), **Tally Counter** (`2×2`), **Terminal Notes** (`4×2`), **Dev Quotes** (`4×2`)

---

## Themes, FX & Updates

- **Themes:** `AUTO` (Dark/Light) · `OLED` · `PAPER` · `GLASS`
- **ASCII Scales:** `░▒▓█` · `.:+*#` · `·∘○●` · **CRT Scanlines FX:** `ON / OFF`
- **Auto-Updates:** checks `zen-dix/mono-ascii` GitHub Releases, downloads the APK in-app with live `%` progress, and automatically opens the Android package installer prompt.

---

## Install / Build

- **Install:** grab `mono-ascii-widgets-v1.9.apk` from [Releases](https://github.com/zen-dix/mono-ascii/releases) (`Android 8.0+`, `API 26–35`).
- **Build:**
  ```bash
  bash build.sh
  ```

---

> Vibecoded with AI · MIT License
