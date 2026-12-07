# Releases

Two tags are published. **`v2` is the stable one — use it.**

## v2 — stable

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
