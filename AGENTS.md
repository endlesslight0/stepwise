# Stepwise — gamified Android learning app

Holds several courses (DevOps/SRE interview prep, telc Deutsch B1). German course content
is written in the telc formats but original; keep it that way (no copying from telc tests). Formerly *Uptime*; the
package id `com.uptimeprep.app` stays so updates keep progress.
Spec: `docs/SPEC.md`. Vocabulary: `GLOSSARY.md`. Course format: `docs/COURSES.md`.

## Build & test

Toolchain: Gradle 9.8, AGP 9.4 and Kotlin 2.5 (the newest versions Kotlin 2.5 is tested
with), run on JDK 25 (LTS), found among the installed JDKs through
`gradle/gradle-daemon-jvm.properties`. AGP 9 compiles Kotlin itself (no `kotlin-android`
plugin); the app still targets Java 17 bytecode. It compiles against SDK 37.2 (current Compose
needs it) and targets SDK 37 (Android 17); `ui/AppFlowTest` runs on Robolectric's Android 17. AGP 9 only creates unit tests for `testBuildType`, so
`gradle.properties` turns them back on for every build type (`testDebugUnitTest`). The Android
SDK path is in the git-ignored `local.properties`. CI is local: `scripts/ci` (no tracked
signing files, APKs or API keys; unit tests; debug build), run by the `.githooks/pre-push` hook
(enable it once per clone: `git config core.hooksPath .githooks`). There is no hosted CI.

```sh
./gradlew testDebugUnitTest      # engine, content validation and Robolectric app-flow tests (JVM)
./gradlew assembleDebug          # debug APK
./gradlew assembleRelease        # signed release APK (needs keystore.properties, see below)
scripts/waydroid-run scripts/minified-test  # R8-shrunk app on a device: starts, and coach replies parse
```

Release shrinking relies on the anthropic-java SDK's bundled R8 rules; don't add blanket
`-keep com.anthropic.**`/Jackson/kotlin.reflect rules (they kept 30 MB of dex instead of 5).
After touching `proguard-rules.pro`, AGP or any dependency, run `scripts/minified-test`
(it once caught WorkManager crashing at startup under AGP 9's R8; `connectedMinifiedAndroidTest`
does the same but AGP 9.4 marks it failed on adb-connected devices even when it passes): the
`minified` build type shrinks like release but installs
as `com.uptimeprep.app.minified`, so it never replaces (or wipes) the real app on a device.
Its extra keeps (`minified-rules.pro`) only cover what the test APK itself calls.

### Memory

`gradle.properties` keeps builds light enough for a laptop with modest RAM: one JVM (Kotlin compiles
in-process, no separate Kotlin daemon), a 3 GB heap (R8 on release runs out at 2 GB), G1
returning idle heap to the OS, and a 30-minute daemon idle timeout. `./gradlew --stop` frees
it immediately. Waydroid holds ~1 GB while running, even frozen: run a round of device
checks between `scripts/waydroid-run --start` and `--stop` (stop once the round is done,
typically after the release build is checked — not around every command).

`keystore.properties` (git-ignored) holds `storeFile`, `storePassword`, `keyAlias`,
`keyPassword`; the keystore lives in `signing/` (git-ignored). Without it, release falls
back to the debug key. Keep the same key for upgrades — Android refuses to update an app
signed with a different key.
Releases are published on GitHub with the signed APK attached (`gh release create vX.Y.Z <apk>`).

## Architecture

Single `:app` module, Kotlin + Jetpack Compose, no DI framework.

- `content/` — course and track model (kotlinx.serialization, `type` discriminator), parser,
  `ContentValidator`. A course is a folder `app/src/main/assets/courses/<dir>/` with
  `course.json`, `tracks/NN_<id>.json` and (Story Bank courses) `behavioral_questions.json`;
  see `docs/COURSES.md`. A course's Mixed track is not JSON: `MixedTrack.from` builds it from
  the course's other tracks at load (fixed seed; borrowed exercises keep their refs via
  `Lesson.refs`).
- `engine/` — pure Kotlin, no Android deps: `AnswerChecker`, `LessonSession`
  (immutable session state machine), `Progress` (XP, streak, hearts, Leitner review deck),
  `Practice` (practice-session selection), `Path` (a track's steps: lessons, unit review,
  mock interview or unit test, chest; unlocks and the current step), `Rubrics` (exam-style
  rating of open answers), `ExamSession` (timed tests and mock exams, scored in exam points).
  All game rules live here and are unit tested.
