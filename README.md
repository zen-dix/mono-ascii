# MONO//ASCII

```text
 __  __  ___  _   _  ___    ____  ____    _    ____   ____ ___ ___
|  \/  |/ _ \| \ | |/ _ \  / / / / ___|  / \  / ___| / ___|_ _|_ _|
| |\/| | | | |  \| | | | |/ / /  \___ \ / _ \ \___ \| |    | | | |
| |  | | |_| | |\  | |_| / / /    ___) / ___ \ ___) | |___ | | | |
|_|  |_|\___/|_| \_|\___/_/_/    |____/_/   \_\____/ \____|___|___|
```

[![Download APK v2.0.0](https://img.shields.io/badge/Download-APK%20v2.0.0-FAFAFA?style=for-the-badge&logo=android&logoColor=09090B)](https://github.com/zen-dix/mono-ascii/releases/latest)
[![Releases](https://img.shields.io/badge/GitHub-Releases-18181B?style=for-the-badge&logo=github)](https://github.com/zen-dix/mono-ascii/releases)

![Vibecoded](https://img.shields.io/badge/100%25-Vibecoded-09090B?style=flat-square)
![Platform](https://img.shields.io/badge/Android-8.0%2B%20(All%20ROMs)-18181B?style=flat-square)
![Widgets](https://img.shields.io/badge/Widgets-32-27272A?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-09090B?style=flat-square)

> **Direct Download:** [**mono-ascii-widgets-v2.0.apk**](https://github.com/zen-dix/mono-ascii/releases/latest) ([All Releases](https://github.com/zen-dix/mono-ascii/releases)) · `Android 8.0+` (`API 26–35`)

**Modern monochrome & ASCII widgets for Android** (OneUI, HyperOS/MIUI, ColorOS, Pixel, AOSP).  
Pure **vibecode** experiment — built directly on-device with zero external libraries or Gradle bloat (`aapt2` + `javac` + `d8` + `apksigner`).  
Tapping any widget toggles its mode/theme/view directly on the home screen (never unexpectedly opens the app).

---

## Previews

<table>
  <tr>
    <td align="center"><img src="screenshots/01-home-btop.png" width="145" alt="Home Btop" /><br/><sub><b>Home · Btop Cores</b></sub></td>
    <td align="center"><img src="screenshots/02-home-github-arch.png" width="145" alt="Home GitHub & Arch" /><br/><sub><b>Home · GitHub & Arch</b></sub></td>
    <td align="center"><img src="screenshots/03-home-lightning-eye.png" width="145" alt="Home Lightning & Eye" /><br/><sub><b>Home · Tesla Arc & Eye</b></sub></td>
    <td align="center"><img src="screenshots/04-studio-config.png" width="145" alt="Studio Config" /><br/><sub><b>Studio · v2.0 Config</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/05-eye-lightning-3d.png" width="145" alt="Eye, Lightning & 3D" /><br/><sub><b>Gothic Eye · Arc · 3D</b></sub></td>
    <td align="center"><img src="screenshots/06-crypto-btop-anime.png" width="145" alt="Crypto, Btop & Anime" /><br/><sub><b>Crypto · Btop · Kitsune</b></sub></td>
    <td align="center"><img src="screenshots/07-cava-bonsai-arch.png" width="145" alt="Arch, Bonsai & Cava" /><br/><sub><b>Arch · Bonsai · Cava</b></sub></td>
    <td align="center"><img src="screenshots/08-weather-github.png" width="145" alt="Weather & GitHub" /><br/><sub><b>Weather · GitHub 2x1/4x2</b></sub></td>
  </tr>
</table>

---

## Widgets (32)

- **Gothic ASCII Eye** (`2×2`, animated) — procedural gothic eye inspired by [`excepterr/asciieye`](https://github.com/excepterr/asciieye) (saccades, blinks, `Ash / Crimson / Violet / Rose`)
- **Lightning Sound String** (`4×2` / `4×1`, animated) — always-vibrating electric lightning string + live audio waveform arcs (tap to switch `Tesla / Dual / Surge`)
- **Cava ASCII Bars** (`4×2`, `2×1`, animated) — always-active pure ASCII equalizer (`░▒▓█` + falling peak caps), syncs live FFT when music plays & pauses on screen off
- **ASCII Donut & 3D Shapes** (`2×2`, animated) — classic `donut.c` torus, 3D shaded cube & pyramid (`.,-~:;=!*#$@`, tap to switch)
- **Crypto / Currency Ticker** (`2×1` & `4×2`) — live `BTC`, `TON`, `ETH` & `USD/RUB` rates with 24h ASCII sparkline & `%` change (CoinGecko + Binance/CBR, keyless)
- **Btop / Htop Monitor** (`4×2`, `2×2`) — tap to cycle 3 modes: **Per-core CPU & Net**, **Top Processes (`/proc` + PSS)** & **Battery Power (`mA` / `W`)**
- **Anime Dance** (`2×2`, animated) — 5 tap-cycled styles: **Idol Twin-Tail**, **Cyber Diva**, **Cafe Maid**, **Kitsune Shrine** & **Neko**
- **Meme Cats** (`2×2`, animated) — spinning/vibing meme cats (`OIIA`, `Maxwell`, `Pop Cat`, `Bongo Cat`)
- **Mini Fastfetch** (`4×2`, `2×2`) & **Distro Logo** (`2×2`) — compact Android/Linux specs & tap-to-switch logos (`Android`, `Arch`, `Nix`, `Void`, `Gentoo`)
- **ASCII Bonsai** (`2×2`, animated) — `cbonsai`-style swaying bonsai (tap for Sakura colors / mono)
- **Netstat & Ping** (`4×2`, `2×2`) — local IP, network, VPN/proxy & tap-to-ping `1.1.1.1`
- **Action Toggle** (`2×2`) — `[ON/OFF]` switch for Torch, Wi-Fi Panel or Termux
- **Game of Life** (`2×2`) & **Entropy RNG** (`2×2`) — interactive Conway automaton & `D20 / COIN / HEX32`
- **GitHub Contributions** (`2×1`, `4×2`, `4×3`), **Weather** (`2×1` & `4×2`, tap `°C/°F`), **System Telemetry 5×** (`4×2`, tap segmented/ASCII bars)
- **Clock & Chronos** (`4×2`, tap `24H/12H`), **World Zones** (`4×2`), **Year Dot-Matrix** (`4×2`), **Calendar & Countdown** (`2×2`), **Moon & Solar** (`2×2`)
- **Focus Pomodoro** (`2×2`), **Habit Matrix** (`4×2`), **Tally Counter** (`2×2`), **Terminal Notes** (`4×2`, tap clean/numbered), **Dev Quotes** (`4×2`)

---

## Themes, Optimization & Updates

- **Themes:** `AUTO` (Dark/Light) · `OLED` · `PAPER` · `GLASS` · **ASCII Scales:** `░▒▓█` · `.:+*#` · `·∘○●` · **CRT Scanlines:** `ON / OFF`
- **Battery & Memory:** all animations pause automatically on `SCREEN_OFF` and resume only on `USER_PRESENT`; pure-text widgets send zero Bitmaps over Binder; `CavaService` runs off Main Thread with reusable `PorterDuff.Mode.CLEAR` buffers and 2.6s silence auto-sleep.
- **Auto-Updates:** checks `zen-dix/mono-ascii` GitHub Releases, downloads the APK in-app with `%` progress, and automatically opens the Android installer prompt.

---

## Install / Build

- **Download APK:** [**mono-ascii-widgets-v2.0.apk (Latest Release)**](https://github.com/zen-dix/mono-ascii/releases/latest)
- **Build from source:**
  ```bash
  bash build.sh
  ```

---

> Vibecoded with AI · MIT License
