package com.aurex.app.apk

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import java.io.File

/**
 * Reads APK package metadata using Android's own package parser.
 *
 * The APK is parsed as data only; it is never installed or executed.
 * Call from a background dispatcher because package parsing performs I/O.
 */
class AndroidApkMetadataReader(context: Context) {
    private val packageManager = context.applicationContext.packageManager

    fun read(apkFile: File): ApkMetadataResult {
        if (!apkFile.isFile || !apkFile.canRead()) {
            return ApkMetadataResult.Rejected(ApkMetadataError.NOT_READABLE_FILE)
        }

        return try {
            val packageInfo = parsePackage(apkFile)
                ?: return ApkMetadataResult.Rejected(ApkMetadataError.INVALID_APK)

            val packageName = packageInfo.packageName
                ?: return ApkMetadataResult.Rejected(ApkMetadataError.MISSING_PACKAGE_NAME)
            val versionName = packageInfo.versionName.orEmpty()
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }

            if (versionCode <= 0L || versionName.isBlank()) {
                return ApkMetadataResult.Rejected(ApkMetadataError.MISSING_VERSION)
            }

            ApkMetadataResult.Success(
                ApkMetadata(
                    packageName = packageName,
                    versionName = versionName,
                    versionCode = versionCode,
                    minSdkVersion = packageInfo.applicationInfo?.minSdkVersion,
                    targetSdkVersion = packageInfo.applicationInfo?.targetSdkVersion,
                )
            )
        } catch (_: SecurityException) {
            ApkMetadataResult.Rejected(ApkMetadataError.ACCESS_DENIED)
        } catch (_: RuntimeException) {
            ApkMetadataResult.Rejected(ApkMetadataError.INVALID_APK)
        }
    }

    private fun parsePackage(file: File): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }
    }
}

data class ApkMetadata(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdkVersion: Int?,
    val targetSdkVersion: Int?,
)

sealed interface ApkMetadataResult {
    data class Success(val metadata: ApkMetadata) : ApkMetadataResult
    data class Rejected(val error: ApkMetadataError) : ApkMetadataResult
}

enum class ApkMetadataError {
    NOT_READABLE_FILE,
    INVALID_APK,
    ACCESS_DENIED,
    MISSING_PACKAGE_NAME,
    MISSING_VERSION,
}
