<img src="docs/banner.svg" alt="Nines" width="100%">

Nines is a habit tracker for Android whose score works like an uptime SLO. Miss a day and you spend part of an error budget that decays over time, instead of watching a streak reset to zero. The score is a moving average over your history, so one bad day dents it and a good week repairs it.

Your habits stay on your phone unless you choose to export or sync them. Nines has no account, no ads, no analytics and no internet permission. It runs on Android 8.0 and later and follows your wallpaper colors with Material 3 Expressive.

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/home.png" alt="The habit list for today, with a 2 of 6 done progress line, score blooms, streaks and a ring around each day of the week" width="250"><br>
      <sub><b>Today</b><br>Streaks and progress at a glance</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/detail.png" alt="The Meditate habit's detail screen with an 87% score bloom, a Mark today done button, streaks and a monthly history grid" width="250"><br>
      <sub><b>Habit detail</b><br>Consistency, streaks and history</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/log-value.png" alt="The value editor sheet showing 12 of a 20-page target" width="250"><br>
      <sub><b>Log a value</b><br>Measurable habits against a target</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/past-days.png" alt="Viewing Mon, Nov 9 with each habit's status for that day" width="250"><br>
      <sub><b>Any past day</b><br>Log or fix an entry after the fact</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/new-habit.png" alt="The new habit sheet with type, frequency, reminder, color, background and icon" width="250"><br>
      <sub><b>New habit</b><br>Color, background and icon</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/appearance.png" alt="Choosing a color palette: the system wallpaper or one made for Nines" width="250"><br>
      <sub><b>Palettes</b><br>Your wallpaper, or one made for Nines</sub>
    </td>
  </tr>
  <tr>
    <td align="center" colspan="3">
      <img src="docs/screenshots/widget.webp" alt="The home-screen widget: 2 of 7 done, with check-off buttons and logged values for four habits" width="300"><br>
      <sub><b>Home-screen widget</b><br>Tick a habit off or log a value without opening the app</sub>
    </td>
  </tr>
</table>

## What it does

- Yes/no habits and measurable habits with a target, such as 20 pages or 8 glasses.
- Daily, weekly and custom frequencies. Changing a schedule only affects days from then on, so history is never rewritten.
- Browse any past day and log or fix entries there.
- Score, streak and best-streak history, always derived from your entries. A habit you do four times a week keeps its streak in weeks, so rest days never break it.
- Reminders with Mark done, Not today and Snooze right from the notification.
- Archive a habit and keep its history, restore it later, or delete it for good.
- A compact home-screen widget: tick habits off or log a value without opening the app.
- The week strip on the home screen shows how much of each day you finished.
- Export all habits and history to a JSON file, and import one back in. Import only adds, so it is safe to repeat.
- Optional sync keeps a file of your habits up to date in Google Drive or any storage app Android's file picker offers. Scripts and other apps can [read it](docs/habits-file.md), and a new phone can restore from it. They can also [log and edit habits](docs/changes-file.md) through a second file, if you choose one.
- Backs up with Android's device backup.

## Install

Download the APK from the [latest release](https://github.com/dhevdotdev/Nines/releases/latest) and open it on your phone. Updates install over it and keep your habits.

## Build

You need the Android SDK (set `ANDROID_HOME` or `sdk.dir` in `local.properties`) and a full JDK 25. GraalVM builds fail: their `jlink` cannot create the Android JDK image.

```sh
./gradlew :app:assembleDebug     # debug APK
./gradlew :app:testDebugUnitTest # unit tests
```

Format with `./gradlew spotlessApply`, run static analysis with `./gradlew :app:detekt`, and enable the pre-commit hook once with `git config core.hooksPath .githooks`. The app needs no environment variables or secrets. Instrumented tests (Room, reminders, UI) run on a device or emulator with `./gradlew :app:connectedDebugAndroidTest`; the `verify-nines` skill in `.agents/skills/` launches the app on an emulator and drives it.

## How it is built

Kotlin, Jetpack Compose with Material 3 Expressive, Room, Koin and Navigation 3, in a single `:app` module. `docs/architecture.md` explains the layout, `GLOSSARY.md` defines the domain terms (Habit, Entry, Schedule, Score, Streak) and `docs/adr/` records the decisions. Planned work is in [GitHub Issues](https://github.com/dhevdotdev/Nines/issues).

## License

Nines is released under the [MIT License](LICENSE). Third-party attributions are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
