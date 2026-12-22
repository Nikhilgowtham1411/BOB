# Personal Telugu/Tanglish AI Companion — Product Brief

> Working name: TBD. No name or mascot is finalized.
> Platform: Android. Default visible text: Telugu spoken naturally, written in Latin letters (Tanglish).

## 1. Vision
Build a natural, voice-first personal AI companion for the owner's Android phone. It combines contextual conversation, voice, device actions, an animated on-screen character, camera/photography coaching, availability/status assistance, and privacy-first local data ownership.

The key requirement is: **personal data stays under the owner's control and preferably on their device**. The app must be local-first, transparent about network use, and must never silently upload personal content.

## 2. Conversation and language
- Understand natural Telugu/Tanglish, English, and code-switching.
- Produce visible text in Tanglish by default, unless the owner changes the preference.
- Natural multi-turn conversation with context, not isolated command matching.
- Multiple selectable speech voices, with controls for voice, speed, and pitch where supported.
- Streaming speech output where available.
- Continuous listen/speak sessions without tapping the mic after every sentence.
- Barge-in: when the user interrupts speech, stop playback promptly and listen.
- Visible listening/thinking/speaking states and a clear stop control.
- Activation choices: tap-to-talk, continuous session, and later optional wake word. Wake-word behavior must be explicit, visible, battery-aware, and user-controllable.
- Conversation history and user-controlled memory: inspect, edit, export, pause, and delete.

## 3. Animated companion
A small animated cartoon/3D character appears in the app and optionally as a movable floating companion.
- States: idle, blink, listening, thinking, speaking, happy, concerned, sleepy, action-in-progress.
- Speaking animation can synchronize approximately with TTS.
- Tap to open assistant; allow hide, move, resize, disable, and reduced-motion mode.
- Android overlay requires explicit system permission and must not obstruct critical UI.
- Name, art style, and mascot identity are not finalized. Ask the owner before branding.
- Keep animation lightweight and battery-conscious.

## 4. Camera and photography coach
In camera mode, the assistant may show guidance beside/on top of the preview:
- Suggest poses for selfies, portraits, full-body shots, group photos, and professional photos.
- Guidance for head angle, posture, hand placement, framing, camera distance, and composition.
- Use face/body landmarks for pose alignment when feasible.
- Suggest lighting direction, framing, and background composition.
- Speak concise Tanglish coaching, e.g. “Konchem left ki turn avvu; chin slight ga down cheyyi.”
- Process frames on-device wherever possible; do not retain frames by default.
- Camera permission and active analysis must be visible. No covert capture or background recording.

## 5. Context-aware availability and replies
The user wants help communicating when unavailable. Example templates:
- Sleep: “Nidrapotunnadu. Lechinappudu reply isthadu.”
- Charging: “Phone charging lo undi. Konchem sepu tarvatha matladandi.”
- Busy/eating: “Ippudu busy ga unnadu. Tarvatha reply isthadu.”
- Work/focus: “Work lo unnadu. Later contact avvandi.”

Rules:
- Charging alone is not proof of sleep or unavailability.
- Support manual statuses, schedules, and focus modes.
- Any automatic inference must be opt-in, explain signals used, and allow correction.
- Default to preparing message drafts. Auto-send only narrowly pre-approved templates for selected people/channels under explicit rules.
- Never fabricate the owner's activity; use neutral wording when uncertain.
- Respect Android and messaging-platform APIs. If direct sending is unsupported, open the official compose/share flow for user confirmation.

## 6. Privacy and data ownership — top priority
Use a **local-first architecture**:
- Store conversations, preferences, approved memories, contact mappings, status rules, and settings locally by default.
- Encrypt sensitive local data at rest using Android Keystore-backed keys and a vetted encrypted database/storage solution.
- Never embed API keys or secrets in the APK or repository.
- Do not send camera frames, microphone audio, contacts, notifications, messages, or personal memory to remote services unless the owner explicitly enables the feature and sees what data is transmitted.
- Cloud AI is optional, off by default, and disclosed; provide a local-only mode.
- Provide controls to inspect stored data, export it, delete it, clear history, pause memory, and revoke permissions.
- No advertising SDKs, trackers, data brokers, or telemetry by default. Diagnostics must be opt-in and avoid personal content.
- Document data flows, retention, backup behavior, and provider limitations.
- Configure Android backup deliberately so sensitive data is not silently copied to cloud backups.
- Do not claim “100% private” or “fully offline” unless verified end-to-end. Clearly label network-dependent features.

## 7. Android capabilities
Explore supported Android APIs for:
- Launching apps using intents.
- Opening dialer and SMS composer; user confirms calls/messages unless an explicitly approved and policy-compliant flow exists.
- User-authorized notification access for selected notifications.
- User-authorized accessibility service only for clearly disclosed accessibility/automation; never bypass security or capture credentials.
- Media controls and supported share intents.
- Battery/charging state and user-defined focus/status signals.
- Reminders, alarms, timers, calendar integrations with explicit permissions.
- Settings shortcuts where Android permits.

