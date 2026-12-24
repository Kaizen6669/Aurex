package com.aurex.patcher.compat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class YoutubeCompatibilityPolicyTest {
    private val knownBuild = SupportedYoutubeBuild(
        versionName = "20.47.62",
        versionCode = 1543210987L,
    )

    @Test
    fun acceptsOnlyAnExplicitlySupportedYoutubeBuild() {
        val policy = YoutubeCompatibilityPolicy(setOf(knownBuild))

        val result = policy.evaluate(
            ApkPackageMetadata(
                packageName = YoutubeCompatibilityPolicy.YOUTUBE_PACKAGE,
                versionName = knownBuild.versionName,
                versionCode = knownBuild.versionCode,
            )
        )

        assertEquals(CompatibilityResult.Supported(knownBuild), result)
    }

    @Test
    fun rejectsAnUnlistedYoutubeVersion() {
        val policy = YoutubeCompatibilityPolicy(setOf(knownBuild))

        val result = policy.evaluate(
            ApkPackageMetadata(
                packageName = YoutubeCompatibilityPolicy.YOUTUBE_PACKAGE,
                versionName = "20.48.00",
                versionCode = 1543210999L,
            )
        )

        assertEquals(
            CompatibilityResult.Rejected(CompatibilityRejection.UNSUPPORTED_VERSION),
            result,
        )
    }

    @Test
    fun rejectsOtherPackages() {
        val result = YoutubeCompatibilityPolicy(setOf(knownBuild)).evaluate(
            ApkPackageMetadata(
                packageName = "com.example.fakeyoutube",
                versionName = knownBuild.versionName,
                versionCode = knownBuild.versionCode,
            )
        )

        assertEquals(
            CompatibilityResult.Rejected(CompatibilityRejection.WRONG_PACKAGE),
            result,
        )
    }


    @Test
    fun rejectsMorphePackageEvenWhenVersionMatches() {
        val result = YoutubeCompatibilityPolicy(setOf(knownBuild)).evaluate(
            ApkPackageMetadata(
                packageName = "app.morphe.android.youtube",
                versionName = knownBuild.versionName,
                versionCode = knownBuild.versionCode,
            )
        )

        assertEquals(
            CompatibilityResult.Rejected(CompatibilityRejection.WRONG_PACKAGE),
            result,
        )
    }

    @Test
    fun rejectsMissingVersionMetadata() {
        val result = YoutubeCompatibilityPolicy(setOf(knownBuild)).evaluate(
            ApkPackageMetadata(
                packageName = YoutubeCompatibilityPolicy.YOUTUBE_PACKAGE,
                versionName = "",
                versionCode = 0L,
            )
        )

        assertIs<CompatibilityResult.Rejected>(result)
        assertEquals(CompatibilityRejection.INVALID_VERSION_METADATA, result.reason)
    }

    @Test
    fun emptyAllowlistFailsClosed() {
        val result = YoutubeCompatibilityPolicy().evaluate(
            ApkPackageMetadata(
                packageName = YoutubeCompatibilityPolicy.YOUTUBE_PACKAGE,
                versionName = knownBuild.versionName,
                versionCode = knownBuild.versionCode,
            )
        )

        assertEquals(
            CompatibilityResult.Rejected(CompatibilityRejection.UNSUPPORTED_VERSION),
            result,
        )
    }
}
