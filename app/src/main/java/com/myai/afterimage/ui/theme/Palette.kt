/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode { NIGHT, DUSK, DAY, FOLLOW }

/**
 * 配色门面（**只读兼容层**）。
 *
 * 【历史】4.4.0 之前，全工程几十处直接写 `Palette.Bg` / `Palette.Cream`，Palette 本身是
 * 一个带 `mutableStateOf` 的全局可变单例。这套写法有两个规范问题（05 §5.3 / 06 §11.4）：
 *  - 业务页面在"自己决定颜色"，而不是由主题层提供语义令牌；
 *  - 全局可变状态承担了本应由状态持有者承担的业务职责（切换主题时整棵树被动重排）。
 *
 * 【现在】真正的值在不可变的 [LiyanColors] 里，由 [AfterImageTheme] 通过 [LocalLiyanColors] 提供；
 * 本对象退化为**只读兼容门面**：属性还在（老调用点不改），但值来自当前主题，不再直接写死。
 * 新代码请使用 `LocalLiyanColors.current.xxx`（或 MaterialTheme.colorScheme 的对应角色）。
 */
@Deprecated("改用 LocalLiyanColors.current（语义令牌，随主题提供）", ReplaceWith("LocalLiyanColors.current"))
object Palette {

    /** 当前主题的语义色板（state 源，切换主题时整体替换） */
    private var state by mutableStateOf(darkColors(Accent.TEAL))

    var mode: ThemeMode = ThemeMode.NIGHT
        private set
    private var accent: Accent = Accent.TEAL

    /** 新代码入口 */
    val colors: LiyanColors get() = state

    // ---- 兼容属性（语义命名保持与 4.4.0 一致，值改由 tokens 决定） ----
    val Bg: Color get() = state.bg
    val Surface: Color get() = state.surface
    val Surface2: Color get() = state.surfaceRaised
    val Line: Color get() = state.outlineSubtle
    val Text: Color get() = state.textPrimary
    val Text2: Color get() = state.textSecondary
    val Text3: Color get() = state.textTertiary
    val Cream: Color get() = state.brand
    val CreamDim: Color get() = state.brandDim
    val Danger: Color get() = state.danger
    /** 旧命名 `Mint` 实际语义是"成功/正向" */
    val Mint: Color get() = state.success
    val Glow: Color get() = state.glow

    /** 切换主题：整套语义色板替换，触发一次重组（不做逐属性 if/else） */
    fun apply(mode: ThemeMode, systemDark: Boolean = true, accent: Accent = this.accent) {
        this.mode = mode
        this.accent = accent
        val dark = when (mode) {
            ThemeMode.NIGHT -> true
            ThemeMode.DUSK -> true
            ThemeMode.DAY -> false
            ThemeMode.FOLLOW -> systemDark
        }
        state = when {
            mode == ThemeMode.DUSK -> duskColors(accent)
            dark -> darkColors(accent)
            else -> lightColors(accent)
        }
    }

    val isDark: Boolean get() = state.isDark

    /** 当前强调色 id，设置页用来显示选中态 */
    val accentId: String get() = accent.id
}

/**
 * 强调色。
 *
 * 只换"品牌三色"（brand / brandDim / 容器底），不动可读性骨架 ——
 * 换色是为了情绪，不是为了把界面重新调一遍对比度。
 * 亮色模式下的四个值都按 07 §3.1 校过对比度（≥4.5:1）。
 */
enum class Accent(
    val id: String,
    val label: String,
    val dark: Color,
    val dim: Color,
    val light: Color,
    val lightDim: Color
) {
    AMBER("amber", "鎏金", Color(0xFFF1D287), Color(0xFFC8A95F), Color(0xFF705411), Color(0xFF755B1B)),
    CLAY("clay", "珊瑚", Color(0xFFFF9E86), Color(0xFFD47762), Color(0xFF8A382C), Color(0xFF8B4236)),
    OLIVE("olive", "青柠", Color(0xFFD5EB91), Color(0xFFA9BE6B), Color(0xFF4F641B), Color(0xFF556A21)),
    ROSE("rose", "冰粉", Color(0xFFF3B1D0), Color(0xFFC587A5), Color(0xFF833C5B), Color(0xFF874564)),
    BLUE("blue", "冰川", Color(0xFF88C8FF), Color(0xFF5C9ED1), Color(0xFF16557F), Color(0xFF205E88)),
    TEAL("teal", "折光青", Color(0xFF75E7D3), Color(0xFF4CB9A8), Color(0xFF0E665A), Color(0xFF176D61)),
    VIOLET("violet", "极光紫", Color(0xFFD1B8FF), Color(0xFFA288D0), Color(0xFF60438F), Color(0xFF674C96)),
    MOSS("moss", "苔光", Color(0xFFB9E49C), Color(0xFF8DB875), Color(0xFF46642C), Color(0xFF4D6B33));

    companion object {
        fun of(id: String?): Accent = entries.firstOrNull { it.id == id } ?: TEAL
    }
}

/** 兼容旧调用的尺寸常量。新代码请用 [Spacing] / [Sizes] / [Radius]。 */
@Deprecated("改用 Spacing / Sizes / Radius 语义令牌", ReplaceWith("Spacing"))
object Dimens {
    val screenH = Spacing.gutter
    val gapXs = Spacing.xs
    val gapSm = Spacing.sm
    val gapMd = Spacing.lg
    val gapLg = Spacing.xl
    val radiusPill = Radius.xl
    val radiusCard = Radius.card

    /** 仅用于确实需要"一个像素级细线"的少数位置 */
    val hairline = 0.8.dp
}
