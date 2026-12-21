<div align="center">

# 🫙 EmptyJar

### One good thing a day. One jar a year. One unforgettable New Year.

[![Android](https://img.shields.io/badge/Platform-Android-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Build](https://github.com/AnonAmit/EmptyJar/actions/workflows/android.yml/badge.svg)](https://github.com/AnonAmit/EmptyJar/actions/workflows/android.yml)

**[Download the latest release](https://github.com/AnonAmit/EmptyJar/releases/latest)** · [Report a bug](https://github.com/AnonAmit/EmptyJar/issues) · [Request a feature](https://github.com/AnonAmit/EmptyJar/issues)

</div>

---

## What is EmptyJar?

EmptyJar is a digital version of a simple, beautiful ritual: the gratitude jar.

Every day, you write **one small note about something good that happened** — a kind word, a good chai, a tiny win — and drop it into your jar. The jar fills up, slip by slip, all year long.

On **January 1st, you break the jar open** and relive your entire year, one good moment at a time. Then EmptyJar builds your **Year Wrapped** — a Spotify-style recap of your year in good moments.

> Even a small thing counts. A good chai counts.

## ✨ Features

| | |
|---|---|
| 🫙 **Interactive 3D jar** | Drag to spin it, tap to shake the slips, watch new notes drop in. The jar fills with real depth as your year grows. |
| 📝 **Daily slips** | One good thing a day, with optional mood tags. Takes five seconds. |
| 💥 **Break the jar** | A New Year ceremony: cracks spread, glass shatters, and your year reveals itself slip by slip. |
| 🎁 **Year Wrapped** | Total moments, best month, longest streak, your most-written words, mood mix — plus a shareable recap card. |
| ☁️ **Google Drive sync** | Backs up to your own Google Drive. New phone? Sign in and everything comes back. |
| 🔔 **Gentle reminders** | A daily nudge: *"What good happened today?"* |
| 🔒 **Private by design** | Notes live on your device. Drive backup uses a private app folder only EmptyJar can access. No ads, no tracking. |
| 📤 **Export anytime** | Your slips, your data — export as text or JSON whenever you like. |

## 📱 Screenshots

| Jar | Add a slip | Break the jar | Wrapped |
|---|---|---|---|
| _coming soon_ | _coming soon_ | _coming soon_ | _coming soon_ |

## ⬇️ Download

Grab the latest signed APK from **[GitHub Releases](https://github.com/AnonAmit/EmptyJar/releases/latest)** and install it on any Android 8.0+ device.

> Android may ask you to allow installs from your browser/files app the first time — that's normal for APK installs outside the Play Store.

## 🛠️ Tech stack

- **Kotlin** + **Jetpack Compose** (Material 3)
- **Room** for local storage, **DataStore** for settings
- **WorkManager** for reminders and background sync
- **Google Sign-In** + **Drive REST API** (app-data scope) for backup & sync
- Custom **Compose Canvas** rendering for the 3D jar — no game engine, pure math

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
