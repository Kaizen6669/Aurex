package com.aurex.patcher.apk

import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ApkArchiveInspectorTest {
    @Test
    fun acceptsArchiveWithManifestAndReportsDexFiles() {
        val apk = createArchive(
            "AndroidManifest.xml" to byteArrayOf(1, 2, 3),
            "classes.dex" to byteArrayOf(4, 5),
            "classes2.dex" to byteArrayOf(6),
            "resources.arsc" to byteArrayOf(7),
        )

        val result = ApkArchiveInspector().inspect(apk)

        val accepted = assertIs<ApkInspectionResult.Accepted>(result)
        assertEquals(listOf("classes.dex", "classes2.dex"), accepted.report.dexFiles)
        assertEquals(true, accepted.report.hasManifest)
        assertEquals(true, accepted.report.hasResourcesTable)
        assertEquals(4, accepted.report.entryCount)
    }

    @Test
    fun rejectsArchiveWithoutManifest() {
        val apk = createArchive("classes.dex" to byteArrayOf(1))

        val result = ApkArchiveInspector().inspect(apk)

        assertEquals(
            ApkInspectionResult.Rejected(ApkRejectionReason.MISSING_MANIFEST),
            result,
        )
    }

    @Test
    fun rejectsUnsafeArchivePaths() {
        val apk = createArchive(
            "AndroidManifest.xml" to byteArrayOf(1),
            "../outside.txt" to byteArrayOf(2),
        )

        assertEquals(
            ApkInspectionResult.Rejected(ApkRejectionReason.UNSAFE_ENTRY_PATH),
            ApkArchiveInspector().inspect(apk),
        )
    }

    @Test
    fun enforcesEntryLimit() {
        val apk = createArchive(
            "AndroidManifest.xml" to byteArrayOf(1),
            "classes.dex" to byteArrayOf(2),
        )

        assertEquals(
            ApkInspectionResult.Rejected(ApkRejectionReason.TOO_MANY_ENTRIES),
            ApkArchiveInspector(maxEntries = 1).inspect(apk),
        )
    }

    @Test
    fun enforcesUncompressedSizeLimit() {
        val apk = createArchive("AndroidManifest.xml" to ByteArray(16))

        assertEquals(
            ApkInspectionResult.Rejected(ApkRejectionReason.ARCHIVE_TOO_LARGE),
            ApkArchiveInspector(maxUncompressedBytes = 8).inspect(apk),
        )
    }

    private fun createArchive(vararg entries: Pair<String, ByteArray>): java.nio.file.Path {
        val path = Files.createTempFile("aurex-apk-inspector-", ".apk")
        ZipOutputStream(Files.newOutputStream(path)).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        path.toFile().deleteOnExit()
        return path
    }
}
