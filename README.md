# MONO//ASCII

```text
 __  __  ___  _   _  ___      / // /     _    ____   ____ ___ ___
|  \/  |/ _ \| \ | |/ _ \    / // /     / \  / ___| / ___|_ _|_ _|
| |\/| | | | |  \| | | | |  / // /     / _ \ \___ \| |    | | | |
| |  | | |_| | |\  | |_| | / // /     / ___ \ ___) | |___ | | | |
|_|  |_|\___/|_| \_|\___/ / // /     /_/   \_\____/ \____|___|___|
```

[![Download v2.9](https://img.shields.io/badge/Download-v2.9%20APK-FAFAFA?style=for-the-badge&logo=android&logoColor=09090B)](https://github.com/zen-dix/mono-ascii/releases/latest)
[![Releases](https://img.shields.io/badge/GitHub-Releases-18181B?style=for-the-badge&logo=github)](https://github.com/zen-dix/mono-ascii/releases)

![Widgets](https://img.shields.io/badge/Widgets-52-18181B?style=flat-square)
![Android](https://img.shields.io/badge/Android-8.0%2B-18181B?style=flat-square)
![Vibecode](https://img.shields.io/badge/100%25-Vibecode-09090B?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-09090B?style=flat-square)

Minimalist monochrome, Material 3 & custom-accent ASCII widgets for Android (`OneUI`, `HyperOS`, `ColorOS`, `Pixel`, `AOSP`) — zero emojis, pure terminal aesthetic.  
Pure **vibecode** project written in raw Java + XML (`aapt2` + `javac` + `d8` + `apksigner`) with zero external libraries.

---

## Previews

<p align="center">
  <img src="screenshots/demo.gif" width="190" alt="Live One UI Home Screen Demo" /><br/>
  <sub><b>Live Demo · One UI Home (Tweaked Accent & Animations)</b></sub>
</p>

<table>
  <tr>
    <td align="center"><img src="screenshots/01-studio-accent.png" width="135" alt="Studio Color Picker" /><br/><sub><b>Studio · Accent Picker</b></sub></td>
    <td align="center"><img src="screenshots/02-widgets-violet.png" width="135" alt="Violet Accent Widgets" /><br/><sub><b>Violet · #A78BFA</b></sub></td>
    <td align="center"><img src="screenshots/03-widgets-mono.png" width="135" alt="Pure Mono Widgets" /><br/><sub><b>Pure Monochrome</b></sub></td>
    <td align="center"><img src="screenshots/04-cava-netstat-life.png" width="135" alt="Orange Cava and Netstat" /><br/><sub><b>Orange · #FF6B00</b></sub></td>
    <td align="center"><img src="screenshots/05-cal-notes-quotes.png" width="135" alt="Emerald Green Widgets" /><br/><sub><b>Emerald · #4ADE80</b></sub></td>
  </tr>
</table>

---

## In-App Colors, Constructor & Media Studio

You don't have to stick to black & white — **all colors and custom layouts can be customized directly inside the app** (`01B // ACCENT`, `WIDGET CONSTRUCTOR`):

- **4 Standalone Resizable Linux Eye-Candy Widgets (`2×1` -> `4×3`):**
  - **Lavat 1:1 Lamp ([`AngelJumbo/lavat`](https://github.com/AngelJumbo/lavat) port):** exact inverse-square metaball equation (`sumConst = 0.0225`, `sumConst2 = sumConst * (1 + 0.25 * rim)`), crisp **half-block (`▀`/`▄`/`█`)** rendering, `CLASSIC`, `GRADIENT -g`, `RED/YEL`, and `ASCII -F "@#"` modes.
  - **Asciiquarium:** swimming ASCII fish, rising bubbles, swaying kelp, sandy floor — scales dynamically with more fish lanes and whale silhouette when enlarged (`OCEAN` / `ABYSS` / `CORAL`).
  - **Pipes.sh:** orthogonal twisting terminal pipes with fading trails and glowing heads (`MULTI` / `ACCENT` / `DOUBLE`).
  - **SL Steam Train:** classic Unix `sl` locomotive adding extra wagons (`[MONO]`, `[LINUX]`, `[ASCII]`) when widened and starry skies + headlight beam when stretched tall.
- **Launcher Picker Groups (`[1 STUDIO]` .. `[6 INFO]`):** all **52 widgets** are prefixed by group (`[1 STUDIO]`, `[2 SYS]`, `[3 VFX]`, `[4 PET]`, `[5 XMAS]`, `[6 INFO]`) so OneUI, Pixel Launcher, HyperOS, and Nova cluster them cleanly in order and let you search by group name.
- **Visual Widget Constructor (`+ OPEN CUSTOM WIDGET CONSTRUCTOR`):** build your own 1- or 2-column TUI widget (`Custom TUI Widget`) with live animated canvas preview (`4×2` / `2×2` / `4×3`), **6 quick templates**, editable blocks (`CLOCK`, `TEXT`, `BAR`, `CMATRIX`, `CAVA`, `WAVE`, `STARS`, `SPARK`, `WEATHER`, `GITHUB`, `CRYPTO`, `DIVIDER`, `DOTS`), and customizable borders (`ROUNDED`, `SHARP`, `DASHED`, `NONE`).
- **Photo & Video -> High-Detail ASCII Art (`4 Slots`):** import **photos or short videos** directly from your **Gallery** into 4 independent slots. Photos render crisp and clean with **no effects by default (`FX: NONE`)**, with an optional **Starry-Sky twinkle (`FX: STARS`)** toggle; videos extract **12 smooth frames** and play natively in **`1:1 Color`**, **`Mono`**, or **`Accent`** (`SCREEN_OFF` auto-pause). Tap the widget to cycle slots or corner to cycle color mode.
- **Categorized & Sortable Widget Browser:** filter all **52 widgets** across **7 category tabs** (`ALL`, `STUDIO & MEDIA`, `SYSTEM & CLI`, `AUDIO & VFX`, `PETS & FUN`, `HOLIDAY`, `INFO & DAILY`), cycle sorting (`GROUPED`, `A-Z`, `SIZE`), or search live by name/feature.
- **Material 3 Dynamic (`Android 12+`):** pick `M3 A1`, `M3 A2`, or `M3 A3` directly from your live wallpaper palette, auto-adapting to light/dark themes.
- **Pure `MONO` or Custom RGB:** pick quick swatches, fine-tune with **HUE / LUM** sliders, or enter any **`#RRGGBB` Hex** code — tinting Studio UI and all 52 widgets simultaneously.
- **Surface Themes & Display:** `AUTO`, `OLED`, `PAPER`, `GLASS`, custom ASCII glyphs, **7 Fastfetch distro logos**, **`CLEAN`**, **`CRT`**, and **`ALIVE`** animations (`SCREEN_OFF` auto-pause), plus full-screen OTA update screen when new releases publish.
- **Per-Widget Inline Controls:** configure **Currencies & Crypto** (`26` selectable coins/fiat pairs + `$`/`₽`/`€` quote currency across `4` slots), **World Zones** (`21` selectable cities), and **Chronos** (`24H/12H` & `TZ2`) directly under their widget cards without cluttering settings.

---

## Widgets (52)

| Group | Included Widgets |
| :--- | :--- |
| **`[1 STUDIO]`** | **Custom TUI Widget** (`4×2` resizable — DIY constructor + animated `CMatrix`/`Cava`/`Wave`/`Stars` blocks), **Photo & Video -> ASCII** (`2×2` / `4×2` — 4 gallery photo/video slots, `1:1 Color` / `Mono` / `Accent`, `FX: NONE` default + optional `FX: STARS` + 12-frame video playback) |
| **`[2 SYS]`** | **TUI System Logs (`dmesg` / `journalctl`)** (`4×2` live events), **Mini Fastfetch** (`4×2`, `4×3`), **Distro Logo** (`2×2`), **Btop** (`4×2`, `2×2`), **Telemetry 5×**, **Disk & RAM** (`2×2`, `4×2`), **Netstat & Ping**, **Action Toggle**, **Chrono Stopwatch** |
| **`[3 VFX]`** | **Lavat 1:1 Lamp** (`2×1` -> `4×3` — exact `AngelJumbo/lavat` half-block port), **Asciiquarium** (`2×1` -> `4×3`), **Pipes.sh** (`2×1` -> `4×3`), **SL Steam Train** (`2×1` -> `4×3`), **Cava Visualizer** (`4×2`, `2×1`), **Lightning String** (`4×2`), **Water Ripple & Perlin 3D Terrain** (`4×2` · `.:-=+*#%@`), **Retro CRT TV `LT-99`** (`2×2`), **Singularity Black Hole** (`2×2`), **CMatrix** (`2×2`), **ASCII Donut & 3D** (`2×2`), **Gothic Eye** (`2×2` · [`asciieye`](https://github.com/excepterr/asciieye)), **Cozy Hearth** (`2×2`), **Game of Life** (`2×2`) |
| **`[4 PET]`** | **ASCII Coder Pet** (`2×2` — types code, sips coffee & sleeps `zZz` <20% battery), **Cyber-Neko Pet** (`2×2`), **Anime Dance** (`2×2`), **Meme Cats** (`2×2`), **ASCII Bonsai** (`2×2`) |
| **`[5 XMAS]`** | **Holiday Garland** (`4×1`), **Holiday Tree** (`2×2`), **Frost Snowman** (`2×2`), **Snowball Fight** (`4×2`) |
| **`[6 INFO]`** | **ASCII Weather Art** (`2×1`, `4×2` — animated rain `/`, snow `*`, drifting clouds `(~)`), **Multi-Currency & Crypto** (`2×1`, `4×2` — 26 selectable assets), **GitHub** (`2×1`, `4×2`, `4×3`), **Clock & Selectable World Zones**, **Calendar & Countdown**, **Year Matrix**, **Moon & Solar**, **Focus Pomodoro**, **Habit Matrix**, **Tally Counter**, **Terminal Notes**, **Dev Quotes**, **Entropy RNG** |

---

## Install & Build

- **Download APK:** [**mono-ascii-widgets-v2.9.apk**](https://github.com/zen-dix/mono-ascii/releases/latest) (`Android 8.0+`, `API 26–35`)
- **Auto-Updates:** checks `zen-dix/mono-ascii` GitHub Releases on launch and opens a full-screen terminal updater when a newer release is available.
- **Build from source:**

```bash
bash build.sh
```

> 100% Vibecoded · MIT License
