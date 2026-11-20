# Uptime — Android interview-prep app

Gamified trainer for senior DevOps / SRE / Platform Engineer interviews.
Spec: `docs/SPEC.md`. Vocabulary: `GLOSSARY.md`.

## Build & test

JDK 21 is pinned in `gradle.properties` (`org.gradle.java.home`); Android SDK path is in
the git-ignored `local.properties`.

```sh
./gradlew testDebugUnitTest      # engine, content validation and Robolectric app-flow tests (JVM)
./gradlew assembleDebug          # debug APK
./gradlew assembleRelease        # signed release APK (needs keystore.properties, see below)
./gradlew connectedMinifiedAndroidTest  # R8-shrunk app on a device (Waydroid): coach reply parsing
```

Release shrinking relies on the anthropic-java SDK's bundled R8 rules; don't add blanket
`-keep com.anthropic.**`/Jackson/kotlin.reflect rules (they kept 30 MB of dex instead of 5).
After touching `proguard-rules.pro` or the SDK/Jackson versions, run
`connectedMinifiedAndroidTest`: the `minified` build type shrinks like release but installs
as `com.uptimeprep.app.minified`, so it never replaces (or wipes) the real app on a device.
Its extra keeps (`minified-rules.pro`) only cover what the test APK itself calls.

### Memory

`gradle.properties` keeps builds light enough for a laptop with modest RAM: one JVM (Kotlin compiles
in-process, no separate Kotlin daemon), a 3 GB heap (R8 on release runs out at 2 GB), G1
returning idle heap to the OS, and a 30-minute daemon idle timeout. `./gradlew --stop` frees
it immediately. Waydroid holds ~1.6 GB while running: `waydroid session stop` when not testing.

`keystore.properties` (git-ignored) holds `storeFile`, `storePassword`, `keyAlias`,
`keyPassword`; the keystore lives in `signing/` (git-ignored). Without it, release falls
back to the debug key. Keep the same key for upgrades — Android refuses to update an app
signed with a different key.

## Architecture

Single `:app` module, Kotlin + Jetpack Compose, no DI framework.

- `content/` — track model (kotlinx.serialization, `type` discriminator), parser,
  `ContentValidator`. Content is JSON in `app/src/main/assets/tracks/NN_<id>.json`;
  drill questions in `assets/behavioral_questions.json`. The Mixed track is not JSON:
  `MixedTrack.from` builds it from the others at load (fixed seed; borrowed exercises keep
  their refs via `Lesson.refs`).
- `engine/` — pure Kotlin, no Android deps: `AnswerChecker`, `LessonSession`
  (immutable session state machine), `Progress` (XP, streak, hearts, Leitner review deck),
  `Practice` (practice-session selection), `Path` (a track's steps: lessons, unit review,
  mock interview, chest; unlocks and the current step).
  All game rules live here and are unit tested.
- `data/` — JSON-file persistence of `Progress`, `Settings`, Story Bank.
- `ai/` — optional Claude coach via the official `anthropic-java` SDK. Replies are streamed
  so cancelling the caller closes the connection (blocking calls can't be cancelled).
- `reminder/` — WorkManager daily reminder notification.
- `ui/` — Compose screens; `AppViewModel` owns navigation and state and delegates every
  game rule to `engine/`.

## Conventions

- Adding content: edit/add a track JSON, then run `testDebugUnitTest` — the
  `every bundled track parses and passes validation` test catches authoring errors.
  Exercise refs are `<lessonId>#<index>`; reordering exercises resets review cards.
- Game rules change in `engine/` with a test first (seams listed in `docs/SPEC.md`).
- `ui/AppFlowTest` (Robolectric) is the automated runtime check. It clicks via
  `SemanticsActions.OnClick` because Robolectric touch injection misses bottom sheets.
  It runs in light mode by default; add `@Config(qualifiers = "+night")` for dark-mode checks.

## Running on Android (Waydroid)

Any device or emulator works with adb. On Linux hosts where the Android emulator won't run
(it can hang under KVM on some kernels), Waydroid (Android 13, x86_64) runs the app. adb over TCP:

```sh
waydroid status                                   # session must be RUNNING; note the IP
# one-off: authorise this host's adb key (Android's system uid maps to the host user)
cp ~/.android/adbkey.pub ~/.local/share/waydroid/data/misc/adb/adb_keys
adb connect <waydroid-ip>:5555
adb -s <waydroid-ip>:5555 shell wm size 1080x2340 && adb -s <waydroid-ip>:5555 shell wm density 450  # phone-shaped
adb -s <waydroid-ip>:5555 install -r app/build/outputs/apk/release/app-release.apk
adb -s <waydroid-ip>:5555 shell am start -n com.uptimeprep.app/.MainActivity
adb -s <waydroid-ip>:5555 exec-out screencap -p > shot.png
```

`uiautomator dump` exposes Compose text with bounds, so screens can be driven with
`input tap`. Waydroid follows the system dark theme — check screens there in dark mode.
Undo the screen override with `wm size reset; wm density reset`.
