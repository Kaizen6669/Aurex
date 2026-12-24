# Apktool JVM backend

## Scope

The `:apktool-backend` module provides a JVM/Linux implementation of the existing `ApkTransformationBackend` contract. It invokes the official Apktool CLI without a shell, first decoding and then rebuilding a private input copy. The resulting APK is unsigned.

This module is intentionally not included as an Android app dependency. Apktool's Android-device runtime compatibility has not been established.

## Host requirements

- 64-bit Linux/JVM host with Java 17.
- An externally provisioned Apktool 3.0.3 JAR.
- The host must verify the JAR's official SHA-256 before constructing `ApktoolProcessBackend`.
- A disposable, writable workspace with sufficient disk and memory.

The backend does not download tools, manage credentials, sign APKs, or install applications. It uses argument arrays with `ProcessBuilder`, captures separate decode/build logs, applies a command timeout, and rejects input/output paths outside the workspace.

## Usage

Construct the backend with the verified JAR path, then pass it to `ApkTransformationPipeline`. The pipeline remains responsible for source immutability checks, output archive validation, staging, and destination replacement.

## Current limitations

- No YouTube patch operations are implemented or registered.
- No YouTube package/version is allowlisted.
- Rebuilt APKs are unsigned and cannot replace a signed installed app.
- This module does not bypass DRM, paid access, or account restrictions.
- A successful tool invocation is not proof that a specific target APK can be patched or run.
