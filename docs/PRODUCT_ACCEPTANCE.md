# BOB product acceptance criteria

This is the product bar for BOB. A screen that merely exposes buttons or a text box is not an accepted personal assistant.

## Product identity
BOB is a persistent, voice-first personal assistant that can understand the user's intent, maintain conversation context, and carry out supported actions on Android. UI must feel like one coherent assistant, not a collection of disconnected demo screens.

## P0 — Always-available assistant surface
- User can explicitly enable a movable BOB bubble that stays above other apps.
- Bubble remains available while user switches apps and can be moved out of the way.
- Tapping the bubble opens a compact assistant surface; user can type or speak without navigating back to the launcher.
- User can dismiss/hide the bubble and disable the service from Android settings.
- Permission explanation must say exactly what BOB can and cannot observe/do. No hidden screen capture or input recording.

## P0 — Voice reliability
- Voice input works on the app's declared Android API range when a compatible Android speech provider/language pack is installed.
- Mic permission, speech service availability, recognition errors and TTS availability are visible and actionable.
- No API-31-only requirement for ordinary system speech recognition.
- "Offline" must never be presented as guaranteed unless a bundled/on-device recognizer is actually used.
- User can interrupt speech and start another turn; continuous mode is optional and visible.

## P0 — Real conversation
- Understand Telugu script, Tanglish and English for common assistant tasks.
- Preserve context across turns: "Open Instagram" -> "Reels loki po" must act on the currently open Instagram session, not just relaunch Instagram.
- Resolve follow-ups, corrections, negation and references such as "adi", "akkada", "same person".
- Unknown requests should ask a targeted clarification, not repeat a generic help response.
- Keep conversation history/context across process recreation with user-controlled memory.

## P0 — App navigation and actions
- Launching an app and navigating inside that app are separate capabilities.
- For supported apps, BOB can navigate to a named visible destination (e.g. Instagram Reels) using documented deep links or an explicitly enabled AccessibilityService.
- If the destination cannot be identified or the app UI changed, BOB must say so and offer a safe fallback; never claim success without verifying the destination.
- Android actions (alarm, timer, dial, compose) must use platform-supported intents and report only the handoff actually achieved.
- External communication is draft-first; never silently send messages.

## P1 — Notification intelligence
- User opts in to notification access.
- BOB identifies the app/sender from notification metadata, summarizes only what is exposed, and uses availability/status context to propose a reply.
- Reply actions are used only when Android exposes a valid notification action. Otherwise open the official app/compose surface.
- No private app database access, scraping, or bypassing app restrictions.

## Acceptance test examples
1. "Instagram open chey" launches Instagram.
2. "Reels loki po" while Instagram is foreground navigates to Reels and verifies the resulting UI state; if not possible, explains why.
3. "Unava?" receives a contextual conversational answer, not the generic fallback.
4. "Nenu busy ga unna. Important aithe message cheyamanu" creates a clear status/reply policy proposal and asks before external sending.
5. "5 minutes timer" opens Android's timer UI with 5 minutes prefilled.
6. Voice tests cover microphone denied, speech provider missing, Telugu pack missing, offline provider, network error, and successful recognition.
7. Overlay remains visible over another app, can be moved, and can be disabled.

## Current implementation honesty
- The current overlay slice provides a movable bubble and launches the BOB activity. It does not yet provide an in-overlay chat composer or cross-app UI navigation.
- Current intent understanding remains rule-based. It is not yet model-backed conversational intelligence.
- Notification reading/reply integration is not implemented.
- Device and Android-version coverage must be verified on real devices; CI build success alone is not device acceptance.
