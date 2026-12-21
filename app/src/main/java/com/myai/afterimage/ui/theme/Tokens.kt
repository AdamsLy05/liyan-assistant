/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 设计令牌 · 语义层（Design Tokens）
 *
 * 规范依据：05《设计系统与组件架构》§4（Token 分层与语义命名）、§5（语义颜色、深浅色分别设计）、
 *          §7（间距/尺寸/形状系统）；07《无障碍》§3（对比度）。
 *
 * 三层结构：
 *  1. **原始值**：本文件 `Raw` 里的一次性色值，外面不许再写死颜色。
 *  2. **语义令牌**：[LiyanColors] / [Spacing] / [Radius] / [Size] / [Elevation] / [Opacity] / [Border]。
 *  3. **组件令牌**：组件内部按需组合语义令牌（如 `shapeField = Radius.md`），不再各自拍数字。
 *
 * 为什么单独开这个文件而不是继续堆在 [Palette] 里：
 *  - Palette 是可变全局单例（历史包袱，几十处引用），规范 05 §13.1 要求主题入口集中、业务页不自己判断颜色；
 *  - 现在把"值"收进不可变 [LiyanColors]，由 Theme 通过 CompositionLocal 提供；
 *  - Palette 保留为**只读兼容门面**（标记 @Deprecated），旧调用点逐步迁移，不必一次性改 40 个文件。
 */

// ---------------------------------------------------------------- 原始值

/** 原始色板。**只允许本文件引用**；业务代码一律使用语义令牌。 */
private object Raw {
    // 暗色（暖黑）
    /**
     * 底色由 #14110E 提到 #1A1613（用户三次提到"夜间底太沉"，本轮按"大点五全部做"执行）。
     *
     * 只抬这一个原始值：`darkSurface` / `darkSurfaceRaised` 保持原位，层级仍靠明度差 + 卡片描边表达。
     * 手算（WCAG 2.1 相对亮度）：L 0.005813 → 0.008404；
     *  - surface/bg 由 1.077:1 收窄到 1.029:1（次序仍成立：L(bg) < L(surface) < L(surfaceRaised)）；
     *  - textTertiary/bg 5.34:1 → 5.11:1、textPrimary/bg 15.59:1 → 14.90:1，均仍 ≥4.5:1。
     */
    val darkBg = Color(0xFF060B10)
    val darkSurface = Color(0xFF0B141B)
    val darkSurfaceRaised = Color(0xFF14232C)
    val darkSurfaceSunken = Color(0xFF03070A)
    val darkLine = Color(0xFF20343E)
    val darkText = Color(0xFFE7F5F4)
    val darkText2 = Color(0xFFAEC4C6)
    /** 原 #7E7366 对 bg 仅 4.06:1 → 规范 07 §3.1 要求正文 4.5:1，提到 5.34:1（底色抬到 #1A1613 后实测 5.11:1，仍达标） */
    val darkText3 = Color(0xFF7D979C)
    val darkDanger = Color(0xFFFF8F7D)
    val darkSuccess = Color(0xFF72E3C0)
    val darkWarning = Color(0xFFF3CF78)

    // 亮色（暖纸）
    val lightBg = Color(0xFFEDF5F4)
    val lightSurface = Color(0xFFF8FCFB)
    val lightSurfaceRaised = Color(0xFFFFFFFF)
    val lightSurfaceSunken = Color(0xFFDCE8E6)
    val lightLine = Color(0xFFC7D8D5)
    val lightText = Color(0xFF0C1A1D)
    /** 比 textTertiary 更深一档：二级文字必须比三级"更强"，否则层级是反的（对比度也需 ≥4.5） */
    val lightText2 = Color(0xFF3C5559)
    /** 原 #A1968A 对 bg 仅 2.62:1 → 提到 5.23:1 */
    val lightText3 = Color(0xFF526A6E)
    /** 原 #B4523F 仅 4.50:1（临界）→ 提到 5.61:1 */
    val lightDanger = Color(0xFFA63A2E)
    /** 原 #4F7D5C 4.29:1 → 提到 5.55:1 */
    val lightSuccess = Color(0xFF16634E)
    val lightWarning = Color(0xFF7A5B13)

    const val SCRIM_ALPHA = 0.62f

    /**
     * 分区横线（`hairline` 语义位）的取值。
     *
     * 为什么不是"把 outlineSubtle 直接用"：outlineSubtle 还要承担卡片描边、较重的分隔；
     * 取消卡片语法之后，页面上出现的是**大量极轻的分区线**，它必须比描边再弱一档，
     * 否则一页七八条线会把版面切碎（01 §3.1"有效留白，而不是平均留白"）。
     *
     *  - 亮色：暖纸上的铅笔线，取 lightLine 的 70% 不透明度 → 与底色同族，不抢文字；
     *  - 暗色：不用"深线"（深底上的深线等于没画），改用极低透明白 —— 只在内容需要
     *    "一条分界"时给一丝亮边，比亮色更弱。两种模式各自的取值是**分别设计**的（01 §3.5）。
     */
    val lightHairline = lightLine.copy(alpha = 0.7f)
    val darkHairline = Color(0x14FFFFFF)

