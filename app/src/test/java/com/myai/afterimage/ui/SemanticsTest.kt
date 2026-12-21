/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.ui.components.AppBackButton
import com.myai.afterimage.ui.components.AppSwitchRow
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.theme.AfterImageTheme
import com.myai.afterimage.data.LocalProfile
import com.myai.afterimage.data.ProviderReadiness
import com.myai.afterimage.data.ProviderStatus
import com.myai.afterimage.data.db.ConversationEntity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

/**
 * 语义树检查（Compose UI Test + Robolectric，JVM 内跑）。
 *
 * 规范依据：07 §5.1（语义四要素：角色 / 名称 / 状态 / 操作）、§5.2（Compose 语义）、
 *          §8.2（用语义树检查关键控件的名称、角色、状态与操作）、
 *          08 §3.3（关键控件存在 + 文案/语义/状态 + 交互是否符合预期）。
 *
 * 【它替代的是"TalkBack 实机走查"里可自动化的那部分】
 * 真机走查仍然要做（朗读语气、焦点顺序、打断行为），但"这个开关读屏能不能认出来是开关、
 * 能不能读出开/关、点一下状态会不会变"这类问题，在这里能稳定复现 —— 而且不需要设备。
 *
 * 【为什么用语义查询而不是坐标/索引】
 * 08 §3.3 明确要求优先用语义查询：控件挪个位置、改个间距，测试不该红。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class SemanticsTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `AppSwitchRow 暴露 Switch 角色、可切换状态与开启状态`() {
        compose.setContent {
            AfterImageTheme(reduceMotionOverride = true) {
                AppSwitchRow(
                    title = "跟随系统深色",
                    subtitle = "关闭后始终使用当前主题",
                    checked = true,
                    onCheckedChange = {}
                )
            }
        }

        compose.onNodeWithText("跟随系统深色")
            // 07 §5.1 角色：读屏必须念出"开关"，而不是一个可点的文字
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            // 07 §5.1 状态 + 操作：ToggleableState 与点击动作都由 toggleable(role = Switch) 提供
            .assertIsToggleable()
            .assertIsOn()
    }

    @Test
    fun `AppSwitchRow 点击后状态真的翻转`() {
        // 08 §3.3：不只"控件在"，还要"点了会变"。状态放在 mutableStateOf 里才会触发重组
        val checked = mutableStateOf(true)
        compose.setContent {
            AfterImageTheme(reduceMotionOverride = true) {
                AppSwitchRow(
                    title = "工具执行前二次确认",
                    checked = checked.value,
                    onCheckedChange = { checked.value = it }
                )
            }
        }

        compose.onNodeWithText("工具执行前二次确认").performClick()

        compose.onNodeWithText("工具执行前二次确认").assertIsOff()
    }

    @Test
    fun `AppBackButton 的读屏名称是 返回上一级`() {
        var clicked = false
        compose.setContent {
            AfterImageTheme(reduceMotionOverride = true) {
                AppBackButton(onBack = { clicked = true })
            }
        }

        compose.onNodeWithContentDescription(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(com.myai.afterimage.R.string.settings_back))
            .assertExists()
            // 只有名字没有动作的"假按钮"是最常见的无障碍漏项，一起断言掉
            .assertHasClickAction()

        compose.onNodeWithContentDescription(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(com.myai.afterimage.R.string.settings_back)).performClick()
        // 用 JUnit 的断言而不是 Kotlin assert：后者不带 -ea 时整句被跳过，属于"假绿"
        assertTrue("返回按钮必须把点击交给 onBack（07 §5.1 操作要素）", clicked)
    }

    @Test
    fun `AppToast 的文本能被读屏读到`() {
        compose.setContent {
            AfterImageTheme(reduceMotionOverride = true) { AppToast("已保存") }
        }

        // Toast 是"结果反馈"，文字节点必须真实存在且可取（07 §7）
        compose.onNodeWithText("已保存").assertExists()
    }

    @Test
    fun `字体放大 2 倍时开关行仍可被语义定位`() {
        // 07 §8.2：字体缩放不得让控件从语义树里消失（放大会挤，但不该"读不到"）
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density, fontScale = 2f)
            ) {
                AfterImageTheme(reduceMotionOverride = true) {
                    AppSwitchRow(title = "减少动态效果", checked = false, onCheckedChange = {})
                }
            }
        }

        compose.onNodeWithText("减少动态效果")
            .assertIsToggleable()
            .assertIsOff()
    }

    @Test
    fun `底部导航暴露四个顶层目的地与当前选中项`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val home = context.getString(com.myai.afterimage.R.string.nav_home)
        val labels = listOf(
            context.getString(com.myai.afterimage.R.string.nav_chat),
            context.getString(com.myai.afterimage.R.string.nav_discover),
            context.getString(com.myai.afterimage.R.string.nav_profile)
        )
        compose.setContent {
            AfterImageTheme(reduceMotionOverride = true) {
                BottomNavigationBar(HomeTab.HOME, {})
            }
        }

        compose.onNodeWithContentDescription(home, useUnmergedTree = true)
            .assertExists()
            .assertHasClickAction()
            .assertIsSelected()
        labels.forEach { label ->
            compose.onNodeWithContentDescription(label, useUnmergedTree = true)
                .assertExists()
                .assertHasClickAction()
        }
    }

    @Test
    fun `对话一级页面暴露新建、搜索、模型与历史会话入口`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        compose.setContent {
            AfterImageTheme(reduceMotionOverride = true) {
                ChatOverviewScreen(
                    profile = LocalProfile("AdamsLy", "liyan_test", null, true),
                    conversations = listOf(
                        ConversationEntity(
                            id = 7,
                            title = "整理发布文档",
                            providerId = "cfg",
                            model = "deepseek-chat",
                            createdAt = 1,
                            updatedAt = 2
                        )
                    ),
                    provider = ProviderStatus(
                        readiness = ProviderReadiness.READY,
                        configId = "cfg",
                        label = "DeepSeek",
                        model = "deepseek-chat"
                    ),
                    onModelChanged = {},
                    onOpenSettings = {},
                    onOpenAccount = {},
                    onOpenConversation = {},
                    onNewConversation = {}
                )
            }
        }

        compose.onNodeWithText(context.getString(com.myai.afterimage.R.string.chat_overview_new))
            .assertExists()
            .assertHasClickAction()
        compose.onNodeWithText(context.getString(com.myai.afterimage.R.string.chat_overview_search))
            .assertExists()
        compose.onNodeWithText("deepseek-chat").assertExists()
        compose.onNodeWithText("整理发布文档")
            .assertExists()
            .assertHasClickAction()
    }
}
