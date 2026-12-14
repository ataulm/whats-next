# Agent guidelines

- `spec.md` describes how the app behaves today. Keep it up to date when behaviour changes.
- `ideas.md` collects ideas for future work.

## Secrets

- Letterboxd API keys live in `~/.gradle/gradle.properties` (`letterboxd_api_key`, `letterboxd_api_secret`), outside the repo. They reach code via `BuildConfig`. Never hard-code a key, secret or token, and never write one into a file in this repo, not even temporarily while debugging.
- Don't commit debug output that might contain tokens, such as exported Chucker or network logs, `adb logcat` dumps, or screenshots of auth screens.
- Stage files by name. Don't use `git add -A` or `git add .`, and check `git diff --staged` before committing.
- A gitleaks pre-commit hook lives in `.githooks/`. Enable it once per clone with `git config core.hooksPath .githooks` (needs `brew install gitleaks`). Never bypass it with `--no-verify`. If it flags a false positive, mark that line with `# gitleaks:allow` and explain why in the commit message.
