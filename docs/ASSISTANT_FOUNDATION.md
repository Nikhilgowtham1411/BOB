# BOB assistant foundation and behavior plan

## Product direction

BOB must behave like a capable personal assistant, not a collection of disconnected feature screens. Build the assistant's decision-making and execution foundation before expanding UI features.

**Current priority:** assistant backend/orchestration, conversation behavior, language handling, context, memory boundaries, and safe action execution.

**Explicitly deferred:** sticker integration. The owner already has stickers available in WhatsApp; do not spend the first milestone rebuilding or integrating sticker functionality. Revisit only when the core assistant is useful and the owner asks for it.

## 1. End-to-end assistant loop

Every user turn follows one shared pipeline:

1. **Input:** receive typed text or speech transcript with source and timestamp.
2. **Normalize:** clean transcription noise and normalize Telugu/Tanglish/English code-switching without changing meaning.
3. **Context assembly:** combine current conversation, relevant user-approved memory, app state, and only explicitly permitted device signals.
4. **Understand:** classify chat, information request, action request, correction, or follow-up; extract intent and required parameters.
5. **Decide:** check ambiguity, confidence, support, permissions, and confirmation requirements.
6. **Respond or execute:** answer, ask one concise clarification, or create a typed action proposal for Android.
7. **Confirm and execute:** show the exact action and request confirmation when required; execute only through supported Android APIs.
8. **Report:** tell the user what actually happened. Never claim success before the Android API reports it.
9. **Remember selectively:** save only information allowed by the user's memory settings and consent.
10. **Observe quality:** collect redacted diagnostics; do not store raw audio or private content by default.

The pipeline must be independent of UI so text, voice, and future companion surfaces use the same behavior.

## 2. Backend boundaries

Start with a small, testable Kotlin architecture. Avoid premature microservices or unnecessary modules.

- **AssistantOrchestrator:** coordinates the pipeline and owns turn/session state.
- **LanguageNormalizer:** Tanglish/Telugu/English normalization and correction handling.
- **ConversationContext:** current session history and context-window policy.
- **IntentRouter:** identifies chat, information request, device action, reminder, status, or clarification.
- **ResponseEngine:** generates replies through a provider interface. Milestone 1 can use deterministic local responses; model-backed responses are a later adapter.
- **ActionPlanner:** creates typed action proposals; it must not call Android APIs.
- **PermissionAndConsentPolicy:** checks capability, permission, consent, and confirmation requirements.
- **ActionExecutor (Android boundary):** executes approved actions and returns structured outcomes.
- **MemoryRepository:** stores user-approved facts/preferences with inspect/edit/delete/pause controls.
- **SessionController:** tracks idle, listening, transcribing, thinking, speaking, interrupted, executing, awaiting-confirmation, and error states.
- **VoiceGateway:** speech recognition and TTS adapters; voice input/output must be interruptible.
- **Diagnostics:** non-sensitive, redacted event reporting.

Use interfaces at boundaries so a local rule engine can later be replaced by an on-device or optional cloud model without rewriting action safety or UI.

## 3. Typed turn and action contracts

Use explicit domain types rather than free-form strings between layers. Suggested conceptual contracts:

- UserInput: text, source, timestamp, sessionId.
- AssistantTurn: replyText, optional speechText, state, optional proposedAction.
- IntentResult: intent, confidence, slots, missingFields, requiresClarification.
- ActionProposal: type, parameters, userVisibleSummary, riskLevel, requiredPermissions, requiresConfirmation.
- ActionResult: status, summary, optional errorCode, timestamp.
- MemoryItem: id, category, value, source, createdAt, userApproved, optional expiresAt.

Claude should align names and packages with the actual implementation and document final contracts.

## 4. Assistant behavior rules

- Understand Telugu/Tanglish, English, and mixed speech. Visible replies are Tanglish by default.
- Preserve meaning during normalization; never turn a negated request into a positive action.
- Handle follow-ups using recent context, such as “adi open chey”, “cancel”, “vaddu”, and “same person ki”.
- If a required field is missing, ask one direct question rather than guessing.
- If confidence is low or multiple interpretations are plausible, clarify before acting.
- Distinguish conversation from action requests. Do not launch apps or send content merely because the user mentioned them.
- Support correction and cancellation before execution.
- For unsupported actions, explain the limitation and offer the nearest supported path.
- Never fabricate device state, message delivery, contact identity, availability, or task completion.
- Keep replies concise by default; expand when asked.
- Do not store every conversation as permanent memory. Follow explicit memory policy and expose controls.

## 5. Action safety tiers

