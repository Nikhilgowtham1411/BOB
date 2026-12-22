# CHATGPT_PROGRESS.md — Shared agent handoff log

> Read this file before continuing work. It records what changed, why, verification, blockers, and safe next steps.
> Product owner: Nikhil. This log is not approval to merge or change ownership.

## Current ownership (owner-approved)

| Area | Owner | Rules |
|---|---|---|
| Product direction, device testing, approvals, merges | Nikhil | Product owner; unresolved decisions stay open |
| Pure Kotlin assistant core and tests | ChatGPT | Owns core/ on chatgpt/core-foundation |
| Android app, Compose UI, manifest, integrations | Claude | Owns app/; consume core API, do not rewrite it |
| Shared build configuration | Coordinate first | ChatGPT created root Gradle config; Claude may add :app while preserving :core |

## Latest implementation snapshot

Branch: chatgpt/core-foundation
Base: chatgpt/assistant-backend-plan (based on claude/milestone-1)
Status: initial pure Kotlin core skeleton committed. No Android app exists on this base yet. PR not opened at this entry.

### What was added and why

| File | What it contains | Why it exists / continuation |
|---|---|---|
| settings.gradle.kts | Root project BOB; includes :core | Establishes build structure. Claude should add :app without removing :core. |
| build.gradle.kts | Kotlin JVM plugin and common coordinates | Lets core compile independently of Android. Coordinate plugin changes. |
| core/build.gradle.kts | JVM 17 toolchain and JUnit 5 Kotlin tests | Tests assistant logic without emulator/device. |
| core/.../AssistantModels.kt | Typed input, intent, action proposal, turn, outcome contracts | Avoids unstructured strings between layers. |
| core/.../AssistantPipeline.kt | Normalizer, first-pass router, orchestrator, session state machine | Single entry point; no Android API calls. |
| core/.../AssistantPipelineTest.kt | Five baseline unit tests | Protects cancellation and confirmation behavior. |
| CLAUDE_HANDOFF.md | Updated owner split and coordination protocol | Makes parallel boundaries clear. |

## Current behavior (prototype baseline, not production NLP)

- Text/transcript enters AssistantOrchestrator.handle(UserInput).
- Normalizer trims, lowercases and collapses whitespace only; no translation or transliteration.
- Rule router recognizes a small initial set: cancel, busy status, reply/draft requests, and fallback conversation/unknown.
- Reply requests create an OPEN_MESSAGE_COMPOSER proposal, never a silent send.
- Busy status creates a confirmation-required proposal.
- Core returns proposals only. It cannot send messages, access notifications, open apps, or execute device actions.
- State machine models idle/listening/transcribing/thinking/speaking/confirmation/execution/interruption/error states.

### Known limitations
1. Intent matching is basic and is not full Telugu/Tanglish understanding.
2. Recipient/thread identity, message extraction, slot filling, context resolution and pending-action storage are not implemented.
3. Cancellation classifies a turn; an app/session coordinator must connect it to a pending proposal.
4. No response model, memory store, permission gate, Android executor or notification integration exists.
5. Add table-driven negation and ambiguity tests before broadening keyword rules.

## Verification

- Observed: local kotlinc compiled the two core main-source files into a JAR successfully.
- Not run: Gradle build, JUnit tests, Android build, emulator/device tests, GitHub Actions.
- Reason: no Gradle executable/wrapper was available in the working environment; repository was accessed through GitHub operations rather than a local checkout.
- The compiler check is source compilation only, not a full project build. Do not report Gradle/JUnit/Android as passing.

## Next steps for ChatGPT (core owner)
1. Add stronger intent contracts and tests for correction/negation, ambiguous recipient, missing fields and cancellation.
2. Introduce a PendingActionStore interface with an in-memory implementation.
3. Separate classification from planning; add a policy gate blocking external effects without final confirmation.
4. Keep Android APIs out of core/.
5. Update this log after each meaningful commit with exact verification.

## Next steps for Claude (app owner)
1. Read PROJECT_BRIEF.md, docs/ASSISTANT_FOUNDATION.md, this file and current core sources.
2. Create the Android :app module and include it in settings.gradle.kts, preserving :core. Coordinate Gradle plugin/AGP versions and root config changes.
3. Build a minimal Compose chat shell that calls AssistantOrchestrator.handle(); do not duplicate intent logic in UI.
4. Map AssistantTurn and ActionProposal into visible confirmation/draft UI. A proposal must not silently send a message.
5. Add Android adapters only in app and respect runtime permissions.
6. Record exact build/test commands and results here and in docs/IMPLEMENTATION_STATUS.md.

## Integration notes
- This branch includes the documentation work from PR #4 as its base. PR #4 remains a separate open PR and has not been merged.
- Propose this as a stacked PR against chatgpt/assistant-backend-plan so the diff contains only core/build/handoff additions.
- Do not merge either PR without Nikhil's approval.
- If Claude has changed a shared build file elsewhere, reconcile before cherry-picking/merging; never overwrite work.
- Sticker integration remains deferred.

## Change log
### 2026-12-22 — Initial core foundation
- Added root Gradle config, pure Kotlin :core module, typed contracts, deterministic orchestrator, session state machine and five unit tests.
- Updated ownership: ChatGPT = core/; Claude = app/.
- Verification: main Kotlin sources compiled with local kotlinc before a final routing-precedence-only edit; Gradle/JUnit/Android tests not run. The final edit moves reply-intent detection ahead of the generic busy keyword so “busy ani reply ivvu” is treated as a reply request.