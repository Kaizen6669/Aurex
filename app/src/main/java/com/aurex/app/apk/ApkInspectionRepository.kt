package com.aurex.app.apk

import android.content.Context
import android.net.Uri
import com.aurex.patcher.apk.ApkArchiveInspector
import com.aurex.patcher.apk.ApkInspectionResult
import com.aurex.patcher.compat.ApkPackageMetadata
import com.aurex.patcher.compat.CompatibilityResult
import com.aurex.patcher.compat.YoutubeCompatibilityPolicy
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Copies a user-selected APK into private cache, then performs bounded,
 * read-only archive and package metadata inspection.
 */
class ApkInspectionRepository(context: Context) {
    private val appContext = context.applicationContext
    private val metadataReader = AndroidApkMetadataReader(appContext)
    private val archiveInspector = ApkArchiveInspector()
    private val compatibilityPolicy = YoutubeCompatibilityPolicy()

    suspend fun inspect(uri: Uri): ApkSelectionResult = withContext(Dispatchers.IO) {
        val cachedApk = try {
            copyToCache(uri)
        } catch (error: Exception) {
            return@withContext ApkSelectionResult.Failed(
                error.message?.takeIf(String::isNotBlank) ?: "Unable to read the selected file."
            )
        }

        try {
            when (val archive = archiveInspector.inspect(cachedApk.toPath())) {
                is ApkInspectionResult.Rejected -> {
                    ApkSelectionResult.Failed("APK archive rejected: ${archive.reason.name.lowercase().replace('_', ' ')}.")
                }
                is ApkInspectionResult.Accepted -> {
                    when (val metadata = metadataReader.read(cachedApk)) {
                        is ApkMetadataResult.Rejected -> {
                            ApkSelectionResult.Failed("Android could not read APK metadata: ${metadata.error.name.lowercase().replace('_', ' ')}.")
                        }
                        is ApkMetadataResult.Success -> {
                            val packageMetadata = ApkPackageMetadata(
                                packageName = metadata.metadata.packageName,
                                versionName = metadata.metadata.versionName,
                                versionCode = metadata.metadata.versionCode,
                            )
                            ApkSelectionResult.Inspected(
                                metadata = metadata.metadata,
                                archiveEntryCount = archive.report.entryCount,
                                compatibility = compatibilityPolicy.evaluate(packageMetadata),
                            )
                        }
                    }
                }
            }
        } finally {
            cachedApk.delete()
        }
    }

    private fun copyToCache(uri: Uri): File {
        val target = File.createTempFile("aurex-apk-", ".apk", appContext.cacheDir)
        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("The selected document could not be opened.")

            input.use { source ->
                target.outputStream().buffered().use { destination ->
                    val buffer = ByteArray(COPY_BUFFER_SIZE)
                    var totalBytes = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        totalBytes += count
                        if (totalBytes > MAX_APK_BYTES) {
                            throw IOException("APK exceeds the 1 GB inspection limit.")
                        }
                        destination.write(buffer, 0, count)
                    }
                }
            }

            if (target.length() == 0L) {
                throw IOException("The selected file is empty.")
            }
            return target
        } catch (error: Exception) {
            target.delete()
            throw error
        }
    }

    private companion object {
        const val COPY_BUFFER_SIZE = 64 * 1024
        const val MAX_APK_BYTES = 1_000_000_000L
    }
}

sealed interface ApkSelectionResult {
    data class Inspected(
        val metadata: ApkMetadata,
        val archiveEntryCount: Int,
        val compatibility: CompatibilityResult,
    ) : ApkSelectionResult

    data class Failed(val message: String) : ApkSelectionResult
}
