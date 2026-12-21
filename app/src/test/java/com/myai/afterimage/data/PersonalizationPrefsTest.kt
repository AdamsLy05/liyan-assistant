package com.myai.afterimage.data

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PersonalizationPrefsTest {

    @Test
    fun `首次引导只在明确完成后标记`() {
        val prefs = PrefsStore(ApplicationProvider.getApplicationContext())
        assertFalse(prefs.onboardingCompleted())
        prefs.setOnboardingCompleted(true)
        assertTrue(prefs.onboardingCompleted())
    }

    @Test
    fun `dock 至少保留两个且助手始终存在`() {
        val prefs = PrefsStore(ApplicationProvider.getApplicationContext())
        prefs.setDockTabs(listOf("chat", "discover"))
        val tabs = prefs.dockTabs()
        assertTrue("home" in tabs)
        assertTrue(tabs.size >= 2)
        assertTrue("chat" in tabs)
    }

    @Test
    fun `dock 样式和背景氛围可持久化`() {
        val prefs = PrefsStore(ApplicationProvider.getApplicationContext())
        prefs.setDockStyle("glass")
        prefs.setDockShowLabels(false)
        prefs.setBackgroundStyle("clean")
        assertEquals("glass", prefs.dockStyle())
        assertFalse(prefs.dockShowLabels())
        assertEquals("clean", prefs.backgroundStyle())
    }

    @Test
    fun `首页卡片只接受已知项且保留顺序`() {
        val prefs = PrefsStore(ApplicationProvider.getApplicationContext())
        prefs.setDashboardCards(listOf("studio", "prompt", "unknown", "hero", "studio"))
        assertEquals(listOf("studio", "prompt", "hero"), prefs.dashboardCards())
    }
}
