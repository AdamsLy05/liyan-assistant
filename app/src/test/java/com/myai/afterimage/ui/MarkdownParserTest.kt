package com.myai.afterimage.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {
    @Test
    fun `parser separates headings lists quotes code and tables`() {
        val blocks = parseMarkdown(
            """
            # 标题
            - 一项
            - 二项
            > 引用
            ```kotlin
            val x = 1
            ```
            | A | B |
            |---|---|
            | 1 | 2 |
            """.trimIndent()
        )
        assertTrue(blocks.any { it is MarkdownBlock.Heading })
        assertTrue(blocks.any { it is MarkdownBlock.Bullet })
        assertTrue(blocks.any { it is MarkdownBlock.Quote })
        assertTrue(blocks.any { it is MarkdownBlock.Code })
        assertTrue(blocks.any { it is MarkdownBlock.Table })
    }

    @Test
    fun `unclosed inline markers remain readable`() {
        val blocks = parseMarkdown("流式中的 **半截标记")
        assertEquals(1, blocks.size)
        val paragraph = blocks.first() as MarkdownBlock.Paragraph
        assertTrue(paragraph.text.contains("**"))
    }
}
