# Private APK compatibility validation

## Purpose

This workflow tests the real `:apktool-backend` integration against one APK that you are legally authorized to inspect or modify. It runs on a dedicated, private Linux self-hosted GitHub Actions runner. The source APK is never committed to Aurex, uploaded as an Actions artifact, or copied into the GitHub workspace.

This is a decode/rebuild compatibility check only. It does not apply YouTube patches, sign the rebuilt APK, install it, or establish that the app will run.

## Required private runner

Use a dedicated Linux x64 machine or VM. Do not attach a self-hosted runner with access to personal files or production credentials to a public repository. Anyone able to change trusted `main` workflow code or administer the runner can execute code on that machine. Keep repository write access restricted, review changes before merging, and do not run this workflow from pull-request branches.

Install and register a GitHub Actions self-hosted runner for this repository with these labels:

- `self-hosted`
- `linux`
- `x64`
- `aurex-private-apk`

The runner needs Java 17, network access to GitHub releases and Gradle distribution services, and enough free disk space for Apktool's decoded resources. The workflow provisions its own checksum-pinned Apktool 3.0.3 JAR and Gradle 8.11.1.

## Configure the private APK path

Place the authorized APK somewhere outside the repository checkout, readable only by the runner account. Configure the runner service environment variable:

```text
AUREX_PRIVATE_APK_PATH=/absolute/private/path/to/authorized-test.apk
```

For a systemd-managed runner, add the variable to the runner service's environment configuration, then restart the service. Do not put the APK path in a committed workflow file. The workflow reads the path from the repository Actions variable named `AUREX_PRIVATE_APK_PATH`; create that variable in **Settings → Secrets and variables → Actions → Variables** with the same absolute path. The runner also validates the file before starting.

Do not store the APK itself in a GitHub variable or secret. GitHub variables are configuration, not file storage.

## Run the private test

1. Merge the workflow and documentation to `main) after reviewing them.
2. Confirm the runner is online and has the `aurex-private-apk` label.
3. Open **Actions → Private APK compatibility validation → Run workflow**.
4. Select `main`, tick the authorization confirmation, and run it.
5. Inspect the job result. The integration test verifies that Apktool decodes and rebuilds the supplied APK, that the rebuilt archive passes Aurex's archive inspector, and that the original input hash remains unchanged.

The rebuilt APK, decoded tree, and logs are created only under the private runner's temporary directory. The workflow deliberately does not upload artifacts or print APK contents. Its cleanup step removes the temporary directory even after a failed run.

## Important operational notes

- The runner must be dedicated to this task. Self-hosted runners are not isolated disposable GitHub-hosted machines.
- Keep the original APK backed up elsewhere; this workflow does not modify it.
- A successful run proves only that this Apktool version can round-trip that APK and that Aurex's archive validation accepts the output.
- The rebuilt APK is unsigned. No installation or runtime compatibility is implied.
- Do not use proprietary APKs unless you have the legal right to test them.
- Do not add the APK, decoded resources, logs containing proprietary content, or rebuilt output to the public Aurex repository.
- If you no longer need the fixture, remove it from the runner and clear the Actions variable.
