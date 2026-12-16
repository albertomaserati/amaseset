# AmaseSet

Interval timer and gym routines for **Android** and **iOS**. Set up a Tabata or HIIT workout in seconds, or save your
favorites, then follow the countdown with a large display, the next activity, the total time left and audio cues.
In the **Routines** tab, keep your gym routines at hand: exercises with sets × reps, weight and whether to increase or
repeat it next time, timed exercises (bike 20:00, plank 3 × 0:45) and links to your saved HIIT workouts. Built with Kotlin Multiplatform and Compose Multiplatform: the whole UI and logic are written once
in the [`shared`](./shared/src) module, and the platform apps are thin entry points.

| Home | Workout editor | Run screen | Routines |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/home.png" alt="Home with the quick start row and four saved workouts" width="200"> | <img src="docs/screenshots/editor.png" alt="Workout editor in advanced mode, with a name and times for each cycle" width="200"> | <img src="docs/screenshots/run.png" alt="Run screen during a work phase, on the full phase color" width="200"> | <img src="docs/screenshots/routines.png" alt="Routines tab with exercises showing sets × reps and weight in kg, one ready to increase its weight, bodyweight push-ups, a timed plank and a linked Tabata workout" width="200"> |

## Stack

- **Language:** Kotlin 2.4
- **UI:** Compose Multiplatform 1.11 with Material 3, plus type-safe `navigation-compose`
- **Persistence:** DataStore with kotlinx.serialization (JSON files)
- **Platforms:** Android 9+ (minSdk 28, targetSdk 36) and iOS 18.2+ (Apple Silicon simulators and devices)

## Architecture

Pure domain logic (workout planner, timeline, a clock based on a monotonic time source so the timer never drifts, gym routine operations) sits apart from the UI and repositories, with manual dependency injection.
The run screen uses MVI because a running workout is a state machine with a pure, testable reducer; home, editor, settings and routines are forms and lists, so they use simpler MVVM.

## Features

- **Quick workout**: set preparation, work, rest, cycles, sets and rest between sets, then start right away without saving.
  The Home "Quick start" row shows the last quick configuration ("1 × 8 · 20/10") and starts it again with one tap.
  A cycle is work + rest, except the last cycle of each set, which is work only.
- **Simple and advanced mode** in the same editor: advanced mode lets every cycle have its own name, work and rest time.
  Switching to advanced copies the simple values into each cycle; switching back asks for confirmation if the cycles differ.
- **Fast value entry**: every time/count can be changed with +/- (hold to accelerate) or by tapping the value,
  which opens a numeric keypad with timer-style entry (digits fill `m:ss` from the right) and quick presets.
- **Saved workouts**: up to 50, each with a unique name and an optional description.
- **Home list** sortable by custom order (reorder mode, move to top/bottom), name, most used, newest/oldest, shortest/longest.
  The chosen sort is remembered.
- **Run screen**: the whole screen takes the color of the phase (work, rest, prepare, rest between sets), with a progress
  ring, remaining seconds of the current activity, its name, next activity, total time remaining and a total progress bar,
  cycle/set counter, pause/resume, skip, stop. In the settings, "Full-color background" can be turned off for a dark
  background tinted with the phase color. Audio and haptic cues (can be turned off), an optional
  warning 10 seconds before the end of an activity, screen kept on. The timer is drift-free and auto-pauses when the app goes to the background.
- **Routines** ("Schede", second tab of the bottom bar, next to **HIIT**): gym routines, independent from the HIIT workouts, to check and update
  while training. Up to 20 routines with unique names, up to 50 exercises each. Each exercise has name, optional
  description, sets × reps, an optional weight (half-kilo steps, same for every set) and what to do next time:
  **Increase** (with an increment, default 2 kg) or **Repeat**. Exercises are shown as aligned values that say what they are ("4 × 8", "14.5 kg", A/R), without a column header;
  the A/R circle toggles with a tap; for Increase, "Next 16 · **Apply**" updates the weight and switches back to Repeat,
  with Undo. A reorder mode moves exercises up and down.
  Besides sets × reps, an exercise can be **timed** (shown with a stopwatch, "⏱ 3 × 0:45"; sets of a fixed duration up to 3:00:00, rest between sets,
  3 s of preparation by default; A/R is just a reminder to increase the time) or **HIIT**: a link to one of the
  saved HIIT workouts, which follows its changes. Both start from the routine with ▶ on the usual run screen; a linked
  workout counts as a use. Deleting a workout from the Home says in how many routines it is used,
  and those exercises stay as "Workout deleted".
  Up to 3 routines are switched with segmented buttons, from 4 with a dropdown; the last routine shown is remembered.
  A separate screen renames, duplicates, deletes and reorders routines. Weights are typed with the same keypad,
  with a ",5" key for the half kilo.