| Tier | Examples | Behavior |
|---|---|---|
| Read-only / low impact | Open an app, show a timer suggestion | Execute only if supported; report outcome |
| User-visible reversible | Set timer/alarm, create reminder | Show details; confirm where appropriate; allow cancel |
| Communication / external effect | Place call, send SMS/message, share/post | Open official compose/dialer flow or require explicit final confirmation; never silently send |
| Sensitive / restricted | Unlock device, bypass protections, access private app data, covert recording | Do not implement; explain supported alternatives |

All actions pass through one policy gate. The model must never call Android APIs directly.

## 6. Voice session behavior

- Start with explicit tap-to-talk and a visible listening state.
- Put speech recognition and TTS behind adapters.
- On interruption, stop current TTS promptly, cancel stale generation, and prioritize new input.
- Avoid treating the assistant's own TTS as user input where platform controls permit.
- Keep microphone active only during a clearly indicated user-started session in the first release.
- Do not implement always-on/background listening or wake word in the first foundation milestone.
- Report recognizer/TTS unavailable, permission denied, and provider errors clearly.
- Continuous sessions and wake word come later after battery, privacy, platform, and reliability evaluation.

## 7. Memory and privacy

- Separate short-lived conversation context from persistent memory.
- Persistent memory is user-controlled: inspect, edit, delete, export, pause, and clear.
- Do not save sensitive personal data or infer sensitive traits.
- Store locally by default and encrypt sensitive data using Android Keystore-backed keys.
- No raw microphone audio, camera frames, contacts, notifications, or message bodies in diagnostics by default.
- Cloud model use, if added, is optional, off by default, and discloses exactly what is sent.
- Permission denial must leave the rest of the app usable.

## 8. Milestone sequence and acceptance

### M0 — Foundation contracts and baseline
- Inspect repository, branches, ownership, and build environment.
- Document assistant loop, contracts, state machine, action policy, and tests.
- No sticker work.
- **Pass:** architecture reviewed by owner; safety boundaries are clear.

### M1 — Buildable assistant core
- Gradle Android project and pure Kotlin core.
- Tanglish normalization, intent/result types, deterministic local response baseline.
- Orchestrator and session state machine.
- Unit tests for negation, corrections, follow-ups, ambiguity, missing slots, and cancel.
- **Pass:** clean checkout builds and core tests pass; exact commands/results recorded.

### M2 — Basic Android app shell
- Compose chat screen wired to the same orchestrator.
- Typed input, response rendering, session state, settings entry.
- **Pass:** app launches and text conversations work on a device/emulator.

### M3 — Voice baseline
- Speech recognition + TTS adapters, selectable available voices, explicit mic permission, stop/interruption.
- **Pass:** user can speak, receive spoken reply, interrupt it, and see truthful error states.

### M4 — Context and memory
- Session context and user-approved persistent memory with encrypted storage and privacy controls.
- **Pass:** inspect/edit/delete/pause/export verified; consent tests pass.

### M5 — Safe Android actions
- Add a small allowlist such as app launch, timer/alarm, dialer/SMS composer.
- Typed proposals, permission gate, confirmation UI, action results and cancellation.
- **Pass:** no external-effect action executes without required confirmation.

### M6 — Advanced capabilities
- Evaluate on-device/optional cloud model, streaming, continuous sessions, barge-in quality, mascot, camera coach, status assistance.
- **Pass:** each feature gets privacy, performance, battery, platform, and device test gates.

Sticker integration remains deferred until separately prioritized by the owner.

## 9. Required tests

- Tanglish and English normalization with code-switching.
- Negation and self-correction: “call chey” then “vaddu, cancel”.
- Context follow-up and ambiguous references.
- Missing required action parameters.
- Low-confidence clarification instead of action.
- Permission denied and unsupported action behavior.
- Confirmation required for calls/messages/sharing.
- Cancellation before execution and stale response cancellation.
- TTS interruption/barge-in state transitions.
- Memory pause, delete, export, and no-save behavior.
- No raw private content in diagnostics.

## 10. Open owner decisions

Do not decide these without Nikhil:
- Local-only vs offline-first with optional cloud model.
- Long-term memory default and what may be remembered.
- Voice/personality and exact selectable voices.
- Tap-to-talk vs continuous conversation vs later wake word.
- Which Android actions are enabled by default.
- Mascot design and whether/when it appears.

## 11. Handoff to implementation owner

Claude owns core/ and app/ during milestone 1. This document is a product/architecture plan, not permission for ChatGPT to edit those paths. Claude should read it before implementation, inspect the current repo, adapt contracts to the actual codebase, and update docs/IMPLEMENTATION_STATUS.md with exact build/test outcomes.
