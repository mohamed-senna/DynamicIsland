# Dynamic Island for Android

An iPhone-style **Dynamic Island** for Android — a live pill around your front camera that shows music, calls, notifications, timers and more, with smooth spring animations.

**⬇️ Download:** https://github.com/mohamed-senna/DynamicIsland/releases/latest

[![Get it on GitHub](https://img.shields.io/badge/Get%20it%20on-GitHub-181717?style=for-the-badge&logo=github)](https://github.com/mohamed-senna/DynamicIsland/releases/latest)
[![Get it on Uptodown](https://img.shields.io/badge/Get%20it%20on-Uptodown-1F8FE0?style=for-the-badge)](https://com-mohamed-dynamicisland.uptodown.com/android)
[![Get it on Obtainium](https://img.shields.io/badge/Get%20it%20on-Obtainium-7B4BFF?style=for-the-badge)](http://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/mohamed-senna/DynamicIsland)

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" width="200">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" width="200">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg" width="200">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.jpg" width="200">
</p>

> **Install note:** Google Play Protect may block sideloaded apps that use notification access / accessibility. Install through **Obtainium** (it installs and auto-updates the app straight from GitHub Releases), or temporarily turn off *Play Store → Play Protect → Scan apps with Play Protect*, install, then turn it back on.
> The app has **no internet permission** — see [PRIVACY.md](PRIVACY.md).

## Features

| Activity | Compact | Expanded |
|---|---|---|
| **Music** | Album art + equalizer in the song's color (optionally moving with the real sound) | Title, artist, seekable progress bar, previous / play-pause / next |
| **Calls** | Phone icon + call timer | Caller name + answer / decline / hang up |
| **Notifications** | App icon + dot | App, title, text, action buttons and **quick reply** |
| **Timers & stopwatch** | Live countdown | Full timer view |
| **Downloads / progress** | Progress ring | Progress bar with percentage |
| **Navigation** | Next turn | Direction and distance |
| **Charging / low battery** | Battery level | Charging status |
| **Bluetooth, ringer, flashlight, privacy dots** | Short status alerts | — |

- **Above everything** — draws over the status bar and notification shade.
- **Album-art colors** — the island takes the color of the current song's cover.
- **Tap to play/pause** music without expanding.
- **Unread badges** — app icons of unread messages and missed calls stay by the camera, with a count, until you read them.
- **Excluded apps** — pick apps that never show in the island.
- **Smart notifications** — no duplicates with the system pop-ups.
- **Full size control** — fit the pill exactly to your camera cutout (auto-detect or manual).
- **Styles & themes** — island background, glow, corner radius; app theme Light / Dark / AMOLED / Material You.
- **13 languages** — English, Arabic, French, Spanish, German, Portuguese, Italian, Russian, Turkish, Indonesian, Hindi, Chinese, Japanese.
- **Runs in the background** — survives clearing recents and restarts after reboot.
- **Private** — no internet, no ads, no analytics, no tracking.

## Setup

1. Install the APK and open the app.
2. Grant the permissions listed on the Home tab:
   - **Notification access** — reads media, calls and notifications to show them in the island.
   - **Accessibility** — used **only** to draw the island above the status bar. It does not read screen content.
   - **Notifications**, **Battery: unrestricted**, and (optionally) **Nearby devices** for Bluetooth and **Microphone** for real-sound music bars (nothing is recorded).
3. **Android 13+ sideloaded APK:** if a permission is greyed out, open *App info → ⋮ → Allow restricted settings*, then grant it.
4. **Xiaomi / HyperOS:** also enable **Autostart** (there's a shortcut card in the app).
5. Try the demo buttons on the Home tab.

## Build

Requirements: JDK 17, Android SDK 35.

```bash
./gradlew assembleDebug        # debug build
```

Release (Windows): run `make_release.bat` — creates a signing key on first run and outputs `release/DynamicIsland-<version>.apk`.
Keep `release.jks` and `keystore.properties` private and backed up; they are excluded from git.

## Project structure

```
app/src/main/java/com/mohamed/dynamicisland/
├── IslandService.kt              NotificationListenerService: media, calls, notifications, timers, progress
├── IslandAccessibilityService.kt Hosts the island window above the status bar
├── IslandWindow.kt               Overlay window, camera-cutout geometry, fullscreen detection
├── IslandHub.kt                  Shared controller between the services
├── IslandController.kt           Priorities, timers, gestures, actions, quick reply
├── IslandModel.kt                Island types (Media, Call, Notification, Timer, ...)
├── IslandUI.kt                   Compose UI and animations
├── AudioVisualizer.kt            Optional real-sound music bars (Android Visualizer)
├── SystemWatchers.kt             Battery, Bluetooth, ringer, torch, camera/mic privacy
├── KeepAliveService.kt           Foreground service + boot receiver
├── IslandSettings.kt             Settings (Compose state + SharedPreferences)
├── AppTheme.kt                   App themes and accents
├── DevInfo.kt                    Developer links
└── MainActivity.kt               Home, Features, Style, About tabs
```

## Requirements

- Android 10 or newer (some extras need newer versions: Material You colors on 12+, in-app language on 13+)
- A device with a front camera cutout works best (manual positioning available otherwise)

## Developer

**Mohamed Senna** — Egypt 🇪🇬

Thanks to PJBee for the fix

## License

[MIT](LICENSE)
