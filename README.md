# Aurex

**Your Playback. Your Rules.**

Aurex is an independent Android project for locally patching a user-provided YouTube APK and applying playback, interface, and customization features.

> **Project status: Early development.** No APK patching engine or YouTube patches are shipped yet. Do not treat this repository as a usable ad-blocking release.

## Priorities

1. Reliable ad-related patches, with compatibility tests for every supported upstream version.
2. A clear, safe workflow for selecting and patching an APK supplied by the user.
3. Google sign-in compatibility through a separately installed, compatible GmsCore implementation where supported.
4. Playback features such as background playback and picture-in-picture.
5. SponsorBlock integration and user-facing customization.
6. Automated build, static-analysis, and compatibility checks.

## Project principles

- **Independent identity:** Aurex has its own name, package identity, UI, assets, and documentation.
- **Local-first:** the app should patch a user-selected APK on-device where technically practical; it must not redistribute Google's proprietary APK.
- **Transparent compatibility:** supported app versions and known limitations must be documented. Never claim that a patch works without a reproducible test.
- **License compliance:** upstream code may be reused only after reviewing its exact license, notices, and obligations.
- **No credential collection:** Aurex must not collect Google passwords or ask users to enter them into Aurex.
- **No DRM circumvention:** Aurex does not aim to defeat DRM, paid entitlements, or access controls.

## Planned modules

| Module | Responsibility |
| --- | --- |
| `app` | Android interface and user workflow |
| `core` | Shared models, preferences, validation |
| `patcher` | APK inspection and patch orchestration |
| `patches/youtube` | Versioned YouTube patch definitions |
| `docs` | Architecture, compatibility, and contributor guidance |

## Development

The Android application uses Kotlin, Jetpack Compose, and Gradle. The patching engine is kept separate from the Android UI so it can be tested independently.

See [the architecture notes](docs/ARCHITECTURE.md) and [contribution guide](CONTRIBUTING.md).

## Disclaimer

Aurex is an independent, community-oriented project and is not affiliated with or endorsed by Google or YouTube. YouTube is a trademark of Google LLC. Users are responsible for ensuring that their use of modified software complies with applicable laws and service terms. Compatibility may change when upstream apps are updated.

## License

No project-wide license has been selected yet. Until a license and any third-party notices are added, all rights are reserved. Do not assume that this repository is licensed for reuse.
