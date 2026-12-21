package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.myai.afterimage.data.ProviderReadiness
import com.myai.afterimage.data.ProviderStatus
import com.myai.afterimage.data.LocalProfile
import com.myai.afterimage.data.db.ConversationEntity
import com.myai.afterimage.ui.theme.AfterImageTheme
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Palette
import com.myai.afterimage.ui.theme.ThemeMode
import com.myai.afterimage.viewmodel.ToolStep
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
class HomeScreenshotTest {

    @Test
    fun `首页暗色`() {
        render("home_dashboard_dark.png", dark = true)
    }

    @Test
    fun `首页亮色`() {
        render("home_dashboard_light.png", dark = false)
    }

    @Test
    fun `首页黄昏`() {
        Palette.apply(ThemeMode.DUSK, systemDark = true)
        RenderPng.render("home_dashboard_dusk.png") {
            AfterImageTheme(reduceMotionOverride = true) { HomeSample() }
        }
    }

    @Test
    @Config(qualifiers = "zh-rCN-w840dp-h900dp-xhdpi")
    fun `首页宽屏`() {
        render("home_dashboard_w840.png", dark = true)
    }

    @Test
    fun `首页两倍字体`() {
        render("home_dashboard_font2x.png", dark = true, fontScale = 2f)
    }

    @Test
    fun `发现页`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("home_discover_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                val colors = LocalLiyanColors.current
                Box(Modifier.fillMaxSize().liyanThemeBackground(colors, strong = true)) {
                    DiscoverHome(hiddenModules = emptySet(), onNavigate = {})
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        BottomNavigationBar(HomeTab.DISCOVER, {}, profile = sampleProfile)
                    }
                }
            }
        }
    }

    @Test
    fun `我的页面`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("home_profile_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                val colors = LocalLiyanColors.current
                Box(Modifier.fillMaxSize().background(colors.bg)) {
                    ProfileHome(
                        provider = readyProvider,
                        profile = sampleProfile,
                        authorizations = emptyList(),
                        onOpenSettings = {},
                        onOpenAccount = {},
                        onNavigate = {},
                        onRevokeAuthorization = {}
                    )
                    Box(Modifier.align(Alignment.BottomCenter)) {
                BottomNavigationBar(HomeTab.PROFILE, {}, profile = sampleProfile)
                    }
                }
            }
        }
    }

    @Test
    fun `对话一级页面`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("chat_overview_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                Box(Modifier.fillMaxSize()) {
                    ChatOverviewScreen(
                        profile = sampleProfile,
                        conversations = sampleConversations,
                        provider = readyProvider,
                        onModelChanged = {},
                        onOpenSettings = {},
                        onOpenAccount = {},
                        onOpenConversation = {},
                        onNewConversation = {}
                    )
                    Box(Modifier.align(Alignment.BottomCenter)) {
                BottomNavigationBar(HomeTab.CHAT, {}, profile = sampleProfile)
                    }
                }
            }
        }
    }

    @Test
    fun `对话一级页面黄昏`() {
        Palette.apply(ThemeMode.DUSK, systemDark = true)
        RenderPng.render("chat_overview_dusk.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                Box(Modifier.fillMaxSize()) {
                    ChatOverviewScreen(
                        profile = sampleProfile,
                        conversations = sampleConversations,
                        provider = readyProvider,
                        onModelChanged = {},
                        onOpenSettings = {},
                        onOpenAccount = {},
                        onOpenConversation = {},
                        onNewConversation = {}
                    )
                    Box(Modifier.align(Alignment.BottomCenter)) {
                        BottomNavigationBar(HomeTab.CHAT, {}, profile = sampleProfile)
                    }
                }
            }
        }
    }

    private fun render(name: String, dark: Boolean, fontScale: Float = 1f) {
        Palette.apply(if (dark) ThemeMode.NIGHT else ThemeMode.DAY, systemDark = dark)
        RenderPng.render(name, fontScale) {
            AfterImageTheme(reduceMotionOverride = true) { HomeSample() }
        }
    }

    @Composable
    private fun HomeSample() {
        val colors = LocalLiyanColors.current
        Box(Modifier.fillMaxSize().liyanThemeBackground(colors, strong = true)) {
            AssistantHome(
                provider = readyProvider,
                profile = sampleProfile,
                busy = true,
                steps = sampleSteps,
                conversations = sampleConversations,
                onOpenChat = {},
                onOpenDiscover = {},
                onOpenSettings = {},
                onNavigate = {}
            )
            Box(Modifier.align(Alignment.BottomCenter)) {
                BottomNavigationBar(HomeTab.HOME, {}, profile = sampleProfile)
            }
        }
    }

    private companion object {
        val sampleProfile = LocalProfile("AdamsLy", "liyan_preview", null, true)
        val readyProvider = ProviderStatus(
            readiness = ProviderReadiness.READY,
            configId = "cfg_deepseek",
            label = "DeepSeek",
            model = "deepseek-chat",
            baseUrl = "https://api.deepseek.com"
        )

        val sampleSteps = listOf(
            ToolStep(1, "file_list", "查看项目目录", true, 240),
            ToolStep(2, "shell_exec", "整理文档结构", true, 1280),
            ToolStep(3, "web_fetch", "生成目录摘要", false, 0, running = true)
        )

        val sampleConversations = listOf(
            ConversationEntity(
                id = 1,
                title = "整理项目文档结构",
                providerId = "cfg_deepseek",
                model = "deepseek-chat",
                createdAt = 1_764_000_000_000L,
                updatedAt = 1_764_000_120_000L
            ),
            ConversationEntity(
                id = 2,
                title = "讨论新的首页布局",
                providerId = "cfg_deepseek",
                model = "deepseek-chat",
                createdAt = 1_763_990_000_000L,
                updatedAt = 1_763_990_120_000L
            )
        )
    }
}
