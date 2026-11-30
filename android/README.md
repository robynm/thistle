# Thistle for Android

The native Android version of Thistle, in Kotlin and Jetpack Compose. It exists because a web app can't show reliable lock-screen controls. Here a run is a foreground service shown as a lock-screen media player: Play/Pause and Skip work without unlocking, and the beeps keep time with the screen off.

It is being built in stages. This stage has:

- the Timers tab (read-only), with lists as collapsible sections
- Quick start, with 5-second steps for work and rest
- the run screen: ring, Back / Pause / Skip, hold to exit, the summary at the end
- a lock-screen media player for the run, with Play/Pause and Skip icon buttons and the time left in the step as its title, colored by the step. It plays no audio, so music keeps playing, but a music app's player shares the same lock-screen area.
- the Counters tab: − and + on each card, an editor (name, color, count, reset, list, delete), and counter lists you can add, rename and delete
- "Show on lock screen" for one counter at a time (turning it on for another moves it): an ongoing notification with − and + buttons in its collapsed view, so they work without expanding it. Only one, because phones bundle an app's notifications once there are more than a couple, and bundled ones lose their buttons. Taps are saved even if the app isn't running, and the notifications come back after a reboot or an app update.
- History saving (there is no History tab yet)
- importing a backup file from the PWA (⋯ → Import backup…)

Still to come: the timer editor, the History tab, drag reordering, export, and a theme choice. The app follows the phone's dark mode for now.

## Building and installing

You need Android Studio. It comes with the JDK and the Android SDK.

1. In Android Studio, choose **Open** and pick this `android/` folder. Let the Gradle sync finish. The first sync downloads Gradle 8.9 and the dependencies.
2. On the phone, turn on **Developer options** (Settings → About phone → tap Build number 7 times), then turn on **USB debugging** in Settings → System → Developer options.
3. Connect the phone by USB, accept the prompt on the phone, pick it in the device menu at the top of Android Studio, and press **Run**.

The repo doesn't include the Gradle wrapper scripts (`gradlew`). Android Studio doesn't need them. To build from a terminal, run `gradle wrapper` once in this folder with any installed Gradle, which writes them.

Unit tests (the run engine, flattening, and backup reading) are in `app/src/test`. Run them from Android Studio, or with `./gradlew test` once the wrapper exists.

## Moving your data over from the PWA

1. In the PWA, open ⋯ → Backup & restore and export. This saves `thistle-backup-YYYY-MM-DD.json`.
2. In the Android app, open ⋯ → Import backup… and pick that file.
3. Choose **Merge** to add what isn't already on the phone, or **Replace** to make the backup the whole set.

Both apps use the same backup format, so a file can go either way.

## Layout

```
app/src/main/java/net/robynm/thistle/
├── ThistleApp.kt        ← creates the store and settings at app start
├── model/
│   ├── Model.kt         ← data classes (same fields as the PWA), flatten, totals, list grouping
│   ├── Backup.kt        ← reading/cleaning and writing the backup format, merge/replace
│   └── Format.kt        ← duration formatting and parsing
├── counter/
│   ├── CounterNotifier.kt ← the lock-screen notification for pinned counters
│   └── CounterReceiver.kt ← its − and + buttons; restoring after reboot/update
├── data/
│   ├── Store.kt         ← app data in memory plus thistle.json on disk; per-device settings
│   ├── Counters.kt      ← counter and counter-list changes, shared by the tab and the notification
│   └── Log.kt           ← Logcat lines in the PWA's event style (tag "Thistle")
├── run/
│   ├── RunEngine.kt     ← the countdown state machine (pure; unit tested)
│   ├── RunController.kt ← the one active run: ticks, cues, saving to History
│   ├── RunService.kt    ← foreground service, wake lock, the lock-screen notification
│   └── Beeper.kt        ← generated beep tones
└── ui/
    ├── MainActivity.kt  ← screen switching, backup import
    ├── Theme.kt         ← Thistle and Dusk colors from DESIGN.md
    ├── TimersScreen.kt
    ├── QuickSheet.kt
    └── RunScreen.kt
```

## How a run keeps time

`RunEngine` has no clock of its own. Every call passes the current time (`SystemClock.elapsedRealtime()`), and the position moves on by the time since the last call. A late tick lands on the right step and plays a single cue, like the PWA's runner. `RunController` times its ticks to land just after each whole second of the countdown, which is when a beep or step change can happen. They come every 50 ms while the run screen is showing, so the ring moves smoothly. `RunService` holds a partial wake lock while the run isn't paused, so ticks keep coming with the screen off.

Beeps play at media volume without taking audio focus, so they mix over music instead of pausing or ducking it.

## Data

Everything is stored in `thistle.json` in the app's private files, in the same shape as a backup's `data` object. Writes are atomic. If the file can't be read at startup, it is renamed to `thistle.json.unreadable-<time>` instead of being overwritten, and the app starts empty. To recover it, copy it off with Android Studio's Device Explorer (`/data/data/net.robynm.thistle/files/`).
