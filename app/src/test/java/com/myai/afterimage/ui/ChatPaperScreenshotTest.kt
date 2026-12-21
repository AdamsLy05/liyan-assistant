/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.myai.afterimage.data.db.MessageEntity
import com.myai.afterimage.ui.components.DateRule
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.components.paperGrain
import com.myai.afterimage.ui.theme.AfterImageTheme
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Palette
import com.myai.afterimage.ui.theme.ThemeMode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File

/**
 * 聊天页"纸面版式"的渲染截图（6.1.0 的视觉证据）。
 *
 * 【为什么不用 `createComposeRule().captureToImage()`】
 * 实测那条路会抛 `ComposeTimeoutException`：聊天页里存在**无限循环动画**
 * （思考点、呼吸环、光标这类"活着"的指示器），Compose 测试的空闲判定永远等不到 settled，
 * 而 `captureToImage()` 内部一定会先 `waitForIdle()` —— 于是"取图"变成了"等一个永远不会到的空闲"。
 * 旧 `ScreenshotTest` 被 @Ignore 也是同一类原因（注释写的是"native 图形模式不稳定"）。
 *
 * 这里的做法绕开 Compose 测试框架：
 *  1. 真起一个 `ComponentActivity`，把 `ComposeView` 挂上去（Robolectric 的 NATIVE 后端会真画）；
 *  2. 手动 measure/layout 到窗口尺寸；
 *  3. 把 View 画进 Bitmap 并写 PNG。
 * 没有空闲判定，所以**有循环动画也能出图**；代价是拿不到测试框架的语义查询 —— 那部分由别的测试负责。
 *
 * 【截的是真东西，不是示意图】
 * 用的是 `ChatShell` 里**同一批** composable（`TopBar` / `DateRule` / `MessageRow` / `InputBar`，
 * 已从 private 放开为 internal），喂的是真实 `MessageEntity` 数据。
 *
 * 【四个场景各回答一个问题】
 *  1. `dark`：换了暗色令牌之后，纸面还读得清吗；
 *  2. `light`：亮色是**独立设计**的一套（不是把暗色反过来），衬线标题在暖纸上成立吗；
 *  3. `tablet`（w840dp）：大屏上正文有没有真的被限宽居中（审计 G3）；
 *  4. `font2x`：2 倍字体下正文/输入框有没有被裁（07 §3.2）。
 *
 * 【口径】这些图能证明"布局与配色按代码这么画"，**不能**证明真机上的字重、行距手感、
 * 动画流畅度 —— 那部分仍是"未做真机验收"。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "zh-rCN-w411dp-h891dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@Suppress("DEPRECATION") // Palette 是刻意保留的只读兼容门面，测试里用它切主题最省事
class ChatPaperScreenshotTest {

    @Test
    fun `暗色纸面聊天页`() {
        render("chat_paper_dark.png", dark = true)
    }

    @Test
    fun `亮色纸面聊天页`() {
        render("chat_paper_light.png", dark = false)
    }

    @Test
    fun `黄昏纸面聊天页`() {
        Palette.apply(ThemeMode.DUSK, systemDark = true)
        RenderPng.render("chat_paper_dusk.png") {
            AfterImageTheme(reduceMotionOverride = true) { PaperChatSample() }
        }
    }

    @Test
    @Config(qualifiers = "zh-rCN-w840dp-h900dp-xhdpi")
    fun `大屏 840dp 内容限宽`() {
        render("chat_paper_w840.png", dark = true)
    }

    @Test
    fun `两倍字体不被裁切`() {
        render("chat_paper_font2x.png", dark = true, fontScale = 2f)
    }

    @Test
    fun `流式中间态`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("chat_paper_streaming.png") {
            AfterImageTheme(reduceMotionOverride = true) { PaperChatSample(streaming = true) }
        }
    }

    // ------------------------------------------------------------------

    private fun render(name: String, dark: Boolean, fontScale: Float = 1f) {
        Palette.apply(if (dark) ThemeMode.NIGHT else ThemeMode.DAY, systemDark = dark)
        RenderPng.render(name, fontScale) {
            AfterImageTheme(reduceMotionOverride = true) { PaperChatSample() }
        }
    }

    /** 与聊天页同构的一段静态内容（同组件、同令牌，数据是假的） */
    @Composable
    private fun PaperChatSample(streaming: Boolean = false) {
        val colors = LocalLiyanColors.current
        Box(
            Modifier
                .fillMaxSize()
                .liyanThemeBackground(colors, strong = true)
                // 纸纹：与真实聊天页同一条修饰符（顺序也一样：先底色后噪点）
                .paperGrain()
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                TopBar(
                    title = "今天的记录",
                    model = "deepseek-chat",
                    scrim = Color.Transparent,
                    onBack = {},
                    onNewChat = {},
                    onModelTap = {}
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        // 与真实聊天页同一条限宽修饰符：宽屏上正文最多 640dp 并居中
                        .contentMaxWidth(ContentWidth.reading)
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    DateRule("今天")
                    Spacer(Modifier.height(16.dp))
                    MessageRow(
                        m = userMessage,
                        liveStreaming = "",
                        liveReasoning = "",
                        busy = false,
                        model = "deepseek-chat",
                        onLongPress = {}
                    )
                    Spacer(Modifier.height(16.dp))
                    if (streaming) {
                        AssistantBubble(
                            text = "正在把这一周零散的记录归到一条线上——先看睡眠，再看支出和心情有没有同时转向。",
                            reasoning = "先确认本周范围，再把睡眠、支出与心情的转折点对齐；只引用记录里真实出现的内容。",
                            showCursor = false
                        )
                    } else {
                        MessageRow(
                            m = assistantMessage,
                            liveStreaming = "",
                            liveReasoning = "",
                            busy = false,
                            model = "deepseek-chat",
                            onLongPress = {}
                        )
                    }
                }
                InputBar(
                    value = "",
                    busy = false,
                    queued = 0,
                    optimizing = false,
                    onValueChange = {},
                    onSend = {},
                    onStop = {},
                    onOptimize = {}
                )
                Spacer(Modifier.navigationBarsPadding().height(8.dp))
            }
        }
    }

    private companion object {
        const val OUT = "build/outputs/roborazzi"

        /** 真实长度阶梯里的"中长"一条：够看出行宽与折行 */
        val userMessage = MessageEntity(
            id = 1L,
            conversationId = 1L,
            role = "user",
            content = "帮我看看这周过得怎么样，顺便把周三那次没记完的补上。",
            createdAt = 1_764_000_000_000L
        )

        val assistantMessage = MessageEntity(
            id = 2L,
            conversationId = 1L,
            role = "assistant",
            content = "这周你记了 5 天，比上周多 1 天。\n\n" +
                "睡眠平均 6.4 小时，周三只有 5 小时——那天你写了「加班到十一点」，" +
                "后面两天精神值也偏低。周三那条记录只写了开头，我把它补成了一句完整的话：" +
                "「项目上线前一晚，回家路上买了碗馄饨」。",
            createdAt = 1_764_000_060_000L,
            promptTokens = 1_240,
            completionTokens = 386
        )

    }
}
