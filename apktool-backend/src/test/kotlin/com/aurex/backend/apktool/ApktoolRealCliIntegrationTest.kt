package com.aurex.backend.apktool

import com.aurex.patcher.apk.ApkArchiveInspector
import com.aurex.patcher.apk.ApkInspectionResult
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue

/**
 * Executes the real Apktool CLI only when CI explicitly supplies all fixture paths.
 * Ordinary unit-test runs skip this integration test safely.
 */
class ApktoolRealCliIntegrationTest {
    @Test
    fun decodesAndRebuildsTheProvidedFixtureWithTheRealApktoolCli() {
        val jarValue = System.getenv("AUREX_APKTOOL_JAR")
        val inputValue = System.getenv("AUREX_APKTOOL_INPUT")
        val evidenceValue = System.getenv("AUREX_APKTOOL_EVIDENCE_DIR")
        assumeTrue(!jarValue.isNullOrBlank() && !inputValue.isNullOrBlank() && !evidenceValue.isNullOrBlank())

        val jar = Path.of(jarValue!!)
        val source = Path.of(inputValue!!).toAbsolutePath().normalize()
        val evidence = Path.of(evidenceValue!!).toAbsolutePath().normalize()
        Files.createDirectories(evidence)

        assertTrue(Files.isRegularFile(jar) && Files.isReadable(jar), "Apktool JAR must be provisioned by the verified CI step.")
        assertTrue(Files.isRegularFile(source) && Files.isReadable(source), "Input fixture must exist and be readable.")

        val sourceHashBefore = sha256(source)
        val workspace = Files.createDirectory(evidence.resolve("workspace"))
        val privateInput = workspace.resolve("input.apk")
        Files.copy(source, privateInput)

        val backend = ApktoolProcessBackend(
            apktoolJar = jar,
            timeout = Duration.ofMinutes(10),
        )
        val rebuilt = backend.transform(privateInput, workspace)

        assertTrue(Files.isRegularFile(rebuilt) && Files.size(rebuilt) > 0L)
        val inspection = ApkArchiveInspector().inspect(rebuilt)
        assertTrue(inspection is ApkInspectionResult.Accepted, "Rebuilt APK must pass Aurex archive validation: $inspection")
        assertEquals(sourceHashBefore, sha256(source), "The original fixture must remain unchanged.")

        Files.copy(rebuilt, evidence.resolve("aurex-backend-rebuilt-unsigned.apk"))
        assertTrue(Files.isRegularFile(workspace.resolve("apktool-decode.log")))
        assertTrue(Files.isRegularFile(workspace.resolve("apktool-build.log")))
        Files.copy(workspace.resolve("apktool-decode.log"), evidence.resolve("apktool-decode.log"))
        Files.copy(workspace.resolve("apktool-build.log"), evidence.resolve("apktool-build.log"))
        Files.copy(
            workspace.resolve("apktool-resource-repair.log"),
            evidence.resolve("apktool-resource-repair.log"),
        )
        Files.writeString(
            evidence.resolve("integration-summary.txt"),
            "Real Apktool CLI integration: PASS\nInput SHA-256: $sourceHashBefore\n" +
                "Output SHA-256: ${sha256(rebuilt)}\nOutput: unsigned rebuilt APK\n" +
                "Resource compatibility repair: applied only to missing attributes reported during decode.\n",
        )
    }

    private fun sha256(path: Path): String {
        val digest = MessageDigest.getInstance("SHA-256")
        Files.newInputStream(path).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
