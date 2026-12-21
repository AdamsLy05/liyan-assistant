/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 设计令牌契约测试（源码级）。
 *
 * 【为什么需要扫源码，而不是只测几个函数】
 * 审计 F1/F2/F6 的问题不是"某个组件写错了"，而是**页面绕开了令牌**：
 * 190 处裸字号（实际字面量 39 处）、12 档圆角、页面里直接写色值。
 * 这类问题用 JS/单测测不出来 —— 只能去检查"源码里还有没有绕过令牌的写法"。
 * 于是把它写成断言：以后再有人写 `fontSize = 19.sp`，`testDebugUnitTest` 立刻红。
 *
 * 【为什么允许 theme 包内出现字面量】
 * `Type.kt` / `Tokens.kt` 就是"定义值的地方"。契约约束的是**使用者**（页面与组件），
 * 不是定义处本身；否则令牌自身也会被自己的规则拦住。
 *
 * 【为什么不扫描测试目录】
 * 测试里构造 `TextStyle(fontSize = 99.sp)` 是合法的（要测极端字号），
 * 契约只约束会进包的生产代码。
 */
class TypeScaleTest {

    /** 生产源码根（单元测试的工作目录是 app 模块目录） */
    private val sourceRoot: File = sequenceOf(
        File("src/main/java/com/myai/afterimage"),
        File("app/src/main/java/com/myai/afterimage")
    ).firstOrNull { it.isDirectory }
        ?: error("找不到生产源码目录：单元测试的工作目录应为 app 模块目录")

    /** 令牌定义处：本包（theme）内的字面量是"定义"，不算绕开 */
    private val themeDir = File(sourceRoot, "ui/theme")

    private fun productionFiles(): List<File> =
        sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { !it.absolutePath.startsWith(themeDir.absolutePath) }
            .toList()

    /** 去掉行注释与块注释：注释里写 `fontSize = 19.sp` 是说明，不是违规 */
    private fun stripComments(text: String): String {
        val noBlock = Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL).replace(text, " ")
        return noBlock.lineSequence()
            .map { line ->
                val idx = line.indexOf("//")
                // `//` 出现在字符串里（如 "https://"）时不当作注释
                if (idx >= 0 && !line.substring(0, idx).contains('"')) line.substring(0, idx) else line
            }
            .joinToString("\n")
    }

    private fun offenders(pattern: Regex): List<String> = productionFiles().flatMap { file ->
        val text = stripComments(file.readText())
        pattern.findAll(text).map { m ->
            val line = text.substring(0, m.range.first).count { it == '\n' } + 1
            "${file.name}:$line  ${m.value.trim()}"
        }.toList()
    }

    @Test
    fun `页面与组件不得裸写字号`() {
        // `fontSize = 19.sp` / `fontSize = 19f.sp` 都算违规；`LiyanType.body.fontSize` 不算
        val bad = offenders(Regex("""fontSize\s*=\s*\d+(\.\d+)?f?\.sp"""))
        assertTrue(
            "以下位置绕开了排版令牌（应为 LiyanType.<role>.fontSize）：\n" + bad.joinToString("\n"),
            bad.isEmpty()
        )
    }

    @Test
    fun `页面不得写裸色值`() {
        val bad = offenders(Regex("""Color\(0x[0-9A-Fa-f]{6,8}\)"""))
        assertTrue(
            "以下位置在页面里写死了颜色（应改用 LocalLiyanColors.current 的语义位）：\n" + bad.joinToString("\n"),
            bad.isEmpty()
        )
    }

    @Test
    fun `令牌只提供约定的字阶`() {
        // 8 档：11 / 12 / 14 / 16 / 17 / 18 / 22 / 28。改这里等于改设计决策，必须过评审。
        assertEquals(
            "字号档位变化必须同步更新 allowedSizes 与本文档",
            setOf(11f, 12f, 14f, 16f, 17f, 18f, 22f, 28f),
            LiyanType.allowedSizes
        )
        val roles = listOf(
            LiyanType.display, LiyanType.headline, LiyanType.title, LiyanType.subtitle,
            LiyanType.body, LiyanType.bodyLarge, LiyanType.label, LiyanType.caption, LiyanType.number
        )
        roles.forEach { style ->
            assertTrue(
                "排版角色用了约定外的字号：${style.fontSize}",
                style.fontSize.value in LiyanType.allowedSizes
            )
        }
    }

    @Test
    fun `标题族与正文族是分开的`() {
        // 审计 D1：全站只有一个字体族 → 没有"字体声音"。
        // 这里锁住"标题用衬线、正文用默认"的分工，避免以后被顺手改回同一族。
        assertEquals(LiyanType.headingFamily, LiyanType.display.fontFamily)
        assertEquals(LiyanType.headingFamily, LiyanType.headline.fontFamily)
        assertEquals(LiyanType.headingFamily, LiyanType.title.fontFamily)
        assertEquals(LiyanType.bodyFamily, LiyanType.body.fontFamily)
        assertEquals(LiyanType.bodyFamily, LiyanType.caption.fontFamily)
        assertTrue("标题族与正文族不应相同", LiyanType.headingFamily != LiyanType.bodyFamily)
    }

    @Test
    fun `数字开启等宽数字特性`() {
        // 审计 C6：KPI 数字列不对齐。tnum 让"1"与"8"同宽。
        assertEquals("tnum", LiyanType.number.fontFeatureSettings)
    }
}
