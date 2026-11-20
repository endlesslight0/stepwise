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

A track is `{id, title, subtitle, color, icon, units: [{id, title, description, lessons:
[{id, title, exercises: [...]}]}]}`. Each exercise has a `type`; see `content/Model.kt`
for the kinds and their fields. Track, unit and lesson ids must be unique across **all**
courses, because saved progress is keyed by them; an exercise's identity is
`<lesson id>#<index>`, so reordering a lesson's exercises resets their review cards.

`ContentRepositoryTest` parses and validates every bundled course; run
`./gradlew testDebugUnitTest` after editing content.
