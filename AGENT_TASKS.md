# BOB agent task board

This file is the shared handoff board. Update it when ownership or status changes.

## Current ownership (preserve until explicitly changed)

| Owner | Scope | Rules |
|---|---|---|
| Nikhil (product owner) | Product decisions, requirements, Android device testing, approvals | Final say on scope and merges |
| Claude | `core/` and `app/` during milestone 1 | Do not let another agent edit these paths without an explicit handoff |
| ChatGPT | Assigned documentation, Tanglish regression corpus, Sticker Studio research, review support | Use its own branch and PR; do not modify Claude-owned paths |

## Current branches and pull requests

- `claude/milestone-1`: Claude's milestone 1 working branch.
- `chatgpt/docs-tanglish-stickers`: documentation contribution; PR #2 targets `claude/milestone-1`.
- `chatgpt/codespaces-setup`: this Codespaces configuration and collaboration guide; PR will target `claude/milestone-1`.

## Collaboration rules

1. Check this board and the latest `docs/IMPLEMENTATION_STATUS.md` before starting work.
2. One owner per file/path at a time. Do not make simultaneous edits to the same file.
3. Create a task branch from the latest agreed base branch.
4. Commit and push work; use PRs for integration and review.
5. Do not merge PRs or change ownership without Nikhil's approval.
6. Never commit secrets, credentials, signing keys, or private user data.
7. Mark work complete only after tests or verification have actually run; state what was not tested.

## Active work

| Task | Owner | Status |
|---|---|---|
| Milestone 1 Android foundation | Claude | In progress; see `docs/IMPLEMENTATION_STATUS.md` |
| Tanglish regression corpus and Sticker Studio study | ChatGPT | PR #2 open |
| Codespaces dev container and collaboration guide | ChatGPT | PR in preparation |
| Product decisions and real-device validation | Nikhil | Ongoing |

## Handoff template

When assigning a task, record:
- Task:
- Owner:
- Allowed paths:
- Excluded paths:
- Acceptance criteria:
- Branch / PR:
- Verification performed:
- Next handoff:
