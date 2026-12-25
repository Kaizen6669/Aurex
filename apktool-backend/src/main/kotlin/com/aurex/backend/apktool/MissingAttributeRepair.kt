package com.aurex.backend.apktool

import java.io.InputStream
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Restores declarations for package-local attributes that Apktool reports as
 * "Unexpected style item key" while decoding optimized APK resource tables.
 *
 * Only explicitly reported attributes are restored. The source APK is never changed.
 */
internal object MissingAttributeRepair {
    private val decodedAttribute = Regex(
        """Unexpected style item key: .*?name=attr\\}, id=0x[0-9a-fA-F]+, name=([A-Za-z_][A-Za-z0-9_.-]*)\\}"""
    )

    fun restoreFromDecodeLog(decodedDirectory: Path, decodeLog: Path, repairLog: Path) {
        val valuesDirectory = decodedDirectory.resolve("res/values")
        if (!Files.isDirectory(valuesDirectory) || Files.isSymbolicLink(valuesDirectory)) {
            writeLog(repairLog, "Skipped resource repair: decoded res/values directory is missing or unsafe.\n")
            return
        }
        if (!Files.isRegularFile(decodeLog) || !Files.isReadable(decodeLog)) {
            writeLog(repairLog, "Skipped resource repair: Apktool decode log is missing or unreadable.\n")
            return
        }

        val log = readUtf8Lenient(decodeLog)
        val missing = decodedAttribute.findAll(log).map { it.groupValues[1] }.toSortedSet()
        if (missing.isEmpty()) {
            writeLog(repairLog, "No missing custom attribute declarations detected.\n")
            return
        }

        val declared = mutableSetOf<String>()
        Files.walk(valuesDirectory).use { paths ->
            paths.filter { Files.isRegularFile(it) && !Files.isSymbolicLink(it) }
                .filter { it.fileName.toString().endsWith(".xml") }
                .forEach { file -> declared += readTopLevelAttributes(file) }
        }

        val additions = missing - declared
        if (additions.isEmpty()) {
            writeLog(repairLog, "All detected attributes already have top-level declarations.\n")
            return
        }

        val target = valuesDirectory.resolve("aurex-compat-missing-attrs.xml")
        check(!Files.exists(target) || !Files.isSymbolicLink(target)) {
            "Compatibility attribute file already exists as an unsafe path."
        }
        val declarations = additions.joinToString("\\n") { name ->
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
        writeLog(
            repairLog,
            "Restored ${additions.size} package-local custom attribute declaration(s):\n" +
                additions.joinToString("\n") { "- $it" } + "\n",
        )
    }

    private fun readTopLevelAttributes(xmlFile: Path): Set<String> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        }
        val builder = factory.newDocumentBuilder()
        val document = Files.newInputStream(xmlFile).use { input ->
            builder.parse(LenientInputStream(input))
        }
        val root = document.documentElement ?: return emptySet()
        if (root.tagName != "resources") return emptySet()
        return buildSet {
            for (index in 0 until root.childNodes.length) {
                val node = root.childNodes.item(index)
                if (node is Element && node.tagName == "attr") {
                    node.getAttribute("name").takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }
    }

    private fun readUtf8Lenient(path: Path): String =
        StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPLACE)
            .onUnmappableCharacter(CodingErrorAction.REPLACE)
            .decode(java.nio.ByteBuffer.wrap(Files.readAllBytes(path)))
            .toString()

    private fun writeLog(path: Path, content: String) {
        Files.writeString(path, content)
    }

    private class LenientInputStream(input: InputStream) : java.io.FilterInputStream(input)
}
