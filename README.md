![EmptyJar on Android: a glass jar with cork and pastel slips in the Tea Room, with 2 Good and 1 Tough moments](docs/assets/hero.png)

# EmptyJar • Fold your day, one jar a year

EmptyJar is a digital gratitude jar for Android. Every day, fold **one small moment** into the jar — a **Good** one in butter yellow, or a **Tough** one in lavender. A kind word, a good chai, a tiny win, or the heavy thing you don't want to carry alone. The jar fills up, slip by slip, all year long. On **January 1st, break the jar open** and relive your whole year.

**[Download the latest APK](https://github.com/AnonAmit/EmptyJar/releases/latest)** · [All releases](https://github.com/AnonAmit/EmptyJar/releases) · [Report a bug](https://github.com/AnonAmit/EmptyJar/issues)

> **Android 8.0+ · Works fully offline**
> No account, no ads, no tracking. Your moments live on your phone. Google Drive backup is optional and uses a private app folder only EmptyJar can see.

## From a day to a slip in the jar

> Chai with a friend, rain outside, no hurry.

Tap **Write a moment**, pick **Good** or **Tough**, choose one of **eight paper colours**, and write it like a sticky note. Tap **Fold it into the jar** and watch it happen: the note folds down to a slip, the cork lifts, and your slip flies in and settles among the others. Even a small thing counts. A good chai counts.

![EmptyJar composer with Good and Tough tabs and eight paper colours, next to the five UI themes](docs/assets/composer-themes.png)

*The composer and theme panels are mockups drawn in the app's palette. The hero image above is a real screenshot.*

- **Eight paper colours** — butter, peach, sage, mint, sky, rose, lavender and cream. Sealed slips keep their colour; only the words stay hidden.
- **Auto theme (default)** — the room changes by itself with the time of day: dawn peach, bright morning, warm afternoon, amber golden hour, lavender-plum dusk, deep-chocolate night. Five manual themes (Tea Cream, Night Library, Rainy Slate, Sakura Blush, Matcha) are one tap away in **Settings → Theme** whenever you want to hold one still.
- **Weather in the room** — Sunny, Cloudy, Rainy, Storm, Snow and Fog paint the room (drifting clouds, rain on the glass, a far-off thunder glow, settling snow, mist bands, sun rays and dust motes), tint the Auto theme, and add a soft weather sound under the music. Weather is automatic by season and time of day, pickable by hand from the chip on home, or live from your approximate location if you turn on **Settings → Weather → Use my location weather** (Open-Meteo; your location is never stored or synced).
- **Day Ledger** — every slip by day, with search and Good/Tough filters. Tap a slip in the jar to unfold it, or replay the whole day.
- **Seal mode** — hide your words until break day, like the real jar. Counts and colours stay visible, text stays folded.
- **Gentle reminder** — one quiet nudge a day: *"Fold your day."*
- **Background music** — a soft ambient loop in the jar room, on by default. The speaker icon on home mutes music and effects together; **Settings → Background music** controls just the music.

## Three rooms for your jar

![Phone mockups of EmptyJar in the Tea Room, Night Library and Rainy Window rooms](docs/assets/rooms.png)

*Room panels are mockups. In the app the jar, cork, twine tag and slips are painted natively with Compose Canvas — no 3D engine.*

- **Tea Room** — shoji light, incense, a plum branch.
- **Night Library** — moon window, bookshelves, lamplight.
- **Rainy Window** — rain on the glass, candles lit.
- **Drag to look around** with parallax, switch **Front / Top / Side** views, shake to stir the pile. Soft paper and glass sounds, with a mute toggle.

## Break the jar, then Wrapped

On break day, press and hold. The room dims, the glass cracks, and your year spills out — then you read it back slip by slip, oldest first. Nothing is deleted; your archive stays.

![EmptyJar Year Wrapped count page in cream and chocolate, showing 3 slips in the jar, 2 Good and 1 Tough](docs/assets/wrapped.png)

*Wrapped panel is a mockup in the app's palette.*

**Year Wrapped** tells your year as a story: total moments with the honest Good/Tough split, your monthly rhythm, longest streak, the words you kept returning to, and a shareable recap card. If your jar is sealed, Wrapped only counts and dates — it never peeks.

## Install and start folding

1. Open the [latest release](https://github.com/AnonAmit/EmptyJar/releases/latest) on Android and download the APK. If you already have EmptyJar, keep it installed and choose **Update** — your jar and moments stay.
2. Open EmptyJar and tap **Write a moment**. No account or setup needed; everything works offline.
3. Optional: in **Settings**, turn on the daily reminder, seal your slips until break day, or pick your room and theme. Auto theme and weather work out of the box — nothing to set up.

### Google Drive backup

| To use | Setup |
| --- | --- |
| Offline only | Nothing. Moments, Wrapped and export all work on-device. |
| Drive backup | One-time setup below, then sign in from **Settings → Google Drive backup**. Backup uses the private `drive.appdata` folder, so EmptyJar cannot see your other files. |
| Export | **Settings → Export as text / JSON** anytime. Your slips, your data. |

#### Setting up Drive backup (one time, about 5 minutes)

Google only lets an app sign in after its owner registers it once in Google Cloud. **The app walks you through this:** open **Settings → Drive sync setup guide** and tick each step as you finish it. In short:

1. Open [Google Cloud Console](https://console.cloud.google.com/) and sign in with the Google account you want your backup in.
2. Create a project (name it **EmptyJar**) and select it.
3. Enable the [Google Drive API](https://console.cloud.google.com/apis/library/drive.googleapis.com) for the project.
4. **APIs & Services → OAuth consent screen**: choose **External**, app name **EmptyJar**, your email as support and developer contact, then Save and continue through the rest.
5. On the same page, add your own Gmail under **Test users** — without this, Google blocks your sign-in.
6. **APIs & Services → Credentials → Create credentials → OAuth client ID → Android**.
7. Paste the **package name** and **SHA-1 fingerprint** — the setup guide in the app shows both for your exact build, with copy buttons, so there is nothing to type or look up. Name it **EmptyJar Android** and create it.
8. Wait 5–10 minutes for Google to activate the key, then tap **Connect Drive** in the guide (or **Sign in with Google** in Settings) with the same account.

If sign-in says **Error 10**, the package name or SHA-1 in Google Cloud does not match the app — copy both values from the in-app guide again. If it says **access blocked**, your email is missing from Test users (step 5). Until setup is done the app keeps working fully offline, and export still covers you.

## Privacy

EmptyJar starts offline and stays that way unless you turn on Drive backup or live location weather. Live weather sends your approximate location to Open-Meteo only to fetch the current weather; it is never stored, logged or synced, and turning it off stops it completely. There are no ads, no analytics SDKs and no tracking. Moments are stored on your device; Drive backup goes to your own Google Drive's private app folder. Sealed slips are never shown in Wrapped, the share card or notifications before break day.

[Report a bug](https://github.com/AnonAmit/EmptyJar/issues/new/choose)

## For developers

EmptyJar is a native Kotlin app built with Jetpack Compose and Material 3. The jar and rooms are painted with Compose Canvas — there is no native 3D engine in the startup path. Notes live in Room; settings in DataStore; Drive sync uses the `drive.appdata` scope with last-write-wins settings merge.

Use JDK 21, Android SDK Platform 36 and Gradle 8.13. Open the project in Android Studio and let it sync (it generates the Gradle wrapper on first sync), then run the `app` configuration — or from a terminal with Gradle installed:

```sh
git clone https://github.com/AnonAmit/EmptyJar.git
cd EmptyJar
gradle wrapper
./gradlew :app:assembleDebug
```

Release APKs are signed and published on [GitHub Releases](https://github.com/AnonAmit/EmptyJar/releases) by CI on every version tag.

## Ownership

EmptyJar is an independent project owned and maintained by [**AnonAmit**](https://github.com/AnonAmit), open source from India 🇮🇳. Released under the [MIT License](LICENSE).
