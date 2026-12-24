# Aurex architecture

## Current state

Aurex has a Compose Android shell, bounded read-only APK inspection, an exact-match YouTube compatibility gate, a platform-neutral patch orchestration engine, and a transactional APK transformation boundary. It does not yet contain a real APK decoder/rebuilder backend, binary/resource patch implementations, a validated YouTube patch set, APK signing, or install hand-off.

## Module boundaries

- **app:** Compose screens, navigation, Android permissions, document picker, and installation hand-off.
- **core:** platform-neutral models, preferences, validation results, compatibility metadata, and shared error types.
- **patcher:** bounded APK archive inspection, compatibility policy, deterministic patch planning/execution, isolated transformation pipeline, and result reporting.
- **patches/youtube:** independently versioned patch definitions and tests. Each patch declares supported upstream versions, dependencies, and conflicts.
- **docs:** setup, threat model, supported versions, and release notes.

The Android UI must not contain patch implementation logic. The patcher must not depend on Compose.

## Patch and transformation pipeline

1. User selects an APK through Android's Storage Access Framework.
2. Aurex validates the archive structure and reads package/version metadata with Android's package parser.
3. The compatibility policy checks the exact package name, version name, and version code against an explicit allowlist. Unknown builds fail closed.
4. The patch engine resolves selected patches and their dependencies, rejects unknown/conflicting/cyclic or unsupported patches, and creates a deterministic execution order.
5. Patch operations run sequentially against an app-private workspace. A failed or skipped prerequisite prevents dependent patches from running.
6. The transformation pipeline copies the source APK into a private temporary workspace and passes only that copy to an injected decoder/patcher/rebuilder backend.
7. The pipeline rejects backend outputs outside its workspace, validates the rebuilt archive, checks that the original source remains unchanged, stages the output beside the destination, and atomically replaces the destination where the filesystem supports it.
8. A future signing stage must verify the generated APK signature before the user can review it and explicitly initiate installation through Android's package installer.

The transformation pipeline is currently a tested safety boundary, not a functioning APK rebuild tool. No decoder/rebuilder backend is registered. No YouTube patch operations are registered, and the project does not yet rewrite YouTube resources or bytecode. The supported-build allowlist remains empty until a complete patch set has been tested.

## Security boundaries

- Treat APK files, archive entries, manifests, and patch metadata as untrusted.
- Never execute code from an input APK as part of inspection.
- The transformation backend receives a private copy, never the user's original APK.
- Backend output must be created inside the private workspace and pass archive validation before it can replace a destination.
- Keep the source APK unchanged and preserve any existing destination if transformation fails.
- Never collect Google credentials. Sign-in, where supported, is delegated to a separately installed compatible GmsCore implementation and the Android account flow.
- Do not implement DRM circumvention or bypass paid access controls.
- Do not install silently or hide installation prompts.

## Compatibility policy

A build is supported only when its exact package name, version name, and version code are explicitly allowlisted and automated tests pass. The allowlist is currently empty because no YouTube patch set has been validated yet. Unknown versions must fail closed with a useful explanation rather than receiving a best-effort patch.

## Toolchain and licensing

Apktool is not officially supported on Android devices. Its documentation identifies native `aapt/aapt2` incompatibilities, and its maintainers note that Android-device support requires architecture-specific native tooling. Aurex therefore does not bundle `org.apktool:apktool-lib` in the Android app.

The standalone Termux round-trip test is documented in [APKTOOL_ANDROID_SMOKE_TEST.md](APKTOOL_ANDROID_SMOKE_TEST.md). A successful Termux test would establish only that the user's installed shell toolchain can decode and rebuild that test APK; it would not prove that Apktool can safely be embedded in Aurex. The app integration gate remains closed until native tooling can be packaged and executed reliably for explicitly supported Android ABIs.

APK signing will use a separately reviewed signing library/toolchain; signing keys must remain user-controlled and must never be committed. Before adopting any patcher or patch set, review the exact upstream license, notices, branding conditions, and distribution obligations. Keep third-party components and notices traceable. A project-wide license will be selected after this review.
