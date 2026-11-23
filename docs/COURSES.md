# Course format

A course is a folder under `app/src/main/assets/courses/`. Folders load in name order
(`01_devops`-style prefixes are fine; the course's identity is the `id` in `course.json`).

```
courses/<dir>/
  course.json                 # the manifest
  tracks/NN_<track id>.json   # tracks, in file-name order
  behavioral_questions.json   # only for courses with "storyBank": true
```

## course.json

| Field | Meaning |
|---|---|
| `id` | Unique course id. Never change it once shipped. |
| `title`, `subtitle` | Shown in the course picker. |
| `color` | `#RRGGBB`. |
| `icon` | Icon name, mapped in `ui/Components.kt` (`trackIcon`); unknown names get a generic icon. |
| `language` | BCP 47 language of the content (`en`, `de`); session screens use it. Default `en`. |
| `storyBank` | `true` shows the Story Bank tab for this course; needs `behavioral_questions.json`. |
| `mixedTrack` | A generated track that interleaves the course's other tracks (see below); omit for none. |
| `rubrics` | Named rubrics for grading open answers like an exam (see below). |
| `coachRole` | The AI coach's persona (system prompt) for this course, e.g. a telc examiner. |

### Mixed track

The Mixed track is built in code from the course's other tracks (every lesson exercise once,
each track spread evenly, lessons of 7–8, six lessons a unit, fixed shuffle). The manifest
only names it, in the course's language:

```json
"mixedTrack": {
  "id": "de-mix",
  "title": "Gemischt: Alle Prüfungsteile",
  "subtitle": "Kurze Aufgaben aus allen Teilen im Wechsel",
  "color": "#0891B2",
  "unitTitle": "Runde",
  "unitDescription": "…",
  "lessonTitle": "Mix",
  "leaveOut": ["Open", "Speak"]
}
```

Units are titled `unitTitle` + number, lessons `lessonTitle` + number; their ids are
`<id>-round-N` and `<id>-N`, so `id` must be unique across courses like any track id.
`leaveOut` lists exercise kinds (`content/Model.kt`'s `ExerciseKind`: `Choice`, `Multi`,
`Fill`, `Build`, `Order`, `Match`, `Categorize`, `Open`, `Speak`, `Read`, `Listen`) kept out
of the mix. Adding or removing a track (or changing `leaveOut`) re-deals every Mixed lesson;
review cards keep their refs, but finished Mixed lessons get new questions.

## Tracks

Session screens (instructions, buttons, feedback, the path's labels) come in the course's
`language`; `ui/Strings.kt` has English and German — add a `Strings` for a new language.

A track is `{id, title, subtitle, color, icon, units: [{id, title, description, lessons:
[{id, title, exercises: [...]}]}]}`. Each exercise has a `type`; see `content/Model.kt`
for the kinds and their fields. Track, unit and lesson ids must be unique across **all**
courses, because saved progress is keyed by them; an exercise's identity is
`<lesson id>#<index>`, so reordering a lesson's exercises resets their review cards.

`ContentRepositoryTest` parses and validates every bundled course; run
`./gradlew testDebugUnitTest` after editing content.

### Exercise types

`choice`, `multi`, `fill`, `build`, `order`, `match`, `categorize`, `open` (see the DevOps
tracks for examples) and `passage`: a `text` with several `questions`, each picking one
option — the reading, cloze and matching tasks of language exams:

```json
{"type": "passage", "prompt": "Welches Wort passt in die Lücken?", "text": "… **(21)** …",
 "options": ["a) ab", "b) bis"],
 "questions": [{"text": "(21)", "answer": 1},
               {"text": "Ist das richtig?", "options": ["richtig", "falsch"], "answer": 0}],
 "explain": "…"}
```

For a listening task, give an `audio` script instead of (or besides) `text`:
`"audio": [{"speaker": "Moderatorin", "text": "…"}, …], "plays": 2`. The phone's
text-to-speech reads it in the course's language, a different voice (or pitch) per speaker,
at most `plays` times; the script is shown after answering. Write numbers the way they
should be spoken when it matters ("vierzehn Uhr fünfunddreißig").

A question uses its own `options`, or the passage's shared ones. Number questions in their
`text` as the exam does; the app shows it as written. It counts as right when every
question is.

An `open` exercise with `"speak": true` is answered aloud: a microphone button dictates into
the answer field with the device's speech recognizer (on-device preferred); typing still works.

### Rubrics

An `open` exercise with `"rubric": "<id>"` is rated like an exam instead of by key points:
the learner (or the AI coach) picks a level per criterion and sees the points and pass mark.

```json
"rubrics": {"schreiben": {
  "title": "Schriftlicher Ausdruck",
  "criteria": [{"name": "Berücksichtigung der Leitpunkte", "fromKeyPoints": true,
                "levels": [{"label": "A", "points": 5, "description": "…"}, …]}, …],
  "bonuses": ["Besonders vielfältiger Wortschatz und Satzbau", …],
  "zeroIfLowest": [0, 2], "multiplier": 3, "passPercent": 60}}
```

Levels are best first. A `"selfRated": true` criterion is left to the learner (the AI coach
doesn't rate it — e.g. pronunciation from a transcript). A `fromKeyPoints` criterion follows the exercise's `keyPoints`
covered (all → first level, one missing → second, …). Bonuses add one point each, but only
when no criterion is below its second level and not all are at the best. `zeroIfLowest`
lists criteria whose lowest level scores the whole answer zero. The sum is multiplied by
`multiplier`; the answer passes at `passPercent` of the maximum.

### Unit tests and mock exams

A unit can end with a timed test in the exam's format. A unit with `"lessons": []` and a
test is a full mock exam (one path step, open from the start):

```json
"test": {"title": "Modelltest 1: Schriftliche Prüfung", "passPercent": 60,
  "sections": [{"title": "Hörverstehen", "minutes": 30, "passPercent": null,
                "parts": [{"title": "Hören Teil 1", "points": 25, "exercises": [ … ]}]}]}
```

Each section runs on its own clock. A part's `points` are shared out by what its tasks
earn: per question for passages, per rubric point for rated answers, all or nothing
otherwise. Sections pass at `passPercent` (default 60; `null` for none); an exam-level
`passPercent` also requires the total. Test exercises have refs `<unit id>:test#<n>`.
