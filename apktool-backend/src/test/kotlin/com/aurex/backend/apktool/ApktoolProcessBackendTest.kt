package com.aurex.backend.apktool

import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ApktoolProcessBackendTest {
    @Test
    fun runsDecodeThenBuildAndReturnsWorkspaceOutput() = withDirectory { root ->
        val jar = Files.writeString(root.resolve("apktool.jar"), "test jar")
        val input = Files.writeString(root.resolve("input.apk"), "fixture")
        val commands = mutableListOf<List<String>>()
        val runner = ApktoolCommandRunner { command, _, logFile, _ ->
            commands += command
            if (command.contains("b")) {
                createApk(Path.of(command[command.indexOf("-o") + 1]))
            } else {
                val decoded = Path.of(command[command.indexOf("-o") + 1])
                Files.createDirectories(decoded.resolve("res/values"))
                Files.writeString(logFile, "")
            }
        }
        val backend = ApktoolProcessBackend(jar, timeout = Duration.ofSeconds(5), commandRunner = runner)

        val output = backend.transform(input, root)

        assertEquals("apktool-rebuilt-unsigned.apk", output.fileName.toString())
        assertTrue(Files.isRegularFile(output))
        assertTrue(Files.isRegularFile(root.resolve("apktool-resource-repair.log")))
        assertEquals(2, commands.size)
        assertTrue(commands[0].contains("d"))
        assertTrue(commands[1].contains("b"))
        assertTrue(commands.all { it.first() == "java" })
    }

    @Test
    fun rejectsInputOutsidePrivateWorkspace() = withDirectory { root ->
        val jar = Files.writeString(root.resolve("apktool.jar"), "test jar")
        val outside = Files.writeString(root.resolveSibling("outside-${System.nanoTime()}.apk"), "fixture")
        val workspace = Files.createDirectory(root.resolve("workspace"))
        val backend = ApktoolProcessBackend(jar, commandRunner = ApktoolCommandRunner { _, _, _, _ ->
            error("runner must not be called")
        })

        try {
            assertFailsWith<IllegalArgumentException> { backend.transform(outside, workspace) }
        } finally {
            Files.deleteIfExists(outside)
        }
    }

    @Test
    fun rejectsMissingApktoolJar() = withDirectory { root ->
        val input = Files.writeString(root.resolve("input.apk"), "fixture")
        val backend = ApktoolProcessBackend(root.resolve("missing.jar"))

        assertFailsWith<IllegalArgumentException> { backend.transform(input, root) }
    }

    private fun createApk(path: Path) {
        ZipOutputStream(Files.newOutputStream(path)).use { zip ->
            zip.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zip.write(byteArrayOf(1, 2, 3))
            zip.closeEntry()
        }
    }

    private inline fun withDirectory(block: (Path) -> Unit) {
        val root = Files.createTempDirectory("aurex-apktool-backend-test")
        try {
            block(root)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
