# MONO//ASCII

```text
 __  __  ___  _   _  ___    ____  ____    _    ____   ____ ___ ___
|  \/  |/ _ \| \ | |/ _ \  / / / / ___|  / \  / ___| / ___|_ _|_ _|
| |\/| | | | |  \| | | | |/ / /  \___ \ / _ \ \___ \| |    | | | |
| |  | | |_| | |\  | |_| / / /    ___) / ___ \ ___) | |___ | | | |
|_|  |_|\___/|_| \_|\___/_/_/    |____/_/   \_\____/ \____|___|___|
```

[![Download APK v2.3.0](https://img.shields.io/badge/Download-APK%20v2.3.0-FAFAFA?style=for-the-badge&logo=android&logoColor=09090B)](https://github.com/zen-dix/mono-ascii/releases/latest)
[![Releases](https://img.shields.io/badge/GitHub-Releases-18181B?style=for-the-badge&logo=github)](https://github.com/zen-dix/mono-ascii/releases)

![Vibecoded](https://img.shields.io/badge/100%25-Vibecoded-09090B?style=flat-square)
![Platform](https://img.shields.io/badge/Android-8.0%2B%20(All%20ROMs)-18181B?style=flat-square)
![Widgets](https://img.shields.io/badge/Widgets-39-27272A?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-09090B?style=flat-square)

> **Direct Download:** [**mono-ascii-widgets-v2.3.apk**](https://github.com/zen-dix/mono-ascii/releases/latest) ([All Releases](https://github.com/zen-dix/mono-ascii/releases)) · `Android 8.0+` (`API 26–35`)

**Modern monochrome, full-accent & live animated ASCII widgets for Android** (OneUI, HyperOS/MIUI, ColorOS, Pixel, AOSP).  
Pure **vibecode** experiment — built directly on-device with zero external libraries or Gradle bloat (`aapt2` + `javac` + `d8` + `apksigner`).  
Every single widget strictly adapts to **pure Monochrome or your chosen Accent Color** with smooth whole-widget animations when unlocked (`SCREEN_OFF` auto-pause).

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

## Widgets (39)

- **Anime Silhouette 1×4** (`1×4` / `1×3`, animated) — tall slender shaded ASCII anime portrait with breeze-animated long hair & eye blinks (`Noir / Kitsune / Valkyrie`, tap to cycle)
- **ASCII Pet // Cyber-Neko** (`2×2`, interactive) — 8-frame animated cyber-kitty (`[FEED]` & `[PLAY]` controls, XP leveling)
- **Cozy Hearth & Scenes** (`2×2`, animated) — 12-frame campfire, ambient rain & warp starfield (tap to cycle)
- **Disk & RAM Storage Gauge** (`2×2` / `4×2`, live) — `/data` usage, RAM, ZRAM/Swap & page cache from `/proc/meminfo`
- **Chrono Stopwatch** (`2×2`, live) — native hardware-ticking `Chronometer` (`[▶ START]`, `[❚❚ PAUSE]`, `[↺ RST]`)
- **Singularity // Black Hole** (`2×2`, animated) — *Interstellar*-style rotating relativistic accretion disk & photon ring
- **CMatrix Rain** (`2×2`, animated) — falling digital terminal rain strictly matching Mono/Accent
- **Gothic ASCII Eye** (`2×2`, animated) — procedural eye inspired by [`excepterr/asciieye`](https://github.com/excepterr/asciieye)
- **Lightning Sound String** (`4×2` / `4×1`, animated) — sharp vibrating electric arc (`Tesla / Dual / Surge`)
- **Cava Audio Visualizer** (`4×2`, `2×1`, animated) — 4 styles (`ASCII Blocks`, `Mirror Wave`, `Terminal Peak`, `Rounded Bars`)
- **Mini Fastfetch** (`4×2` / `4×3`) & **Animated Distro Logo** (`2×2`, 8-frame shimmer) — editable `user@host`, 7 distros (`Android`, `Arch`, `Nix`, `Void`, `Gentoo`, `Ubuntu`, `Debian`), `/data`, RAM, temp & palette swatches
- **ASCII Donut & 3D Shapes** (`2×2`, animated), **Crypto Ticker** (`2×1` & `4×2`), **Btop Monitor** (`4×2`, `2×2`)
- **Anime Dance** (`2×2`, animated), **Meme Cats** (`2×2`, animated), **ASCII Bonsai** (`2×2`, animated)
- **Netstat & Ping**, **Action Toggle**, **Game of Life**, **Entropy RNG**, **GitHub (`2×1`/`4×2`/`4×3`)**, **Weather (`2×1`/`4×2`)**, **System Telemetry 5×**, **Clock & World Zones**, **Year Dots**, **Calendar & Countdown**, **Moon & Solar**, **Focus Pomodoro**, **Habit Matrix**, **Tally Counter**, **Terminal Notes**, **Dev Quotes**

---

## Themes, Universal Accent & Whole-Widget Animations

- **Strict Accent / Mono Engine (`01B // ACCENT COLOR`):** choose `MONO` for pure B&W across all 39 widgets, or pick any color via presets, **HUE / LUM sliders**, and **`#RRGGBB` Hex** — updating Studio UI and every widget simultaneously.
- **Whole-Widget Smooth Animations (`ALIVE: ON/OFF`):** clean crossfading top/bottom scanner beams & full-card ASCII shimmer animations across every widget (auto-pauses on `SCREEN_OFF`).
- **Clean / No-Header Mode (`CLEAN: ON/OFF`):** hides titles on art widgets (`Anime 1×4`, `Pet`, `Hearth`, `Black Hole`, `CMatrix`, `Eye`, `Donut 3D`, `Lightning`, `Bonsai`, `Anime Dance`, `Meme Cats`, `Cava`, `Distro Logo`).
- **Auto-Updates:** checks `zen-dix/mono-ascii` GitHub Releases and launches the Android installer automatically.

---

## Install / Build

- **Download APK:** [**mono-ascii-widgets-v2.3.apk (Latest Release)**](https://github.com/zen-dix/mono-ascii/releases/latest)
- **Build from source:**
  ```bash
  bash build.sh
  ```

---

> Vibecoded with AI · MIT License
