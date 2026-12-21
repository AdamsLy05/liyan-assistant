package com.myai.afterimage.linux

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineCatalogTest {
    @Test
    fun `任何按需组件都会自动补齐基础包`() {
        val selection = EngineCatalog.resolveSelection(setOf("pandas"))
        assertTrue(selection.any { it.id == "base" })
        assertTrue(selection.any { it.id == "pandas" })
        assertEquals("base", selection.first().id)
    }

    @Test
    fun `完善引擎默认排除基础包且包含全部可选组件`() {
        assertTrue(EngineCatalog.fullSelection.isNotEmpty())
        assertTrue("base" !in EngineCatalog.fullSelection)
        assertEquals(EngineCatalog.components.size - 1, EngineCatalog.fullSelection.size)
    }

    @Test
    fun `目录按类别覆盖办公图像音视频OCR开发与网络`() {
        val categories = EngineCatalog.components.map { it.category }.toSet()
        assertTrue(EngineCategory.OFFICE in categories)
        assertTrue(EngineCategory.IMAGE in categories)
        assertTrue(EngineCategory.AUDIO in categories)
        assertTrue(EngineCategory.OCR in categories)
        assertTrue(EngineCategory.DEV in categories)
        assertTrue(EngineCategory.NETWORK in categories)
    }
}

