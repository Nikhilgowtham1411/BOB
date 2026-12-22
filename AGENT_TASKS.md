# Agent task ownership

This file defines the current parallel work split approved by Nikhil.

## Product owner — Nikhil
- Owns product decisions, priorities, acceptance, device testing and merges.

## ChatGPT — pure Kotlin core
- Owns core/ and core unit tests on chatgpt/core-foundation.
- Responsible for assistant contracts, Tanglish handling, intent routing, orchestration, session state, action proposals and core tests.
- Must not add Android framework dependencies to core/.
- Must not claim full language understanding from the initial keyword-based prototype.
- Must update CHATGPT_PROGRESS.md after meaningful changes.

## Claude — Android application
- Owns app/ and Android-specific integration/UI.
- Should create a minimal Compose shell and call the shared core API instead of duplicating business logic.
- May add :app to settings.gradle.kts; preserve :core and coordinate root Gradle/plugin changes before editing.
- Owns Android manifest, runtime permissions, notification listener, speech/TTS adapters, Compose screens and Android action adapters.
- Must not rewrite core/ without explicit owner-approved handoff.
- Must update CHATGPT_PROGRESS.md and docs/IMPLEMENTATION_STATUS.md.

## Shared rules
- Read CHATGPT_PROGRESS.md before work and re-check latest branch/commits.
- Use focused branches and PRs. Do not merge without Nikhil's approval.
- Communication actions default to draft + explicit confirmation.
- Never claim a build/test passed unless actually executed and observed.
- Coordinate shared build-file changes and document the resulting configuration.