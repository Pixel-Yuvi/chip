<p align="center">
  <img src="docs/img/app-icon.png" width="104" alt="Chip's app icon: pixel eyes on a laptop, with CHIP underneath">
</p>

<h1 align="center">Chip</h1>

<p align="center">
  <b>A pixel-art desk buddy for your phone.</b><br>
  Chip's face as a real Android app — no Termux, no Termux:API, no kiFOSSk, no browser "Install app" step —<br>
  with a Windows companion that links the phone to your laptop.
</p>

<p align="center">
  <a href="android/Chip-1.3.6-debug.apk"><b>⬇ Download Chip 1.3.6 (APK)</b></a>
  &nbsp;·&nbsp;
  <a href="#install">Install</a>
  &nbsp;·&nbsp;
  <a href="#link-it-to-your-laptop">Laptop link</a>
  &nbsp;·&nbsp;
  <a href="#build-from-source">Build</a>
  &nbsp;·&nbsp;
  <a href="#versions">Versions</a>
</p>

<p align="center">
  <img src="docs/img/app-face.png" width="320" alt="Chip on a phone: glowing cyan pixel eyes and a small mouth on a black screen, above the clock, weather and air-quality pill">
  <br>
  <sub>The app on a 390 × 844 phone screen: eyes, the clock/weather pill, and the page dots.</sub>
</p>

## What it is

Chip is the face from [DeskBuddy](https://github.com/Shriaman2005/deskbuddy) — the pixel-art buddy with
blinking eyes, a clock, laptop stats, music controls, timers and alerts. Upstream, getting it onto a phone takes
kiFOSSk as a kiosk browser plus Termux with Termux:API for the things a web page cannot do by itself (torch,
speech, battery, notifications).

This repository removes both. It keeps the exact same face page (`phone/www`, copied into the app at build time,
never forked) and wraps it in a native Android app that answers the same `/api/*` calls in Java. The result is a
normal APK you install once, and a normal app icon in your launcher.

- **The face**: glowing pixel eyes that blink, look around and react to taps, on a four-screen swipe deck — face,
  clock and weather, laptop, timers — with a drawer of apps, toggles and a torch.
- **Timers**: Pomodoro (with breaks and a daily goal), countdown and stopwatch.
- **Alerts and speech**: chime, beep, alarm and ping sounds generated from upstream's formulas, torch blinking,
  spoken reminders, and app-scoped night dimming.
- **Dictation**: hold the face with two fingers and talk; the words are typed where you ask.
- **The laptop half**: CPU/RAM/GPU/battery rings, now-playing with media keys, typing along, the audio
  visualizer, and dictation typed into your laptop — served by upstream's bridge, over your own Wi-Fi.

## What's in the repository

| Folder | What it is |
| --- | --- |
| `android/` | The app: Gradle + Java, `com.deskbuddy.chip` 1.3.6, Android 7+ (`minSdk 24`, `targetSdk 34`). Ships the built `Chip-1.3.6-debug.apk`. |
| `windows/` | `Chip.exe`: a .NET 8 WPF window that runs and supervises `laptop/bridge.py`, publishes it to your Wi-Fi behind a pairing token, and shows the pairing address as a QR code. |
| `laptop/`, `phone/` | Upstream DeskBuddy, untouched — so the laptop dashboard's **Update now** keeps working. |
| `docs/` | Screenshots and images. |
| `UPSTREAM-README.md` | The original DeskBuddy README, as it was before this packaging. |

Nothing in `laptop/` or `phone/` is modified: the app and the companion are additions.

## Install

1. Download **[`android/Chip-1.3.6-debug.apk`](android/Chip-1.3.6-debug.apk)** (about 300 KB).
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

Optional: make Chip your home app (Settings → Apps → Default apps → Home app) to use it as a launcher.

### Settings

Long-press Chip's icon in the launcher and pick **Settings**. It is drawn with the face's own font, palette and
pixel boxes, and holds the two things that belong to the phone rather than the laptop:

- **Weather place** — **Use my location** takes a fix from the phone and saves the town it names; type a city and
  press **Use city** instead if you prefer; **Clear** goes back to the place `config.js` ships with. The face
  reloads and fetches the new forecast. With a laptop connected, the dashboard's own place still wins, as
  upstream intends.
- **Laptop address** — the pairing URL, with **Test** asking the laptop for `/stats` before you save it.

## Link it to your laptop

Optional, but it is where the laptop screens, music and typing along come from. `laptop/bridge.py` only listens on
`127.0.0.1:8765`, and this app has no ssh client, so a small proxy on the laptop carries it over your home Wi-Fi.

**With the Windows app** (`windows/README.md`):

1. Run `Chip.exe`. It finds the Chip folder (asking once if the exe lives elsewhere), starts the bridge, and shows
   a pairing address next to a QR code.
2. On the phone: long-press Chip's icon → **Settings** → **Laptop address** → **scan the QR code** (or paste the
   address) → **Test** → **Save**.
3. Allow `Chip.exe` through Windows Firewall on private networks when asked, or the phone cannot connect.

**On any other laptop** (`android/README.md`):

```shell
python android/bridge-lan.py
```

It prints a URL such as `http://192.168.1.5:8766/ab12cd34`; paste that into **Laptop address** → **Test** → **Save**.

Either way, the token in the path is the whole authorisation — keep it on your own Wi-Fi, and press **New code**
(or restart the script) if it leaks. Both proxies forward to the same untouched `laptop/bridge.py`.

## Build from source

**Android** — needs JDK 17 and the Android SDK (platform 34, build-tools 34.0.0), with Gradle able to find it
through `ANDROID_HOME` (or an `android/local.properties` holding `sdk.dir=`):

```shell
cd android
./gradlew assembleDebug
```

The APK lands in `android/app/build/outputs/apk/debug/app-debug.apk`, and the same run refreshes
`android/Chip-1.3.6-debug.apk` — the file the releases ship. `VERSION` at the repo root sets the app's version
name, and the face page is copied from `phone/www` into `assets/www` by a Gradle task at build time.

**Windows companion** — needs the .NET 8 SDK:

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

## How it works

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

## Privacy

No accounts, no analytics, no telemetry. The app talks to the network only for the laptop link when you set one up;
the face's weather and air-quality strip is upstream's own public weather lookup. Location permission is used to
read the Wi-Fi name and to find your weather place and for nothing else, the microphone opens only while you
dictate, and the camera permission is
for the torch only — the app never opens a camera preview. Settings stay on the device
(`%APPDATA%\Chip\windows.json` on the laptop, shared preferences on the phone).

## Versions

- **v2 — stable** (tag [`v2`](https://github.com/Pixel-Yuvi/chip/releases/tag/v2)) — the current release: the app
  and the Windows companion, with the docs, icon and screenshot in this README.
- **v1** (tag [`v1`](https://github.com/Pixel-Yuvi/chip/releases/tag/v1)) — the first complete build of the same
  app and companion.

What changed between them: [`CHANGELOG.md`](CHANGELOG.md).

## Credits and licence

Chip is [DeskBuddy](https://github.com/Shriaman2005/deskbuddy) by **Shriaman2005** — the face, the art, the laptop
bridge and the phone page are theirs, under the MIT licence in [`LICENSE`](LICENSE). This repository adds the
Android app in `android/` and the Windows companion in `windows/`, and leaves the upstream files untouched.
