# Chip for Android (APK)

Chip's face as a normal Android app: no Termux, no Termux:API, no kiFOSSk, no browser "Install app" step.

The app bundles the same `phone/www` face page upstream ships (copied in at build time, not forked), serves it on
`http://127.0.0.1:8080` from inside the app, and answers the `/api/*` calls natively:

| Termux version | This app |
| --- | --- |
| `phone/server.py` (Termux python) | `HttpServer.java` on loopback, same port, same routes and Host/Origin guard |
| `termux-battery-status`, `termux-wifi-connectioninfo` | `Battery.java` |
| `termux-brightness` | the app window's own brightness (no WRITE_SETTINGS permission) |
| `termux-tts-speak` | `Speaker.java` (Android TextToSpeech) |
| `termux-torch`, `alert.py` blink | `Torch.java` (CameraManager, no camera preview) |
| `alert.py` sounds (made with maths, no files) | `Sounds.java`, the same formulas, played with AudioTrack |
| `am start` from the drawer | `Intent`s started by the app itself (works everywhere, not only in a kiosk) |
| `dictation.py` + whisper.cpp | `Dictation.java` (Android's speech recogniser) |
| kiFOSSk kiosk | fullscreen immersive WebView, keep-screen-on, optional home app |
| Termux:Boot | `BootReceiver` + a foreground service |

## Build

Needs JDK 17 and the Android SDK (platform 34, build-tools 34.0.0), and Gradle has to find the SDK: set
`ANDROID_HOME`, or put `sdk.dir=` in `android/local.properties` (git-ignored, because the path is per machine).
Nothing else is needed — the wrapper, the face page and the icons all come from the clone.

```shell
cd android
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`, and the same build also refreshes
`Chip-<version>-debug.apk` in this folder — the file the releases ship — so the two cannot drift. `VERSION` at the
repo root sets the app's version name.

## Install on the phone

Either:
- copy the APK to the phone (USB, Drive, a message to yourself) and tap it, allowing "install unknown apps" for
  the app you opened it from, or
- put it on the laptop and open it from the phone's browser: run `py -3 -m http.server 8000` (or
  `python3 -m http.server 8000`) in the folder holding the APK, then visit `http://<laptop-ip>:8000/` on the phone.
  Same Wi-Fi, and it needs nothing installed on the phone.

First launch asks for a few things, once:
- **Notifications** (Android 13+): the ongoing notification is how Chip stays alive and where the laptop setting lives.
- **Location**: only so the Wi-Fi name can be read for the status card. Deny it and Chip still works, minus the SSID.
- **Battery optimisation exemption**: so Android doesn't suspend Chip when the screen is off.
- **Microphone**: asked the first time you hold the face with two fingers, never before.

Then swipe up on the face for the drawer, tap through the screens, and let it run.

Optional: make Chip the home app (Settings → Apps → Default apps → Home app). Turn on "Start Chip when the phone
starts" behaviour by leaving the app installed; `BootReceiver` restarts the face server after a reboot.

## Laptop link (optional)

Laptop stats, music, typing along and dictation typed into the laptop come from `laptop/bridge.py`, which only
listens on `127.0.0.1:8765`. The Termux version reached it through an ssh tunnel; the app has no ssh client, so a
small proxy on the laptop carries it over your home Wi-Fi:

```shell
python android/bridge-lan.py
```

It prints a URL like `http://192.168.1.5:8766/ab12cd34`. Open Chip's notification → **Laptop address**, paste it,
tap **Test** (it asks the laptop for `/stats` and tells you whether it answered), then save. Chip reloads and the laptop screens come alive. Allow Python through the Windows firewall for private
networks the first time.

On Windows there is a desktop app that does the same thing with a window, and it starts the bridge for you: build
`windows/` (see `windows/README.md`) and paste the address it shows. Either way works — both drive the same
`laptop/bridge.py`.

The token in the path is the whole authorisation: keep it on your home Wi-Fi, and stop the script (Ctrl+C) to put
the bridge back to loopback-only. No file in `laptop/` or `phone/` is modified, so the dashboard's "Update now"
still works.

Keeping Termux just for its sshd also works: install Termux and Termux:API, run the normal pairing, and the app can
use `http://127.0.0.1:8765` the way kiFOSSk did. `bridge-lan.py` is for a phone with no Termux at all.

## Differences from the Termux version

- **Offline Hinglish whisper is gone.** Dictation uses Android's recogniser: fast, but quality and offline support
  depend on the phone and the Google speech service. The drawer's laptop/cloud engines report "offline" here —
  they need a recorded clip and the bridge, and the app has no whisper build.
- **Updates are app installs.** Assets are bundled, so a new upstream version means rebuilding (or downloading)
  and reinstalling the APK. Termux's auto-deploy to the phone is not replicated.
- **Brightness is app-scoped.** The window dims at night; the phone's system brightness is never touched, so no
  "modify system settings" permission.
- The laptop link needs `bridge-lan.py` (or Termux for its tunnel); until then the laptop screens say "not connected".
- Notifications from other apps, GPU/temperature/fan, and the GNOME gaze feed are laptop-side features and work
  exactly as before over the link.
