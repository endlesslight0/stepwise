# Uptime — gamified interview prep

An Android app for current phones that drills a candidate for
**senior DevOps / SRE / Platform Engineer** interviews in short, gamified lessons,
including the behavioral round.

## Decisions (from alignment, 2026-11-18)

| Question | Decision |
|---|---|
| Grading of open answers | Fully usable offline; **optional** Claude API key in Settings enables AI feedback on open answers and STAR stories (model `claude-opus-5-5`, official `anthropic-java` SDK, with server-side `fallbacks: "default"` so a safety-classifier refusal is retried on Anthropic's recommended fallback model). |
| Cloud scope | **AWS** + cloud-agnostic content. |
| Technical depth | All tracks are first-class: Kubernetes & containers; SRE practices & incidents; IaC, CI/CD & platform engineering; System design; Linux & networking. |
| Behavioral | Lessons on STAR / senior competencies **plus** a personal **Story Bank** with timed mock-interview drills. |
| Distribution | Signed release APK, sideloaded. No Play Store, no backend, no account. |

## Experience

- **Home / path:** the Learn tab *is* the current track's path, opened at the next step.
  The top bar has a track switcher, streak, today's XP / goal, hearts and a Practice button
  (badge = due reviews); a pinned banner names the unit in view. Each unit runs: its lessons
  → **Review** (the unit's missed questions first, topped up from the unit; no hearts, earns
  one) → **Mock interview** (up to 3 of the unit's open questions with a 3-minute timer per
  answer; no hearts; hidden when open questions are switched off) → **Bonus chest** (+10 XP,
  once). Lessons unlock in order within a track; the review and mock interview unlock once
  the unit's lessons are done, the chest once both of those are done; none of them block the
  next unit. Tracks are independent.
- **Nodes:** raised ovals that sink when pressed. The icon shows the step type (lesson ★,
  review, mock interview, chest), colour shows state (track colour = done/open, grey =
  locked, gold = lesson fully mastered). The current node has a mastery ring and a bobbing
  speech bubble naming it; titles appear only in the bubble and the step sheet.
- **Mastery:** a lesson question counts as mastered once answered right first time and
  until it's missed again; only switched-on kinds count.
- **Mixed track:** the last track reshuffles every exercise of every other track into
  interleaved lessons of 7–8 (each track spread evenly through the sequence), like a real
  interview loop. Generated in code with a fixed seed, so lessons are stable; exercises
  keep their original refs, so the review deck sees one card per exercise.
- **Lesson:** ~6–10 exercises. Wrong answers cost a heart (charged immediately, so
  closing the app doesn't undo it) and are re-queued at the end of the lesson (must be
  answered correctly to finish). Back asks before quitting a lesson. Feedback banner after each
  answer with an explanation.
- **Exercise kinds:** single choice, multi-select, fill-the-blank, build-a-command
  (token bank with distractors), order-the-steps, match pairs, categorize, open answer
  (rubric self-check or AI feedback). Each kind can be switched off in Settings; lessons
  and practice skip switched-off kinds, and a lesson with no exercise of an enabled kind
  plays in full so it can always be completed.
- **Gamification:** XP per lesson (+accuracy bonus), daily XP goal, day streak,
  hearts (5, refill 1 per 30 min; "Unlimited hearts" setting turns them off), per-lesson completion.
- **Practice (review):** every missed exercise — including in quit or out-of-hearts
  lessons — enters a Leitner review deck, due the same day. A Practice session serves up
  to 10 due cards, topped up with exercises from completed lessons (no open answers), so
  practice is always available once a lesson is done. Passing a due card moves it out by
  1, 3, 7, 16, then 35 days; passing it once more graduates it. Cards served early (as
  top-up) keep their schedule. Practice never costs
  hearts and earns one back, so practising is how hearts refill.
- **Story Bank:** create/edit STAR stories tagged with competencies; a drill picks a
  behavioral question, runs a timer, and asks you to pick & rehearse a story, then
  self-rate and/or get AI feedback on the chosen story for that question. A drill earns
  5 XP (counts toward the daily goal and streak); the rating is kept on the story.
- **Reminder:** optional daily notification at a chosen local hour if today's goal is not
  met; it follows the local clock across daylight-saving changes.

## Non-goals

Cloud sync, multiple users, Play Store publishing, GCP/Azure-specific content, voice
input.

## Test seams (TDD)

1. `AnswerChecker.check(exercise, response)` — grading per exercise kind.
2. `LessonSession` — answer flow, mistake re-queue, hearts, completion result; which
   exercises a lesson plays given switched-off kinds (`playableItems`).
3. `Progress` reducers — XP, daily goal, streaks, hearts refill, unlocks, review deck.
4. Content validation — every bundled track JSON parses and is internally consistent;
   `MixedTrack.from` covers every exercise once, interleaves tracks, and is deterministic.
5. `Practice.queue` — practice-session selection (due first, top-up rules, switched-off kinds).
   `Path` — a unit's steps, their unlock rules, the current step, unit review and mock
   interview selection; `Progress` mastery and chest.
6. App flow smoke tests (Robolectric + Compose UI test, `ui/AppFlowTest`) — launch the
   real activity and play a lesson end to end, plus checks for dark-mode legibility, back
   asking before quitting a lesson, and drafts surviving activity recreation. They give
   a runtime check without a device or emulator. Manual end-to-end runs use a device or
   Waydroid (see AGENTS.md).

7. `AppStore` — save/load round-trip; an unreadable state file is set aside, never
   overwritten; unknown saved values from other app versions are dropped, not fatal.

8. `Coach` against a local fake of the streaming Messages API — reply parsing, and
   cancellation closing the connection.
9. `Reminders.delayUntil` — next reminder time on the local clock, across DST changes.