    /**
     * 墨色块（`ink` 语义位）：承载"印章 / 强调实体"的实心块。
     *
     * 与 textPrimary 同源但**独立成位**：文字色将来要跟着可读性走，墨色块要跟着材质走，
     * 两者不该被一次调色连带绑死。今天取值相同（亮=近黑墨、暗=近白墨），语义已经分开。
     */
    val lightInk = Color(0xFF0C1A1D)
    val darkInk = Color(0xFFE7F5F4)

    /**
     * 纸纹强度（0 表示不画）。
     *
     * 为什么用 alpha 而不是"图案"：材质只能被"感觉到"，不能被抓着看。
     * 亮纸 4%、暗纸 3% —— 暗色下同样的噪声会显得更脏，所以更低一档（不是同一值照抄）。
     */
    const val LIGHT_GRAIN_ALPHA = 0.045f
    const val DARK_GRAIN_ALPHA = 0.03f
}

// ---------------------------------------------------------------- 语义颜色

/**
 * 语义色板。
 *
 * 命名规则（05 §4.1）：表达**用途**而不是色相或数值。
 * 所以是 `textTertiary` 而不是 `gray3`，是 `danger` 而不是 `red`。
 */
@Immutable
data class LiyanColors(
    val isDark: Boolean,
    val atmosphere: ThemeAtmosphere,
    val atmosphereTop: Color,
    val atmosphereBottom: Color,
    val atmosphereGlow: Color,
    val atmosphereFar: Color,
    val atmosphereNear: Color,
    val atmosphereMist: Color,
    /** 页面底 */
    val bg: Color,
    /** 内容承载表面（卡片/输入栏底） */
    val surface: Color,
    /** 比 surface 更高一层（浮层、选中药丸） */
    val surfaceRaised: Color,
    /** 比 bg 更沉（凹陷区、图表底） */
    val surfaceSunken: Color,
    /** 装饰性分隔线（非信息性，允许低对比） */
    val outlineSubtle: Color,
    /** 交互控件边界（输入框、可选中的框）——对比度 ≥3:1 */
    val outlineStrong: Color,
    /** 一级文字（正文/标题） */
    val textPrimary: Color,
    /** 二级文字（说明、副标题） */
    val textSecondary: Color,
    /** 三级文字（时间戳、单位、极弱提示） */
    val textTertiary: Color,
    /** 品牌强调（可点元素、选中态、图表主色） */
    val brand: Color,
    /** 品牌强调的次级（用于次要数据、图标） */
    val brandDim: Color,
    /** 品牌强调的容器背景（选中药丸、chip 底） */
    val brandContainer: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    /** 信息/知识类模块的冷色强调，不承担正文色。 */
    val info: Color,
    /** 工具/创造类模块的辅助强调，不承担正文色。 */
    val creative: Color,
    /** 遮罩层（模态、抽屉背后的压暗） */
    val scrim: Color,
    /** 发光/呼吸光晕（只用于氛围，不承载信息） */
    val glow: Color,
    /** 禁用态前景 */
    val disabledContent: Color,
    /** 禁用态容器 */
    val disabledContainer: Color,
    /** 焦点环（键盘/无障碍焦点） */
    val focusRing: Color,
    /**
     * 分区横线（**极轻**的信息性分隔）。取消卡片语法后，页面靠它分区。
     *
     * 允许带 alpha（它不是文字也不是控件边界）：07 §3.1 的 4.5:1 / 3:1 约束针对
     * "承载信息的文字"与"可交互边界"，装饰性分隔线不在其内；但仍不能"看不见"，
     * 所以取值都在底色上可辨（亮 0.7×outlineSubtle、暗 8% 白）。
     */
    val hairline: Color,
    /** 墨色块（印章、强调实体）；与 textPrimary 分位，见 [darkColors] 注释 */
    val ink: Color,
    /**
     * 印记色：日期章、下划线、"这里有一处被记下"的标记。
     *
     * 与 [brand] 分开是因为两者用途不同：brand 是"可点/可选中"，mark 是"已经被记下"。
     * 今天取值同源（都用强调色），但任何一个未来要改，不必连带另一个。
     */
    val mark: Color,
    /** 纸纹强度（0 = 不画）。材质强度是主题属性，不是页面属性。 */
    val paperGrainAlpha: Float,
) {
    /** 选中/强调用的半透明底 */
    fun brandTint(alpha: Float = 0.14f): Color = brand.copy(alpha = alpha)
}