- **Languages**: Italian and English, switchable inside the app (or following the system).
- **Theme**: light, dark or system.
- **About** section in the settings with the app version and a link to the developer website.
- App icon (a kettlebell with a stopwatch face) and splash screen on both platforms.
- Numbers and a few titles use **Barlow Condensed** (SIL Open Font License 1.1, see
  [`docs/licenses/BarlowCondensed-OFL.txt`](./docs/licenses/BarlowCondensed-OFL.txt)).

## Requirements

- A JDK to launch Gradle (Android Studio's bundled JBR works). If `java` is not on your `PATH`:
  `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`.
  The Gradle daemon itself runs on JDK 21 (see `gradle/gradle-daemon-jvm.properties`; Gradle downloads it if missing).
- Android SDK with compileSdk 36. Android app: minSdk 28.
- Xcode for the iOS app (deployment target iOS 18.2). iOS targets are `iosArm64` and `iosSimulatorArm64` (Apple Silicon).

## Build and run

- Android debug APK: `./gradlew :androidApp:assembleDebug`
  → `androidApp/build/outputs/apk/debug/amaseset-<versionName>-debug.apk` (e.g. `amaseset-1.2-debug.apk`)
- Install on a connected device/emulator: `./gradlew :androidApp:installDebug`
- iOS app: open [`iosApp`](./iosApp) in Xcode and run it; the Xcode build invokes Gradle to produce the `Shared` framework.
- iOS compile check without Xcode: `./gradlew :shared:compileKotlinIosSimulatorArm64`

If the build fails with `Unresolved reference _collect…Resources` after adding or removing files in `composeResources`,
run `./gradlew :shared:clean` (stale generated Compose resource accessors).

## Tests

Tests live in `shared/src/commonTest` and run on both platforms:

- JVM (Android host): `./gradlew :shared:testAndroidHostTest`
- iOS simulator: `./gradlew :shared:iosSimulatorArm64Test`
- Single class: `./gradlew :shared:testAndroidHostTest --tests "com.amasesoft.amaseset.domain.WorkoutPlannerTest"`

## Project structure

- [`shared/src/commonMain`](./shared/src/commonMain/kotlin/com/amasesoft/amaseset) (package `com.amasesoft.amaseset`)
  - `domain/` – pure Kotlin: workout model, planner (config → steps), timeline, drift-free clock, sorting, gym routines.
  - `data/` – persistence with DataStore + kotlinx.serialization (JSON files for workouts, settings and gym routines).
  - `ui/` – screens: `home`, `editor`, `run` (MVI), `settings`, `routines` (gym routines tab, manage routines,
    exercise editor); `navigation` with type-safe routes and the bottom bar.
  - `components/` – reusable composables (steppers, value-entry dialog, cards, weight formatting).
  - `theme/` – Material 3 theme, phase colors, typography.
  - `platform/` – `expect` declarations (in-app locale, keep screen on, sound/haptic cues, system bars).
  - `composeResources/` – strings (`values` English, `values-it` Italian) and vector icons; the generated `Res` class is
    in `com.amasesoft.amaseset.resources`.
- `shared/src/androidMain`, `shared/src/iosMain` – platform `actual` implementations.
- [`androidApp`](./androidApp) – Android entry point (`MainActivity`), launcher icon and splash theme.
- [`iosApp`](./iosApp) – UIKit entry point (scene delegate + root view controller) hosting the Compose UI, app icon and launch screen.
- [`design/icon`](./design/icon) – source SVGs of the app icon. If they change, regenerate the iOS PNGs and update the
  Android vector drawables (`androidApp/src/main/res/drawable/ic_launcher_*.xml`) by hand.
- [`design/store`](./design/store) – Play Store feature graphic and screenshots, in Italian (`it`) and English (`en`).

Dependency versions are centralized in [`gradle/libs.versions.toml`](./gradle/libs.versions.toml).

## Known limitations

- No background execution: the run pauses when the app leaves the foreground and must be resumed manually.
- Routines have no history and no workout mode: Apply overwrites the weight (Undo only right after).
