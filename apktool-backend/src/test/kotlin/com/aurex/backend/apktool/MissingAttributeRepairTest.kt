package com.aurex.backend.apktool

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MissingAttributeRepairTest {
    @Test
    fun restoresOnlyAttributesReportedByApktool() = withDirectory { root ->
        val decoded = Files.createDirectories(root.resolve("decoded/res/values"))
        val decodeLog = Files.writeString(
            root.resolve("decode.log"),
            """
                W: Unexpected style item key: ResEntry{type=ResType{spec=ResTypeSpec{pkg=ResPackage{id=0x7f, name=app.example}, id=0x04, name=attr}, config=[DEFAULT]}, spec=ResEntrySpec{typeSpec=ResTypeSpec{pkg=ResPackage{id=0x7f, name=app.example}, id=0x04, name=attr}, id=0x0b2d, name=morphe_header}, value=ResString{value=}}
                W: Unexpected style item key: ResEntry{type=ResType{spec=ResTypeSpec{pkg=ResPackage{id=0x7f, name=app.example}, id=0x04, name=attr}, config=[DEFAULT]}, spec=ResEntrySpec{typeSpec=ResTypeSpec{pkg=ResPackage{id=0x7f, name=app.example}, id=0x04, name=attr}, id=0x0b2e, name=morphe_header_custom}, value=ResString{value=}}
            """.trimIndent(),
        )
        val repairLog = root.resolve("repair.log")

        MissingAttributeRepair.restoreFromDecodeLog(decoded.parent.parent, decodeLog, repairLog)

        val repaired = Files.readString(decoded.resolve("aurex-compat-missing-attrs.xml"))
        assertTrue(repaired.contains("""name="morphe_header" """))
        assertTrue(repaired.contains("""name="morphe_header_custom" """))
        assertEquals(2, Regex("""<attr name=""").findAll(repaired).count())
        assertTrue(Files.readString(repairLog).contains("Restored 2"))
    }

    @Test
    fun doesNotDuplicateExistingAttributeDeclarations() = withDirectory { root ->
        val values = Files.createDirectories(root.resolve("decoded/res/values"))
        Files.writeString(values.resolve("attrs.xml"), """<resources><attr name="morphe_header" format="reference" /></resources>""")
        val decodeLog = decodeLog(root)

        MissingAttributeRepair.restoreFromDecodeLog(root.resolve("decoded"), decodeLog, root.resolve("repair.log"))

        assertFalse(Files.exists(values.resolve("aurex-compat-missing-attrs.xml")))
        assertTrue(Files.readString(root.resolve("repair.log")).contains("already have declarations"))
    }

    @Test
    fun doesNotDuplicateAttributeDeclaredInsideDeclareStyleable() = withDirectory { root ->
        val values = Files.createDirectories(root.resolve("decoded/res/values"))
        Files.writeString(
            values.resolve("attrs.xml"),
            """<resources><declare-styleable name="MorpheHeader"><attr name="morphe_header" format="reference" /></declare-styleable></resources>""",
        )
        val decodeLog = decodeLog(root)

        MissingAttributeRepair.restoreFromDecodeLog(root.resolve("decoded"), decodeLog, root.resolve("repair.log"))

        assertFalse(Files.exists(values.resolve("aurex-compat-missing-attrs.xml")))
        assertTrue(Files.readString(root.resolve("repair.log")).contains("already have declarations"))
    }

    @Test
    fun doesNotDuplicateIncompleteStyleableAttribute() = withDirectory { root ->
        val values = Files.createDirectories(root.resolve("decoded/res/values"))
        Files.writeString(
            values.resolve("attrs.xml"),
            """<resources><declare-styleable name="MorpheHeader"><attr name="morphe_header" /></declare-styleable></resources>""",
        )
        val decodeLog = decodeLog(root)

        MissingAttributeRepair.restoreFromDecodeLog(root.resolve("decoded"), decodeLog, root.resolve("repair.log"))

        assertFalse(Files.exists(values.resolve("aurex-compat-missing-attrs.xml")))
        assertTrue(Files.readString(root.resolve("repair.log")).contains("already have declarations"))
    }

    @Test
    fun detectsNamespacedAndItemStyleAttributeDeclarations() = withDirectory { root ->
        val values = Files.createDirectories(root.resolve("decoded/res/values"))
        Files.writeString(
            values.resolve("attrs.xml"),
            """<resources xmlns:x="urn:aurex:test"><x:declare-styleable name="MorpheHeader"><x:attr name="morphe_header" /></x:declare-styleable><item type="attr" name="morphe_header_custom" /></resources>""",
        )
        val decodeLog = Files.writeString(
            root.resolve("decode.log"),
            """
                Unexpected style item key: ResEntry{type=ResType{spec=ResTypeSpec{pkg=ResPackage{id=0x7f, name=app.example}, id=0x04, name=attr}, config=[DEFAULT]}, spec=ResEntrySpec{typeSpec=ResTypeSpec{pkg=app.example, id=0x04, name=attr}, id=0x0b2d, name=morphe_header}, value=ResString{value=}}
                Unexpected style item key: ResEntry{type=ResType{spec=ResTypeSpec{pkg=ResPackage{id=0x7f, name=app.example}, id=0x04, name=attr}, config=[DEFAULT]}, spec=ResEntrySpec{typeSpec=ResTypeSpec{pkg=app.example, id=0x04, name=attr}, id=0x0b2e, name=morphe_header_custom}, value=ResString{value=}}
            """.trimIndent(),
        )

        MissingAttributeRepair.restoreFromDecodeLog(root.resolve("decoded"), decodeLog, root.resolve("repair.log"))

        assertFalse(Files.exists(values.resolve("aurex-compat-missing-attrs.xml")))
        assertTrue(Files.readString(root.resolve("repair.log")).contains("already have declarations"))
    }

    private fun decodeLog(root: java.nio.file.Path) = Files.writeString(
        root.resolve("decode.log"),
        """Unexpected style item key: ResEntry{type=ResType{spec=ResTypeSpec{pkg=ResPackage{id=0x7f, name=app.example}, id=0x04, name=attr}, config=[DEFAULT]}, spec=ResEntrySpec{typeSpec=ResTypeSpec{pkg=ResPackage{id=0x7f, name=app.example}, id=0x04, name=attr}, id=0x0b2d, name=morphe_header}, value=ResString{value=}}""",
    )

    private inline fun withDirectory(block: (java.nio.file.Path) -> Unit) {
        val root = Files.createTempDirectory("aurex-missing-attribute-test")
        try {
            block(root)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
