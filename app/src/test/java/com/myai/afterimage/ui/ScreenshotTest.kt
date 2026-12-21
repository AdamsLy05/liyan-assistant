/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.myai.afterimage.ui.components.AppSwitchRow
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.Hairline
import com.myai.afterimage.ui.components.InkSeal
import com.myai.afterimage.ui.components.SectionRule
import com.myai.afterimage.ui.components.TaskCard
import com.myai.afterimage.ui.components.paperGrain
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

/**
 * 基础控件的渲染截图（组件级视觉证据）。
 *
 * 规范依据：08 §3.3（组件测试要看文案/状态/字体缩放下的呈现）、08 §10（截图必须真跑出来）、
 *          07 §8.2（字体缩放）、07 §8.3（深浅两套）。
 *
 * 【6.1.0 的改动：从"录不到"变成"真的录"】
 * 5.x 里这个类被 `@Ignore` 掉了，原因是 `captureRoboImage` / `captureToImage` 在无限动画存在时
 * 会卡在空闲判定上（见 `RenderPng` 的注释）。现在改走"真 Activity + 手动 measure + 画进 Bitmap"，
 * 于是它重新变成**真的会产出 PNG 的测试**，而不是一条永远跳过的用例。
 *
 * 【四个场景不是凑数】
 *  1. 暗色：全局默认主题，令牌的真实观感；
 *  2. 亮色：亮色是**独立设计**的一套（4.4.0 只有暗色 ColorScheme，亮色长期没人看过）；
 *  3. 字体 2 倍：07 §8.2 的硬要求 —— 放大后不许裁切/重叠；
 *  4. 横屏 w891dp：07 §9 的代理观测（布局约束变了会不会崩/挤）。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "zh-rCN-w411dp-h891dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@Suppress("DEPRECATION") // Palette 是刻意保留的只读兼容门面，测试里用它切主题最省事
class ScreenshotTest {

    @Test
    fun `暗色主题 基础控件组`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("dark_basics.png") {
            AfterImageTheme(reduceMotionOverride = true) { BasicsSheet() }
        }
    }

    @Test
    fun `亮色主题 基础控件组`() {
        Palette.apply(ThemeMode.DAY, systemDark = false)
        RenderPng.render("light_basics.png") {
            AfterImageTheme(reduceMotionOverride = true) { BasicsSheet() }
        }
    }

    @Test
    fun `字体放大 2 倍`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("font_scale_2x.png", fontScale = 2f) {
            AfterImageTheme(reduceMotionOverride = true) { BasicsSheet() }
        }
    }

    @Test
    @Config(qualifiers = "zh-rCN-w891dp-h411dp-land-xxhdpi")
    fun `横屏 基础控件组`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("landscape_basics.png") {
            AfterImageTheme(reduceMotionOverride = true) { BasicsSheet() }
        }
    }

    // ---- 被截图的内容：6.1.0 的纸面组件 + 三个基础控件 ----

    @Composable
    private fun BasicsSheet() {
        val colors = LocalLiyanColors.current
        Column(
            Modifier
                .fillMaxSize()
                // 与页面一致：先底色、再纸纹（顺序反了噪点会被盖住）
                .background(colors.bg)
                .paperGrain()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionRule("外观")
            AppSwitchRow(
                title = "跟随系统深色",
                subtitle = "关闭后始终使用上面选的强调色",
                checked = true,
                onCheckedChange = {}
            )
            Hairline()
            AppSwitchRow(
                title = "工具执行前二次确认",
                subtitle = null,
                checked = false,
                onCheckedChange = {}
            )
            Hairline()
            Spacer(Modifier.height(2.dp))
            AppToast("已保存")
            InkSeal("今天")
            // running = false：运行态是无限呼吸动画，静帧没有意义还会让截图不稳定
            TaskCard(steps = sampleSteps, running = false)
        }
    }

    private companion object {
        /** 三步里夹一个失败：卡片头部会变成"N 步 · 1 步失败"，边框转红，正好覆盖失败态配色 */
        val sampleSteps: List<ToolStep> = listOf(
            ToolStep(index = 0, name = "file_read", summary = "读 settings.json", ok = true, elapsedMs = 120),
            ToolStep(index = 1, name = "shell_exec", summary = "ls -la ~/notes", ok = true, elapsedMs = 340),
            ToolStep(index = 2, name = "web_fetch", summary = "抓取失败：连接超时", ok = false, elapsedMs = 5020)
        )
    }
}
