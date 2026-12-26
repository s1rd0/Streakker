package pl.streakker.app

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class TranslationsTest {
    private val format = Regex("""%\d+\$[ds]""")

    private fun catalog(folder: String): Map<String, List<String>> {
        val file = File("src/main/res/$folder/strings.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.documentElement.childNodes
        val entries = mutableMapOf<String, List<String>>()
        for (index in 0 until nodes.length) {
            val node = nodes.item(index) as? Element ?: continue
            val key = "${node.tagName}/${node.getAttribute("name")}"
            assertTrue(key, node.textContent.isNotBlank())
            val placeholders = format.findAll(node.textContent).map { it.value }.toSortedSet().toList()
            assertNull("Duplicate $key", entries.put(key, placeholders))
            if (node.tagName == "string-array") {
                assertEquals(7, node.getElementsByTagName("item").length)
            }
        }
        return entries
    }

    @Test fun englishAndPolishHaveTheSameKeysAndFormattingArguments() {
        val english = catalog("values")
        assertTrue(english.containsKey("plurals/streak_label"))
        assertEquals(english, catalog("values-pl"))
    }
}