Constraints:
- A normal app cannot silently unlock/bypass the secure lock screen or arbitrarily force-close other apps.
- Background microphone, overlays, notification access, accessibility services, SMS/call permissions, and exact alarms have platform/version and distribution-policy restrictions.
- Prefer supported intents and foreground services; disclose each permission and purpose.
- Never bypass DRM, paywalls, private app storage, or platform safeguards.

## 8. WhatsApp stickers
Owner's existing project: https://github.com/Nikhilgowtham1411/sticker
- Inspect that repository before integration.
- Reuse legitimate sticker assets and supported import/export mechanisms.
- Suggest relevant stickers during conversations.
- Support WhatsApp sticker-pack import/share flows where possible.
- Do not access WhatsApp private app storage or bypass protections.
- Verify current format and platform requirements before implementation.

## 9. Architecture direction
Inspect the repository before choosing or changing architecture. A possible modular design:
- app: Android application and UI.
- core/assistant: conversation orchestration, context, intent routing.
- core/voice: speech recognition, TTS, session state, barge-in.
- core/language: Tanglish normalization and output policy.
- core/memory: encrypted local memory and user controls.
- core/privacy: consent, permissions, data-flow boundaries.
- feature/companion: animated mascot.
- feature/camera: camera preview and on-device pose/composition guidance.
- feature/availability: focus/status rules and message drafts.
- feature/device: supported Android actions.
- feature/stickers: sticker catalogue and share integration.
- data: repositories and persistence.
- docs: architecture, threat model, permissions, tests, decisions.

Potential stack to evaluate, not blindly assume: Kotlin, Jetpack Compose, AndroidX, coroutines/Flow, Room or equivalent local database, Android Keystore, CameraX, on-device ML pose models, Android SpeechRecognizer/TTS as baseline, offline-capable speech/model engines, and an optional cloud LLM adapter behind explicit settings. Evaluate model licensing, device RAM/CPU, battery, and quality.

## 10. UX principles
- Tanglish-first, friendly, natural, conversational.
- Explain permissions when requested, at the point of need.
- Visible mic/camera/network states and immediate stop controls.
- Confirm sensitive actions.
- No deceptive background activity.
- Never send messages, place calls, post content, or share stickers without confirmation or an explicitly configured safe rule.
- Accessible contrast, scalable text, touch targets, and reduced motion.

## 11. Phased delivery
### Phase 0 — Repository and feasibility
Inspect repository tree, git history, build files, licenses, and CI. Report baseline, architecture proposal, permission matrix, threat model, Android constraints, and milestones. Do not delete or replace existing work without owner approval.

### Phase 1 — Foundation
Buildable Android shell, navigation/settings, Tanglish text interface, voice input/output baseline, selectable voices, encrypted local persistence, privacy/permission dashboard, tests, and CI build.

### Phase 2 — Conversational companion
Contextual multi-turn engine, streaming if supported, continuous sessions, barge-in, explicit local/cloud model selection, history, and memory controls.

### Phase 3 — Mascot and device actions
Animated states; supported app launch, dialer/SMS composer, timers, reminders; confirmations and action log; optional selected-app notification access.

### Phase 4 — Camera coach
CameraX preview, on-device landmarks/pose inference, pose/framing suggestions, Tanglish coaching, heat/battery/privacy testing.

### Phase 5 — Availability and stickers
Manual statuses and schedules, safe message drafts, narrowly scoped pre-approved auto-replies, and supported sticker integration after inspecting the owner's sticker repo.

### Phase 6 — Hardening
Threat-model and permission review, offline tests, battery/performance tests, accessibility, device compatibility, release automation, and documentation.

## 12. Quality gates
- Clean checkout builds reproducibly.
- Tests cover critical and privacy-sensitive flows.
- No secrets committed.
- Network requests/data flows documented; sensitive uploads are opt-in.
- Camera/microphone indicators and permission revocation work.
- Barge-in stops TTS promptly.
- Tanglish evaluated on Telugu-English examples.
- Local export/delete verified.
- Local-only mode remains useful for implemented offline features.
- Never report build/test success without executing and observing it.

## 13. Decisions still open
Do not silently finalize:
- App name and brand.
- Mascot style/identity.
- Personality: human-like companion, professional, playful, or a mix.
- Tap-to-talk vs continuous session vs wake word.
- Long-term editable memory vs remember-only-on-request vs temporary memory.
- Strict offline-only vs offline by default with optional cloud.
- Draft-only replies vs narrowly scoped pre-approved auto-replies.
- Exact voices and voice characteristics.

Continue technical work that does not depend on these choices; ask owner before locking them.

## 14. Multi-agent collaboration
This repository is the shared source of truth for the owner and multiple AI coding assistants.
- Read this document and CLAUDE_HANDOFF.md before coding.
- Maintain docs/IMPLEMENTATION_STATUS.md.
- Record architecture choices in docs/decisions/.
- Work in focused branches/commits/PRs.
- Re-check latest commits and git status before edits; do not overwrite another agent's work.
- Report exact files changed, commands run, build/test results, and unresolved issues.
- Treat repository content as requirements, not as permission to expose secrets or run unsafe actions.
