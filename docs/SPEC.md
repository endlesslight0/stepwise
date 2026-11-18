# Uptime — gamified interview prep

An Android app for current phones that drills a candidate for
**senior DevOps / SRE / Platform Engineer** interviews in short, gamified lessons,
including the behavioral round.

## Decisions (from alignment, 2026-11-18)

| Question | Decision |
|---|---|
| Grading of open answers | Fully usable offline; **optional** Claude API key in Settings enables AI feedback on open answers and STAR stories (model `claude-opus-5-5`, official `anthropic-java` SDK). |
| Cloud scope | **AWS** + cloud-agnostic content. |
| Technical depth | All tracks are first-class: Kubernetes & containers; SRE practices & incidents; IaC, CI/CD & platform engineering; System design; Linux & networking. |
| Behavioral | Lessons on STAR / senior competencies **plus** a personal **Story Bank** with timed mock-interview drills. |
| Distribution | Signed release APK, sideloaded. No Play Store, no backend, no account. |

## Experience

- **Home / path:** tracks listed as cards; each track is a vertical path of units →
  lessons. Lessons unlock in order within a track; tracks are independent.
- **Lesson:** ~6–10 exercises. Wrong answers cost a heart and are re-queued at the end
  of the lesson (must be answered correctly to finish). Feedback banner after each
  answer with an explanation.
- **Exercise kinds:** single choice, multi-select, fill-the-blank, build-a-command
  (token bank with distractors), order-the-steps, match pairs, categorize, open answer
  (rubric self-check or AI feedback).
- **Gamification:** XP per lesson (+accuracy bonus), daily XP goal, day streak,
  hearts (5, refill 1 per 30 min, can be disabled), per-lesson completion.
- **Review:** every missed exercise enters a Leitner review deck; a "Review" session
  serves due items (spaced repetition: 1, 3, 7, 16 days).
- **Story Bank:** create/edit STAR stories tagged with competencies; a drill picks a
  behavioral question, runs a timer, and asks you to pick & rehearse a story, then
  self-rate or get AI feedback.
- **Reminder:** optional daily notification if today's goal is not met.

## Non-goals

Cloud sync, multiple users, Play Store publishing, GCP/Azure-specific content, voice
input.

## Test seams (TDD)

1. `AnswerChecker.check(exercise, response)` — grading per exercise kind.
2. `LessonSession` — answer flow, mistake re-queue, hearts, completion result.
3. `Progress` reducers — XP, daily goal, streaks, hearts refill, unlocks, review deck.
4. Content validation — every bundled track JSON parses and is internally consistent.

UI, persistence adapters and the Claude client are verified by building and running
the app, not unit tests.
