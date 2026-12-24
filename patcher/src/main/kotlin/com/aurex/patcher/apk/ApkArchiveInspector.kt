package com.aurex.patcher.apk

import java.nio.file.Files
import java.nio.file.Path
import java.util.Enumeration
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Performs bounded, read-only structural inspection of an APK archive.
 *
 * This class never extracts or executes archive contents. Binary Android
 * manifest parsing and package/version compatibility checks are separate stages.
 */
class ApkArchiveInspector(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val maxUncompressedBytes: Long = DEFAULT_MAX_UNCOMPRESSED_BYTES,
) {
    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
        require(maxUncompressedBytes > 0) { "maxUncompressedBytes must be positive" }
    }

    fun inspect(apkPath: Path): ApkInspectionResult {
        if (!Files.isRegularFile(apkPath) || !Files.isReadable(apkPath)) {
            return ApkInspectionResult.Rejected(ApkRejectionReason.NOT_READABLE_FILE)
        }

        return try {
            ZipFile(apkPath.toFile()).use { zip ->
                inspectEntries(zip.entries())
            }
        } catch (_: java.util.zip.ZipException) {
            ApkInspectionResult.Rejected(ApkRejectionReason.INVALID_ARCHIVE)
        } catch (_: SecurityException) {
            ApkInspectionResult.Rejected(ApkRejectionReason.NOT_READABLE_FILE)
        } catch (_: java.io.IOException) {
            ApkInspectionResult.Rejected(ApkRejectionReason.IO_ERROR)
        }
    }

    private fun inspectEntries(entries: Enumeration<out ZipEntry>): ApkInspectionResult {
        val seen = HashSet<String>()
        var count = 0
        var uncompressedBytes = 0L
        var hasManifest = false
        var hasResources = false
        val dexFiles = mutableListOf<String>()

        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            count++
            if (count > maxEntries) {
                return ApkInspectionResult.Rejected(ApkRejectionReason.TOO_MANY_ENTRIES)
            }

            val name = entry.name
            if (!isSafeEntryName(name)) {
                return ApkInspectionResult.Rejected(ApkRejectionReason.UNSAFE_ENTRY_PATH)
            }
            if (!seen.add(name)) {
                return ApkInspectionResult.Rejected(ApkRejectionReason.DUPLICATE_ENTRY)
            }

            if (entry.size < 0L) {
                return ApkInspectionResult.Rejected(ApkRejectionReason.UNKNOWN_ENTRY_SIZE)
            }
            if (entry.size > maxUncompressedBytes - uncompressedBytes) {
                return ApkInspectionResult.Rejected(ApkRejectionReason.ARCHIVE_TOO_LARGE)
            }
            uncompressedBytes += entry.size

            if (!entry.isDirectory) {
                when {
                    name == "AndroidManifest.xml" -> hasManifest = true
                    name == "resources.arsc" -> hasResources = true
                    DEX_ENTRY.matches(name) -> dexFiles += name
                }
            }
        }

        if (!hasManifest) {
            return ApkInspectionResult.Rejected(ApkRejectionReason.MISSING_MANIFEST)
        }

        return ApkInspectionResult.Accepted(
            ApkArchiveReport(
                entryCount = count,
                uncompressedBytes = uncompressedBytes,
                dexFiles = dexFiles.sorted(),
                hasManifest = hasManifest,
                hasResourcesTable = hasResources,
            )
        )
    }

    private fun isSafeEntryName(name: String): Boolean {
        if (name.isBlank() || name.startsWith('/') || '\\' in name || '\u0000' in name) {
            return false
        }
        if (Regex("^[A-Za-z]:").containsMatchIn(name)) return false
        return name.split('/').none { it == ".." || it == "." }
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 100_000
        const val DEFAULT_MAX_UNCOMPRESSED_BYTES = 1_500_000_000L
        private val DEX_ENTRY = Regex("classes(?:[2-9]|[1-9][0-9]+)?\\.dex")
    }
}

data class ApkArchiveReport(
    val entryCount: Int,
    val uncompressedBytes: Long,
    val dexFiles: List<String>,
    val hasManifest: Boolean,
    val hasResourcesTable: Boolean,
)

sealed interface ApkInspectionResult {
    data class Accepted(val report: ApkArchiveReport) : ApkInspectionResult
    data class Rejected(val reason: ApkRejectionReason) : ApkInspectionResult
}

enum class ApkRejectionReason {
    NOT_READABLE_FILE,
    INVALID_ARCHIVE,
    IO_ERROR,
    TOO_MANY_ENTRIES,
    UNSAFE_ENTRY_PATH,
    DUPLICATE_ENTRY,
    UNKNOWN_ENTRY_SIZE,
    ARCHIVE_TOO_LARGE,
    MISSING_MANIFEST,
}
