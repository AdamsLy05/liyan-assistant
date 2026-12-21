/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 排版令牌（05 §6：有限且清晰的排版层级）。
 *
 * 规则：
 *  - 只有 8 档，禁止在页面里随手写 `fontSize = 19.sp`；
 *  - 字号一律 `sp`，行高与字号一起给（07 §3.2 动态字体）；
 *  - 层级靠**字号 + 字重 + 行高 + 字间距**四件事一起拉开，而不是只改字号；
 *  - 中英混排：正文行高 22/15 ≈ 1.47，标题行高 1.25，避免中文挤在一起。
 *
 * 【5.x → 6.0 的排版变化：给标题一副"嗓子"】
 * 审计 D1 指出全站只有一个字体族（`FontFamily.Default`），标题与正文同族同谱系，
 * 这是"看不出是谁做的"的首要原因。这里的处理不是去打包一套字体（+0.6–0.9MB，
 * 且会碰"素材只做尺寸适配"的既有约定），而是**分层用族**：
 *  - 标题族（display / headline / title / bodyLarge）走 `FontFamily.Serif`：
 *    系统若带 Noto Serif CJK 就是真衬线，缺字时逐字回退到黑体 —— 回退不会破版，
 *    只是少一点性格（这正是提案 §9 K3 登记的风险，缓解方式是"只在标题用"）；
 *  - 正文族（subtitle / body / label / caption / number）保持 `FontFamily.Default`：
 *    长文与控件文字的可读性优先，衬线在小字号中文上会糊。
 * 这是"排版有声音"与"正文不降级"之间的取舍，改回去只需改本文件 5 行。
 *
 * 【数字：等宽数字】
 * `number` 打开 `tnum` 特性：统计页三行的数字左边缘不再随字形宽度跳动（审计 C6）。
 */
object LiyanType {

    /** 标题族（有衬线的"书面"声音） */
    val headingFamily: FontFamily = FontFamily.Serif

    /** 正文族（系统默认黑体，可读性优先） */
    val bodyFamily: FontFamily = FontFamily.Default

    /**
     * 全站允许出现的字号（单位 sp）。[com.myai.afterimage.ui.theme.TypeScaleTest] 以它为基线，
     * 扫描 `ui/` 源码里是否还有裸写的字号 —— 令牌之外的数字一律判红。
     *
     * 保持 8 档的理由见类注释；新增一档必须同时改这里，等于强制过一次评审。
     */
    val allowedSizes: Set<Float> = setOf(11f, 12f, 14f, 16f, 17f, 18f, 22f, 28f)

    /** 展示型大标题：开屏、空态主标题（一屏最多一个） */
    val display = TextStyle(
        fontFamily = headingFamily,
        fontSize = 28.sp,
        lineHeight = 35.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.8.sp
    )

    /** 页面主标题 */
    val headline = TextStyle(
        fontFamily = headingFamily,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp
    )

    /** 区块标题 / 卡片主标题 */
    val title = TextStyle(
        fontFamily = headingFamily,
        fontSize = 17.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp
    )

    /** 列表项主文字、设置项标题 */
    val subtitle = TextStyle(
        fontFamily = bodyFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    )

    /** 正文（长文、消息气泡、说明） */
    val body = TextStyle(
        fontFamily = bodyFamily,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    )

    /** 大正文（阅读型内容，如记录详情）—— 与标题同族，长文读起来像纸上的字 */
    val bodyLarge = TextStyle(
        fontFamily = headingFamily,
        fontSize = 16.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Normal
    )

    /** 按钮、标签、次级说明 */
    val label = TextStyle(
        fontFamily = bodyFamily,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp
    )

    /** 时间戳、单位、极弱提示 */
    val caption = TextStyle(
        fontFamily = bodyFamily,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.1.sp
    )

    /**
     * 数字/统计（等宽数字感）。
     *
     * `fontFeatureSettings = "tnum"` 是真正的等宽数字：只调 letterSpacing 只能让字距一致，
     * 挡不住"1"比"8"窄导致的列不对齐。
     */
    val number = TextStyle(
        fontFamily = bodyFamily,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum"
    )

    /** Material 组件要用的一份映射，保证 TextField/Button 等系统组件不跑偏 */
    val material = Typography(
        displayLarge = display,
        displayMedium = display,
        displaySmall = headline,
        headlineLarge = headline,
        headlineMedium = headline,
        headlineSmall = title,
        titleLarge = title,
        titleMedium = subtitle,
        titleSmall = label,
        bodyLarge = body,
        bodyMedium = body,
        bodySmall = caption,
        labelLarge = label,
        labelMedium = label,
        labelSmall = caption
    )
}

/** 兼容旧调用（`LiyanType.body.fontSize` 等）。新代码请用 [LiyanType]。 */
@Deprecated("改用 LiyanType（语义命名 + 行高/字距完整）", ReplaceWith("LiyanType"))
object Fonts {
    val caption = LiyanType.caption.fontSize
    val label = LiyanType.label.fontSize
    val body = LiyanType.body.fontSize
    val bodyLg = LiyanType.bodyLarge.fontSize
    val title = LiyanType.title.fontSize
    val hero = LiyanType.display.fontSize

    val medium = FontWeight.Medium
    val semibold = FontWeight.SemiBold
}
