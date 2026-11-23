# Stepwise — a gamified learning app

An Android app for current phones that teaches in short, gamified lessons
along a path. It holds several **courses** from unrelated subjects, switched from a course picker:

1. **DevOps / SRE / Platform interviews** — drills a candidate for senior interviews,
   including the behavioral round. (The app's first course; it was called *Uptime*.)
2. **telc Deutsch B1** — prepares for the telc Deutsch B1 (Zertifikat Deutsch) exam,
   entirely in German, with reading, Sprachbausteine, listening, writing and speaking.

More courses are added as bundled content (see *Courses*), without code changes as long as
they use the existing exercise kinds.

## Courses (from alignment, 2026-11-20)

| Question | Decision |
|---|---|
| Name | **Stepwise**. The package id stays `com.uptimeprep.app`, so updates install over the old app and keep progress. |
| Adding a course | **Bundled JSON**: `assets/courses/<course id>/course.json` plus its `tracks/`. A new course is a folder and a rebuild; the format is documented in `docs/COURSES.md` so an import feature could follow later. No in-app import or AI-generated courses yet. |
| Shared vs per course | **XP, daily goal, streak, hearts, reminder and settings are shared**; each course has its own path, current track, review deck (Practice serves only the current course) and features. Ids are unique across all courses, so the existing DevOps progress keeps working. |
| Course features | A course declares what it uses: the **Story Bank** (DevOps only), a generated **Mixed track**, its **language** (session screens are shown in it) and how the AI coach grades its open answers. Tabs and screens for features a course doesn't use are hidden while it is selected. |

## telc Deutsch B1 course (from alignment, 2026-11-20)

| Question | Decision |
|---|---|
| Exam | **telc Deutsch B1 / Zertifikat Deutsch** (general, not DTZ or Beruf). |
| Language | **German only**: prompts, texts, explanations and the session screens. (The app's tabs, profile and settings stay English.) |
| Audio | **Listening** via the phone's offline German text-to-speech, with distinct voices per speaker when available and the exam's play limits (Hören Teil 1 once, Teil 2 and 3 twice). **Speaking**: answer aloud; Android's speech recognizer transcribes it, **preferring on-device recognition but allowed to use Google's online service** when no offline German pack is installed; typing is always available. Graded by self-check or the AI coach. |
| Scope | **Full exam coverage**: a unit per exam part plus grammar and vocabulary units, ~150–200 exercises. Original content in the exam's formats — nothing copied from telc's published tests. |
| Exam simulation | Each exam-part unit ends with a **timed exam-format task** scored in telc points; a **Modelltest** runs the whole written exam (and optionally the oral) with telc timings, points and the 60% pass marks. |

### The exam (telc Deutsch B1, from telc's official Übungstest)

| Part | Format | Points |
|---|---|---|
| Leseverstehen 1 — Globalverstehen | 5 short texts, match one of 10 headlines each | 25 |
| Leseverstehen 2 — Detailverstehen | 1 longer text, 5 × a/b/c | 25 |
| Leseverstehen 3 — Selektives Verstehen | 10 situations, match one of 12 ads each (or x = none) | 25 |
| Sprachbausteine 1 | letter with 10 gaps, a/b/c each | 15 |
| Sprachbausteine 2 | text with 10 gaps, choose from 15 words, each used once | 15 |
| Hörverstehen 1 — Global | 5 short texts heard **once**, richtig/falsch | 25 |
| Hörverstehen 2 — Detail | 1 conversation heard **twice**, 10 × richtig/falsch | 25 |
| Hörverstehen 3 — Selektiv | 5 announcements heard **twice**, richtig/falsch | 25 |
| Schriftlicher Ausdruck | informal or semi-formal e-mail/letter covering 4 Leitpunkte, 30 min | 45 |
| **Schriftliche Prüfung** | Lesen + Sprachbausteine 90 min, Hören ~30 min, Schreiben 30 min | **225, pass ≥ 135** |
| Mündlich 1 — Kontaktaufnahme | get to know each other | 15 |
| Mündlich 2 — Gespräch über ein Thema | report on a text, exchange opinions | 30 |
| Mündlich 3 — Gemeinsam etwas planen | plan something together | 30 |
| **Mündliche Prüfung** | 20 min preparation, ~15 min in pairs | **75, pass ≥ 45** |

Writing is rated on I *Berücksichtigung der Leitpunkte*, II *Kommunikative Gestaltung*,
III *Formale Richtigkeit* (A/B/C/D = 5/3/1/0 each, up to 2 bonus points for range and
length unless any criterion is C or worse, D in I or III zeroes the text; the sum × 3).
Speaking is rated per part on I *Ausdrucksfähigkeit*, II *Aufgabenbewältigung*, III
*Formale Richtigkeit* (A/B/C/D = 4/3/1/0) and IV *Aussprache und Intonation* (3/2/1/0),
doubled for parts 2 and 3. The certificate needs ≥ 60% in both the written and the oral exam.

## DevOps course decisions (from alignment, 2026-11-18)

| Question | Decision |
|---|---|
| Grading of open answers | Fully usable offline; **optional** Claude API key in Settings enables AI feedback on open answers and STAR stories (model `claude-opus-5-5`, official `anthropic-java` SDK, with server-side `fallbacks: "default"` so a safety-classifier refusal is retried on Anthropic's recommended fallback model). |
| Cloud scope | **AWS** + cloud-agnostic content. |
| Technical depth | All tracks are first-class: Kubernetes & containers; SRE practices & incidents; IaC, CI/CD & platform engineering; System design; Linux & networking. |
| Behavioral | Lessons on STAR / senior competencies **plus** a personal **Story Bank** with timed mock-interview drills. |
| Psychological prep (2026-11-23) | A small **Interview Mindset** track (~25 exercises, 2 units): nerves and self-talk before the interview, and staying composed in the room (blanking, "I don't know", recovering mid-answer, between rounds, after a rejection). Evidence-based techniques only, no pop-psychology myths. It is part of the Mixed track like every other track (adding it re-deals the Mixed lessons once; review cards keep their refs). |
| Distribution | Signed release APK, sideloaded from GitHub Releases. Open source (MIT). No Play Store, no backend, no account. |

## Experience

- **Courses:** a course chip at the left of the Learn top bar opens the course list; picking
  one switches the path, tracks, Practice and course features. The app opens on the course
  used last.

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
  interview loop. A course names its Mixed track's titles (in its language) and may leave
  exercise kinds out of it: telc B1's *Gemischt* track leaves out letters and speaking
  turns (kinds Open and Speak), so its lessons stay short. Generated in code with a fixed seed, so lessons are stable; exercises
  keep their original refs, so the review deck sees one card per exercise.
- **Lesson:** ~6–10 exercises. Wrong answers cost a heart (charged immediately, so
  closing the app doesn't undo it) and are re-queued at the end of the lesson (must be
  answered correctly to finish). Back asks before quitting a lesson. Feedback banner after each
  answer with an explanation.
- **Exercise kinds:** single choice, multi-select, fill-the-blank, build-a-command
  (token bank with distractors), order-the-steps, match pairs, categorize, open answer
  (rubric self-check or AI feedback), **reading** (a text with several questions — also
  used for multi-gap cloze texts), **listening** (the same, but the text is spoken by
  text-to-speech, up to a play limit, and shown only after answering) and **speaking** (an
  open answer given aloud and transcribed). A reading or listening exercise counts as right
  when every question is; it reports how many were. Each kind can be switched off in Settings; lessons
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

- **Graded open answers:** a course can give open and speaking answers a **rubric** of
  criteria with levels and points (telc writing and speaking). The self-check then asks
  for a level per criterion, with the descriptors; the AI coach rates each criterion and
  explains, in the course's language — except criteria marked self-rated (pronunciation,
  which a transcript can't show), which only the learner rates. Without a rubric, open answers keep the key-point
  self-check.
- **Unit test (Prüfungsteil):** a unit can end with a timed task in the exam's format,
  in place of the mock interview. Tasks are answered one after another with no feedback or
  second tries (they can be skipped); no hearts. When a section's time runs out, the task on
  screen keeps whatever was answered (e.g. 9 of 10 matches). Written and spoken answers are
  only handed in during the test; like telc's examiners, the learner rates them afterwards,
  off the clock (self-assessment or AI coach), or skips the rating (0 points); leaving the
  rating step keeps the result with unrated answers at 0. A test in progress lives only in
  memory: if Android ends the app in the background, the attempt is lost (like a lesson). The result
  shows points per part in the exam's scoring (to the half point) and the pass mark; misses
  go to the review deck.
- **Modelltest:** a unit with no lessons and only a test is a full mock exam; the German
  course has a Modelltest track (written exam: Lesen + Sprachbausteine 90 min, Hören 30,
  Schreiben 30, passed from 135/225; oral exam: 75, passed from 45). Sections run in order,
  each with its own clock, and end when time runs out. An exam can have a pass mark of its
  own (telc's written exam passes on its total) or per section. Every attempt is kept and
  the last one is shown on the step.
- **Mock interview** steps only collect open answers checked by key points (interview
  questions); rubric-rated tasks (letters, speaking) are exam practice instead.

## Non-goals

Cloud sync, multiple users, Play Store publishing, GCP/Azure-specific content, importing
courses on the phone, AI-generated courses, recording or replaying the learner's voice.

## Test seams (TDD)

1. `AnswerChecker.check(exercise, response)` — grading per exercise kind.
2. `LessonSession` — answer flow, mistake re-queue, hearts, completion result; which
   exercises a lesson plays given switched-off kinds (`playableItems`).
3. `Progress` reducers — XP, daily goal, streaks, hearts refill, unlocks, review deck.
4. Content validation — every bundled track JSON parses and is internally consistent;
   `MixedTrack.from` covers every exercise once (except kinds the course leaves out),
   interleaves tracks, and is deterministic.
5. `Practice.queue` — practice-session selection (due first, top-up rules, switched-off kinds).
   `Path` — a unit's steps, their unlock rules, the current step, unit review and mock
   interview selection; `Progress` mastery and chest. `Practice.forCourse`/`due`/`deckSize` —
   practice and review counts per course.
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
10. Courses — `ContentRepository` loads every bundled course; ids are unique across
    courses; Practice and the review deck counts are per course; switching course keeps
    each course's current track.
11. `Rubrics` — telc writing/speaking points from criterion levels (bonus rules, zeroing,
    weighting, pass mark); `ExamSession` — order of tasks, skipping, time running out, part
    points from questions/rubric points, section and exam pass marks; `Path` test steps;
    `Progress.completeExam`.

## Plan (vertical slices)

1. **Courses** — course manifest and asset layout, DevOps moved into a course with ids
   unchanged, course switcher, per-course current track and Practice, course features
   (Story Bank tab, Mixed track), app renamed Stepwise.
2. **German course + reading** — the course with its language for session screens; the
   reading exercise (texts, matching, cloze); Lesen and Sprachbausteine/grammar units.
3. **Listening** — text-to-speech with speaker voices and play limits; Hören units.
4. **Writing** — course rubrics, rubric self-check, coach rating by criteria; Schreiben units.
5. **Speaking** — speech-to-text answers (prefer on-device), microphone permission; Mündlich units.
6. **Unit tests and Modelltest** — timed exam-format steps, exam runs and scoring.
7. **Content** — fill every unit to the target size; review pass; device checks on Waydroid.
8. **Mixed track per course** — the course manifest configures its Mixed track (id, titles,
   colour, kinds left out); telc B1 gets *Gemischt* without Open/Speak exercises.
9. **Interview Mindset** — the DevOps course's psychological-prep track.
