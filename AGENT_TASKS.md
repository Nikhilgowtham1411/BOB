# Agent collaboration rules

This file contains stable collaboration rules. The live record of changes belongs only in PROJECT_PROGRESS.md.

## Project owner — Nikhil
- Owns product direction, priorities, acceptance, device testing and merge approval.

## Claude and ChatGPT
- Both may modify any project files: app/, core/, tests, documentation and shared Gradle/build configuration.
- No permanent exclusive code ownership. Coordinate before overlapping edits or changing shared contracts/configuration.
- Inspect the latest branch/commits and PROJECT_PROGRESS.md before editing.
- Do not overwrite another contributor's work without reviewing it and recording why the change is needed.
- Update PROJECT_PROGRESS.md in the same commit after every meaningful change.

## Mandatory progress entry
Record:
- Contributor/agent, branch/PR/commit when known.
- Exact files changed and what changed.
- Why the change was needed and design reasoning/trade-offs.
- How it works and dependencies/impact on other modules.
- Exact build/test commands and observed results.
- What was not tested, known issues, blockers and next steps.

## Shared engineering rules
- Use focused commits/PRs where practical.
- Do not merge without Nikhil's approval.
- Communication actions default to draft + explicit confirmation.
- Respect platform permissions and app restrictions.
- Never claim a build/test passed unless it was actually run and observed.
