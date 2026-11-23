# Contributing

Thanks for helping. Bug reports, content fixes and new courses are all welcome.

## Reporting a problem

Open an issue with the app version (*Profile → Settings*), your Android version and the
steps to reproduce it. For a wrong or unclear question, include the course, lesson and
question text.

## Development

See [README.md](README.md#build-from-source) for setup and [AGENTS.md](AGENTS.md) for the
architecture and conventions. In short:

- **Game rules** (scoring, unlocking, review deck, exams) live in `app/.../engine/`, in
  plain Kotlin. Change them test first; the test seams are listed in
  [docs/SPEC.md](docs/SPEC.md#test-seams-tdd).
- **UI** is Jetpack Compose in `ui/`. `AppViewModel` holds navigation and state and hands
  every rule to `engine/`.
- Run `scripts/ci` before opening a pull request. It's the project's CI, run locally: it
  checks that no signing files, APKs or API keys are tracked, then runs the tests and a
  debug build. `git config core.hooksPath .githooks` makes every `git push` run it.

## Content

Courses are JSON; see [docs/COURSES.md](docs/COURSES.md).

- **Write original material.** Don't copy questions, texts or audio scripts from published
  exams, textbooks or paid courses. telc-style tasks must follow the exam's *format*, not its
  published content.
- Track, unit and lesson ids must be unique across all courses, and an id must never change
  once released: saved progress is keyed by them.
- Exercise identity is `<lesson id>#<index>`, so reordering a lesson's exercises resets
  learners' review cards for it. Add new exercises at the end of a lesson where you can.
- Every exercise except open answers needs an `explain` that teaches, not just "B is correct".

## Pull requests

Keep each pull request to one change, and describe what it does and how you checked it.
Include screenshots for UI changes, in light and dark mode.
