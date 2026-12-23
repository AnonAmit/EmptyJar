<div align="center">

# 🫙 EmptyJar

### Fold your day. One jar a year. One unforgettable New Year.

[![Android](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Build](https://github.com/AnonAmit/EmptyJar/actions/workflows/android.yml/badge.svg)](https://github.com/AnonAmit/EmptyJar/actions/workflows/android.yml)

**[Download the latest release](https://github.com/AnonAmit/EmptyJar/releases/latest)** · [Report a bug](https://github.com/AnonAmit/EmptyJar/issues) · [Request a feature](https://github.com/AnonAmit/EmptyJar/issues)

</div>

---

## What is EmptyJar?

EmptyJar is a digital version of a simple, beautiful ritual: the gratitude jar.

Every day, you fold **one small moment** into the jar — a good one (butter yellow) or a tough one (lavender). A kind word, a good chai, a tiny win, or the heavy thing you don't want to carry alone. The jar fills up, slip by slip, all year long.

On **January 1st, you break the jar open** and relive your entire year, one good moment at a time. Then EmptyJar builds your **Year Wrapped** — a Spotify-style recap of your year in good moments.

> Even a small thing counts. A good chai counts.

## ✨ Features

| | |
|---|---|
| 🫙 **Painted jar room** | A glass apothecary jar with cork, twine and a sun/moon tag, painted in native Compose Canvas — no 3D engine, no native crashes. Drag to look around with parallax, tap a slip to unfold it, shake to stir. |
| 🏠 **Three rooms** | Tea room with shoji light and incense, a night library under a moon window, or a rainy window with candles. Front / Top / Side views of the jar. |
| 📝 **Good & tough moments** | Fold your day on a sticky note — Good or Tough, three paper colours, handwritten feel. The cork lifts and your slip flutters in. |
| 💥 **Break the jar** | A New Year ceremony: cracks spread, glass shatters, and your year reveals itself slip by slip. |
| ✨ **Warm parchment design** | Cream room, chocolate-brown ink, serif headings, frosted-cream cards, butter yellow and lavender paper. Day Ledger with search and filters, replay-the-day, unfold view. |
| 🔊 **Haptics & sound** | Tactile ticks as slips collide, paper rustles, glass taps, lid clicks — synthesized, subtle, toggleable. |
| 🎁 **Year Wrapped** | A cinematic story recap: total moments, monthly rhythm, longest streak, most-written words, mood mix — plus a shareable recap card. |
| ☁️ **Google Drive sync** | Backs up to your own Google Drive. New phone? Sign in and everything comes back. |
| 🔔 **Gentle reminders** | A daily nudge: *"Fold your day"* |
| 🔒 **Private by design** | Notes live on your device. Drive backup uses a private app folder only EmptyJar can access. No ads, no tracking. |
| 📤 **Export anytime** | Your slips, your data — export as text or JSON whenever you like. |

## 📱 Screenshots

| Jar room | Fold your day | Day Ledger | Wrapped |
|---|---|---|---|
| _coming soon_ | _coming soon_ | _coming soon_ | _coming soon_ |

## ⬇️ Download

Grab the latest signed APK from **[GitHub Releases](https://github.com/AnonAmit/EmptyJar/releases/latest)** and install it on any Android 8.0+ device.

> Android may ask you to allow installs from your browser/files app the first time — that's normal for APK installs outside the Play Store.

## 🛠️ Tech stack

- **Kotlin** + **Jetpack Compose** (Material 3)
- **Compose Canvas** painted scene — rooms, glass jar, paper slips and animations are all drawn in code; zero native rendering libraries, so the APK stays small and launches everywhere
- **Room** for local storage, **DataStore** for settings
- **WorkManager** for reminders and background sync
- **Google Sign-In** + **Drive REST API** (app-data scope) for backup & sync
- Procedurally synthesized sound design (pure-Python synthesis, no audio assets)

## 🏗️ Build from source

```bash
git clone https://github.com/AnonAmit/EmptyJar.git
cd EmptyJar
./gradlew assembleDebug
```

Or open the project in **Android Studio** (Ladybug or newer) and hit Run. Minimum SDK 26, target SDK 36.

### Google Drive sync setup (optional)

Drive sync needs a free OAuth client from Google Cloud Console:

1. Create a project at [console.cloud.google.com](https://console.cloud.google.com)
2. Enable the **Google Drive API**
3. Configure the **OAuth consent screen** (External; add your email as a test user)
4. Create an **Android OAuth client** with package `com.anonamit.emptyjar` and your signing key's SHA-1 fingerprint

Without this, the app works fully offline — only the Drive sign-in will show a "not configured" message.

## 🗺️ Roadmap

- [ ] Play Store release
- [ ] Home-screen widget (today's slip at a glance)
- [ ] Photo slips
- [ ] Multiple jars (work jar, family jar…)
- [ ] Themes and jar skins
- [ ] Year-over-year Wrapped comparison

## 🤝 Contributing

Issues and pull requests are welcome. If EmptyJar made your year a little brighter, a ⭐ on the repo means a lot.

## 📄 License

Released under the [MIT License](LICENSE) — free to use, learn from, and build on.

---

<div align="center">

Made with ❤️ in India 🇮🇳 by [Amit Sahani](https://github.com/AnonAmit)

</div>
