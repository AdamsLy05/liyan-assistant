package com.myai.afterimage.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.AppGraph
import com.myai.afterimage.domain.studio.ExtensionKind
import com.myai.afterimage.ui.theme.AfterImageTheme
import com.myai.afterimage.ui.theme.Palette
import com.myai.afterimage.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "zh-rCN-w411dp-h891dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@Suppress("DEPRECATION")
class StudioScreenshotTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppGraph.init(context)
        runBlocking {
            AppGraph.studio.ensureBuiltins()
            if (AppGraph.journals.allEntries().isEmpty()) AppGraph.prefs.setJournalExamplesSeeded(false)
            AppGraph.journals.ensureExamples()
            val fixedJournalTime = 1_765_185_600_000L
            AppGraph.journals.allEntries().forEachIndexed { index, entry ->
                AppGraph.db.journalDao().updateEntry(
                    entry.copy(
                        createdAt = fixedJournalTime - index * 86_400_000L,
                        updatedAt = fixedJournalTime - index * 86_400_000L
                    )
                )
            }
            if (AppGraph.assistants.all().isEmpty()) AppGraph.prefs.setAssistantTemplatesSeeded(false)
            AppGraph.assistants.ensureBuiltins()
            AppGraph.profile.save("理砚用户", "liyan_preview", null, completed = false)
            if (AppGraph.studio.inbox(1).isEmpty()) {
                AppGraph.studio.addInbox("LY Studio 设计草案", "统一收件箱、跨模块搜索与受控扩展层。")
                AppGraph.studio.addInbox(
                    "MCP 接入资料",
                    "https://modelcontextprotocol.io/",
                    kind = "link",
                    source = "share"
                )
            }
        }
    }

    @Test
    fun `统一收件箱`() {
        render("studio_inbox_dark.png") { InboxScreen(onBack = {}) }
    }

    @Test
    fun `插件中心`() {
        val items = runBlocking { AppGraph.studio.extensions().filter { it.kind == ExtensionKind.PLUGIN.name } }
        render("studio_plugins_dark.png") {
            ExtensionCenterScreen(kind = ExtensionKind.PLUGIN, onBack = {}, initialItems = items)
        }
    }

    @Test
    fun `连接器中心`() {
        val items = runBlocking { AppGraph.studio.extensions().filter { it.kind == ExtensionKind.CONNECTOR.name } }
        render("studio_connectors_dark.png") {
            ExtensionCenterScreen(kind = ExtensionKind.CONNECTOR, onBack = {}, initialItems = items)
        }
    }

    @Test
    fun `全局搜索空态`() {
        render("studio_search_dark.png") { GlobalSearchScreen(onBack = {}, onNavigate = {}) }
    }

    @Test
    fun `备份与迁移`() {
        render("studio_backup_dark.png") { StudioBackupScreen(onBack = {}, onChanged = {}) }
    }

    @Test
    fun `手记时间线`() {
        val entries = runBlocking { AppGraph.journals.timeline() }
        render("journal_timeline_dark.png") {
            JournalScreen(onBack = {}, onEdit = {}, initialEntries = entries)
        }
    }

    @Test
    fun `设置中心`() {
        render("settings_hub_dark.png") { SettingsHubScreen(onBack = {}, onRoute = {}) }
    }

    @Test
    fun `AI 与模型`() {
        render("settings_ai_dark.png") {
            SettingsScreen(
                onBack = {},
                page = SettingsPage.AI
            )
        }
    }

    @Test
    fun `通用与关于`() {
        render("settings_general_dark.png") {
            SettingsScreen(
                onBack = {},
                page = SettingsPage.GENERAL
            )
        }
    }

    @Test
    fun `引擎页面`() {
        render("engine_dark.png") { EngineScreen(onBack = {}) }
    }

    @Test
    fun `扩展与连接`() {
        render("extensions_hub_dark.png") { ExtensionsHubScreen(onBack = {}, onRoute = {}) }
    }

    @Test
    fun `数据与隐私`() {
        render("data_privacy_dark.png") { DataPrivacySettingsScreen(onBack = {}, onRoute = {}) }
    }

    @Test
    fun `我的助手`() {
        val assistants = runBlocking { AppGraph.assistants.all() }
        render("assistant_center_dark.png") {
            AssistantCenterScreen(onBack = {}, onOpenChat = {}, initialAssistants = assistants)
        }
    }

    @Test
    fun `本机资料`() {
        render("local_profile_dark.png") { LocalProfileScreen(reopen = true, onDone = {}, onBack = {}) }
    }

    @Test
    fun `Skills 中心`() {
        render("skills_center_dark.png") { SkillsCenterScreen(onBack = {}) }
    }

    @Test
    fun `个性化设置`() {
        render("personalization_settings_dark.png") {
            PersonalizationSettingsScreen(onBack = {}, onThemeChanged = {}, onOpenDashboard = {})
        }
    }

    private fun render(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render(name, warmupMillis = 600) {
            AfterImageTheme(reduceMotionOverride = true) { content() }
        }
    }
}
