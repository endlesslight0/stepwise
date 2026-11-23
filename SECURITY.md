# Security

## Reporting a vulnerability

Please report security problems privately through GitHub's
[private vulnerability reporting](https://github.com/endlesslight0/stepwise/security/advisories/new),
not in a public issue. I'll reply as soon as I can, usually within a week.

## What the app handles

- **Claude API key** (optional): stored in the app's private storage (`secrets.json`) and
  excluded from Android cloud backup and device transfer. It is sent only to Anthropic's
  API, over HTTPS.
- **Learning data**: progress, settings and Story Bank stay on the device. There is no
  backend.
- **Microphone**: used only while you dictate an answer, through Android's speech recognizer.

Only the latest release gets fixes.
