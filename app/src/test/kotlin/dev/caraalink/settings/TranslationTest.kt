package dev.caraalink.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every English string needs a Bahasa Indonesia one, with the same %1$s / %1$d placeholders. */
class TranslationTest {

    private fun strings(folder: String): Map<String, String> {
        val file = listOf("src/main/res/$folder/strings.xml", "app/src/main/res/$folder/strings.xml").map(::File).first { it.exists() }
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it) as org.w3c.dom.Element }
            .filter { it.getAttribute("translatable") != "false" }
            .associate { it.getAttribute("name") to it.textContent }
    }

    private fun placeholders(s: String) = Regex("%\\d+\\$[sd]").findAll(s).map { it.value }.sorted().toList()

    @Test
    fun indonesianHasEveryStringWithTheSamePlaceholders() {
        val en = strings("values")
        val id = strings("values-in")
        val missing = en.keys - id.keys
        assertTrue("Missing in values-in/strings.xml: $missing", missing.isEmpty())
        val extra = id.keys - en.keys
        assertTrue("Only in values-in/strings.xml (remove or add to English): $extra", extra.isEmpty())
        en.forEach { (name, text) -> assertEquals("Placeholders differ in $name", placeholders(text), placeholders(id.getValue(name))) }
        en.forEach { (name, text) -> assertEquals("**bold** marks differ in $name", text.split("**").size, id.getValue(name).split("**").size) }
    }

    @Test
    fun languageTagsMapToTheRightChoice() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags(""))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTags("en-US"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTags("in"))
        assertEquals(AppLanguage.INDONESIAN, AppLanguage.fromTags("id-ID"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTags("fr"))
    }
}