enum class ThemeAtmosphere {
    PAPER,
    DUSK,
    INK
}

/** 暗色语义色板 */
fun darkColors(accent: Accent): LiyanColors = LiyanColors(
    isDark = true,
    atmosphere = ThemeAtmosphere.INK,
    atmosphereTop = Color(0xFF0D2029),
    atmosphereBottom = Color(0xFF020508),
    atmosphereGlow = Color(0xFF7FE7DA),
    atmosphereFar = Color(0xFF1D5361),
    atmosphereNear = Color(0xFF030A0E),
    atmosphereMist = Color(0xFFB7D8D8),
    bg = Raw.darkBg,
    surface = Raw.darkSurface,
    surfaceRaised = Raw.darkSurfaceRaised,
    surfaceSunken = Raw.darkSurfaceSunken,
    outlineSubtle = Raw.darkLine,
    outlineStrong = Raw.darkText3,
    textPrimary = Raw.darkText,
    textSecondary = Raw.darkText2,
    textTertiary = Raw.darkText3,
    brand = accent.dark,
    brandDim = accent.dim,
    brandContainer = accent.dark.copy(alpha = 0.16f),
    danger = Raw.darkDanger,
    success = Raw.darkSuccess,
    warning = Raw.darkWarning,
    info = Color(0xFF78BFFF),
    creative = Color(0xFFFF9DCA),
    scrim = Color.Black.copy(alpha = Raw.SCRIM_ALPHA),
    glow = accent.dark.copy(alpha = 0.16f),
    disabledContent = Raw.darkText3.copy(alpha = 0.45f),
    disabledContainer = Raw.darkSurfaceRaised.copy(alpha = 0.55f),
    focusRing = accent.dark,
    hairline = Raw.darkHairline,
    ink = Raw.darkInk,
    mark = accent.dark,
    paperGrainAlpha = Raw.DARK_GRAIN_ALPHA,
)

/** 亮色语义色板（**独立设计**，不是把暗色反过来 —— 05 §5.2） */
fun lightColors(accent: Accent): LiyanColors = LiyanColors(
    isDark = false,
    atmosphere = ThemeAtmosphere.PAPER,
    atmosphereTop = Color(0xFFFAFFFD),
    atmosphereBottom = Color(0xFFDCEAE7),
    atmosphereGlow = Color(0xFFF4D487),
    atmosphereFar = Color(0xFF8DB0AA),
    atmosphereNear = Color(0xFFB8CBC6),
    atmosphereMist = Color(0xFFFFFFFF),
    bg = Raw.lightBg,
    surface = Raw.lightSurface,
    surfaceRaised = Raw.lightSurfaceRaised,
    surfaceSunken = Raw.lightSurfaceSunken,
    outlineSubtle = Raw.lightLine,
    outlineStrong = Raw.lightText3,
    textPrimary = Raw.lightText,
    textSecondary = Raw.lightText2,
    textTertiary = Raw.lightText3,
    brand = accent.light,
    brandDim = accent.lightDim,
    brandContainer = accent.light.copy(alpha = 0.12f),
    danger = Raw.lightDanger,
    success = Raw.lightSuccess,
    warning = Raw.lightWarning,
    info = Color(0xFF235F8F),
    creative = Color(0xFF8F3F64),
    scrim = Color(0xFF071419).copy(alpha = 0.45f),
    glow = accent.light.copy(alpha = 0.12f),
    disabledContent = Raw.lightText3.copy(alpha = 0.55f),
    disabledContainer = Raw.lightSurfaceSunken.copy(alpha = 0.6f),
    focusRing = accent.light,
    hairline = Raw.lightHairline,
    ink = Raw.lightInk,
    mark = accent.light,
    paperGrainAlpha = Raw.LIGHT_GRAIN_ALPHA,
)

