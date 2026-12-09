# Releases

Five tags are published. **`v1.3.9` is the stable one — use it.** `v1.3.8`, `v3`, `v2` and `v1` are the earlier releases, kept for
history.

## v1.3.9 — stable (Chip 1.3.9)

`com.deskbuddy.chip` 1.3.9, APK `android/Chip-1.3.9-debug.apk` (debug-signed, Android 7+), and the single-file
`Chip-1.3.9-windows.exe`.

- **The licence is in the built files**: the full MIT text now rides inside the APK (`assets/LICENSE`, copied from
  the repo-root `LICENSE` at build time) and inside Chip.exe, and the exe's version info carries
  `Copyright (c) 2026 Aman Shrivastava`. No behaviour changes.

## v1.3.8 — Chip 1.3.8

`com.deskbuddy.chip` 1.3.8, APK `android/Chip-1.3.8-debug.apk` (debug-signed, Android 7+), and the single-file
`Chip-1.3.8-windows.exe`.

- **Update check in both apps**: Android Settings → **Check for updates** and the Windows **Check for updates**
  button ask GitHub for the newest release, only when the user taps them. A newer release can be opened from the
  app. Nothing checks or downloads in the background.
- **CI builds both apps**: the `apps` job in `.github/workflows/ci.yml` builds the APK (`./gradlew assembleDebug`)
  and `Chip.exe` (`dotnet build Chip.Windows -c Release`) on every push and pull request.
- **Contributor files**: `CONTRIBUTING.md`, issue forms, and a pull request template.

## v3 — Chip 1.3.7

`com.deskbuddy.chip` 1.3.7, APK `android/Chip-1.3.7-debug.apk` (debug-signed, Android 7+). Everything below is in
this release.

- Chip stops when you leave it: the foreground service, the ongoing notification, the boot receiver and the
  battery-optimisation prompt are gone. The page's timers pause while Chip is away and carry on where they were.
- **Settings** (long-press the Chip icon → Settings) is now a page on the app's own server, drawn with the face's
  VT323 font, palette and pixel boxes instead of a plain white dialog.
- **Weather place** can be set on the phone: **Use my location** (a fix from the phone's providers, town name from
  Geocoder) or a typed city (Open-Meteo geocoding); **Clear** returns to `config.js`. The app patches the place
  into the `config.js` it serves to the untouched face page and reloads it.
- **Chip for Windows is the dashboard**: the old cards-and-console window is gone; the app opens the bridge's own
  dashboard in WebView2 at `http://127.0.0.1:8765/`, so every dashboard page and route works as it does in a
  browser. The one piece of chrome is **Pair phone**, which shows the LAN link as a QR code (with Copy and
  Close), and the window stays usable in `--headless` mode.
- **The phone can scan that code**: `QrScanActivity` (ZXing core, camera preview, no Play Services) saves the
  address the QR carries and returns to the page underneath — the same settings page, reloaded with the new
  address, never a second copy on top of it. Reached from Settings' **Scan QR** button or the launcher shortcut.
- **The link heals itself** (1.3.7): when the PC's Wi-Fi address changes — a new DHCP lease after a few hours, a
  different network — the phone finds it again with no second QR scan. The port and the pairing code do not change,
  so `LanFind` asks every address on the phone's own network for `/<code>/stats` and keeps the first that answers
  200; `LinkKeeper` runs that check while the face is open (and only then), saves the new address and reloads the
  page with it. Settings has a **Find the PC again** button for the same search on demand, and the Windows pair
  sheet re-reads this PC's own addresses every time it opens, so the QR code it shows is never stale.
- Permissions: `ACCESS_COARSE_LOCATION` added; `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `WAKE_LOCK`,
  `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS` and `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` removed.

## v2 — the earlier release

The branding and documentation release: everything in `v1`, plus what you need to find, install and pair it. No
behaviour change, and the APK is the same file.

- New top-level `README.md`: the app name, the app icon, a phone screenshot, install steps, the laptop pairing
  guide, build commands, permissions and privacy.
- `docs/img/app-icon.png` (the launcher icon) and `docs/img/app-face.png` (a 390 × 844 capture of the running
  face page).
- This changelog, the `v1`/`v2` tags and their release notes.
- The original DeskBuddy README preserved as `UPSTREAM-README.md` instead of being overwritten.
- Stray APKs at the repo root ignored, so a build leaves `git status` clean.

## v1

The first complete build: the native Android app and the Windows companion.

**Android app** — `com.deskbuddy.chip` 1.3.6 (build 10306), `minSdk 24`, `targetSdk 34`, label "Chip":

- `phone/www` copied into `assets/www` at build time, so the face page is never forked.
- A loopback HTTP server on `127.0.0.1:8080` serving those assets with upstream's `Host`/`Origin` guard, so the
  existing page, service worker and `/api/*` calls work with no JavaScript changes.
- `/api/*` implemented natively: `status` (battery, charging, temperature, torch, Wi-Fi), `brightness`, `say`,
  `alert` and `alert/stop` (torch blink plus the chime/beep/alarm/ping sounds), `torch`, `launch`, and
  `dictate/*` (start, status, stop, cancel) with the same `silence`/`too_short`/`no_words`/`busy` errors.
- Immersive fullscreen WebView that keeps the screen on, a foreground service holding the server, boot restart, an
  optional home-app intent filter, and crash auto-restart (at most three times a minute).
- `Chip-1.3.6-debug.apk`, debug-signed, with `android/README.md` covering build, install and pairing.

**Windows companion** — `Chip.exe`, .NET 8 WPF:

- Runs and supervises the untouched `laptop/bridge.py`, finding the Chip folder or asking once and remembering it.
- A token-in-path LAN proxy on port 8766 forwarding to `127.0.0.1:8765` with the `Host`/`Origin` the bridge
  requires, plus CORS.
- The pairing address as a QR code and as text, with Copy, New code, port and Wi-Fi switches, a live log, and a
  `--headless` mode.
- `android/bridge-lan.py` for pairing a laptop that does not run the Windows app, and `windows/README.md`.
