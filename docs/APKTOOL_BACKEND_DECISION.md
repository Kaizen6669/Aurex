# APK decoder/rebuilder backend decision

## Decision

Do not embed Apktool in the Android application or run it on the user's phone at this stage. Use a controlled 64-bit Linux CI worker as the first decode/rebuild validation environment. The Android application should continue to report inspection-only capability until a supported on-device backend has been proven.

## Evidence

- Apktool publishes `org.apktool:apktool-lib:3.0.3` under Apache-2.0. See [Maven Central](https://central.sonatype.com/artifact/org.apktool/apktool-lib/3.0.3).
- Apktool's official FAQ says Android-device execution is not officially supported because of native `aapt` compatibility and Java NIO issues. See [Apktool FAQ](https://apktool.org/docs/faq/).
- Apktool 3.x requires 64-bit support and uses aapt2. See the [Apktool 3.0.0 release notes](https://apktool.org/blog/apktool-3.0.0/).
- The CLI supports decode and rebuild, but a successful round trip does not prove a YouTube patch works. See [3.x CLI parameters](https://apktool.org/docs/cli-parameters/).

## Staged integration

1. Run Apktool 3.0.3 on a disposable Linux CI worker using a checksum-pinned official release binary.
2. Test only with a user-provided APK in a private test repository or another appropriately access-controlled workflow. Never commit proprietary APKs to this public repository.
3. Record decode and rebuild logs, input/output hashes, archive validation, and signature state.
4. Add a patch operation only after a reproducible target-specific patch test exists.
5. Re-sign the modified APK with the user's private key in a separate protected release job. Never retain or publish the keystore or passwords in logs or artifacts.
6. Consider an on-device backend only after proving Android ABI compatibility, native binary availability, memory use, storage limits, and device coverage.

## Current limitation

No real decoder/rebuilder backend is registered in the app. The existing `ApkTransformationPipeline` is a safety boundary around a future backend, not an implementation. No YouTube patches are registered. The release APK remains an APK-inspection app, not a YouTube replacement or ad blocker.