/** 黄昏·暮色：不是暗色的别名，使用暖紫底、琥珀高光和更柔和的层级。 */
fun duskColors(accent: Accent): LiyanColors = LiyanColors(
    isDark = true,
    atmosphere = ThemeAtmosphere.DUSK,
    atmosphereTop = Color(0xFF281A2D),
    atmosphereBottom = Color(0xFF08060C),
    atmosphereGlow = Color(0xFFFFB66D),
    atmosphereFar = Color(0xFF6C365C),
    atmosphereNear = Color(0xFF24162B),
    atmosphereMist = Color(0xFFFFD8B9),
    bg = Color(0xFF100C17),
    surface = Color(0xFF1A1423),
    surfaceRaised = Color(0xFF2A2034),
    surfaceSunken = Color(0xFF08060D),
    outlineSubtle = Color(0xFF46354E),
    outlineStrong = Color(0xFFC8B2C7),
    textPrimary = Color(0xFFFFF4E9),
    textSecondary = Color(0xFFE0CDD5),
    textTertiary = Color(0xFFAE99A7),
    brand = accent.dark,
    brandDim = accent.dim,
    brandContainer = accent.dark.copy(alpha = 0.18f),
    danger = Color(0xFFF3A08A),
    success = Color(0xFFAAC9AB),
    warning = Color(0xFFF4C177),
    info = Color(0xFF8FC4FF),
    creative = Color(0xFFFF9DCB),
    scrim = Color(0xFF0D0A12).copy(alpha = 0.68f),
    glow = Color(0xFFF3A866).copy(alpha = 0.22f),
    disabledContent = Color(0xFFAD98A6).copy(alpha = 0.48f),
    disabledContainer = Color(0xFF3A2D39).copy(alpha = 0.58f),
    focusRing = accent.dark,
    hairline = Color(0x1CFFE5D0),
    ink = Color(0xFFFFF2DF),
    mark = Color(0xFFF4C177),
    paperGrainAlpha = 0.025f
)

val LocalLiyanColors = staticCompositionLocalOf { darkColors(Accent.AMBER) }

// ---------------------------------------------------------------- 间距 / 尺寸 / 形状

/**
 * 间距刻度。
 *
 * 4dp 基准的有限刻度；页面横向留白单独一个 [gutter]，避免每页各写 18/20/22。
 */
object Spacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    /** 页面左右留白（原 `Dimens.screenH`，历史值为 20dp，保持视觉不变） */
    val gutter: Dp = 20.dp
}

/** 尺寸令牌：触控目标、图标层级、常用高度 */
object Sizes {
    /** 07 §4.1：常用触控目标下限 */
    val touchTarget: Dp = 48.dp
    /** 视觉上可以更小、但必须靠 padding 撑到 touchTarget 的图标按钮 */
    val iconButtonVisual: Dp = 40.dp

    val iconSm: Dp = 16.dp
    val iconMd: Dp = 20.dp
    val iconLg: Dp = 24.dp
    val iconXl: Dp = 32.dp

    val topBar: Dp = 56.dp
    val listItemMin: Dp = 56.dp
    val inputMin: Dp = 48.dp
    val hairline: Dp = 0.8.dp

    /** 卡片媒体区比例（宽:高 = 4:3 的倒数） */
    const val mediaAspect: Float = 0.75f
}

/**
 * 形状令牌（06 §7.4）。
 *
 * 圆角表达层级：小控件小圆角、输入中圆角、卡片/面板大圆角、胶囊全圆。
 * 不给所有东西套同一个 18dp —— 那是"千篇一律"的典型来源。
 */
object Radius {
    val xs: Dp = 6.dp
    val sm: Dp = 10.dp
    val md: Dp = 14.dp
    val lg: Dp = 18.dp
    val xl: Dp = 28.dp

    /** 直角：满宽区块、分区线、贴边面板。存在这一档，页面才不必为了"有点圆角"而写 5dp。 */
    val none: Dp = 0.dp

    /** 角色化（组件按角色取，不按数字取） */
    val field: Dp get() = md
    val card: Dp get() = lg
    val sheet: Dp get() = xl
    val chip: Dp get() = xl
    val dialog: Dp get() = lg

    /** 弹层（底部面板、菜单卡）：比卡片再大一点，暗示"浮起" */
    val panel: Dp get() = xl

    /** 分区线 / 满宽分隔块：不给圆角 */
    val rule: Dp get() = none
}

/** 层级（阴影）。深色下尽量靠明度差而不是阴影，见 05 §5.2 */
object Elevation {
    val level0: Dp = 0.dp
    val level1: Dp = 1.dp
    val level2: Dp = 3.dp
    val level3: Dp = 6.dp
}

/** 透明度规则 */
object Opacities {
    const val disabled = 0.38f
    const val hint = 0.6f
    const val scrim = 0.62f
    const val hairline = 0.08f
    const val pressed = 0.12f
}

/** 描边宽度 */
object Borders {
    val hairline: Dp = 0.8.dp
    val regular: Dp = 1.dp
    val emphasis: Dp = 1.4.dp
}

/**
 * 窗口断点（07 §6.1）。
 *
 * 用**最小宽度**判定，不认设备型号；值取 Material 的 600/840 惯例，
 * 但本项目只在明确需要重排的页面使用（聊天页、设置页、图表页）。
 */
object WindowBreaks {
    val compact: Dp = 0.dp
    val medium: Dp = 600.dp
    val expanded: Dp = 840.dp

    fun classOf(width: Dp): WindowClass = when {
        width >= expanded -> WindowClass.Expanded
        width >= medium -> WindowClass.Medium
        else -> WindowClass.Compact
    }
}

enum class WindowClass { Compact, Medium, Expanded }
