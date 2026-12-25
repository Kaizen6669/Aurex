package com.aurex.backend.apktool

import java.io.StringReader
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

/**
 * Restores declarations for package-local attributes that Apktool reports as
 * "Unexpected style item key" while decoding optimized APK resource tables.
 *
 * Only explicitly reported attributes absent from all decoded XML declarations are
 * restored. An attr nested in declare-styleable is still a real resource declaration,
 * even when it has no format/enum/flag metadata; adding a second top-level attr would
 * create an AAPT2 duplicate-resource error.
 */
internal object MissingAttributeRepair {
    private val decodedAttribute = Regex(
        """Unexpected style item key: .*?name=attr\}, id=0x[0-9a-fA-F]+, name=([A-Za-z_][A-Za-z0-9_.-]*)\}"""
    )

    fun restoreFromDecodeLog(decodedDirectory: Path, decodeLog: Path, repairLog: Path) {
        val valuesDirectory = decodedDirectory.resolve("res/values")
        check(!Files.isSymbolicLink(valuesDirectory)) {
            "Decoded res/values directory must not be a symbolic link."
        }
        if (!Files.isDirectory(valuesDirectory)) {
            writeLog(repairLog, "Skipped resource repair: decoded res/values directory is missing.\n")
            return
        }
        if (!Files.isRegularFile(decodeLog) || !Files.isReadable(decodeLog)) {
            writeLog(repairLog, "Skipped resource repair: Apktool decode log is missing or unreadable.\n")
            return
        }

        val missing = decodedAttribute.findAll(readUtf8Lenient(decodeLog))
            .map { it.groupValues[1] }
            .toSortedSet()
        if (missing.isEmpty()) {
            writeLog(repairLog, "No missing custom attribute declarations detected.\n")
            return
        }

        val declared = mutableSetOf<String>()
        Files.walk(valuesDirectory).use { paths ->
            paths.filter { Files.isRegularFile(it) && !Files.isSymbolicLink(it) }
                .filter { it.fileName.toString().endsWith(".xml") }
                .forEach { file -> declared += readDeclaredAttributes(file) }
        }

        val additions = missing - declared
        if (additions.isEmpty()) {
            writeLog(repairLog, "All detected attributes already have declarations.\n")
            return
        }

        val target = valuesDirectory.resolve("aurex-compat-missing-attrs.xml")
        check(!Files.isSymbolicLink(target)) {
            "Compatibility attribute file must not be a symbolic link."
        }
        val declarations = additions.joinToString("\n") { name ->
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

    private fun readDeclaredAttributes(xmlFile: Path): Set<String> {
        val factory = DocumentBuilderFactory.newInstance().apply {\n            isNamespaceAware = true
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        }
        val document = factory.newDocumentBuilder().parse(
            InputSource(StringReader(readUtf8Lenient(xmlFile))),
        )
        val root = document.documentElement ?: return emptySet()
        return buildSet {
            // Apktool can emit declarations beneath styleables and can preserve XML
            // namespace prefixes. Scan every element by local tag name instead of
            // relying on getElementsByTagName("attr"), which misses prefixed nodes.
            val elements = root.getElementsByTagName("*")
            for (index in 0 until elements.length) {
                val element = elements.item(index) as? Element ?: continue
                val tagName = (element.localName ?: element.tagName).substringAfterLast(':')
                val isAttributeDeclaration = tagName == "attr" ||
                    (tagName == "item" && element.getAttribute("type") == "attr")
                if (!isAttributeDeclaration) continue
                val name = element.getAttribute("name").takeIf { it.isNotBlank() } ?: continue
                // Any existing declaration reserves the resource name. Do not create a
                // duplicate top-level resource merely because styleable metadata is sparse.
                add(name)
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
}
