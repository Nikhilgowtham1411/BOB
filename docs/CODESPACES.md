# BOB development in GitHub Codespaces

## What this provides

The repository dev container provides a reproducible cloud workspace with:
- JDK 17
- Android SDK command-line tools, platform-tools, Android API 36 and build-tools 36.0.0
- GitHub CLI
- VS Code extensions for Kotlin, Gradle, GitHub PRs, and Claude Code

The Android project is still being bootstrapped. SDK installation does not mean the app currently builds; Gradle wrapper and project modules must exist first.

## Ownership and branch rules

The existing milestone ownership remains in force:
- Product owner (Nikhil): requirements, device testing, product decisions, final approvals.
- Claude: `core/` and `app/` for milestone 1.
- ChatGPT: documentation work already assigned, Tanglish test corpus, Sticker Studio study, and review support.
- Do not edit another agent's owned files without an explicit handoff.
- Work on task branches and open PRs. Do not push directly to `main` or merge without the product owner's approval.

Use a task branch from the latest agreed integration branch. Keep PRs small and focused. Before editing, check `AGENT_TASKS.md`, the current PR list, and the latest implementation status.

## Create the Codespace

After this configuration is merged into the branch you intend to develop on:

1. Open the BOB repository on GitHub.
2. Select the intended branch (initially `claude/milestone-1`).
3. Choose **Code → Codespaces → Create codespace on ...**.
4. Choose a machine with enough memory for Android/Gradle builds. A 4-core / 16-GB machine is a sensible target when available; check the displayed billing/usage details before creating it.
5. Wait for the dev container to finish building.
6. In the terminal, verify:
   - `java -version`
   - `sdkmanager --version`
   - `adb version`
   - `gh auth status`

If you already have a Codespace open when this configuration changes, run **Codespaces: Rebuild Container** from the Command Palette.

## Running Claude Code

The Claude Code VS Code extension is included in the workspace recommendations. Open it and authenticate with your own Anthropic account. Do not put API keys, tokens, or passwords in repository files, terminal transcripts, or committed settings.

Claude Code and the human user can work in the same Codespace filesystem. Avoid having two agents edit the same file concurrently; use the ownership rules and Git branches above.

## How ChatGPT participates

ChatGPT does not attach to this Codespace's live terminal or see unsaved editor buffers. ChatGPT can work with the GitHub repository through its connected GitHub tools: inspect committed files, create task branches/PRs, review diffs, and help coordinate tests. Push or commit changes before asking ChatGPT to review them.

Therefore the practical collaboration loop is:
1. You and Claude work in the Codespace.
2. Commit and push to a task branch.
3. ChatGPT reviews the pushed branch or PR and reports issues.
4. Fix review findings in the owning branch.
5. Run CI and device tests; merge only after approval.

For live co-editing with another human, VS Code Live Share is a separate optional feature. It does not connect ChatGPT to the live session.

## Important limitations

- The Android SDK is installed through a community-maintained Dev Container Feature (`akhildevelops/devcontainer-features/android-cli`), not an official GitHub feature. Review its installation source and permissions before building the container; replace it with a pinned, audited installer if your security policy requires that.
- Codespaces is a cloud development environment, not an Android emulator with guaranteed hardware acceleration. Use a physical Android device for final microphone, camera, Bluetooth, notification, and background-service testing.
- Codespaces usage can consume the account's included compute/storage quota or incur charges. Review the cost shown by GitHub before creating a larger machine, and stop the Codespace when finished.
- Do not commit signing keys, keystores, local.properties, API tokens, personal data, or Anthropic credentials.