- `data/` — `ContentRepository` (loads every course), JSON-file persistence of `Progress`,
  `Settings`, Story Bank.
- `ai/` — optional Claude coach via the official `anthropic-java` SDK. Replies are streamed
  so cancelling the caller closes the connection (blocking calls can't be cancelled).
- `audio/` — `ScriptPlayer` reads listening scripts with the device's text-to-speech;
  `Dictation` turns spoken answers into text with the speech recognizer (on-device preferred).
- `reminder/` — WorkManager daily reminder notification.
- `ui/` — Compose screens; `AppViewModel` owns navigation and state and delegates every
  game rule to `engine/`.

## Conventions

- Adding content: edit/add a track JSON (or a whole course folder), then run
  `testDebugUnitTest` — `ContentRepositoryTest` parses and validates every bundled course.
  Ids (tracks, units, lessons) must be unique across all courses: progress is keyed by them.
  Exercise refs are `<lessonId>#<index>`; reordering exercises resets review cards.
- Game rules change in `engine/` with a test first (seams listed in `docs/SPEC.md`).
- `ui/AppFlowTest` (Robolectric) is the automated runtime check. It clicks via
  `SemanticsActions.OnClick` because Robolectric touch injection misses bottom sheets.
  It runs in light mode by default; add `@Config(qualifiers = "+night")` for dark-mode checks.

## Running on Android (Waydroid)

Any device or emulator works with adb. On Linux hosts where the Android emulator won't run
(it can hang under KVM on some kernels), Waydroid (Android 13, x86_64) runs the app through
`scripts/waydroid-run`.
`--start` boots it (~15 s), connects adb over TCP, keeps Android awake and phone-shaped
(1080x2340 @ 450 dpi) and leaves it running; commands run with `scripts/waydroid-run <cmd>`
then reuse it (with `ANDROID_SERIAL` set); `--stop` undoes the screen settings and stops it.
A command run while Waydroid is down starts it just for that command — fine for a one-off,
wasteful for a series: start once, run the checks, stop at the end.

```sh
# one-off: authorise this host's adb key (Android's system uid maps to the host user)
cp ~/.android/adbkey.pub ~/.local/share/waydroid/data/misc/adb/adb_keys
scripts/waydroid-run --start
scripts/waydroid-run adb install -r app/build/outputs/apk/release/app-release.apk
scripts/waydroid-run adb shell am start -n com.uptimeprep.app/.MainActivity
scripts/waydroid-run adb exec-out screencap -p > shot.png
scripts/waydroid-run --stop
```

Don't start Waydroid headless (`waydroid session start`): with no window Android sleeps within
about two minutes, and Waydroid then freezes the container (adb hangs) or, with
`suspend_action = stop` in `/var/lib/waydroid/waydroid.cfg` (recommended), shuts the
session down. The latter also stops a Waydroid left idle without its window; an open window keeps
it awake.

Waydroid has no Google services, so speech needs open-source stand-ins, installed there
from F-Droid (Waydroid is x86_64 without ARM translation, so apps need x86_64 builds):

- Text-to-speech (listening tasks): eSpeak NG (`com.reecedunn.espeak`), the default engine.
  Open `com.reecedunn.espeak/.DownloadVoiceData` once after installing it.
- Speech recognition (speaking tasks): Sayboard (`com.elishaazaria.sayboard`, Vosk) with the
  small German model, set as `voice_recognition_service`. Its keyboard has to be enabled
  (`ime enable`) for the model screen to open; the app's keyboard choice is unchanged.

Waydroid's microphone is the desktop's. To test dictation without talking, tap a speaking
task's microphone, then run `scripts/waydroid-say "Ich heiße …"` while Waydroid is up:
eSpeak NG says it into a temporary virtual microphone linked straight into Waydroid's
recording stream (next to the desktop mic). Don't `pactl move-source-output` Waydroid's
stream instead: WirePlumber saves a moved stream's target permanently, even with
`node.stream.restore-target` off, and keeps pointing Waydroid's mic at it.

`uiautomator dump` exposes Compose text with bounds, so screens can be driven with
`input tap`. Waydroid follows the system dark theme — check screens there in dark mode.
