# MONO//ASCII

```text
 __  __  ___  _   _  ___    ____  ____    _    ____   ____ ___ ___
|  \/  |/ _ \| \ | |/ _ \  / / / / ___|  / \  / ___| / ___|_ _|_ _|
| |\/| | | | |  \| | | | |/ / /  \___ \ / _ \ \___ \| |    | | | |
| |  | | |_| | |\  | |_| / / /    ___) / ___ \ ___) | |___ | | | |
|_|  |_|\___/|_| \_|\___/_/_/    |____/_/   \_\____/ \____|___|___|
```

[![Download APK v2.2.0](https://img.shields.io/badge/Download-APK%20v2.2.0-FAFAFA?style=for-the-badge&logo=android&logoColor=09090B)](https://github.com/zen-dix/mono-ascii/releases/latest)
[![Releases](https://img.shields.io/badge/GitHub-Releases-18181B?style=for-the-badge&logo=github)](https://github.com/zen-dix/mono-ascii/releases)

![Vibecoded](https://img.shields.io/badge/100%25-Vibecoded-09090B?style=flat-square)
![Platform](https://img.shields.io/badge/Android-8.0%2B%20(All%20ROMs)-18181B?style=flat-square)
![Widgets](https://img.shields.io/badge/Widgets-38-27272A?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-09090B?style=flat-square)

> **Direct Download:** [**mono-ascii-widgets-v2.2.apk**](https://github.com/zen-dix/mono-ascii/releases/latest) ([All Releases](https://github.com/zen-dix/mono-ascii/releases)) · `Android 8.0+` (`API 26–35`)

**Modern monochrome, accent-customizable & live animated ASCII widgets for Android** (OneUI, HyperOS/MIUI, ColorOS, Pixel, AOSP).  
Pure **vibecode** experiment — built directly on-device with zero external libraries or Gradle bloat (`aapt2` + `javac` + `d8` + `apksigner`).  
Every widget features live animations when the screen is unlocked (auto-pausing on `SCREEN_OFF`), custom RGB/HEX accent support, and tap-to-toggle modes right on the home screen.

---

## Previews

<table>
  <tr>
    <td align="center"><img src="screenshots/01-home-btop.png" width="145" alt="Home Btop" /><br/><sub><b>Home · Btop Cores</b></sub></td>
    <td align="center"><img src="screenshots/02-home-github-arch.png" width="145" alt="Home GitHub & Arch" /><br/><sub><b>Home · GitHub & Arch</b></sub></td>
    <td align="center"><img src="screenshots/03-home-lightning-eye.png" width="145" alt="Home Lightning & Eye" /><br/><sub><b>Home · Tesla Arc & Eye</b></sub></td>
    <td align="center"><img src="screenshots/04-studio-config.png" width="145" alt="Studio Config" /><br/><sub><b>Studio · Config</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="screenshots/05-eye-lightning-3d.png" width="145" alt="Eye, Lightning & 3D" /><br/><sub><b>Gothic Eye · Arc · 3D</b></sub></td>
    <td align="center"><img src="screenshots/06-crypto-btop-anime.png" width="145" alt="Crypto, Btop & Anime" /><br/><sub><b>Crypto · Btop · Kitsune</b></sub></td>
    <td align="center"><img src="screenshots/07-cava-bonsai-arch.png" width="145" alt="Arch, Bonsai & Cava" /><br/><sub><b>Arch · Bonsai · Cava</b></sub></td>
    <td align="center"><img src="screenshots/08-weather-github.png" width="145" alt="Weather & GitHub" /><br/><sub><b>Weather · GitHub 2x1/4x2</b></sub></td>
  </tr>
</table>

---

## Widgets (38)

- **ASCII Pet // Tamagotchi Neko** (`2×2`, interactive) — animated cyber-kitty that blinks, wags its tail, hops & levels up as you tap `[FEED]` or `[PET ♥]`
- **Cozy Hearth & Scenes** (`2×2`, animated) — 12-frame crackling campfire, neon rain window & warp starfield (tap to cycle)
- **Disk & RAM Storage Gauge** (`2×2` / `4×2`, live) — internal `/data` usage, RAM, ZRAM/Swap & page cache from `/proc/meminfo` (tap to switch views)
- **Chrono Stopwatch** (`2×2`, live) — hardware-ticking native `Chronometer` stopwatch with `[▶ START]`, `[❚❚ PAUSE]` & `[↺ RST]`
- **Singularity // Black Hole** (`2×2`, animated) — procedural *Interstellar*-style relativistic black hole with spinning accretion disk, gravitational lensing halo & starfield (tap to switch `Mono / Amber / Cyan`)
- **CMatrix Rain** (`2×2`, animated) — classic falling digital terminal rain (tap to cycle `Green / Mono / Cyan`)
- **Gothic ASCII Eye** (`2×2`, animated) — procedural gothic eye inspired by [`excepterr/asciieye`](https://github.com/excepterr/asciieye) (saccades, blinks, `Ash / Crimson / Violet / Rose`)
- **Lightning Sound String** (`4×2` / `4×1`, animated) — razor-sharp vibrating electric arc + live audio forks (tap to switch `Tesla / Dual / Surge`)
- **Cava Audio Visualizer** (`4×2`, `2×1`, animated) — 4 tap-cycled modes including **ASCII Blocks** (`░▒▓█`), **Mirror Wave**, **Terminal Peak**, and classic **Rounded Bars** (`cava // bars`)
- **Mini Fastfetch** (`4×2` / `4×3`) & **Distro Logo** (`2×2`) — larger, bolder terminal card with editable `user@host`, 7 distro logos (`Android`, `Arch`, `Nix`, `Void`, `Gentoo`, `Ubuntu`, `Debian`), `/data` disk, RAM, battery temp & Fastfetch swatches
- **ASCII Donut & 3D Shapes** (`2×2`, animated) — classic `donut.c` torus, 3D shaded cube & pyramid (`.,-~:;=!*#$@`, tap to switch)
- **Crypto / Currency Ticker** (`2×1` & `4×2`) — live `BTC`, `TON`, `ETH` & `USD/RUB` rates with 24h ASCII sparkline & `%` change (CoinGecko + Binance/CBR, keyless)
- **Btop / Htop Monitor** (`4×2`, `2×2`) — tap to cycle 3 modes: **Per-core CPU & Net**, **Top Processes (`/proc` + PSS)** & **Battery Power (`mA` / `W`)**
- **Anime Dance** (`2×2`, animated) & **Meme Cats** (`2×2`, animated) — 5 anime dance styles (`Idol`, `Diva`, `Maid`, `Kitsune`, `Neko`) + meme cats (`OIIA`, `Maxwell`, `Pop Cat`, `Bongo Cat`)
- **ASCII Bonsai** (`2×2`, animated), **Netstat & Ping** (`4×2`, `2×2`), **Action Toggle** (`2×2`), **Game of Life** (`2×2`), **Entropy RNG** (`2×2`)
- **GitHub Contributions** (`2×1`, `4×2`, `4×3`), **Weather** (`2×1` & `4×2`), **System Telemetry 5×** (`4×2`)
- **Clock & Chronos** (`4×2`), **World Zones** (`4×2`), **Year Dot-Matrix** (`4×2`), **Calendar & Countdown** (`2×2`), **Moon & Solar** (`2×2`)
- **Focus Pomodoro** (`2×2`), **Habit Matrix** (`4×2`), **Tally Counter** (`2×2`), **Terminal Notes** (`4×2`), **Dev Quotes** (`4×2`)

---

## Themes, Accent Picker, Live Micro-Animations & Updates

- **Any Accent Color (`01B // ACCENT COLOR`):** pick preset swatches (`MONO`, `GREEN`, `CYAN`, `ROSE`, `VIOLET`, `AMBER`, `ORANGE`, `BLUE`) or **literally any color** using the Hue/Luminance sliders and `#RRGGBB` Hex input — tinting headers, heatmaps, progress bars, sparklines, Cava, Lightning, Clock & more.
- **Universal Live Micro-Animations (`ALIVE: ON/OFF`):** every widget displays a thematic zero-bitmap animated badge/sprite while unlocked, automatically pausing on `SCREEN_OFF`.
- **Clean / No-Header Mode (`CLEAN: ON/OFF`):** hides headers & `↻` badges on art widgets (`Pet`, `Hearth`, `Black Hole`, `CMatrix`, `Eye`, `Donut 3D`, `Lightning`, `Bonsai`, `Anime`, `Meme Cats`, `Cava`, `Distro Logo`).
- **Themes:** `AUTO` · `OLED` · `PAPER` · `GLASS` · **ASCII Scales:** `░▒▓█` · `.:+*#` · `·∘○●` · **CRT Scanlines:** `ON / OFF`
- **Auto-Updates:** checks `zen-dix/mono-ascii` GitHub Releases, downloads the APK in-app with `%` progress, and automatically opens the Android installer prompt.

---

## Install / Build

- **Download APK:** [**mono-ascii-widgets-v2.2.apk (Latest Release)**](https://github.com/zen-dix/mono-ascii/releases/latest)
- **Build from source:**
  ```bash
  bash build.sh
  ```

---

> Vibecoded with AI · MIT License
