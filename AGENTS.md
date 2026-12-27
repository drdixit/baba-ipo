# Rules for AI agents

## Never publish sensitive data

This repository is public. Anything pushed can be copied within minutes, and deleting it later does not undo that.

Never commit, push, upload to a release, or print in chat or logs:

- `google-services.json`
- Firebase service account keys (`*firebase-adminsdk*.json` or any file containing `PRIVATE KEY`)
- the Android signing key and its password (`*.jks`, `*.keystore`, `signing.properties`)
- `.env` files, passwords, tokens, API keys
- the owner's email addresses, phone number or other personal details

Before every commit:

1. Stage files by name. Do not use `git add -A`, `git add .` or `git add -f`.
2. Read `git diff --cached --name-only`, then search `git diff --cached` for `AIza`, `PRIVATE KEY`, `password`, `token` and `secret`. Check every match.
3. If anything looks sensitive, stop and ask the owner.

Do not remove the secret entries from `.gitignore`. Keep new secrets outside this folder.

If a secret is ever pushed, tell the owner at once. It must be replaced, not just deleted.

## Signing key

Every release must use the existing key in `Documents/baba-ipo-android-keys`. Never create a new one, because installed apps would stop updating. Publish only with `release.ps1`, which checks this, and only when the owner asks.
