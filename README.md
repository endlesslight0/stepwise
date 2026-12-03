# Stepwise

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

A gamified Android app for learning in short, bite-sized lessons along a path. It comes
with two courses: **senior DevOps & SRE interview prep** and **telc Deutsch B1 exam prep**. New
courses are plain JSON folders, so you can add your own without writing code.

Works offline. No account, no ads, no tracking.

<p>
  <img src="docs/screenshots/path.png" width="200" alt="A track's path: lessons, review, mock interview and chest">
  <img src="docs/screenshots/feedback.png" width="200" alt="An answered question with its explanation">
  <img src="docs/screenshots/listening.png" width="200" alt="A German listening task read by text-to-speech">
  <img src="docs/screenshots/courses.png" width="200" alt="The course and track picker">
</p>

## Features

- **A path to follow**: lessons unlock in order. Each unit ends with a review, a timed mock
  interview or exam task, and a bonus chest.
- **Game mechanics**: XP, a daily goal, streaks and hearts (or unlimited hearts). An optional
  daily reminder.
- **Spaced repetition**: questions you miss come back after 1, 3, 7, 16 and 35 days.
  Practice mode never costs hearts.
- **Many exercise kinds**: single and multiple choice, fill the gap, build a command, put
  steps in order, match pairs, sort into categories, reading and listening tasks, and open
  answers that you write or speak.
- **Optional AI coach**: paste your own [Claude API key](https://console.anthropic.com/)
  and the coach grades open answers and STAR stories. Without a key you check your answers
  against key points and model answers.

## Courses

### DevOps & SRE interviews

Prep for senior DevOps, SRE and Platform Engineer interviews: 8 tracks, 61 lessons and
404 exercises.

| Track | Covers |
|---|---|
| Kubernetes & Containers | pods and probes, workloads and scheduling, networking and storage, troubleshooting, autoscaling and operators |
| SRE Practices & Incidents | SLOs and burn-rate alerting, observability, incidents and postmortems, resilience, on-call |
| IaC, CI/CD & Platform | Terraform, pipelines and GitOps, platform engineering, supply chain and secrets |
| System Design | scaling and caching, consistency, messaging, rate limiting, estimation, the design interview |
| Linux & Networking | processes and memory, TCP/IP, DNS, TLS, systemd, file systems, packet capture |
| AWS | IAM, VPC, compute and data, observability, containers, multi-account and cost |
| Behavioral Interview | STAR, senior competencies, a **Story Bank** with timed drills |
| Interview Mindset | nerves, self-talk, blanking, recovering mid-answer, rejection |

A **Mixed** track deals questions from every track, like a real interview loop.

### telc Deutsch B1

Preparation for the telc Deutsch B1 (Zertifikat Deutsch) exam, entirely in German: 222
exercises in the exam's formats.

- **Lesen** and **Sprachbausteine**, with grammar units.
- **Hören**: the phone reads the scripts aloud with text-to-speech, and you get only as
  many plays as the exam allows.
- **Schreiben**: letters rated by telc's criteria, by yourself or by the AI coach.
- **Sprechen**: answer aloud and the phone transcribes it (or type).
- A **timed task** at the end of each unit, and a full **Modelltest** scored in telc
  points (written exam: 225 points, pass from 135; oral exam: 75 points, pass from 45).
- **Gemischt**: the short tasks of every part, mixed together.

## Install

Download the APK from the [latest release](https://github.com/endlesslight0/stepwise/releases/latest).
Open it on your phone and allow installing apps from that source when Android asks. You
need Android 8.0 or newer.

For the German course you'll also want:

- **A German text-to-speech voice**, for the listening tasks: *Settings → Text-to-speech*.
- **A German offline speech-recognition pack**, for the speaking tasks. Without one,
  Android may use its online recognizer instead.

## Privacy

- Your progress, settings and Story Bank are stored only on the device.
- The app has no analytics, no ads and no backend.
- The network is used only by the optional AI coach. With a key set, the answer you ask
  it to grade is sent to Anthropic's API using **your** key. The key stays on the device
  and is excluded from Android backups.
- Dictation uses Android's speech recognizer. It prefers on-device recognition, but
  without an offline pack the recognizer may send audio to its provider (usually Google).

## Build from source

You need:

- **JDK 25**. Gradle finds an installed JDK 25 by itself (`gradle/gradle-daemon-jvm.properties`).
- **The Android SDK** with platform 37.2. Set `ANDROID_HOME`, or put `sdk.dir` in
  `local.properties`.

```sh
scripts/ci                    # local CI: repo hygiene checks, tests, debug build
./gradlew testDebugUnitTest   # unit, content-validation and Robolectric UI tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease     # minified release build
```

`assembleRelease` signs with the debug key unless a `keystore.properties` file exists
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Keep that file and your keystore
out of git; `.gitignore` already excludes both.

The app is written in Kotlin with Jetpack Compose, in a single module and without DI.
All game rules live in plain, unit-tested Kotlin under `engine/`. For the layout and
conventions, see [AGENTS.md](AGENTS.md). For the product decisions, see
[docs/SPEC.md](docs/SPEC.md).

## Add a course

A course is a folder under `app/src/main/assets/courses/`: a `course.json` manifest plus
one JSON file per track. [docs/COURSES.md](docs/COURSES.md) describes the format.
`./gradlew testDebugUnitTest` checks every bundled course.

## How it was built

The code and the course content (questions, explanations, German texts and listening
scripts) were written by an LLM coding agent under my direction. Every change is checked by
automated tests, and the app is run on Android before each release. That's also why the
commits list an AI co-author, and why [AGENTS.md](AGENTS.md) reads like instructions for an
agent: it is one.

Questions and explanations can still contain mistakes. If you find one, please
[open an issue](https://github.com/endlesslight0/stepwise/issues).

## Contributing

Issues and pull requests are welcome; see [CONTRIBUTING.md](CONTRIBUTING.md). To report a
security problem, see [SECURITY.md](SECURITY.md).

## Disclaimer

This is an independent project. It is not affiliated with or endorsed by telc gGmbH
or Anthropic. "telc" is a trademark of telc gGmbH.

The German course is original practice material written in the exam's formats; it is
not taken from official telc tests. Neither course guarantees an exam result or a job
offer, and the AI coach's feedback can be wrong.

## License

[MIT](LICENSE) © 2026 endlesslight0
