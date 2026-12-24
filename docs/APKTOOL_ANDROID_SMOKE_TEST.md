# Apktool Android compatibility smoke test

This test determines whether the installed Apktool toolchain can decode and rebuild an APK in the current Android shell environment (for example, Termux). It is deliberately separate from the Aurex Android app: Apktool does not officially support running directly on Android devices.

**Preferred test for large APKs:** use the [GitHub Linux round-trip workflow](APKTOOL_GITHUB_TEST.md). Do not run full decode/rebuild jobs on a phone that is already lagging.

## Requirements

- Termux or another Android shell environment.
- A working Java runtime.
- An installed Apktool command available as `apktool`.
- `unzip` and either `sha256sum` or `shasum`.
- A legally obtained APK that you are authorized to inspect and modify. Use a small, non-critical test APK first.

Install missing shell utilities using the package manager for your environment. Do not download random prebuilt native binaries from untrusted sources.

## Run

From the Aurex repository root:

```bash
bash tools/apktool-android-smoke-test.sh /absolute/path/to/test.apk
```

The script reports the device architecture, Java runtime, and Apktool version. It then:

1. Decodes the selected APK into a temporary directory.
2. Rebuilds it without changing decoded files.
3. Validates the rebuilt ZIP archive and checks for `AndroidManifest.xml`.
4. Confirms the original APK's SHA-256 hash did not change.

All generated files are stored in a temporary directory and removed when the script exits. The original APK is read-only from the script's perspective.

## Interpreting results

- **PASS** means the installed Apktool build completed this decode/rebuild round-trip in this shell environment. It does not prove that Apktool can be embedded in Aurex, that all APKs are supported, or that the rebuilt APK is installable.
- **Failure mentioning aapt/aapt2, ELF, or executable format** indicates a native-tool architecture/runtime incompatibility. Capture the full terminal output and device architecture.
- **Resource/framework errors** may indicate an APK-specific Apktool limitation rather than a general Android runtime failure. Compare against the GitHub Linux workflow before drawing conclusions.
- **A successful rebuild is unsigned or has a different signature.** Do not install it as an update over the original app. APK signing and verification are a separate milestone.

## Aurex integration gate

Do not add `org.apktool:apktool-lib` to the Android app merely because the standalone command works in Termux. An app integration needs its own proof that the required native tools can be safely packaged, executed for supported ABIs, and maintained. Until that proof exists, the transformation backend remains unregistered and the supported YouTube build allowlist remains empty.
