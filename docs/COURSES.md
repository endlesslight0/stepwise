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
| `mixedTrack` | Id of a generated track that interleaves the course's other tracks; omit for none. |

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
