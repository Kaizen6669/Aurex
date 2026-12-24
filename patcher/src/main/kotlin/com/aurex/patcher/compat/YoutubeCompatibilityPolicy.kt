package com.aurex.patcher.compat

/**
 * Exact-match compatibility gate for YouTube APK inputs.
 *
 * Supported builds are intentionally explicit. An empty allowlist means
 * every version is rejected until a patch set has been tested against it.
 */
class YoutubeCompatibilityPolicy(
    supportedBuilds: Set<SupportedYoutubeBuild> = emptySet(),
) {
    private val supportedBuilds = supportedBuilds.toSet()

    fun evaluate(metadata: ApkPackageMetadata): CompatibilityResult {
        if (metadata.packageName != YOUTUBE_PACKAGE) {
            return CompatibilityResult.Rejected(CompatibilityRejection.WRONG_PACKAGE)
        }

        if (metadata.versionName.isBlank() || metadata.versionCode <= 0L) {
            return CompatibilityResult.Rejected(CompatibilityRejection.INVALID_VERSION_METADATA)
        }

        val build = SupportedYoutubeBuild(
            versionName = metadata.versionName,
            versionCode = metadata.versionCode,
        )

        return if (build in supportedBuilds) {
            CompatibilityResult.Supported(build)
        } else {
            CompatibilityResult.Rejected(CompatibilityRejection.UNSUPPORTED_VERSION)
        }
    }

    companion object {
        const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    }
}

data class ApkPackageMetadata(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
)

data class SupportedYoutubeBuild(
    val versionName: String,
    val versionCode: Long,
)

sealed interface CompatibilityResult {
    data class Supported(val build: SupportedYoutubeBuild) : CompatibilityResult
    data class Rejected(val reason: CompatibilityRejection) : CompatibilityResult
}

enum class CompatibilityRejection {
    WRONG_PACKAGE,
    INVALID_VERSION_METADATA,
    UNSUPPORTED_VERSION,
}
