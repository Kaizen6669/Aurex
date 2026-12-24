#!/usr/bin/env bash
set -Eeuo pipefail

usage() {
  cat <<'USAGE'
Usage:
  bash tools/apktool-android-smoke-test.sh /path/to/input.apk

Runs an unchanged decode/rebuild round-trip using the installed Apktool.
The input APK is never modified. Temporary files are removed on exit.
USAGE
}

if [[ ${1:-} == "-h" || ${1:-} == "--help" ]]; then
  usage
  exit 0
fi

if [[ $# -ne 1 ]]; then
  usage >&2
  exit 2
fi

INPUT_APK="$1"
if [[ ! -f "$INPUT_APK" || ! -r "$INPUT_APK" ]]; then
  printf 'ERROR: APK is not a readable regular file: %s\n' "$INPUT_APK" >&2
  exit 2
fi

for required_command in apktool java unzip; do
  if ! command -v "$required_command" >/dev/null 2>&1; then
    printf 'ERROR: Required command not found: %s\n' "$required_command" >&2
    exit 2
  fi
done

if command -v sha256sum >/dev/null 2>&1; then
  hash_file() { sha256sum "$1" | awk '{print $1}'; }
elif command -v shasum >/dev/null 2>&1; then
  hash_file() { shasum -a 256 "$1" | awk '{print $1}'; }
else
  printf 'ERROR: Install coreutils or a SHA-256 utility first.\n' >&2
  exit 2
fi

INPUT_APK="$(cd "$(dirname "$INPUT_APK")" && pwd)/$(basename "$INPUT_APK")"
TEMP_BASE="${TMPDIR:-${PREFIX:-/data/local/tmp}}"
mkdir -p "$TEMP_BASE"
WORK_DIR="$(mktemp -d "$TEMP_BASE/aurex-apktool-smoke.XXXXXX")"

cleanup() {
  rm -rf "$WORK_DIR"
}
trap cleanup EXIT

printf '%s\n' 'Aurex Apktool Android compatibility smoke test'
printf 'Device architecture: %s\n' "$(uname -m)"
printf 'Java runtime: '
java -version 2>&1 | head -n 1
printf 'Apktool version: '
apktool --version
printf 'Input APK: %s\n' "$INPUT_APK"

SOURCE_HASH_BEFORE="$(hash_file "$INPUT_APK")"

printf '\n[1/3] Decoding APK...\n'
apktool d -f "$INPUT_APK" -o "$WORK_DIR/decoded"

if [[ ! -d "$WORK_DIR/decoded" || ! -f "$WORK_DIR/decoded/AndroidManifest.xml" ]]; then
  printf 'ERROR: Apktool did not produce a decoded manifest.\n' >&2
  exit 1
fi

printf '\n[2/3] Rebuilding APK without modifications...\n'
apktool b "$WORK_DIR/decoded" -o "$WORK_DIR/rebuilt.apk"

if [[ ! -s "$WORK_DIR/rebuilt.apk" ]]; then
  printf 'ERROR: Apktool did not produce a non-empty rebuilt APK.\n' >&2
  exit 1
fi

printf '\n[3/3] Validating rebuilt archive and source integrity...\n'
unzip -tqq "$WORK_DIR/rebuilt.apk"
unzip -Z1 "$WORK_DIR/rebuilt.apk" > "$WORK_DIR/rebuilt-entries.txt"
if ! grep -Fxq 'AndroidManifest.xml' "$WORK_DIR/rebuilt-entries.txt"; then
  printf 'ERROR: Rebuilt APK is missing AndroidManifest.xml.\n' >&2
  exit 1
fi

SOURCE_HASH_AFTER="$(hash_file "$INPUT_APK")"
if [[ "$SOURCE_HASH_BEFORE" != "$SOURCE_HASH_AFTER" ]]; then
  printf 'ERROR: Source APK changed during the smoke test.\n' >&2
  exit 1
fi

printf '\nPASS: decode, rebuild, ZIP validation, and source-integrity checks succeeded.\n'
printf 'Rebuilt APK size: %s bytes\n' "$(wc -c < "$WORK_DIR/rebuilt.apk" | tr -d ' ')"
printf 'Source SHA-256 unchanged: %s\n' "$SOURCE_HASH_AFTER"
printf '%s\n' 'Note: this does not verify APK signing, installation, or compatibility with every APK.'
