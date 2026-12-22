# PROJECT_PROGRESS.md — BOB shared project log

> **Single source of truth for project changes by every contributor and AI agent.**
> Read this file and inspect the latest branch/commits before editing. Update it in the same commit as every meaningful code or architecture change.
> Product owner: Nikhil. This log does not authorize merges or product decisions.

## Collaboration rule

- Claude and ChatGPT may both modify any project area: `app/`, `core/`, tests, docs, and shared Gradle/build files.
- There are no permanently exclusive code-ownership boundaries. Coordinate before overlapping or high-impact edits.
- Before editing, inspect the latest repository state and this log.
- After editing, record **what changed, why, how it works, the design reasoning/trade-offs, affected files, dependencies, verification actually performed, known risks, and next steps**.
- Update this file in the same commit as the meaningful change. If a change is experimental or incomplete, label it clearly.
- Never overwrite another contributor's work without inspecting it and documenting the reason.
- Nikhil owns product decisions, acceptance, device testing, and merge approval.
- Never claim a build/test passed unless it was actually run and the result observed.

## Project snapshot at 2026-12-22

Repository: `Nikhilgowtham1411/BOB`
Current implementation branch: `chatgpt/core-foundation`
PR: [#5 — core: add first pure Kotlin assistant foundation](https://github.com/Nikhilgowtham1411/BOB/pull/5)
PR #5 status at last check: OPEN, not merged. Do not infer that it is merged.

The branch is stacked on `chatgpt/assistant-backend-plan`, which is based on `claude/milestone-1`. Therefore it contains the earlier project baseline/docs from that line of work as well as the changes listed below.

## Change history and implementation notes

### A. Earlier project baseline inherited from `claude/milestone-1`

- This branch is based on a line that originated from Claude's `claude/milestone-1` branch.
- The product brief and existing project documentation were treated as the starting requirements/baseline.
- We have not independently re-authored or re-verified every inherited file in this entry. Check Git history and the relevant PRs to identify the exact author and revision before attributing individual inherited files.
- No claim is made here that Claude's entire milestone was modified by ChatGPT.

### B. ChatGPT changes in PR #5

#### Build foundation

| File | What changed | Why / design reasoning |
|---|---|---|
| `settings.gradle.kts` | Added root project name `BOB` and included `:core`. | Establishes a small JVM core module. Future Android setup must add `:app` without dropping `:core`. |
| `build.gradle.kts` | Added Kotlin JVM plugin declaration (2.1.20, apply false) and common group/version. | Gives the pure Kotlin module a basic root build configuration. This version is provisional until coordinated with the Android Gradle Plugin/Kotlin versions. |
| `core/build.gradle.kts` | Added Kotlin JVM plugin, JVM 17 toolchain, JUnit 5 test configuration and Kotlin test dependency. | Allows core logic to be tested without Android framework dependencies or an emulator. |

#### Core domain and pipeline

| File | What changed | Why / design reasoning |
|---|---|---|
| `core/src/main/kotlin/com/nikhil/bob/core/AssistantModels.kt` | Added typed input, intent, risk, action, proposal, assistant-turn and action-outcome models. | Creates explicit contracts between UI/platform adapters and business logic instead of passing loosely structured strings. |
| `core/src/main/kotlin/com/nikhil/bob/core/AssistantPipeline.kt` | Added conservative text normalizer, first-pass keyword intent router, orchestrator, confirmation-required action proposals and session state machine. | Establishes a deterministic, platform-independent first slice. Core returns proposals; Android/UI layer remains responsible for presenting confirmation and performing supported actions. |
| `core/src/test/kotlin/com/nikhil/bob/core/AssistantPipelineTest.kt` | Added five baseline tests for normalization, cancellation precedence, reply draft confirmation, busy-status confirmation and valid/invalid state transitions. | Captures the initial safety and routing expectations before adding more complex behavior. |

#### Documentation / coordination changes made by ChatGPT

| File | What changed | Why / design reasoning |
|---|---|---|
| `CLAUDE_HANDOFF.md` | ChatGPT edited the collaboration section from the earlier general multi-agent guidance to describe the then-proposed split and progress-log workflow. | The intention was to reduce conflicting edits while parallel work began. That first proposal made ownership too restrictive and named `CHATGPT_PROGRESS.md`; Nikhil has now clarified that both agents may edit any area and must document changes in one shared file. The collaboration section is being corrected to match that decision. |
| `AGENT_TASKS.md` | ChatGPT added an ownership/task note describing the initial proposed split and shared engineering rules. | This was intended as coordination guidance, not a permanent technical restriction. It is being revised so it does not contradict Nikhil's latest decision: no exclusive code ownership; shared change log is mandatory. |
| `CHATGPT_PROGRESS.md` | ChatGPT created the initial detailed implementation/handoff record. | This file captured the first core work, but its name created a second-log problem. It is now superseded by this canonical `PROJECT_PROGRESS.md`. Do not continue adding progress entries there. |

### C. Core behavior currently implemented

- Entry point: `AssistantOrchestrator.handle(UserInput)`.
- Normalization: replaces curly apostrophe, trims, lowercases and collapses whitespace. It does **not** translate, transliterate or semantically understand Telugu/Tanglish.
- Router: small keyword-based rules for cancellation, reply/draft requests, busy status and fallback conversation.
- Reply request: creates an `OPEN_MESSAGE_COMPOSER` proposal requiring confirmation. It does not send a message.
- Busy status: creates a confirmation-required status proposal.
- Session state machine: models idle, listening, transcribing, thinking, speaking, awaiting confirmation, executing, interrupted and error states.
- No Android API, notification access, message sending, app launching, speech recognition, TTS or real device action execution exists in this core prototype.

### D. Design thinking and deliberate trade-offs

1. **Start platform-independent:** Keep the first assistant logic in pure Kotlin so it can be tested without Android and reused by the app layer.
2. **Prefer typed contracts:** Inputs, intents, proposals and outcomes are explicit types so later UI and Android integrations have a stable boundary.
3. **Conservative first router:** Keyword rules are intentionally a prototype, not a claim of real language understanding. A replaceable router/model adapter can be introduced after test cases and expected behavior are agreed.
4. **Draft before sending:** Communication requests produce a draft/composer proposal and require confirmation. This avoids accidental external actions while recipient resolution, message extraction and action policy are not implemented.
5. **No fake platform capability:** Core does not pretend it can read notifications, access private app data, send messages or execute Android actions.
6. **Keep state explicit:** A session state machine gives the UI/voice layer a defined lifecycle and a place to represent interruption and confirmation.
7. **Avoid premature feature breadth:** Pending action storage, memory, model integration, notification listener, voice, camera and Android execution remain future work until the foundation and integration are verified.

### E. Verification status — be precise

- Observed earlier: local `kotlinc` compiled the two core main-source files into a JAR.
- Important qualification: that compile happened **before** the final small intent-precedence edit that moved reply detection ahead of the generic busy keyword.
- Not run / not verified: Gradle build, JUnit tests, Android build, emulator/device tests and GitHub Actions.
- No passing Gradle/JUnit/Android test result is claimed.
- Re-run compilation and the full test suite after the next code changes in an environment with the project build tooling.

## Known limitations and risks

1. Intent routing is keyword-based and does not provide full Telugu/Tanglish understanding.
2. Negation, correction, ambiguity, context and multi-turn slot filling need explicit test coverage.
3. Recipient/thread resolution and incoming message extraction are not implemented.
4. Cancellation currently classifies an input; it is not yet connected to a persistent pending-action store.
5. No policy gate, persistent pending-action store, memory store, model adapter, Android executor or notification integration exists.
6. Kotlin/AGP/Gradle version compatibility must be checked when the Android module is integrated.
7. Existing PR is stacked; check branch ancestry and latest commits before rebasing or merging.

## Next work candidates

- Re-run compilation after the final router precedence change and establish Gradle wrapper/build verification.
- Add table-driven tests for negation, correction, ambiguous requests, missing recipient/message details and cancellation.
- Add a pending-action store abstraction and explicit action-policy gate before any Android side effects.
- Integrate a minimal Android app shell that calls the shared core API.
- Coordinate shared Gradle/plugin versions and preserve both `:app` and `:core`.
- Keep notification, voice, TTS, camera and other platform adapters permission-gated and accurately represented as implemented only after tests.

## How to append future entries

For every meaningful change, add a newest-first dated entry containing:

- Contributor/agent and branch/PR/commit (when known).
- Files changed.
- What changed and why.
- Design reasoning, alternatives considered and trade-offs.
- Dependencies or effects on other modules.
- Exact verification command(s) and observed result; explicitly list what was not run.
- Known issues, follow-up tasks and any coordination needed.

## Change log

### 2026-12-22 — Canonical shared log established
- Consolidated the previous `CHATGPT_PROGRESS.md` implementation record into this file.
- Recorded ChatGPT's core/build/test work and the specific coordination-document edits made to `CLAUDE_HANDOFF.md` and `AGENT_TASKS.md`, including why the initial ownership split is being corrected.
- Established Nikhil's clarified rule: Claude and ChatGPT may both edit any project files; every meaningful change must be explained in this one shared log.
- No application/core feature code was changed by this documentation consolidation.
