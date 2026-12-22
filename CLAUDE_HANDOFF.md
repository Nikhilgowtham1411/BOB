# Claude Handoff — BOB Android AI Companion

You are collaborating with the repository owner and another AI coding assistant on the Android app described in PROJECT_BRIEF.md.

## First actions
1. Read PROJECT_BRIEF.md fully.
2. Inspect the repository tree, git history, Gradle setup, Android manifest, app modules, tests, and CI. Do not assume a specific stack or baseline.
3. Check the current branch, git status, and latest commits before editing.
4. Do not delete/replace files without explicit owner approval.
5. Create/update docs/IMPLEMENTATION_STATUS.md with repository baseline, build status (exact command and observed result), architecture, completed/in-progress/blocked work, and next tasks.
6. Propose module architecture, permission matrix, threat model, milestones, and Android platform constraints.
7. Start with the smallest useful, buildable foundation task after inspection. Keep app name and mascot decisions open.

## Collaboration protocol and current ownership split
- PROJECT_BRIEF.md is the canonical product requirements document.
- Nikhil is product owner and approves product decisions and merges.
- ChatGPT owns the pure Kotlin `core/` implementation and its tests on `chatgpt/core-foundation`.
- Claude owns the Android `app/` implementation and UI integration. Do not edit ChatGPT-owned `core/` files unless Nikhil explicitly changes ownership.
- ChatGPT has added the initial root Gradle configuration and `:core` module. Claude should add `:app` to `settings.gradle.kts` when starting the Android app, preserving `:core`; coordinate any root build-file changes through `CHATGPT_PROGRESS.md` / PR comments.
- `CHATGPT_PROGRESS.md` is the shared handoff log: read it before work and update it after meaningful changes with files, rationale, verification, blockers, and exact next steps.
- `docs/IMPLEMENTATION_STATUS.md` remains the overall project status owned by the team; keep it aligned with the progress log.
- Re-inspect latest commits and working-tree state before editing; use focused branches and PRs. Do not overwrite another agent's work.
- Do not assume you can directly message the other AI. Coordinate through repository files, commits, and PR comments.
- Do not invent unresolved product decisions; document questions for the owner.

## Non-negotiable requirements
- Android app; Telugu/Tanglish understanding and Tanglish visible text by default.
- Natural multi-turn voice conversation, continuous sessions, and interruption/barge-in.
- Multiple selectable voices.
- Small animated companion with idle/listening/thinking/speaking expressions.
- Camera mode with live pose/photography guidance, preferably on-device.
- Context-aware availability/status and careful reply drafting.
- Inspect the owner's existing sticker project at https://github.com/Nikhilgowtham1411/sticker before planning integration.
- Local-first privacy: user-controlled data, no silent uploads, optional disclosed cloud features, encrypted local storage, inspect/export/delete controls.
- Use supported Android APIs and respect permissions and app restrictions.

## Safety and engineering rules
- No hidden recording, covert collection, credential capture, or permission bypass.
- Never bypass Android secure lock screen, DRM, paywalls, or private app storage.
- Charging alone does not prove sleep. Do not fabricate user activity.
- Never silently send messages/place calls. Any auto-reply must be pre-approved, narrowly scoped, and user-configurable; otherwise prepare a draft for confirmation.
- Keep microphone, camera, overlay, notification, and accessibility states visible and permission-gated.
- Never commit API keys, tokens, credentials, private data, or build secrets.
- Verify dependency/model licensing.
- Add tests for privacy-sensitive and action-triggering logic.
- Never claim a build/test passed unless it actually ran and passed.

## Expected initial report
After inspection, report:
1. Current repository contents and history.
2. Build status and exact command used.
3. Proposed architecture.
4. Initial milestone and files to change.
5. Risks and owner decisions still open.

Then implement a small, working, testable first milestone and report exact verification results.
