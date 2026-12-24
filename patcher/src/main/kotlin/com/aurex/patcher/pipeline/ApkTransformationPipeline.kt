package com.aurex.patcher.pipeline

import com.aurex.patcher.apk.ApkArchiveInspector
import com.aurex.patcher.apk.ApkArchiveReport
import com.aurex.patcher.apk.ApkInspectionResult
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Backend boundary for a real APK decoder/patcher/rebuilder.
 * The input is a private copy; implementations must write all outputs below workspace.
 */
fun interface ApkTransformationBackend {
    fun transform(privateInputApk: Path, workspace: Path): Path
}

class ApkTransformationPipeline(
    private val backend: ApkTransformationBackend,
    private val archiveInspector: ApkArchiveInspector = ApkArchiveInspector(),
) {
    fun transform(sourceApk: Path, destinationApk: Path): ApkTransformationResult {
        val source = sourceApk.toAbsolutePath().normalize()
        val destination = destinationApk.toAbsolutePath().normalize()

        if (source == destination) {
            return failure(ApkTransformationFailure.SOURCE_EQUALS_DESTINATION)
        }
        if (!Files.isRegularFile(source) || !Files.isReadable(source)) {
            return failure(ApkTransformationFailure.SOURCE_NOT_READABLE)
        }

        val destinationParent = destination.parent
            ?: return failure(ApkTransformationFailure.INVALID_DESTINATION)
        try {
            Files.createDirectories(destinationParent)
            if (!Files.isDirectory(destinationParent) || !Files.isWritable(destinationParent)) {
                return failure(ApkTransformationFailure.DESTINATION_NOT_WRITABLE)
            }
        } catch (_: IOException) {
            return failure(ApkTransformationFailure.DESTINATION_NOT_WRITABLE)
        }

        val sourceDigest = try {
            sha256(source)
        } catch (_: IOException) {
            return failure(ApkTransformationFailure.SOURCE_READ_FAILED)
        }

        var workspace: Path? = null
        var stagedOutput: Path? = null
        try {
            workspace = Files.createTempDirectory(destinationParent, ".aurex-work-")
            val privateInput = workspace.resolve("input.apk")
            Files.copy(source, privateInput)

            val candidate = backend.transform(privateInput, workspace)
                .toAbsolutePath()
                .normalize()

            val workspaceRealPath = workspace.toRealPath()
            val candidateRealPath = candidate.toRealPath()
            if (!candidate.startsWith(workspace) || !candidateRealPath.startsWith(workspaceRealPath) ||
                candidate == privateInput || Files.isSymbolicLink(candidate) ||
                !Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS) || !Files.isReadable(candidate)
            ) {
                return failure(ApkTransformationFailure.INVALID_BACKEND_OUTPUT)
            }

            if (sha256(source) != sourceDigest) {
                return failure(ApkTransformationFailure.SOURCE_CHANGED)
            }

            val report = when (val inspection = archiveInspector.inspect(candidate)) {
                is ApkInspectionResult.Accepted -> inspection.report
                is ApkInspectionResult.Rejected ->
                    return failure(ApkTransformationFailure.INVALID_APK_OUTPUT, inspection.reason.name)
            }

            stagedOutput = Files.createTempFile(destinationParent, ".aurex-output-", ".apk")
            Files.copy(candidate, stagedOutput, StandardCopyOption.REPLACE_EXISTING)

            if (sha256(source) != sourceDigest) {
                return failure(ApkTransformationFailure.SOURCE_CHANGED)
            }

            try {
                Files.move(
                    stagedOutput,
                    destination,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(stagedOutput, destination, StandardCopyOption.REPLACE_EXISTING)
            }
            stagedOutput = null

            return ApkTransformationResult.Success(
                outputApk = destination,
                sha256 = sha256(destination),
                archiveReport = report,
            )
        } catch (error: Exception) {
            return failure(
                ApkTransformationFailure.BACKEND_OR_IO_ERROR,
                error.message?.takeIf(String::isNotBlank) ?: error.javaClass.simpleName,
            )
        } finally {
            stagedOutput?.let { runCatching { Files.deleteIfExists(it) } }
            workspace?.let { directory ->
                runCatching {
                    Files.walk(directory).use { paths ->
                        paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
                    }
                }
            }
        }
    }

    private fun sha256(path: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(path).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun failure(
        reason: ApkTransformationFailure,
        detail: String? = null,
    ) = ApkTransformationResult.Failed(reason, detail)
}

sealed interface ApkTransformationResult {
    data class Success(
        val outputApk: Path,
        val sha256: String,
        val archiveReport: ApkArchiveReport,
    ) : ApkTransformationResult

    data class Failed(
        val reason: ApkTransformationFailure,
        val detail: String? = null,
    ) : ApkTransformationResult
}

enum class ApkTransformationFailure {
    SOURCE_EQUALS_DESTINATION,
    SOURCE_NOT_READABLE,
    SOURCE_READ_FAILED,
    INVALID_DESTINATION,
    DESTINATION_NOT_WRITABLE,
    INVALID_BACKEND_OUTPUT,
    INVALID_APK_OUTPUT,
    SOURCE_CHANGED,
    BACKEND_OR_IO_ERROR,
}
