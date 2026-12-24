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
### 2026-12-24 — Claude — full retro-futuristic redesign

**Why:** the owner asked for the whole UI to change.

**Changes:** new `app/Retro.kt` (palette, monospace type, sunset-and-grid background with scanlines, cut-corner drawable). `MainActivity.kt`: rotating hexagon core, neon header, terminal-style messages, cut-corner chips, input, settings panels. `BobOverlayService.kt`: popup and bubble in the same style. New launcher icon. Animations run only while BOB is busy. Behaviour and accessibility labels are unchanged.

**Checks:** CI for this commit. **Not verified:** the look itself; no screenshot has been reviewed.

### 2026-12-24 — Claude — on-device model, stable signing, visible version

**Why:** the owner saw no real improvement. His screenshot shows the latest UI installed, and two typed commands failing: "Opn Instagram and go to dms" and "Instagram open CHESI" (both fixed here, with other common typos of open/Instagram/WhatsApp/YouTube). Separately, found that the workflow cached `~/.android/debug.keystore`, which did not exist on the runner, so no cache was ever saved and every APK had a new signature. A new APK could not install over the old one.

**Changes**
- Workflow: own keystore at `~/bob-debug.keystore`, cached; certificate printed in the log; phone APK built for arm64 only. The old app must be uninstalled once. The cache can be evicted after a week unused; a repository secret would be the permanent fix (a key committed to this public repo was rejected: anyone could sign a replacement APK).
- `app/LocalModel.kt`: LiteRT-LM 0.16.1, CPU, model imported through the file picker (no network). Kotlin 2.2.21, minSdk 24.
- `core`: `ModelText`, `acceptCommand`: the model may only word a command; the rules resolve contacts and run it. Calls and messages worded by the model need a tap (a model can get them wrong).
- UI and popup show the version; settings section for the model.

**Checks:** local `core` tests; CI for this commit.
**Not verified:** model inference has not been run anywhere; speed, memory use and reply quality on the phone are unknown.

### 2026-12-24 — Claude — direct messaging, contacts, calls, phone actions, UI (code in 3cf3007)

This entry was meant to be in 3cf3007 itself; an editing error left it out, so it follows in its own commit.

**Base:** includes ChatGPT's retro-future UI (PR #12, cherry-picked). Not included: PR #11 (network TTS voices conflict with `docs/PRIVACY.md`) and PR #10 (notifications, still open).

