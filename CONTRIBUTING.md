# Contributing to Aurex

Aurex is at an early design and implementation stage. Small, reviewable contributions are preferred.

## Before opening a pull request

1. Open or find an issue describing the change.
2. Explain the user-visible behavior and the affected Android/API versions.
3. Check upstream licenses before copying code, patches, assets, or documentation.
4. Do not include proprietary APKs, signing keys, tokens, personal data, or credentials.
5. Add tests for parsing, patch selection, compatibility decisions, and failure paths.

## Pull request requirements

- Keep changes focused and modular.
- Include a clear summary, testing performed, and known limitations.
- Do not claim YouTube compatibility without a reproducible test against a named upstream version.
- Do not silently weaken validation or security checks to make a build pass.
- Preserve existing license notices and add required third-party notices.

## Development status

The initial repository scaffold is not a functional patcher. New patch implementations must include a documented compatibility range and tests before being described as supported.
