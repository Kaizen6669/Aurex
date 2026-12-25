package com.aurex.backend.apktool

import com.aurex.patcher.pipeline.ApkTransformationBackend
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Linux/JVM adapter for the official Apktool CLI.
 *
 * This module is deliberately not an Android dependency. The configured JAR must be
 * obtained and checksum-verified by the host before this backend is constructed.
 */
class ApktoolProcessBackend(
    apktoolJar: Path,
    private val javaExecutable: String = "java",
    private val timeout: Duration = Duration.ofMinutes(10),
    private val commandRunner: ApktoolCommandRunner = ProcessApktoolCommandRunner(),
) : ApkTransformationBackend {
    private val apktoolJar = apktoolJar.toAbsolutePath().normalize()

    init {
        require(javaExecutable.isNotBlank()) { "Java executable must not be blank." }
        require(!timeout.isNegative && !timeout.isZero) { "Timeout must be positive." }
    }

    override fun transform(privateInputApk: Path, workspace: Path): Path {
        val input = privateInputApk.toAbsolutePath().normalize()
        val root = workspace.toAbsolutePath().normalize()

        require(Files.isRegularFile(apktoolJar) && Files.isReadable(apktoolJar)) {
            "Configured Apktool JAR is missing or unreadable."
        }
        require(Files.isDirectory(root) && Files.isWritable(root)) {
            "Transformation workspace is missing or not writable."
        }
        require(input.startsWith(root) && Files.isRegularFile(input) && Files.isReadable(input)) {
            "Input APK must be a readable file inside the private workspace."
        }

        val decoded = root.resolve("apktool-decoded")
        val output = root.resolve("apktool-rebuilt-unsigned.apk")
        val decodeLog = root.resolve("apktool-decode.log")
        val buildLog = root.resolve("apktool-build.log")
        val repairLog = root.resolve("apktool-resource-repair.log")

        commandRunner.run(
            listOf(javaExecutable, "-jar", apktoolJar.toString(), "d", "-f", input.toString(), "-o", decoded.toString()),
            root,
            decodeLog,
            timeout,
        )
        check(Files.isDirectory(decoded) && !Files.isSymbolicLink(decoded)) {
            "Apktool decode did not produce a safe workspace directory."
        }

        runCatching {
            MissingAttributeRepair.restoreFromDecodeLog(decoded, decodeLog, repairLog)
        }.onFailure { error ->
            Files.writeString(
                repairLog,
                "Resource repair skipped after non-fatal error: ${error.javaClass.simpleName}: ${error.message ?: "unknown error"}\n",
            )
        }

        commandRunner.run(
            listOf(javaExecutable, "-jar", apktoolJar.toString(), "b", decoded.toString(), "-o", output.toString()),
            root,
            buildLog,
            timeout,
        )

        check(output.startsWith(root) && Files.isRegularFile(output) &&
            !Files.isSymbolicLink(output) && Files.isReadable(output) && Files.size(output) > 0L
        ) {
            "Apktool rebuild did not produce a readable APK inside the workspace."
        }
        return output
    }
}

fun interface ApktoolCommandRunner {
    fun run(command: List<String>, workingDirectory: Path, logFile: Path, timeout: Duration)
}

class ProcessApktoolCommandRunner : ApktoolCommandRunner {
    override fun run(command: List<String>, workingDirectory: Path, logFile: Path, timeout: Duration) {
        require(command.isNotEmpty()) { "Command must not be empty." }
        Files.createDirectories(logFile.toAbsolutePath().normalize().parent)

        val process = ProcessBuilder(command)
            .directory(workingDirectory.toFile())
            .redirectErrorStream(true)
            .redirectOutput(logFile.toFile())
            .start()

        if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
            process.descendants().forEach { it.destroyForcibly() }
            process.destroyForcibly()
            process.waitFor()
            throw TimeoutException("Apktool command exceeded the configured timeout.")
        }

        check(process.exitValue() == 0) {
            "Apktool command failed with exit code ${process.exitValue()}; see ${logFile.fileName}."
        }
    }
}
