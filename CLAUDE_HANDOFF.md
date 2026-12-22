# Claude Handoff — BOB Android AI Companion

You are collaborating with the repository owner and another AI coding assistant on the Android app described in PROJECT_BRIEF.md.

## First actions
1. Read PROJECT_BRIEF.md fully.
2. Read PROJECT_PROGRESS.md and inspect the latest repository tree, git history, Gradle setup, Android manifest, app modules, tests, and CI.
3. Check the current branch, git status, and latest commits before editing.
4. Do not delete/replace files without inspecting their role and the latest changes.
5. Keep docs/IMPLEMENTATION_STATUS.md accurate for implementation status, build results, architecture, completed/in-progress/blocked work, and next tasks.
6. Propose module architecture, permission matrix, threat model, milestones, and Android platform constraints.
7. Start with the smallest useful, buildable foundation task. Keep app name and mascot decisions open.

## Collaboration protocol
- PROJECT_BRIEF.md is the canonical product requirements document.
- PROJECT_PROGRESS.md is the **single shared change log and handoff source of truth** for Claude, ChatGPT and other contributors.
- Claude and ChatGPT may both modify any project area, including app/, core/, tests, docs and shared Gradle/build files. There are no exclusive code ownership boundaries.
- Before editing, inspect PROJECT_PROGRESS.md and the latest commits/branch state. Coordinate overlapping or high-impact changes, especially shared build files and public core APIs.
- After every meaningful change, update PROJECT_PROGRESS.md in the same commit. Record files, what changed, why, how it works, design reasoning/trade-offs, dependencies, exact verification results, blockers and next steps.
- Never overwrite another contributor's work without first inspecting it and documenting the reason for the change.
- Nikhil is product owner and approves product decisions and merges. Do not merge without his approval.
- docs/IMPLEMENTATION_STATUS.md may remain as a technical implementation-status document, but it is not a second agent change log. Keep it consistent with PROJECT_PROGRESS.md.
- Do not assume you can directly message the other AI. Coordinate through repository files, commits, issues and PR comments.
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

## Expected implementation report
After inspection, report:
1. Current repository contents and relevant history.
2. Build status and exact command used.
3. Proposed architecture.
4. Initial milestone and files to change.
5. Risks and owner decisions still open.

Then implement a small, working, testable milestone and record exact verification results in PROJECT_PROGRESS.md.
