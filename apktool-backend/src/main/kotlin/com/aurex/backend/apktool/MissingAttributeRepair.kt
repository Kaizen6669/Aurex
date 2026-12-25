package com.aurex.backend.apktool

import java.nio.file.Files
import java.nio.file.Path

/**
 * Restores declarations for package-local attributes that Apktool reports as
 * "Unexpected style item key" while decoding optimized APK resource tables.
 *
 * Only names explicitly reported by Apktool as missing attribute-table entries
 * are restored. The decoded workspace is changed; the source APK is never touched.
 */
internal object MissingAttributeRepair {
    private val decodedAttribute = Regex(
        """Unexpected style item key: .*?name=attr\}, id=0x[0-9a-fA-F]+, name=([A-Za-z_][A-Za-z0-9_]*)\}"""
    )
    private val existingAttribute = Regex(
        """<attr\s+[^>]*name\s*=\s*["']([A-Za-z_][A-Za-z0-9_]*)["']"""
    )

    fun restoreFromDecodeLog(decodedDirectory: Path, decodeLog: Path, repairLog: Path) {
        val valuesDirectory = decodedDirectory.resolve("res/values")
        require(Files.isDirectory(valuesDirectory) && !Files.isSymbolicLink(valuesDirectory)) {
            "Decoded resource values directory is missing or unsafe."
        }
        require(Files.isRegularFile(decodeLog) && Files.isReadable(decodeLog)) {
            "Apktool decode log is missing or unreadable."
        }

        val log = Files.readString(decodeLog)
        val missing = decodedAttribute.findAll(log)
            .map { it.groupValues[1] }
            .toSortedSet()
        if (missing.isEmpty()) {
            Files.writeString(repairLog, "No missing custom attribute declarations detected.\n")
            return
        }

        val declared = Files.walk(valuesDirectory).use { paths ->
            paths.filter { Files.isRegularFile(it) && !Files.isSymbolicLink(it) }
                .filter { it.fileName.toString().endsWith(".xml") }
                .flatMap { file ->
                    existingAttribute.findAll(Files.readString(file))
                        .map { it.groupValues[1] }
                        .iterator()
                }
                .toList()
                .toSet()
        }
        val additions = missing - declared
        if (additions.isEmpty()) {
            Files.writeString(repairLog, "All detected attributes already have declarations.\n")
            return
        }

        val target = valuesDirectory.resolve("aurex-compat-missing-attrs.xml")
        check(!Files.exists(target) || !Files.isSymbolicLink(target)) {
            "Compatibility attribute file already exists as an unsafe path."
        }
        val declarations = additions.joinToString("\n") { name ->
            // These attributes are used as opaque style keys. The union keeps
            // AAPT2 permissive without guessing one narrower value type.
            """    <attr name="$name" format="reference|string|integer|boolean|color|float|dimension|fraction" />"""
        }
        Files.writeString(
            target,
            """<?xml version="1.0" encoding="utf-8"?>
<resources>
$declarations
</resources>
""",
        )
        Files.writeString(
            repairLog,
            "Restored ${additions.size} package-local custom attribute declaration(s):\n" +
                additions.joinToString("\n") { "- $it" } + "\n",
        )
    }
}
