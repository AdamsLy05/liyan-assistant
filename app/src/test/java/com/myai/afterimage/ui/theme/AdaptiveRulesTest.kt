package com.myai.afterimage.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveRulesTest {

    @Test
    fun `window classes use the documented boundaries`() {
        assertEquals(WindowClass.Compact, WindowBreaks.classOf(599.dp))
        assertEquals(WindowClass.Medium, WindowBreaks.classOf(600.dp))
        assertEquals(WindowClass.Medium, WindowBreaks.classOf(839.dp))
        assertEquals(WindowClass.Expanded, WindowBreaks.classOf(840.dp))
    }

    @Test
    fun `column counts grow by window class and never drop below one`() {
        assertEquals(2, columnsFor(WindowClass.Compact, compact = 2))
        assertEquals(3, columnsFor(WindowClass.Medium, compact = 2))
        assertEquals(4, columnsFor(WindowClass.Expanded, compact = 2))
        assertEquals(1, columnsFor(WindowClass.Compact, compact = 0))
    }

    @Test
    fun `content width tokens preserve useful reading and chart sizes`() {
        assertTrue(ContentWidth.wide > ContentWidth.standard)
        assertTrue(ContentWidth.standard > ContentWidth.reading)
        assertTrue(ContentWidth.reading > ContentWidth.form)
        assertEquals(640.dp, ContentWidth.reading)
    }
}
