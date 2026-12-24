# Apktool CI round-trip test

This workflow tests Apktool against an APK built from Aurex's own source code. It does not download, store, or redistribute YouTube/Morphe or other third-party APKs.

## What it verifies

- Downloads Apktool 3.0.3 from the upstream GitHub release.
- Verifies the JAR against a pinned SHA-256 digest.
- Builds Aurex's debug APK from this repository.
- Decodes and rebuilds that Aurex-owned APK on a disposable Linux runner.
- Validates ZIP integrity and the rebuilt manifest.
- Confirms the original APK's SHA-256 is unchanged.
- Uploads logs and the unsigned rebuilt test APK as a short-lived Actions artifact.

## Run

Open **Actions → APK decode-rebuild compatibility → Run workflow**. The workflow also runs for relevant pull requests and main-branch changes.

## Important limits

A successful round trip only demonstrates that this Apktool version can decode and rebuild this specific Aurex fixture on Linux. It does not establish compatibility with YouTube APKs, validate any patch, preserve the original signature, or provide an on-device decoder. The rebuilt APK is unsigned and must not be installed as an update.

The app's transformation backend remains unregistered until a separate implementation is integrated and tested. No YouTube patch or ad-blocking feature is added by this workflow.
