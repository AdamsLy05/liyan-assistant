/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * 对比度契约测试（07 §3.1：正文 ≥ 4.5:1，图标/描边 ≥ 3:1）。
 *
 * 为什么用测试而不是"设计时肉眼判断"：
 * 4.4.0 的 `Text3` 在夜间是 4.08:1、白天是 2.62:1 —— 肉眼完全看不出来，但读屏用户与
 * 低视力用户在白天几乎读不到次要信息。把阈值写成断言，改色板时立刻会被拦下。
 *
 * 算法：WCAG 2.1 相对亮度 + (L1+0.05)/(L2+0.05)。
 */
class ContrastTest {

    private fun luminance(c: Color): Double {
        fun channel(v: Float): Double {
            val s = v.toDouble()
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    }

    private fun ratio(a: Color, b: Color): Double {
        val l1 = luminance(a)
        val l2 = luminance(b)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertAtLeast(min: Double, label: String, fg: Color, bg: Color) {
        val r = ratio(fg, bg)
        assertTrue(
            "$label 对比度 ${"%.2f".format(r)}:1 低于要求 ${min}:1",
            r >= min
        )
    }

    private fun checkPalette(colors: LiyanColors, name: String) {
        val surfaces = listOf("bg" to colors.bg, "surface" to colors.surface, "surfaceRaised" to colors.surfaceRaised)

        // 正文与说明文字：4.5:1
        surfaces.forEach { (sName, s) ->
            assertAtLeast(4.5, "$name textPrimary/$sName", colors.textPrimary, s)
            assertAtLeast(4.5, "$name textSecondary/$sName", colors.textSecondary, s)
            assertAtLeast(4.5, "$name textTertiary/$sName", colors.textTertiary, s)
        }

        // 语义色（品牌/危险/成功/警告）用于文字或图标：4.5:1
        assertAtLeast(4.5, "$name brand/bg", colors.brand, colors.bg)
        assertAtLeast(4.5, "$name brandDim/bg", colors.brandDim, colors.bg)
        assertAtLeast(4.5, "$name danger/bg", colors.danger, colors.bg)
        assertAtLeast(4.5, "$name success/bg", colors.success, colors.bg)
        assertAtLeast(4.5, "$name warning/bg", colors.warning, colors.bg)

        // 交互控件边界（输入框、可选中框）：3:1
        assertAtLeast(3.0, "$name outlineStrong/bg", colors.outlineStrong, colors.bg)
    }

    @Test
    fun `暗色主题全部满足 WCAG AA`() {
        Accent.entries.forEach { accent ->
            checkPalette(darkColors(accent), "dark/${accent.id}")
        }
    }

    @Test
    fun `亮色主题全部满足 WCAG AA`() {
        Accent.entries.forEach { accent ->
            checkPalette(lightColors(accent), "light/${accent.id}")
        }
    }

    @Test
    fun `正文与三级文字的层级是可感知的`() {
        // 三级文字应当比二级弱，但仍达 4.5:1（不是"越弱越高级"）
        val dark = darkColors(Accent.AMBER)
        assertTrue(
            "textSecondary 应比 textTertiary 更亮（暗色主题）",
            luminance(dark.textSecondary) > luminance(dark.textTertiary)
        )
        val light = lightColors(Accent.AMBER)
        assertTrue(
            "textSecondary 应比 textTertiary 更深（亮色主题）",
            luminance(light.textSecondary) < luminance(light.textTertiary)
        )
    }

    /** 把带 alpha 的前景合成到底色上（WCAG 只认最终呈现出来的颜色） */
    private fun over(fg: Color, bg: Color): Color {
        val a = fg.alpha
        return Color(
            red = fg.red * a + bg.red * (1 - a),
            green = fg.green * a + bg.green * (1 - a),
            blue = fg.blue * a + bg.blue * (1 - a),
            alpha = 1f
        )
    }

    /**
     * 6.0.0 新增语义位的契约。
     *
     * 三个新位（`ink` / `mark` / `hairline`）的用途不同，阈值也就不同：
     *  - `mark` 会被当作**文字**用（[com.myai.afterimage.ui.components.InkSeal] 的字色）→ 4.5:1；
     *  - `ink` 是**图形/块**（承载"印章、标题下的墨条"）→ 3:1（07 §3.1 对非文本对象的要求）；
     *  - `hairline` 是**装饰性分区线**，不承载信息，不适用 3:1；但它必须"看得见"，
     *    所以给一个下限（合成后与底色 ≥1.12:1）与上限（≤2.2:1，太强会把版面切碎）。
     */
    @Test
    fun `新增语义位满足各自用途的对比度`() {
        listOf("dark" to darkColors(Accent.AMBER), "light" to lightColors(Accent.AMBER))
            .forEach { (name, c) ->
                assertAtLeast(4.5, "$name mark/bg", c.mark, c.bg)
                assertAtLeast(3.0, "$name ink/bg", c.ink, c.bg)

                val line = over(c.hairline, c.bg)
                val visible = ratio(line, c.bg)
                assertTrue(
                    "$name hairline 合成后 ${"%.2f".format(visible)}:1 —— 低于 1.12:1 就看不见了",
                    visible >= 1.12
                )
                assertTrue(
                    "$name hairline 合成后 ${"%.2f".format(visible)}:1 —— 高于 2.2:1 会把版面切成格子",
                    visible <= 2.2
                )

                assertTrue(
                    "$name 纸纹强度应在 0.02–0.08 之间（材质要「感觉到」，不能「看出来」）",
                    c.paperGrainAlpha in 0.02f..0.08f
                )
            }
    }

    /** 亮暗两套必须"分别设计"：同一语义位在两套里的取值不能是同色（01 §3.5） */
    @Test
    fun `亮暗两套的分区材质不是同一个值`() {
        val dark = darkColors(Accent.AMBER)
        val light = lightColors(Accent.AMBER)
        assertTrue("hairline 两套取值不应相同", dark.hairline != light.hairline)
        assertTrue("ink 两套取值不应相同", dark.ink != light.ink)
        assertTrue("纸纹强度两套应有差异", dark.paperGrainAlpha != light.paperGrainAlpha)
    }
}
