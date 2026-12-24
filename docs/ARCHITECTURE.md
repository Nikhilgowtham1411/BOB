# Architecture
Two Gradle modules to start; split further only when a feature needs it.

| Module | Contents |
|---|---|
| `core` | Pure Kotlin, no Android: Telugu-to-Latin transliteration, intent parsing, replies, status drafts. Unit-testable anywhere. |
| `app` | Compose UI, speech recognition, TTS, mascot, encrypted store, Android intents. |

Flow: text/voice -> `core` (transliterate, parse) -> Reply + optional Action -> UI confirms -> Android intent.

Each reply carries Tanglish text (shown) and Telugu script (spoken), because Telugu TTS voices read Latin text badly.

## Roadmap
1. Foundation: chat, voice, mascot, encrypted storage, privacy screen, CI.
2. Conversation: on-device LLM evaluation (RAM, licence, Telugu quality), streaming, voice barge-in with echo cancellation.
3. Floating companion overlay, reminders, action log, opt-in notification access.
4. CameraX pose coach with on-device landmarks.
5. Schedules, pre-approved auto-replies, stickers.
6. Hardening.

## Permission matrix
| Permission | Why | Milestone |
|---|---|---|
| RECORD_AUDIO | Voice input, asked on first mic tap | 1 |
| SET_ALARM | Timers and alarms via the clock app | 1 |
| SYSTEM_ALERT_WINDOW | Floating companion | 3 |
| Notification listener | Opt-in replies | 3 |
| CAMERA | Pose coach | 4 |

INTERNET is used only by the optional AI conversation (off by default). The accessibility service reads screens only while running a command.

## Threat model
| Risk | Mitigation |
|---|---|
| Stolen data file | AES-GCM with Android Keystore key |
| Cloud backup copies data | `allowBackup=false` and extraction rules |
| Speech sent to a server | On-device recognizer by default; system recognizer is opt-in with disclosure (it is a separate app with its own network access) |
| Export file is readable | Warn before export |
| Unwanted action | Every action needs a tap; dialer and SMS only prefill |
| Secrets in a public repo | No keys committed |
