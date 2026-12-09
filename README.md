<div align="center">
  <img src="docs/img/app-face.png" width="320" alt="Chip on a phone: glowing cyan pixel eyes and a small mouth on a black screen, above the clock, weather and air-quality pill">
</div>

<h1 align="center">Chip</h1>

<p align="center">
  <b>The Android revival of DeskBuddy — same face, same pack, now an app you install.</b><br>
  A pixel-art desk buddy for your phone: no Termux, no Termux:API, no kiFOSSk, no browser "Install app" step —<br>
  with a Windows companion that links the phone to your laptop.
</p>

<p align="center">
  <sub>Face, art, bridge and dashboard by <a href="https://github.com/Shriaman2005">Aman Shrivastava</a> ·
  revived as a real Android app by <a href="https://github.com/Pixel-Yuvi">Pixel-Yuvi</a></sub>
</p>

<p align="center">
  <a href="https://github.com/Shriaman2005/deskbuddy"><img alt="A revival of DeskBuddy, by Aman Shrivastava" src="https://img.shields.io/badge/original-DeskBuddy%20by%20Aman%20Shrivastava-0a6673?style=for-the-badge&labelColor=0b1f24"></a>
  <img alt="Android 7+" src="https://img.shields.io/badge/android-7.0%2B-0a6673?style=for-the-badge&labelColor=0b1f24">
  <img alt="Version 1.3.9" src="https://img.shields.io/badge/version-1.3.9-0a6673?style=for-the-badge&labelColor=0b1f24">
  <img alt="Windows companion" src="https://img.shields.io/badge/windows-.NET%208-0a6673?style=for-the-badge&labelColor=0b1f24">
  <img alt="MIT licence" src="https://img.shields.io/badge/licence-MIT-0a6673?style=for-the-badge&labelColor=0b1f24">
  <img alt="No telemetry" src="https://img.shields.io/badge/telemetry-none-0a6673?style=for-the-badge&labelColor=0b1f24">
</p>

<p align="center">
  <a href="android/Chip-1.3.9-debug.apk"><b>⬇ Download Chip 1.3.9 (APK, for the phone)</b></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/Pixel-Yuvi/chip/releases/download/v1.3.9/Chip-1.3.9-windows.exe"><b>⬇ Chip 1.3.9 for Windows (EXE)</b></a>
  &nbsp;·&nbsp;
  <a href="https://github.com/Pixel-Yuvi/chip/releases/tag/v1.3.9">All files and source</a>
  &nbsp;·&nbsp;
  <a href="#install">Install</a>
  &nbsp;·&nbsp;
  <a href="#link-it-to-your-laptop">Laptop link</a>
  &nbsp;·&nbsp;
  <a href="#build-from-source">Build</a>
  &nbsp;·&nbsp;
  <a href="#versions">Versions</a>
  &nbsp;·&nbsp;
  <a href="#the-original-and-the-credit">Credits</a>
</p>

<p align="center">
  Like Chip? <a href="https://github.com/Shriaman2005/deskbuddy"><strong>Give Aman's original a ⭐</strong></a>
  — the face, the motion, the bridge and the dashboard are his work.
</p>

<p align="center">
  <img src="docs/img/chip-tabs.gif" width="80%" alt="Chip types, bobs to music with headphones, then shows the LED visualizer, clock, laptop stats and Pomodoro timer">
</p>

<img src="docs/img/readme/divider.svg" width="100%" alt="">

## Start here

1. **Install.** Download [`android/Chip-1.3.9-debug.apk`](android/Chip-1.3.9-debug.apk) and tap it on an
   Android 7 or newer phone. Allow "install unknown apps" for the app you opened it from.
2. **Open Chip.** The face fills the screen. Swipe for the clock, timers and laptop screens; long-press the icon
   for **Settings**.
3. **Link your PC (optional).** Run `Chip.exe` on the laptop, press **Pair phone**, then on the phone open
   **Settings → Scan QR**. Laptop stats, music and typing along come alive.

That is the whole setup. No account, no sign-in, nothing runs while Chip is closed. The laptop can change its
Wi-Fi address later — Chip finds it again by itself, with no second scan. MIT licence: use it, change it, share it.

## What it is

