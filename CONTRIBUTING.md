# Contributing to Chip

Chip is the Android revival of DeskBuddy by Aman Shrivastava. The face page, the laptop bridge and the dashboard
are his work (MIT licence, see `LICENSE`). This repository adds the Android app in `android/` and the Windows
companion in `windows/`.

## Rules

- Leave `phone/` and `laptop/` untouched. The Android app copies the face page from `phone/www` at build time and
  never forks it.
- New code goes in `android/` or `windows/`.
- Do not add adb or a webcam. Do not clear caches.

## Build

Android (JDK 17, Android SDK platform 34):

```shell
cd android
./gradlew assembleDebug
```

Windows (.NET 8 SDK):

```shell
cd windows
dotnet build Chip.Windows -c Release
```

## Before you open a pull request

- The build must pass.
- Tell in the pull request what you changed and what you checked.
- Do not run the app on a real phone or laptop unless the owner asks you to. CI builds both apps.
