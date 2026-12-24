package com.aurex.patcher.pipeline

import com.aurex.patcher.apk.ApkArchiveInspector
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ApkTransformationPipelineTest {
    @Test
    fun writesValidatedOutputAndPreservesOriginal() = withDirectory { root ->
        val source = createApk(root.resolve("source.apk"))
        val originalBytes = Files.readAllBytes(source)
        val destination = root.resolve("out/result.apk")
        val pipeline = ApkTransformationPipeline(ApkTransformationBackend { _, workspace ->
            createApk(workspace.resolve("rebuilt.apk"), "patched-manifest")
        })

        val result = pipeline.transform(source, destination)

        val success = assertIs<ApkTransformationResult.Success>(result)
        assertTrue(Files.exists(success.outputApk))
        assertNotEquals(success.sha256, "")
        assertEquals(originalBytes.toList(), Files.readAllBytes(source).toList())
        assertEquals(1, success.archiveReport.entryCount)
    }

    @Test
    fun rejectsInvalidOutputWithoutReplacingExistingDestination() = withDirectory { root ->
        val source = createApk(root.resolve("source.apk"))
        val destination = root.resolve("result.apk")
        Files.writeString(destination, "keep-me")
        val pipeline = ApkTransformationPipeline(ApkTransformationBackend { _, workspace ->
            val invalid = workspace.resolve("broken.apk")
            Files.writeString(invalid, "not an apk")
            invalid
        })

        val result = pipeline.transform(source, destination)

        assertEquals(
            ApkTransformationFailure.INVALID_APK_OUTPUT,
            assertIs<ApkTransformationResult.Failed>(result).reason,
        )
        assertEquals("keep-me", Files.readString(destination))
    }

    @Test
    fun rejectsBackendOutputOutsidePrivateWorkspace() = withDirectory { root ->
        val source = createApk(root.resolve("source.apk"))
        val outside = createApk(root.resolve("outside.apk"))
        val pipeline = ApkTransformationPipeline(ApkTransformationBackend { _, _ -> outside })

        val result = pipeline.transform(source, root.resolve("result.apk"))

        assertEquals(
            ApkTransformationFailure.INVALID_BACKEND_OUTPUT,
            assertIs<ApkTransformationResult.Failed>(result).reason,
        )
    }

    @Test
    fun rejectsSourceAsDestination() = withDirectory { root ->
        val source = createApk(root.resolve("source.apk"))
        val pipeline = ApkTransformationPipeline(ApkTransformationBackend { input, _ -> input })

        val result = pipeline.transform(source, source)

        assertEquals(
            ApkTransformationFailure.SOURCE_EQUALS_DESTINATION,
            assertIs<ApkTransformationResult.Failed>(result).reason,
        )
    }

    @Test
    fun reportsBackendFailureAndKeepsOriginal() = withDirectory { root ->
        val source = createApk(root.resolve("source.apk"))
        val originalHash = Files.readAllBytes(source).contentHashCode()
        val pipeline = ApkTransformationPipeline(ApkTransformationBackend { _, _ ->
            error("decoder failed")
        })

        val result = pipeline.transform(source, root.resolve("result.apk"))

        assertEquals(
            ApkTransformationFailure.BACKEND_OR_IO_ERROR,
            assertIs<ApkTransformationResult.Failed>(result).reason,
        )
        assertEquals(originalHash, Files.readAllBytes(source).contentHashCode())
    }

    private fun createApk(path: Path, manifest: String = "manifest"): Path {
        Files.createDirectories(path.parent)
        ZipOutputStream(Files.newOutputStream(path)).use { zip ->
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zip.write(manifest.toByteArray())
            zip.closeEntry()
        }
        return path
    }

    private inline fun withDirectory(block: (Path) -> Unit) {
        val root = Files.createTempDirectory("aurex-pipeline-test")
        try {
            block(root)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
