# Apktool compatibility testing

Aurex separates two tests because they answer different questions:

- **GitHub Linux round-trip:** tests whether a pinned Apktool release can decode and rebuild a selected APK on a standard Linux x64 runner.
- **Android/Termux smoke test:** tests the installed Android shell toolchain only. It is optional and should not be run on large APKs on low-memory phones.

## Recommended: GitHub Actions

The workflow is [Apktool Linux round-trip](../.github/workflows/apktool-roundtrip.yml).

### Privacy requirement

The workflow intentionally refuses to run unless the Aurex repository is private. A release asset attached to a public repository is publicly downloadable. Do not upload proprietary, modified, or otherwise non-redistributable APKs to a public repository or public release.

If Aurex is public, use a separate private repository for this test or use a legally redistributable test APK. Do not change the visibility of the main Aurex repository just to run this test unless you have decided that is appropriate.

### Run it

1. In the private repository, create a GitHub Release and attach exactly one APK asset.
2. Publishing the release starts the workflow automatically.
3. Alternatively, open **Actions → Apktool Linux round-trip → Run workflow**, then enter the existing release tag and the exact APK asset filename.
4. Open the run to inspect decode/rebuild logs.
5. Download the `aurex-apktool-roundtrip-<run-id>` artifact. It contains diagnostic logs and, if rebuilding succeeded, the rebuilt APK.

The workflow downloads Apktool 3.0.3 from its official GitHub release and verifies the JAR against a pinned SHA-256 checksum before use. It runs on an ephemeral GitHub-hosted Linux runner, uses read-only repository permissions, and retains diagnostic artifacts for seven days.

The workflow checks decoding, rebuilding, ZIP integrity, manifest presence, and that the original APK's SHA-256 remains unchanged. A successful rebuild is not signed and is not proof of installability. Do not install it as an update over the original application.

## Android/Termux test

The optional device test is documented in [APKTOOL_ANDROID_SMOKE_TEST.md](APKTOOL_ANDROID_SMOKE_TEST.md). Do not use it for large APKs on a phone that is already lagging. A Termux failure does not prove that the same APK will fail on Linux.

## What the results mean

- If Linux decode and rebuild both pass, the Termux failure is likely specific to the Android shell/native toolchain or its environment.
- If Linux decode passes but rebuild fails with the same invalid resource-entry names, the issue is likely tied to the APK's resource data or Apktool's handling of it, not simply Android's CPU/RAM limits.
- If both environments fail differently, compare the complete logs before changing the APK or Aurex code.

This workflow is a compatibility experiment only. It does not patch YouTube, implement ad blocking, sign APKs, or register a transformation backend in Aurex.
