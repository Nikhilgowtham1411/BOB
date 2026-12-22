# Initial Architecture Proposal

Status: proposed for review; not yet implemented or owner-approved as final architecture.

## Principles
1. Local-first: no personal content leaves the device unless the owner explicitly enables a clearly described remote feature.
2. Build in vertical slices: get a small app building and testable before adding advanced capabilities.
3. Separate platform actions from conversational reasoning.
4. Permission minimization: request camera, microphone, overlay, notifications, and other access only when the relevant feature is enabled.
5. Provider independence: speech and language model implementations sit behind interfaces.
6. Observable behavior: visible mic/camera/network indicators, explicit stop controls, and auditable user-triggered actions.

## Proposed first-stage stack
- Kotlin and Jetpack Compose.
- Single Android app module initially; package-level feature boundaries.
- AndroidX lifecycle/navigation and Kotlin coroutines/Flow.
- Room for structured local data; DataStore for preferences.
- Android Keystore-backed encryption for sensitive persisted content, using a maintained vetted crypto/storage library rather than custom cryptography.
- CameraX in the later camera milestone.
- Android SpeechRecognizer and TextToSpeech as a baseline only; validate Telugu recognition/voice availability on target devices.
- Optional model adapters only after a local-only baseline and data-flow review.

Versions must be selected against current Android Gradle Plugin, Kotlin, and target SDK compatibility when scaffold is created. Do not guess dependency versions without checking compatibility.

## Suggested package boundaries
- app: application, navigation, dependency wiring.
- core/language: Tanglish input/output normalization and tests.
- core/assistant: conversation state, turn orchestration, action routing interfaces.
- core/voice: speech recognition, TTS, session lifecycle, interruption.
- core/memory: local memory repository and user controls.
- core/privacy: consent, permission state, data-flow policy.
- feature/chat: conversation UI.
- feature/companion: mascot state and animation.
- feature/camera: CameraX and pose coaching.
- feature/availability: manual status, schedules, reply drafts.
- feature/device: supported intents and explicit action confirmation.
- feature/stickers: catalogue and supported share integration.
- data: database and repository implementations.

Keep this as package organization inside one app module initially. Split into Gradle modules only when build times, dependency isolation, or team ownership justify it.

## First vertical slice
1. Create a clean Android project with Compose and a minimal launcher activity.
2. Add a Tanglish-first chat screen with text input and deterministic local placeholder responses clearly marked as demo behavior.
3. Add settings screen shell with privacy status and voice settings placeholders.
4. Add unit tests for Tanglish normalization/output formatting.
5. Add CI or documented local build command.
6. Verify a clean debug build and report exact command/output.

Do not claim this is a functioning AI backend. The first slice is a UI/build foundation only.

## Voice architecture (later)
Define interfaces such as SpeechInput, SpeechOutput, and ConversationEngine. Model conversation as explicit states: Idle, Listening, Thinking, Speaking, Interrupted, Error. Use coroutine cancellation to stop TTS/audio output on barge-in. Test lifecycle changes, permission denial, audio focus, and device-specific speech engine behavior. Continuous listening must be foreground, visible, and user-controlled; wake word is a separate later decision.

## Privacy boundaries
- Keep data repositories local by default.
- Centralize remote requests behind an explicit cloud-provider adapter and consent setting.
- Never pass raw camera/audio/contact/notification content to a remote model without explicit feature consent.
- Use Android Keystore for key material; never hardcode keys.
- Decide backup/export behavior explicitly.
- Log metadata only; redact personal content.
- Provide data inspection/export/deletion before long-term memory is enabled.

## Key risks
- Telugu ASR/TTS quality and availability vary by Android device and installed engine.
- True full-duplex streaming and reliable barge-in may require a dedicated audio pipeline, not basic SpeechRecognizer/TTS alone.
- On-device LLM and pose models can be large and battery/thermal intensive.
- Overlay, background microphone, notification listener, and accessibility APIs have Android policy and version restrictions.
- WhatsApp sticker integration must use supported formats and sharing/import flows; private app storage is out of scope.

## Review requested
Claude: review this proposal against current Android tooling and recommend concrete compatible versions and a minimal first scaffold. Flag architecture changes before implementation. Owner decisions on name, mascot style, activation, memory policy, and cloud policy remain open.