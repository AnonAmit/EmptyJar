# EmptyJar

I made an app for a simple idea. You know how some people keep a real jar at home? Every day they write one good thing that happened on a small paper slip and drop it in the jar. On New Year, they open the jar and read the whole year back.

EmptyJar is that jar, on your phone.

## How it works

1. Every day, the app asks you one question: **What good happened today?**
2. You write it on a paper slip and drop it in the jar. Even a small thing counts. A good chai counts.
3. The jar fills up slowly through the year. You can spin it, shake it, and watch your slips pile up.
4. On January 1 (or any break day you choose), you break the jar. It cracks, it shatters, and your whole year spills out, slip by slip.
5. Then you get your **Wrapped** — like Spotify Wrapped, but for your good days.

## Features

- **A real 3D jar** — drag to spin it, tap to shake it, watch slips fall in with a bounce. The glass, the paper, the pile — it feels like holding the jar.
- **One slip a day** — write your good moment, pick a mood if you like, done in ten seconds.
- **Seal mode** — hide your slips until break day, like the real jar. Or keep them readable. Your choice.
- **Break the jar** — cracks spread, shards fly, and your year comes back one slip at a time.
- **Wrapped recap** — total good moments, your longest streak, your best month, the words you kept using, how your year felt, and a random memory from the jar. Share it as a card.
- **Daily reminder** — one gentle nudge in the evening. No spam.
- **Export** — take your slips out as text or JSON any time.
- **Private by design** — everything stays on your phone. No account, no cloud, no tracking.

## Screenshots

Coming soon. (Jar home, writing a slip, breaking the jar, and Wrapped.)

## Build it yourself

You need Android Studio and JDK 17.

1. Clone the repo and open it in Android Studio.
2. Let Gradle sync. If Android Studio asks about the Gradle wrapper, accept — or run `gradle wrapper` once from the project root.
3. Run the `app` configuration on any device or emulator with Android 8.0 (API 26) or above.

Or from the terminal:

```bash
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

## Tech

- Kotlin + Jetpack Compose (Material 3)
- Room for slips, DataStore for settings
- WorkManager for the daily reminder
- The 3D jar is pure Compose Canvas — no game engine, just math and springs

## Roadmap

- Home-screen widget with today's question
- Photos on slips
- A jar for every year, kept side by side on a shelf
- Hindi + Hinglish writing help for slips

## License

MIT. Do what you want with it, just keep the notice.

---

Made by Amit Sahani. Open source from India.
