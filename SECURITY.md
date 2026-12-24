# Security policy

## Reporting a vulnerability

Do not publish secrets, account data, or an exploitable vulnerability in a public issue. Use GitHub's private vulnerability reporting feature for this repository if it is enabled. Otherwise, contact the maintainers privately through GitHub.

## Scope

Security reports may include APK parsing, file handling, patch execution, update delivery, dependency integrity, credential handling, and build/release workflows.

## Rules for contributors

- Never commit signing keys, tokens, passwords, or private APKs.
- Treat selected APKs and patch metadata as untrusted input.
- Avoid shell execution with user-controlled strings.
- Verify downloaded artifacts and pin dependencies where practical.
- Aurex must not request or store Google account passwords.
