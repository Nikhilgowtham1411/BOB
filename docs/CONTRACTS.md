# Core contracts (milestone 1)
Implements docs/ASSISTANT_FOUNDATION.md in `core/src/main/kotlin/bob/core`.

| Foundation name | Code |
|---|---|
| AssistantOrchestrator | `AssistantOrchestrator` (`handle`, `confirm(id)`, `report`, `cancel`) |
| LanguageNormalizer | `LanguageNormalizer`, `Transliterator` |
| IntentRouter | `IntentRouter` -> `IntentResult` |
| ResponseEngine | `ResponseEngine`, `RuleResponseEngine` |
| ActionPlanner | `ActionPlanner` -> `ActionProposal` |
| Policy | In `ActionPlanner` and `confirm`: every action needs a tap |
| ActionExecutor | `app/.../Actions.kt` `execute` -> `ActionResult` |
| MemoryRepository | `MemoryRepository`; persisted by the app, AES-GCM |
| SessionController | `SessionController` |
| VoiceGateway | `app/.../Voice.kt` (no interface yet) |
| Diagnostics | None: the app logs and sends nothing |

Conversation context is what the orchestrator holds in memory: the pending proposal, the field being asked for,
and the last app, person and number. It is not persisted.

## Known limits
- Keyword rules only; no model. Unknown phrases get an honest "not understood".
- No contacts access, so calls and messages need a number.
- "Draft but don't send" is treated as a cancel. Safe, but not what was asked.
- Camera, reminders, voice selection by chat and language switching from the ChatGPT corpus are not implemented.
- Barge-in is by tapping, not by speaking over the reply.
