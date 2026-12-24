# Aurex architecture

## Current state

This document describes the intended boundaries. The initial repository scaffold is not yet a working APK patcher and does not ship YouTube patches.

## Module boundaries

- **app:** Compose screens, navigation, Android permissions, document picker, and installation hand-off.
- **core:** platform-neutral models, preferences, validation results, compatibility metadata, and shared error types.
- **patcher:** bounded APK archive inspection, platform-neutral compatibility policy, resource/bytecode patch orchestration, patch ordering, output validation, and deterministic reporting.
- **patches/youtube:** independently versioned patch definitions and tests. Each patch declares its supported upstream versions and dependencies.
- **docs:** setup, threat model, supported versions, and release notes.

The Android UI must not contain patch implementation logic. The patcher must not depend on Compose.

## Patch pipeline

1. User selects an APK through Android's Storage Access Framework.
2. Aurex validates the archive structure and reads package/version metadata with Android's package parser.
3. The compatibility policy checks the exact package name, version name, and version code against an explicit allowlist. Unknown builds fail closed.
4. The patch engine applies explicitly selected patches in a deterministic order.
5. Aurex validates the output archive and reports applied, skipped, and failed patches.
6. The user reviews the result and explicitly initiates installation through Android's package installer.

No Google APK is bundled or redistributed by this project.

## Security boundaries

- Treat APK files, archive entries, manifests, and patch metadata as untrusted.
- Never execute code from an input APK as part of inspection.
- Never collect Google credentials. Sign-in, where supported, is delegated to a separately installed compatible GmsCore implementation and the Android account flow.
- Do not implement DRM circumvention or bypass paid access controls.
- Do not install silently or hide installation prompts.

## Compatibility policy

A build is supported only when its exact package name, version name, and version code are explicitly allowlisted and automated tests pass. The allowlist is currently empty because no YouTube patch set has been validated yet. Unknown versions must fail closed with a useful explanation rather than receiving a best-effort patch.

## Licensing

Before adopting any patcher or patch set, review the exact upstream license, notices, branding conditions, and distribution obligations. Keep third-party components and notices traceable. A project-wide license will be selected after this review.
