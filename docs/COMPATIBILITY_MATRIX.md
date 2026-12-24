# YouTube APK compatibility matrix

**Status: no supported YouTube builds yet.**

Aurex must not infer compatibility from a version number alone. A build becomes eligible only after its package identity, version name, version code, archive characteristics, decode/rebuild round trip, patch-specific tests, install test, and playback regression tests have been recorded.

## Current policy

| Input | Result | Reason |
| --- | --- | --- |
| Official YouTube package `com.google.android.youtube`, any version | Rejected | No exact build has completed the validation process. |
| Morphe package `app.morphe.android.youtube`, version `20.47.62` | Rejected | Third-party package identity; it is not the official YouTube package and has no Aurex patch profile. |
| Any other package or unknown version | Rejected | Unknown inputs fail closed. |

The Morphe APK inspected during development reported version name `20.47.62`, version code `1558230464`, min SDK 28, and target SDK 36. These values are inspection observations, not an approval or supported-build declaration.

## Promotion checklist

A candidate can be added only when all of the following are true:

1. The exact source package, version name, and version code are recorded.
2. The source is obtained lawfully by the tester; Aurex does not redistribute proprietary APKs.
3. Archive inspection and Android metadata parsing pass.
4. The selected decoder/rebuilder completes a clean round trip on CI without modifying the input.
5. Every patch declares this exact build in its supported-build set.
6. Patch unit tests, output archive validation, APK signature verification, and installation tests pass.
7. Playback, account integration (where supported), background playback, and regression tests are documented.
8. A maintainer reviews the evidence and updates this matrix in the same change as the allowlist.

Until then, the compatibility allowlist remains empty. Do not remove the fail-closed check to make an unsupported APK appear supported.
