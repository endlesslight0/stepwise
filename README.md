# Stepwise

A gamified Android learning app with several courses. (Formerly *Uptime*; updates
install over it and keep your progress.)

## Courses

**DevOps & SRE interviews** — senior DevOps / SRE / Platform Engineer interview prep.
- 8 tracks, 61 lessons, 404 exercises: Kubernetes & Containers · SRE Practices & Incidents ·
  IaC, CI/CD & Platform · System Design · Linux & Networking · AWS · Behavioral Interview ·
  **Interview Mindset** (nerves, self-talk, blanking, recovering, rejection) — plus a **Mixed**
  track that interleaves them like a real interview loop.
- **Story Bank**: STAR stories, competency coverage, timed behavioral drills.

**telc Deutsch B1** — preparation for the telc Deutsch B1 (Zertifikat Deutsch) exam,
entirely in German. Original content in the exam's formats, 222 exercises:
- **Leseverstehen** Teil 1–3, **Sprachbausteine** Teil 1–2 with grammar units.
- **Hörverstehen** Teil 1–3, read aloud by the phone's text-to-speech (needs a German voice:
  *Settings → Text-to-speech*), with the exam's play limits.
- **Schriftlicher Ausdruck**: e-mails rated by telc's criteria (Leitpunkte, Kommunikative
  Gestaltung, Formale Richtigkeit, bonus points) — by yourself or by the AI coach, which
  also lists corrections.
- **Mündlicher Ausdruck** Teil 1–3: answer out loud; the phone transcribes (on-device when
  a German offline pack is installed), or type.
- **Gemischt**: the short tasks of every part interleaved (169 exercises, no letters or
  speaking turns).
- A **timed Prüfungsteil** at the end of each exam-part unit, and **Modelltest 1** (written:
  225 points, pass from 135; oral: 75 points, pass from 45), scored in telc points.

## Everywhere

- **Gamified**: XP, daily goal, streaks, hearts (or unlimited), a path that unlocks as you go.
- **Spaced repetition**: missed questions enter a review deck (1 → 3 → 7 → 16 → 35 days);
  Practice serves the current course and never costs hearts.
- **Optional AI coach**: paste a Claude API key in *Profile → Settings*. Everything else
  works offline.
- Optional daily reminder.

## Install on your phone

1. Copy `dist/stepwise-1.1.4.apk` to the phone (USB, cloud drive, or
   `adb install dist/stepwise-1.1.4.apk`).
2. Open it from *My Files*; allow "Install unknown apps" for that source when asked.

## Develop

See `AGENTS.md` for build/test commands and architecture, `docs/SPEC.md` for the product
spec, `docs/COURSES.md` for adding a course, and `GLOSSARY.md` for vocabulary.