Chip is the face from [DeskBuddy](https://github.com/Shriaman2005/deskbuddy) by **Aman Shrivastava** — the pixel-art buddy with
blinking eyes, a clock, laptop stats, music controls, timers and alerts. Upstream, getting it onto a phone takes
kiFOSSk as a kiosk browser plus Termux with Termux:API for the things a web page cannot do by itself (torch,
speech, battery, notifications).

This repository removes both. It keeps the exact same face page (`phone/www`, copied into the app at build time,
never forked) and wraps it in a native Android app that answers the same `/api/*` calls in Java. The result is a
normal APK you install once, and a normal app icon in your launcher.

<p align="center">
  <sub>The app on a 390 × 844 phone screen — eyes, the clock/weather pill, and the page dots.</sub>
</p>

<table align="center">
  <tr>
    <th width="50%" align="center">Typing along</th>
    <th width="50%" align="center">Headphones while music plays</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/chip-typing.gif" alt="Chip typing along with the laptop"></td>
    <td align="center"><img src="docs/img/chip-headphones.gif" alt="Chip bobbing to music with headphones on"></td>
  </tr>
  <tr>
    <th width="50%" align="center">Clock &amp; weather</th>
    <th width="50%" align="center">Laptop stats and music</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/clock.png" alt="Clock and weather screen"></td>
    <td align="center"><img src="docs/img/laptop.png" alt="Laptop stats and music screen"></td>
  </tr>
  <tr>
    <th width="50%" align="center">Pomodoro timer</th>
    <th width="50%" align="center">Music visualizer</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/timer.png" alt="Pomodoro timer screen"></td>
    <td align="center"><img src="docs/img/chip-visualizer.gif" alt="Chip's music visualizer cycling through its styles"></td>
  </tr>
  <tr>
    <th width="50%" align="center">Voice dictation</th>
    <th width="50%" align="center">Eyes follow the cursor</th>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/chip-dictation.gif" alt="After a two-finger hold, the dictated sentence is typed into the laptop"></td>
    <td align="center"><img src="docs/img/chip-cursor-follow.gif" alt="Chip's eyes track the mouse pointer"></td>
  </tr>
</table>

## The original, and the credit

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="laptop/logo/chip-dark.png">
    <img src="laptop/logo/chip-light.png" width="120" alt="Chip's logo, drawn by Aman Shrivastava">
  </picture>
</p>

Chip is [DeskBuddy](https://github.com/Shriaman2005/deskbuddy) by **Aman Shrivastava**
([@Shriaman2005](https://github.com/Shriaman2005)), and it shipped first. The pixel face and its whole motion pack,
the laptop bridge, the dashboard, the skins, the sounds — all his work, MIT licensed. This repository only adds the
Android app and the Windows companion around it, leaves `phone/` and `laptop/` untouched, and keeps his name on the
face it draws. If the revival is useful to you, star his repository first: that is where the soul of Chip lives.

- Original project: [Shriaman2005/deskbuddy](https://github.com/Shriaman2005/deskbuddy)
- His README, kept exactly as it was: [`UPSTREAM-README.md`](UPSTREAM-README.md)
- Licence: MIT © 2026 Aman Shrivastava, in [`LICENSE`](LICENSE)
- What this revival added: [`CHANGELOG.md`](CHANGELOG.md) and [`docs/pairing-ideas.md`](docs/pairing-ideas.md)

## What it does

| | |
| --- | --- |
| **A face with a mood** | Glowing pixel eyes that blink, look around and react to taps, on a four-screen swipe deck — face, clock and weather, laptop, timers — with a drawer of apps, toggles and a torch. |
| **Timers that count** | Pomodoro with breaks and a daily goal, a countdown and a stopwatch, all running on the page's own clock. |
| **Alerts and speech** | Chime, beep, alarm and ping sounds generated from upstream's formulas, torch blinking, spoken reminders and app-scoped night dimming. |
| **Dictation** | Hold the face with two fingers and talk; the words are typed where you ask. |
| **The laptop half** | CPU/RAM/GPU/battery rings, now-playing with media keys, typing along, the audio visualizer and dictation typed into your laptop — served by upstream's bridge, over your own Wi-Fi. |
| **Normal app behaviour** | A launcher icon, an app-scoped settings screen, crash auto-restart, and nothing running while Chip is closed: no notification, no service, no boot receiver. |

## What's in the repository

| Folder | What it is |
| --- | --- |
| `android/` | The app: Gradle + Java, `com.deskbuddy.chip` 1.3.9, Android 7+ (`minSdk 24`, `targetSdk 34`). Ships the built `Chip-1.3.9-debug.apk`. |
| `windows/` | `Chip.exe`: a .NET 8 WPF window that runs and supervises `laptop/bridge.py`, opens the bridge's own dashboard inside WebView2, and shows the pairing code as a QR code. |
| `laptop/`, `phone/` | Upstream DeskBuddy, untouched — so the laptop dashboard's **Update now** keeps working. |
| `docs/` | Screenshots, the animated README art in `docs/img/readme/`, and `pairing-ideas.md`. |
| `UPSTREAM-README.md` | The original DeskBuddy README, as it was before this packaging. |

Nothing in `laptop/` or `phone/` is modified: the app and the companion are additions.

<img src="docs/img/readme/divider.svg" width="100%" alt="">

## Install

1. Download **[`android/Chip-1.3.9-debug.apk`](android/Chip-1.3.9-debug.apk)** (about 600 KB).
2. Get it onto the phone — USB, a message to yourself, or serve the folder from your laptop
   (`py -3 -m http.server 8000`, then open `http://<laptop-ip>:8000/` on the phone) — and tap it.
   Allow "install unknown apps" for whatever you opened it from.
3. Open **Chip**. It runs fullscreen and keeps the screen on.

The APK is debug-signed, so Play Protect may ask you to confirm the install. Chip runs only while it is open: no
ongoing notification, nothing started at boot, no battery-optimisation prompt, and the page's timers pause while
you are away and carry on when you come back. Permissions are asked only when something needs one:

- **Location** — the Wi-Fi name on the status card and the weather place both need it. Deny it and everything
  else works; a place can also be typed in by hand.
- **Microphone** — the first time you hold the face with two fingers, never before.
- **Camera** — only the torch, and the QR scanner while you pair the laptop.

Optional: make Chip your home app (Settings → Apps → Default apps → Home app) to use it as a launcher.

### Settings

Long-press Chip's icon in the launcher and pick **Settings**. It is drawn with the face's own font, palette and
pixel boxes, and holds the two things that belong to the phone rather than the laptop:

- **Weather place** — **Use my location** takes a fix from the phone and saves the town it names; type a city and
  press **Use city** instead if you prefer; **Clear** goes back to the place `config.js` ships with. The face
  reloads and fetches the new forecast. With a laptop connected, the dashboard's own place still wins, as
  upstream intends.
- **Laptop address** — the pairing URL, with **Test** asking the laptop for `/stats` before you save it, and
  **Scan QR** to fill it in from the code Chip for Windows shows. **Find the PC again** repeats the search the
  app runs by itself, for when you want the answer now.

## Link it to your laptop

Optional, but it is where the laptop screens, music and typing along come from. `laptop/bridge.py` only listens on
`127.0.0.1:8765`, and this app has no ssh client, so a small proxy on the laptop carries it over your home Wi-Fi.

<p align="center">
  <img src="docs/img/readme/flow.svg" width="100%" alt="A phone on the left reaches a laptop on the right over the home Wi-Fi with one pairing code">
</p>

**With the Windows app** (`windows/README.md`):

1. Run `Chip.exe`. It finds the Chip folder (asking once if the exe lives elsewhere), starts the bridge, opens the
   dashboard, and has a **Pair phone** button that shows the link as a QR code.
2. On the phone: long-press Chip's icon → **Settings** → **Scan QR** — the scanner saves the address and the same
   settings page comes back with it filled in. No camera? Paste the address and press **Test**, then **Save**.
3. Allow `Chip.exe` through Windows Firewall on private networks when asked, or the phone cannot connect.

**On any other laptop** (`android/README.md`):

```shell
python android/bridge-lan.py
```

It prints a URL such as `http://192.168.1.5:8766/ab12cd34`; scan its QR code or paste the address into **Laptop
address** → **Test** → **Save**.

Either way, the token in the path is the whole authorisation — keep it on your own Wi-Fi, and press **New code**
(or restart the script) if it leaks. Both proxies forward to the same untouched `laptop/bridge.py`.

**When the PC's address changes** — a new DHCP lease after a few hours, or another network — the link does not need
a new QR code. The port and the code stay the same, so the phone asks every address on its own Wi-Fi for
`/<code>/stats` and uses the one that answers. It does this by itself while the face is open (a few seconds after a
failed knock, then every 30 s, and once a minute while the PC stays away), saves the new address and reloads the
page with it. Settings' **Find the PC again** button runs the same search on demand. This works on the same Wi-Fi;
if the phone joined a different network, pair again.

<p align="center">
  <img src="docs/img/readme/terminal.svg" width="100%" alt="A terminal: the APK builds, Chip.exe starts, prints its link address and the dashboard URL">
</p>

<img src="docs/img/readme/divider.svg" width="100%" alt="">

## Build from source

<details open>
<summary><b>Android</b> — JDK 17, Android SDK platform 34, build-tools 34.0.0</summary>

Gradle finds the SDK through `ANDROID_HOME` (or an `android/local.properties` holding `sdk.dir=`):

```shell
cd android
./gradlew assembleDebug
```

The APK lands in `android/app/build/outputs/apk/debug/app-debug.apk`, and the same run refreshes
`android/Chip-1.3.9-debug.apk` — the file the releases ship. `VERSION` at the repo root sets the app's version
name, and the face page is copied from `phone/www` into `assets/www` by a Gradle task at build time.
</details>

<details open>
<summary><b>Windows companion</b> — the .NET 8 SDK</summary>

```shell
cd windows
dotnet build Chip.Windows -c Release
Chip.Windows\bin\Release\net8.0-windows\Chip.exe
```

For a single file you can keep anywhere (the Desktop, say), publish it; the result needs only the .NET 8 Desktop
Runtime:

```shell
dotnet publish Chip.Windows -c Release -r win-x64 --self-contained false -p:PublishSingleFile=true
```

The bridge itself needs Python 3.12+ with `psutil` — either from running `Install Chip.cmd` once, or a normal
Python install with `pip install -r laptop/requirements.txt`.
</details>

<details>
<summary><b>How it works</b> — what replaced Termux, line by line</summary>

| Upstream Termux setup | In this app |
| --- | --- |
| `phone/server.py` under Termux | A loopback HTTP server inside the app on `127.0.0.1:8080`, same routes, same `Host`/`Origin` guard, `Cache-Control: no-cache` |
| `termux-battery-status`, `termux-wifi-connectioninfo` | `Battery.java` |
| `termux-tts-speak`, `termux-torch`, `termux-brightness` | `Speaker.java`, `Torch.java`, and the app window's own brightness (no `WRITE_SETTINGS`) |
| `alert.py` sounds | `Sounds.java`, the same formulas, played with `AudioTrack` |
| `dictation.py` + whisper.cpp | `Dictation.java`, Android's speech recogniser |
| kiFOSSk kiosk + Termux:Boot | Immersive fullscreen WebView that runs while it is open; nothing at boot |
| The ssh tunnel to `bridge.py` | A token-in-path LAN proxy (`windows/` or `android/bridge-lan.py`) |

The page, the service worker and every `/api/*` call are exactly upstream's, so the app and the Termux setup stay
in sync. Details and the differences from the Termux version are in [`android/README.md`](android/README.md) and
[`windows/README.md`](windows/README.md).
</details>

## Privacy

No accounts, no analytics, no telemetry. The app talks to the network only for the laptop link when you set one up;
the face's weather and air-quality strip is upstream's own public weather lookup. Location permission is used to
read the Wi-Fi name and to find your weather place and for nothing else, the microphone opens only while you
dictate, and the camera is only the torch plus the QR scanner while you pair. Settings stay on the device
(`%APPDATA%\Chip\windows.json` on the laptop, shared preferences on the phone).

## Versions

- **v1.3.9 — stable** (tag [`v1.3.9`](https://github.com/Pixel-Yuvi/chip/releases/tag/v1.3.9)) — the current release: Chip
  1.3.9, with the licence text inside both built files.
- **v1.3.8** (tag [`v1.3.8`](https://github.com/Pixel-Yuvi/chip/releases/tag/v1.3.8)) — Chip 1.3.8, with the update
  check in both apps, the CI build of both apps, and contributor files.
- **v3** (tag [`v3`](https://github.com/Pixel-Yuvi/chip/releases/tag/v3)) — Chip 1.3.7, with QR pairing in both
  directions, the in-app settings page, and a laptop link that finds the PC again by itself when its Wi-Fi address
  changes.
- **v2** (tag [`v2`](https://github.com/Pixel-Yuvi/chip/releases/tag/v2)) — the earlier release: the same APK as v1,
  plus this README, the icon and the phone screenshot.
- **v1** (tag [`v1`](https://github.com/Pixel-Yuvi/chip/releases/tag/v1)) — the first complete build of the same
  app and companion.

What changed between them: [`CHANGELOG.md`](CHANGELOG.md). Pairing ideas still open:
[`docs/pairing-ideas.md`](docs/pairing-ideas.md).

## Credits and licence

Chip is [DeskBuddy](https://github.com/Shriaman2005/deskbuddy) by **Aman Shrivastava**
([@Shriaman2005](https://github.com/Shriaman2005)) — the face, the art, the laptop bridge and the phone page are
his, under the MIT licence in [`LICENSE`](LICENSE) © 2026 Aman Shrivastava. This repository adds the Android app in
`android/` and the Windows companion in `windows/`, and leaves the upstream files untouched. His art was designed
in Claude Design; the pixel font is VT323, weather and air quality come from [Open-Meteo](https://open-meteo.com/),
and speech from [whisper.cpp](https://github.com/ggml-org/whisper.cpp).

<p align="center">
  <img src="docs/img/readme/footer.svg" width="100%" alt="Chip asleep — made of pixels, MIT licence">
</p>
