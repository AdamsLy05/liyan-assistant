package com.myai.afterimage.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocalizationCoverageTest {

    @Test
    fun `zh and en string keys and placeholders stay aligned`() {
        val zh = readStrings(File("src/main/res/values/strings.xml"))
        val en = readStrings(File("src/main/res/values-en/strings.xml"))

        assertEquals("中英资源键必须一致", zh.keys, en.keys)
        zh.forEach { (key, value) ->
            assertEquals("占位符不一致：$key", placeholders(value), placeholders(en.getValue(key)))
        }
        assertTrue("资源文件不应为空", zh.size > 400)
    }

    @Test
    fun `new UI text does not bypass string resources`() {
        val offenders = File("src/main/java/com/myai/afterimage")
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines().asSequence().mapIndexedNotNull { index, line ->
                    val trimmed = line.trimStart()
                    if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) {
                        null
                    } else if (HARD_CODED_TEXT.containsMatchIn(line)) {
                        "${file.path}:${index + 1}: ${line.trim()}"
                    } else null
                }
            }
            .toList()

        assertTrue("界面文字必须走 stringResource：\n${offenders.joinToString("\n")}", offenders.isEmpty())
    }

    private fun readStrings(file: File): Map<String, String> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        return buildMap {
            for (index in 0 until nodes.length) {
                val element = nodes.item(index) as Element
                put(element.getAttribute("name"), element.textContent)
            }
        }
    }

    private fun placeholders(value: String): Set<String> =
        Regex("""%(\d+)\$[a-zA-Z]""").findAll(value).map { it.value }.toSet()

    private companion object {
        val HARD_CODED_TEXT = Regex("""Text\(\s*"[^"\r\n]*[\u4E00-\u9FFF]""")
    }
}
