# Aurex architecture

## Current state

Aurex has a Compose Android shell, bounded read-only APK inspection, an exact-match YouTube compatibility gate, and a platform-neutral patch orchestration engine. It does not yet contain binary/resource patch implementations, a validated YouTube patch set, APK signing, or install hand-off.

## Module boundaries

- **app:** Compose screens, navigation, Android permissions, document picker, and installation hand-off.
- **core:** platform-neutral models, preferences, validation results, compatibility metadata, and shared error types.
- **patcher:** bounded APK archive inspection, compatibility policy, deterministic patch planning/execution, and result reporting.
- **patches/youtube:** independently versioned patch definitions and tests. Each patch declares supported upstream versions, dependencies, and conflicts.
- **docs:** setup, threat model, supported versions, and release notes.

The Android UI must not contain patch implementation logic. The patcher must not depend on Compose.

## Patch pipeline

1. User selects an APK through Android's Storage Access Framework.
2. Aurex validates the archive structure and reads package/version metadata with Android's package parser.
3. The compatibility policy checks the exact package name, version name, and version code against an explicit allowlist. Unknown builds fail closed.
4. The patch engine resolves selected patches and their dependencies, rejects unknown/conflicting/cyclic or unsupported patches, and creates a deterministic execution order.
5. Patch operations run sequentially against an app-private workspace. A failed or skipped prerequisite prevents dependent patches from running.
6. A future output stage must validate and sign the resulting APK before the user can review it and explicitly initiate installation through Android's package installer.

The current engine is orchestration infrastructure only. No YouTube patch operations are registered, and it does not yet rewrite APK resources or bytecode. The supported-build allowlist remains empty until a complete patch set has been tested.

No Google APK is bundled or redistributed by this project.

## Security boundaries

- Treat APK files, archive entries, manifests, and patch metadata as untrusted.
- Never execute code from an input APK as part of inspection.
- Patch operations must write only to the supplied private workspace; the source APK is treated as read-only.
- Never collect Google credentials. Sign-in, where supported, is delegated to a separately installed compatible GmsCore implementation and the Android account flow.
- Do not implement DRM circumvention or bypass paid access controls.
- Do not install silently or hide installation prompts.

## Compatibility policy

A build is supported only when its exact package name, version name, and version code are explicitly allowlisted and automated tests pass. The allowlist is currently empty because no YouTube patch set has been validated yet. Unknown versions must fail closed with a useful explanation rather than receiving a best-effort patch.

## Licensing

Before adopting any patcher or patch set, review the exact upstream license, notices, branding conditions, and distribution obligations. Keep third-party components and notices traceable. A project-wide license will be selected after this review.