**Changes**
- `core`: new `Contacts.kt` (name matching, mom/amma and dad/nanna) and `Commanding.kt` (send / tell / same message / call / torch / Bluetooth / Wi-Fi / downloads / play). `Orchestrator` resolves recipients, asks which contact when unsure, keeps last recipient and message for follow-ups. `Action.Sms`/`Dial` replaced by `Action.Send`/`Call`.
- **Behaviour change:** explicit commands run without a confirm tap (owner's request). Only model-suggested actions still need one. Negated, "should I", bulk, money and attachment requests send nothing.
- `app`: `Phone.kt` (contacts, SMS with sent-result receiver), WhatsApp Send in `Navigator.kt` after checking the chat title, direct calls, permissions asked on first use then the command resumes, default SMS/WhatsApp setting.
- UI: rebuilt `MainActivity.kt` on the retro-future palette (one send/stop/mic button, tappable examples and contact choices, keyboard send, grouped settings).
- Permissions added: `READ_CONTACTS`, `SEND_SMS`, `CALL_PHONE`.
- Tests: `MessagingTest.kt` new; old tests updated; `DeviceTest` adds a contact and sends an SMS on the emulator.

**Alternatives:** WhatsApp has no official API for silent sending from a personal account, so accessibility automation is used; app updates can break it and WhatsApp's terms restrict automation. `ACTION_SENDTO` (opens a composer) was rejected for SMS.

**Checks:** local `core` tests 43 passed, 0 failed. CI: see Actions for 3cf3007.

**Not verified:** real phone SMS, WhatsApp sending, calls, play, microphone. **Pending:** on-device LLM (LiteRT-LM needs Kotlin 2.2+ and minSdk 24), notification reading.

### 2026-12-24 — ChatGPT: Retro-Future BOB UI and zero-extra-tap launch
- Branch: `chatgpt/retrofuture-ui`, based on `claude/assistant-v2`.
- Files changed: `app/src/main/kotlin/com/nikhil/bob/app/MainActivity.kt`, `app/src/main/kotlin/com/nikhil/bob/app/BobOverlayService.kt`, and this log.
- Reworked the default chat surface into a midnight/neon cyan-violet interface with a BOB status header, status chips, welcome panel, differentiated message bubbles and a single bottom composer with mic/send controls. Existing Brain state, send/listen/stop, pending-action confirmation, status updates and Settings navigation are retained.
- Launcher still opens directly into ChatScreen; no welcome wizard, mode picker or extra in-app setup step. Android's first-use microphone permission remains an OS prompt when Mic is tapped.
- Updated floating bubble and popup styling. No dependencies added; Settings content retained.
- Verification: pending GitHub Actions build/lint/tests. No local Android build or physical-device visual test was run here.
- Follow-up: verify density, keyboard and overlay behavior on the owner's phone.


### 2026-12-24 — Claude — remove cloud AI and network access (owner's privacy decision, 2026-12-23)

**Why:** the owner does not authorise external AI APIs or any off-device speech.

**Changes:** deleted `app/.../Gemini.kt` and its settings/key storage; manifest removes `INTERNET` and `ACCESS_NETWORK_STATE`; `Voice.kt` uses only `createOnDeviceSpeechRecognizer` (Android 12+, mic is off otherwise); CI permission allow-list no longer includes `INTERNET`; new `docs/PRIVACY.md`. `core`'s model hooks (`needsModel`, `ModelCommand`) stay for a future on-device model.

**Alternatives rejected:** keeping Gemini as an off-by-default option (needs `INTERNET`); `EXTRA_PREFER_OFFLINE` on the default recognizer (only a preference).

**Impact:** `docs/ARCHITECTURE.md` mentions of cloud models are superseded by `docs/PRIVACY.md`. PR #11 offers network TTS voices, which conflicts with this rule and should not be merged as is.

**Checks:** CI for this commit.

### 2026-12-23 — Claude — compound navigation commands, Instagram DM button

**Why:** on Nikhil's phone, "insta open chedy dms open chey I want to check who texts" got the generic not-understood reply.

**Files and changes**
- `core/.../Language.kt`: `chedy`, `chesy`, `chye`, `cheyy` fold to `chey`.
- `core/.../Commands.kt`: `dms` is a destination word (messages).
- `core/.../IntentRouter.kt`: `dm`/`dms` without an app means Instagram. New `compoundNavigate`: several steps leading to one place, with an optional "I want to check..." reason. Every word must be on a known list, so sentences that also send, type or delete are not treated as navigation (alternative rejected: keyword spotting). The open-app rule no longer accepts an app name containing "open".
- `app/.../Navigator.kt`: for Instagram DMs also look at the top of the screen, extra labels and `action_bar_inbox_button`; if not found, go to Home once and retry.
- `core/.../CompoundNavigationTest.kt`: new.

**Checks:** local Kotlin compile and test run of `core` (kotlin.test shim): 33 passed, 0 failed. CI result: see Actions for this commit.

**Known issues / impact:** Instagram labels and view ids are not verified against the real app. PR #10 (notifications) does not touch these sources but also edits this file, so merging it needs both entries kept.

### 2026-12-23 — Claude: CI result for `claude/assistant-v2`
- Run 51313888423 (c114310) **failed to compile**: PR #8 had imported `android.provider.Settings` and `Intent` in `MainActivity.kt`, clashing with Claude's imports and the app's `Settings` class. Fixed in a8559f3 by removing the unaliased and duplicate imports. That commit lacked this log entry, which is recorded here.
- Run 51315240297 (a8559f3) **succeeded**: core 31 passed, 0 failed; lint and debug build; permission check; `DeviceTest` `OK (1 test)` on API 30 and API 34 emulators (bubble, popup, `unava` reply, timer opens clock, open Settings, `back po`). APK published as `test-build`.
- Screenshots are uploaded as run artifacts; Claude's workspace could not download them, so they were not visually reviewed.
- Still untested: real phone, microphone, Instagram/YouTube/WhatsApp navigation, Gemini with a real key.

### 2026-12-23 — Claude: working popup, in-app navigation, optional AI (`claude/assistant-v2`)

**Trigger:** owner's device test showed the build behaved like a command bot ("WhatsApp lo personal notes ... open chesi say hi" and "unava" were not understood).

**Reused, not rewritten:** PR #7 (voice via system recognizer, minSdk 23, `unava`) and PR #8 (accessibility bubble, acceptance doc) are cherry-picked with their authorship. Neither PR is merged.

**Changes**
| Area | Files | What / how |
|---|---|---|
| Commands | `core/.../IntentRouter`, `Contracts`, `ActionPlanner`, `Commands`, `Language`, `Orchestrator` | New actions Navigate, OpenChat, Back, Scroll. "reels loki po" uses the last app. Status phrases with "message cheyamanu" set status instead of asking for a number. |
| Confirmation | `ActionPlanner` | Only actions that reach another person (call, SMS, share, chat draft) need a tap. Open, navigate, timer and alarm run at once. This changes the earlier confirm-everything rule. |
| Popup | `app/.../BobOverlayService`, `Brain` | Bubble expands into chat, text, mic, confirm. `Brain` replaces `AssistantViewModel` so app and popup share one conversation. |
| Navigation | `app/.../Navigator` | Accessibility clicks for Instagram/YouTube/WhatsApp tabs and a WhatsApp chat; verifies tab selection or chat title; types drafts, never presses send. |
| AI | `app/.../Gemini`, `Commands.ModelCommand` | Off by default, owner's own key, only for turns the rules answer weakly. Model actions are validated and always confirmed. Private turns (memory, numbers, messages) are not sent. Key is excluded from export. |
| Fixes | `Actions`, `Brain` | Dial/SMS/timer/alarm/share lacked `FLAG_ACTIVITY_NEW_TASK` when started from a non-activity context. State no longer stays "thinking" when speech is off. PR #8's settings button referenced the app's `Settings` class instead of `android.provider.Settings`. |
| CI | workflow, `scripts/emulator-test.sh`, `androidTest/DeviceTest` | Emulator test (API 30, 34) drives bubble and popup; APK is published only if it passes. The no-INTERNET check is now an allowed-permission list. |

**Privacy impact:** the app now declares INTERNET (used only by AI mode) and the accessibility service can read screen content. Both are disclosed in Settings. Owner should confirm he accepts this.

**Why rules plus model:** offline commands stay deterministic; free conversation is not achievable with keywords. An on-device LLM was not chosen: size, RAM and Telugu quality are unevaluated.

**Verification:** core `passed=31 failed=0` locally (compiler bundled with Gradle, `kotlin.test` stand-in). Android build, lint and emulator results come from CI and are recorded in a later entry.

**Incomplete**
- Instagram, YouTube and WhatsApp navigation is untested: those apps are not on the CI emulator. Ids/labels may need tuning on the real phone.
- Gemini path is untested: no key in CI. Model name is editable in Settings.
- Notification reading and reply is not started.
- Popup mic from the service is untested on a device.
- Keystore signing is a cached debug key; if the cache is lost, uninstall before updating.

### 2026-12-23 — ChatGPT: voice compatibility and conversational fallback repair
- Branch: `chatgpt/voice-and-conversation-fix`, rebased logically on latest Claude app branch head `d8a1f8f59bf32d2adf22575c375497a774a69be3`.
- Files changed: `app/src/main/kotlin/com/nikhil/bob/app/Voice.kt`, `core/src/main/kotlin/com/nikhil/bob/core/IntentRouter.kt`, `core/src/main/kotlin/com/nikhil/bob/core/ResponseEngine.kt`, `core/src/test/kotlin/com/nikhil/bob/core/OrchestratorTest.kt`, `app/build.gradle.kts`, `app/src/main/kotlin/com/nikhil/bob/app/MainActivity.kt`, and this log.
- Voice: replaced the API-31-only on-device recognizer requirement with Android's standard `SpeechRecognizer.createSpeechRecognizer` service, available since API 8. Added service availability/start failure handling, recognizer cleanup, useful error messages for common failures, Telugu language preference, partial-result request and offline preference handling.
- Compatibility: lowered `minSdk` from 26 to 23 (Android 6.0+). This is broader support, not literally every Android version.
- Conversation: recognize `unava`, `unnava` and `are you there` as presence/small-talk prompts. Unknown requests now receive a useful clarification instead of the same generic help fallback.
- Privacy: clarified that Android's offline recognition flag is a preference, not a guarantee; the installed speech provider may use network processing. BOB itself still has no INTERNET permission.
- Reasoning: standard Android speech service is the broadest native route across supported Android releases; requiring API-31's on-device service excluded devices that still have the older standard speech service. A truly independent offline recognizer would require bundling a speech model and language packs; a cloud AI assistant requires explicit network/privacy opt-in.
- Verification: no local Gradle/Android build, emulator test or physical-device test was run in this session. The new core regression test has not yet been executed. Do not treat this PR as build-verified until CI completes.
- Remaining: test on API 23, 26, 30, 31+ devices; verify Telugu and Tanglish recognition, offline packs, TTS, microphone permission/privacy switch; then implement model-backed conversation with explicit cloud opt-in and deterministic action safety. Notification reading and app-specific reply integration are still not implemented.
### 2026-12-23 — ChatGPT: first always-available BOB overlay slice + product acceptance bar
- Branch: `chatgpt/always-on-assistant-overlay`, based on the current `claude/core-app` branch snapshot.
- Files added: `app/src/main/kotlin/com/nikhil/bob/app/BobOverlayService.kt`, `app/src/main/res/xml/bob_accessibility_service.xml`, `docs/PRODUCT_ACCEPTANCE.md`.
- Files modified: `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/kotlin/com/nikhil/bob/app/MainActivity.kt`.
- What: added a user-enabled Android AccessibilityService that displays a movable BOB bubble using `TYPE_ACCESSIBILITY_OVERLAY`. The Settings screen now links to Android Accessibility settings so the user can enable it. Tapping the bubble launches BOB.
- Why: BOB must be available while the user is inside other apps; requiring the user to leave the current app and manually launch BOB defeats the assistant concept.
- Design/privacy: use the accessibility overlay window type so a separate `SYSTEM_ALERT_WINDOW` permission is not required. The service config sets `canRetrieveWindowContent=false`; this initial slice does not inspect screen content, click controls in other apps, or collect typed text. The user must explicitly enable the service in Android settings and can disable it there.
- Product direction: added `docs/PRODUCT_ACCEPTANCE.md` defining the acceptance bar for always-available assistant surface, voice reliability, real multi-turn Telugu/Tanglish conversation, in-app navigation (e.g. Instagram -> Reels), safe Android actions and notification intelligence.
- Important incomplete items: bubble tap currently opens the full BOB activity; it is not yet an in-overlay chat/voice composer. This slice does not navigate inside Instagram or other apps. In-app navigation requires a separately scoped, user-enabled accessibility interaction layer or supported app deep links, with target verification and clear permission explanation. The current core remains rule-based, not a model-backed assistant. Notification integration remains unimplemented.
- Verification: no Gradle build, lint, emulator or physical-device test was run in this session. CI must run `:core:test :app:lintDebug :app:assembleDebug`. The service and manifest integration must be checked on devices across the declared API range before release.
- Next: make the bubble expand into a compact overlay composer with mic/text; implement verified, opt-in accessibility navigation for selected app destinations (start with Instagram Reels); add regression tests for command-to-navigation behavior; then build the model-backed conversation layer with an explicit network/privacy choice.
- No existing core was duplicated or replaced.


### 2026-12-23 — ChatGPT review of Claude's unified core and Android app (PR #6)
- Reviewed branch `claude/core-app` at `3e9626312bed0d2a267d7757b96332a732196600`, including the newest progress entries, PR patch, core contracts/router/planner/orchestrator/session/memory, Android ViewModel/actions/voice/store/manifest, Gradle configuration, tests and CI workflow.
- **No duplicate implementation created.** Claude's replacement core is the single current implementation in package `com.nikhil.bob.core`; the earlier `AssistantModels.kt` / `AssistantPipeline.kt` implementation is removed on this branch.
- Confirmed PR #6 remains open and unmerged, targeting `chatgpt/core-foundation`.
- Confirmed GitHub Actions for the latest head commit succeeded: `./gradlew :core:test :app:lintDebug :app:assembleDebug --stacktrace` and APK no-INTERNET-permission check both passed. This is CI evidence only; no emulator or physical-device test has been run.
- Review findings:
  1. **Notification-driven busy/reply workflow is not implemented.** No notification listener, incoming message extraction, contact/thread resolution or inline-reply adapter exists. This remains a major product milestone, not something the current app can do.
  2. **Reply draft is currently a generic Android share chooser.** `DRAFT_REPLY` plans `Action.Share(status.template)`; custom reply instructions/body are not composed into a recipient-specific chat draft. The progress file already records this limitation. Keep draft/confirm safety; do not claim WhatsApp/Telegram reply integration.
  3. **"Draft but don't send" is not yet handled as a distinct intent.** Current progress/docs say it is treated as cancel. Add a dedicated test and behavior before claiming draft-only workflow support.
  4. **Session/context is in-memory only.** Pending proposal, follow-up slots and last app/person/number are lost when the process is recreated; no persistence is currently claimed.
  5. **Voice is not full barge-in.** Interruption is tap-driven; speech-over-speech interruption has not been verified. Device voice availability/TTS quality remain device-dependent.
  6. **Export is intentionally plaintext JSON.** UI labels this; encrypted at-rest storage does not mean exported files are encrypted.
  7. Status changes are applied locally without a confirmation proposal, while external actions remain confirmation-gated. This is a deliberate low-risk/reversible distinction documented for product review.
- Positive review: Android manifest has no INTERNET permission; mic permission is runtime-requested; SMS uses `ACTION_SENDTO`, calls use `ACTION_DIAL`, and Android action handoff reports that the target UI opened rather than claiming the external task completed.
- **Next review priorities:** add explicit tests for draft-only phrasing and custom reply content; design notification listener + app-specific reply capability with opt-in permissions and confirmation policy; test app install, microphone, Telugu recognition/TTS, action handoff, encryption and process recreation on a physical device.
- No source-code changes were made in this review entry. This is a review/handoff record only.

### 2026-12-23 — Claude: show test results in CI (`claude/core-app`)
- File: `core/build.gradle.kts` (`testLogging`). Why: Gradle prints nothing for passing tests, so CI could not show how many ran.
- Previous commit 'feat: Android app and unified assistant core': Actions run 51238902910 **succeeded** (`./gradlew :core:test :app:lintDebug :app:assembleDebug`, plus the no-INTERNET check). Pre-release `test-build` holds the APK. No device test yet.

### 2026-12-23 — Claude: Android app + merged core (branch `claude/core-app`, stacked on `chatgpt/core-foundation`)

**Status:** code complete for this slice. Core tests pass locally. Gradle/Android build: see "Verification".

**Why a new branch:** it keeps ChatGPT's history underneath and merges no open PR (Nikhil approves merges).

**What was implemented**
| Files | What and how |
|---|---|
| `core/src/main/kotlin/com/nikhil/bob/core/` | `Contracts`, `Language` (+`Transliterator`), `IntentRouter`, `ActionPlanner`, `Orchestrator`, `Session`, `Memory`, `ResponseEngine`, `AppMatcher`. Flow: normalize -> route -> fill slots / follow-up -> proposal -> `confirm(id)` -> app executes -> `report(result)`. Names are mapped in `docs/CONTRACTS.md`. |
| `core/src/test/...` | 24 tests: negation, correction, slot filling, stale/single-use confirmation, memory pause, Telugu script. |
| `app/` | Compose chat, speech input, TTS, AES-GCM storage (Android Keystore), confirmation card, app/dialer/SMS/timer/alarm/share intents, settings, memory edit/delete/export. No INTERNET permission. |
| `gradle*`, `settings.gradle.kts`, `build.gradle.kts`, `.github/workflows/android.yml` | Wrapper 8.14.3, AGP 8.7.3, `:app` added next to `:core`. CI tests, lints, builds, checks the APK has no INTERNET permission, publishes pre-release `test-build`. |

**Changes to ChatGPT's code, and why**
- Removed `AssistantModels.kt`, `AssistantPipeline.kt`, `AssistantPipelineTest.kt` and replaced them with the files above (same package). Claude had written a second core in parallel; two cores cannot coexist. The replacement adds Telugu script support, slot filling, corrections, follow-ups, numeric/time parsing and proposal ids.
- Kept from ChatGPT: the package name, group/version, Kotlin 2.1.20, the JUnit 5 + `kotlin.test` setup, `aapu`/`stop` as cancel words, "busy ani reply ivvu" creating a draft that needs confirmation, and draft-never-send.
- Differences to review: a status phrase ("busy ga unna") now applies at once without confirmation (local and reversible); a custom reply instruction is not passed to a composer yet, only status templates; the state machine is event-based (`SessionController.on`) instead of `transitionTo`.
- `rootProject.name` stays `BOB`.

**Reasoning and alternatives**
- Keyword rules, not a model: offline and testable. A model can replace `ResponseEngine`; routing would need its own adapter.
- One encrypted JSON file, not Room: little data, fewer dependencies.
- Mascot and overlay left out, following "foundation before UI extras".

**Verification**
- Passed: `core` sources and tests compiled with the Kotlin 2.0.21 compiler bundled in Gradle 8.14.3, run with a small local `kotlin.test` stand-in: `passed=24 failed=0`. This is not a JUnit/Gradle run.
- Not run locally: Gradle, Android build, lint (Claude's workspace cannot reach Google Maven). GitHub Actions does these; result not yet observed at this commit.
- Not done: any device or emulator test. Voice behaviour is unverified.

**Known issues / pending**
- No contacts access: calls and messages need a number.
- "Draft but don't send" is treated as cancel.
- Barge-in is tap-to-interrupt.
- Context-aware notification workflows (foundation doc section 6, PR #4) are not started.
- PR #2 (test corpus, sticker study) and PR #3 (Codespaces) are not included.
- `main` has its own `docs/ARCHITECTURE.md` (80bf8f8) that will conflict with this line's version at merge time.

**Next:** get CI green, device test on the OnePlus 13, then turn the rest of PR #2's corpus into tests.

### 2026-12-22 — Canonical shared log established
- Consolidated the previous `CHATGPT_PROGRESS.md` implementation record into this file.
- Recorded ChatGPT's core/build/test work and the specific coordination-document edits made to `CLAUDE_HANDOFF.md` and `AGENT_TASKS.md`, including why the initial ownership split is being corrected.
- Established Nikhil's clarified rule: Claude and ChatGPT may both edit any project files; every meaningful change must be explained in this one shared log.
- No application/core feature code was changed by this documentation consolidation.
