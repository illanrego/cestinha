package br.com.cestinha.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringParityTest {
    private val exempt = setOf("language_separator", "prime_video", "prime_word", "video_word")
    private val literalPercent = setOf("field_goals", "three_points")
    private val placeholder = Regex("%(?:([1-9]\\d*)\\$)?([dsf])")

    @Test fun `Portuguese and English resources have exact typed key and placeholder parity`() {
        val pt = parse(resource("values/strings.xml"))
        val en = parse(resource("values-en/strings.xml"))
        assertEquals(pt.strings.keys, en.strings.keys)
        assertEquals(pt.plurals.keys, en.plurals.keys)
        assertEquals(exempt, pt.nonTranslatable)
        assertEquals(exempt, en.nonTranslatable)
        pt.strings.keys.forEach { key -> assertEquals("placeholder mismatch for $key", signatures(pt.strings.getValue(key)), signatures(en.strings.getValue(key))) }
        pt.plurals.keys.forEach { key ->
            assertEquals("quantity mismatch for $key", pt.plurals.getValue(key).keys, en.plurals.getValue(key).keys)
            pt.plurals.getValue(key).keys.forEach { quantity ->
                assertEquals("placeholder mismatch for $key/$quantity", signatures(pt.plurals.getValue(key).getValue(quantity)), signatures(en.plurals.getValue(key).getValue(quantity)))
            }
        }
        (pt.strings.filterKeys { it !in literalPercent }.values + en.strings.filterKeys { it !in literalPercent }.values + pt.plurals.values.flatMap { it.values } + en.plurals.values.flatMap { it.values }).forEach { value ->
            val stripped = placeholder.replace(value, "").replace("%%", "")
            assertFalse("unsupported percent escape in $value", stripped.contains('%'))
            assertFalse("unsupported backslash escape in $value", Regex("\\\\(?!['\\\\nrtu])").containsMatchIn(value))
        }
        assertTrue(pt.strings.size > 99)
        assertTrue(pt.plurals.size > 4)
    }

    private data class Table(
        val strings: LinkedHashMap<String, String>,
        val plurals: LinkedHashMap<String, LinkedHashMap<String, String>>,
        val nonTranslatable: Set<String>,
    )

    private fun parse(file: File): Table {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        val strings = linkedMapOf<String, String>()
        val plurals = linkedMapOf<String, LinkedHashMap<String, String>>()
        val exemptKeys = linkedSetOf<String>()
        for (index in 0 until root.childNodes.length) {
            val element = root.childNodes.item(index) as? Element ?: continue
            val name = element.getAttribute("name")
            if (element.getAttribute("translatable") == "false") exemptKeys += name
            when (element.tagName) {
                "string" -> check(strings.put(name, element.textContent) == null) { "duplicate string $name" }
                "plurals" -> {
                    val quantities = linkedMapOf<String, String>()
                    for (itemIndex in 0 until element.childNodes.length) {
                        val item = element.childNodes.item(itemIndex) as? Element ?: continue
                        check(quantities.put(item.getAttribute("quantity"), item.textContent) == null) { "duplicate plural $name" }
                    }
                    check(plurals.put(name, quantities) == null) { "duplicate plurals $name" }
                }
            }
        }
        return Table(strings, plurals, exemptKeys)
    }

    private fun signatures(value: String): List<String> = placeholder.findAll(value).map { match ->
        "${match.groupValues[1]}:${match.groupValues[2]}"
    }.sorted().toList()

    private fun resource(relative: String): File {
        val direct = File("src/main/res/$relative")
        return if (direct.isFile) direct else File("app/src/main/res/$relative")
    }
}
