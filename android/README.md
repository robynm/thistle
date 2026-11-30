# Thistle for Android

Thistle for Android, in Kotlin and Jetpack Compose. It replaced the Thistle web app, which couldn't show reliable lock-screen controls. Here a run is a foreground service shown as a lock-screen media player: Play/Pause and Skip work without unlocking, and the beeps keep time with the screen off.

It has:

- the Timers tab, with lists as collapsible sections (the ones you open are remembered), and New list below the timers (the pencil on a list renames or deletes it)
- the timer editor: name, list, blocks with a repeat count, and steps with a kind, a name and a length picked on minute and second wheels. Duplicate and delete. Long-press a step, or a block's name or Repeat row, to drag it.
- Quick start, with 5-second steps for work and rest
- the run screen: ring, Back / Pause / Skip, hold to exit, the summary at the end
- a lock-screen media player for the run, with Play/Pause and Skip icon buttons and the time left in the step as its title, colored by the step. It takes no audio focus, so music keeps playing, but a music app's player shares the same lock-screen area.
- the Counters tab: − and + on each card, an editor (name, color, count, reset, list, delete, counting in sets), and counter lists, added with New list below the counters and renamed or deleted with the pencil
- counting in sets: a counter can have a number of reps per set. Reaching it starts the reps over at 0 and adds a set. With a set limit, the counter shows Done when it's reached and + stops; − steps back into the previous set. The old web app didn't have these fields (`resetAt`, `sets`, `setLimit`), so its backups import as plain counters.
- "Show on lock screen" for one counter at a time (turning it on for another moves it): an ongoing notification with − and + buttons in its collapsed view, so they work without expanding it. Only one, because phones bundle an app's notifications once there are more than a couple, and bundled ones lose their buttons. Taps are saved even if the app isn't running, and the notifications come back after a reboot or an app update.
- the History tab: runs grouped by week (the week starts on the day your phone's region uses), swipe a run either way to delete it with Undo, and Clear history. Timer cards show how many times you've finished them.
- exporting a backup to a file you choose (⋯ → Export backup…) and importing one (⋯ → Import backup…), including backups exported from the old web app
- drag reordering: long-press a timer, counter or list and move it. Where an item lands decides its list, the nearest list heading above it. Dropping it just under a closed list's heading adds it to the end of that list. Dragging a list closes every list until you let go.
- a theme choice (⋯ → Theme…): match the phone, light or dark
- beep volume (⋯ → Sound…): on or off, and a level as a share of the phone's alarm volume, with a test beep

## Building and installing

You need Android Studio. It comes with the JDK and the Android SDK.

1. In Android Studio, choose **Open** and pick this `android/` folder. Let the Gradle sync finish. The first sync downloads Gradle and the dependencies.
2. On the phone, turn on **Developer options** (Settings → About phone → tap Build number 7 times), then turn on **USB debugging** in Settings → System → Developer options.
3. Connect the phone by USB, accept the prompt on the phone, pick it in the device menu at the top of Android Studio, and press **Run**.

The repo doesn't include the Gradle wrapper scripts (`gradlew`). Android Studio doesn't need them. To build from a terminal, run `gradle wrapper` once in this folder with any installed Gradle, which writes them.

Unit tests (the run engine, flattening, backups, counters, dragging and History weeks) are in `app/src/test`. In Android Studio, run them from the Gradle panel: **app → Tasks → verification → testDebugUnitTest**. `.github/workflows/android-tests.yml` runs the same task on every pull request that changes `android/`.

## Backups

⋯ → Export backup… saves `thistle-backup-YYYY-MM-DD.json` wherever you choose. ⋯ → Import backup… reads one back: **Merge** adds what isn't already on the phone, and **Replace** makes the backup the whole set. Backups exported from the old web app use the same format and import the same way.

## Layout

```
app/src/main/java/net/robynm/thistle/
├── ThistleApp.kt        ← creates the store and settings at app start
├── model/
│   ├── Model.kt         ← data classes (the same fields as the old web app's backups), flatten, totals, list grouping
│   ├── Arrange.kt       ← turning a dragged order back into lists and positions
│   ├── HistoryWeeks.kt  ← grouping History by week, run dates, finished-run counts
│   ├── Backup.kt        ← reading/cleaning and writing the backup format, merge/replace
│   └── Format.kt        ← duration formatting and parsing
├── counter/
│   ├── CounterNotifier.kt ← the lock-screen notification for pinned counters
│   └── CounterReceiver.kt ← its − and + buttons; restoring after reboot/update
├── data/
│   ├── Store.kt         ← app data in memory plus thistle.json on disk; per-device settings
│   ├── Counters.kt      ← counter and counter-list changes, shared by the tab and the notification
│   ├── Timers.kt        ← saving, deleting and duplicating timers
│   ├── History.kt       ← deleting, restoring and clearing runs
│   └── Log.kt           ← Logcat lines in the old web app's event style (tag "Thistle")
├── run/
│   ├── RunEngine.kt     ← the countdown state machine (pure; unit tested)
│   ├── RunController.kt ← the one active run: ticks, cues, saving to History
│   ├── RunService.kt    ← foreground service, wake lock, the lock-screen notification
│   └── Beeper.kt        ← generated beep tones
└── ui/
    ├── MainActivity.kt  ← screen switching, backup import
    ├── Theme.kt         ← Thistle and Dusk colors from DESIGN.md
    ├── TimersScreen.kt
    ├── HistoryScreen.kt
    ├── TimerEditor.kt
    ├── DurationPicker.kt ← m:ss button and minute/second wheels
    ├── GroupedList.kt   ← the reorderable column on the Timers and Counters tabs
    ├── Lists.kt         ← list header, picker and dialog, shared by timers and counters
    ├── QuickSheet.kt
    └── RunScreen.kt
```

## How a run keeps time

`RunEngine` has no clock of its own. Every call passes the current time (`SystemClock.elapsedRealtime()`), and the position moves on by the time since the last call. A late tick lands on the right step and plays a single cue, like the old web app's runner. `RunController` times its ticks to land just after each whole second of the countdown, which is when a beep or step change can happen. They come every 50 ms while the run screen is showing, so the ring moves smoothly. `RunService` holds a partial wake lock while the run isn't paused, so ticks keep coming with the screen off.

Beeps play on the alarm stream, so their loudness follows the phone's alarm volume rather than the music volume, scaled by ⋯ → Sound… (5–100%). They take no audio focus, so they mix over music instead of pausing or ducking it. Android plays the alarm stream on the phone's speaker as well as on headphones.

## Data

Everything is stored in `thistle.json` in the app's private files, in the same shape as a backup's `data` object. Writes are atomic. If the file can't be read at startup, it is renamed to `thistle.json.unreadable-<time>` instead of being overwritten, and the app starts empty. To recover it, copy it off with Android Studio's Device Explorer (`/data/data/net.robynm.thistle/files/`).
