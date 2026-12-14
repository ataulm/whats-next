# Agent guidelines

- `spec.md` describes how the app behaves today. Keep it up to date when behaviour changes.
- `ideas.md` collects ideas for future work.
- `spec.md` and `ideas.md` may be committed straight to `main`. Every other change goes through a pull request, and unrelated changes go in separate pull requests.

## Screenshots in pull requests

Every pull request that changes anything the user can see needs screenshots in its description. That covers layout, styling, copy, icons, states (loading, empty, error), navigation, and accessibility changes that alter what's shown.

- **Show before and after.** Build and capture `main` for "before" and the branch for "after", on the same device and the same screen, in a side-by-side table. New screens only need "after".
- **Show every state you changed**, not just the happy path. For example, include the error state if you changed it.
- **Use real captures from a device or emulator** (`android screen capture --device <serial> --output <file>`). Compose preview renders are fine as extras, but not as the only evidence.
- **For accessibility changes**, add evidence of what TalkBack gets, such as the relevant `android layout` output (content descriptions, roles, states) before and after.
- **Keep personal data out of screenshots.** The repo is public. Don't show real credentials or other people's accounts, and crop or avoid notifications. For sign-in screens, leave the fields empty or use obviously fake values.
- **Where images live:** never commit screenshots to the repo, on any branch. Upload them as GitHub attachments. Open the pull request in a browser that's signed in to GitHub, attach the images in the description editor, and save. They're hosted at `github.com/user-attachments/...`, outside the repo. GitHub's API and `gh` can't upload attachments, so this has to go through the website. If no signed-in browser is available, open the pull request without screenshots and say so, rather than finding another way to upload.
- If a change can't be captured (for example a timing-only change), say so in the description and explain why.

## Secrets

- Letterboxd API keys live in `~/.gradle/gradle.properties` (`letterboxd_api_key`, `letterboxd_api_secret`), outside the repo. They reach code via `BuildConfig`. Never hard-code a key, secret or token, and never write one into a file in this repo, not even temporarily while debugging.
- Don't commit debug output that might contain tokens, such as exported Chucker or network logs, or `adb logcat` dumps. Screenshots must not show credentials or tokens (see above).
- Stage files by name. Don't use `git add -A` or `git add .`, and check `git diff --staged` before committing.
- A gitleaks pre-commit hook lives in `.githooks/`. Enable it once per clone with `git config core.hooksPath .githooks` (needs `brew install gitleaks`). Never bypass it with `--no-verify`. If it flags a false positive, mark that line with `# gitleaks:allow` and explain why in the commit message.
