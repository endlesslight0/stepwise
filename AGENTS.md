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
```

`keystore.properties` (git-ignored) holds `storeFile`, `storePassword`, `keyAlias`,
`keyPassword`; the keystore lives in `signing/` (git-ignored). Without it, release falls
back to the debug key. Keep the same key for upgrades — Android refuses to update an app
signed with a different key.

## Architecture

Single `:app` module, Kotlin + Jetpack Compose, no DI framework.

- `content/` — track model (kotlinx.serialization, `type` discriminator), parser,
  `ContentValidator`. Content is JSON in `app/src/main/assets/tracks/NN_<id>.json`;
  drill questions in `assets/behavioral_questions.json`.
- `engine/` — pure Kotlin, no Android deps: `AnswerChecker`, `LessonSession`
  (immutable session state machine), `Progress` (XP, streak, hearts, Leitner review deck),
  `Practice` (practice-session selection).
  All game rules live here and are unit tested.
- `data/` — JSON-file persistence of `Progress`, `Settings`, Story Bank.
- `ai/` — optional Claude coach via the official `anthropic-java` SDK.
- `reminder/` — WorkManager daily reminder notification.
- `ui/` — Compose screens; `AppViewModel` owns navigation and state and delegates every
  game rule to `engine/`.

## Conventions

- Adding content: edit/add a track JSON, then run `testDebugUnitTest` — the
  `every bundled track parses and passes validation` test catches authoring errors.
  Exercise refs are `<lessonId>#<index>`; reordering exercises resets review cards.
- Game rules change in `engine/` with a test first (seams listed in `docs/SPEC.md`).
- `ui/AppFlowTest` (Robolectric) is the automated runtime
  check. It clicks via `SemanticsActions.OnClick` because Robolectric touch injection
  misses bottom sheets.
