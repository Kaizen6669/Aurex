#!/usr/bin/env bash
set -Eeuo pipefail

if [[ $# -ne 3 ]]; then
  echo "Usage: $0 <input-apk> <apktool-jar> <work-directory>" >&2
  exit 2
fi

INPUT_APK="$1"
APKTOOL_JAR="$2"
WORK_DIR="$3"
DECODE_DIR="$WORK_DIR/decoded"
OUTPUT_DIR="$WORK_DIR/rebuilt"
LOG_DIR="$WORK_DIR/logs"

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

command -v java >/dev/null 2>&1 || fail "Java is required."
command -v unzip >/dev/null 2>&1 || fail "unzip is required."
command -v sha256sum >/dev/null 2>&1 || fail "sha256sum is required."
[[ -f "$INPUT_APK" ]] || fail "Input APK does not exist: $INPUT_APK"
[[ -f "$APKTOOL_JAR" ]] || fail "Apktool JAR does not exist: $APKTOOL_JAR"

mkdir -p "$DECODE_DIR" "$OUTPUT_DIR" "$LOG_DIR"
INPUT_HASH_BEFORE="$(sha256sum "$INPUT_APK" | awk '{print $1}')"

java -jar "$APKTOOL_JAR" d -f "$INPUT_APK" -o "$DECODE_DIR/source" \
  2>&1 | tee "$LOG_DIR/decode.log"

java -jar "$APKTOOL_JAR" b "$DECODE_DIR/source" -o "$OUTPUT_DIR/aurex-roundtrip-unsigned.apk" \
  2>&1 | tee "$LOG_DIR/build.log"

REBUILT_APK="$OUTPUT_DIR/aurex-roundtrip-unsigned.apk"
[[ -s "$REBUILT_APK" ]] || fail "Apktool did not produce a non-empty APK."
unzip -tqq "$REBUILT_APK" || fail "Rebuilt APK failed ZIP integrity validation."
unzip -Z1 "$REBUILT_APK" | grep -Fxq "AndroidManifest.xml" || fail "Rebuilt APK is missing AndroidManifest.xml."

INPUT_HASH_AFTER="$(sha256sum "$INPUT_APK" | awk '{print $1}')"
[[ "$INPUT_HASH_BEFORE" == "$INPUT_HASH_AFTER" ]] || fail "The source APK changed during the test."

{
  echo "Apktool version:"
  java -jar "$APKTOOL_JAR" --version
  echo "Input SHA-256: $INPUT_HASH_BEFORE"
  echo "Rebuilt SHA-256: $(sha256sum "$REBUILT_APK" | awk '{print $1}')"
  echo "Input APK: $INPUT_APK"
  echo "Output APK: $REBUILT_APK"
  echo "ZIP integrity: PASS"
  echo "AndroidManifest.xml: PASS"
  echo "Source immutability: PASS"
  echo "Signature: not preserved; rebuilt output is unsigned."
} | tee "$LOG_DIR/summary.txt"

echo "Round-trip test passed. This is a toolchain compatibility test, not a YouTube patch."
