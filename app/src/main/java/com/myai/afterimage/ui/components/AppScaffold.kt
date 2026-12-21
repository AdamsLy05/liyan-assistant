/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.myai.afterimage.R
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Spacing

/**
 * 顶栏纵向内边距。
 *
 * 10dp 是既有二级页的历史值，[Spacing] 里没有这一档（4/8/12/16/24/32）。
 * 令牌没有就不硬套最近的 8dp 或 12dp —— 那会让顶栏高度变化 2dp × 2。此值要收进令牌，
 * 必须在同一批里改掉所有页面，否则会出现 8/10/12 三档并存。
 */
private val TopBarVerticalPadding = 10.dp

/**
 * 二级页顶栏（Composite 组件）。
 *
 * 规范依据：05 §8.1（组件分级）、§9.7（Slot API）、§10.1（何时应该抽象）、
 *          07 §4.1（返回按钮的 48dp 触控目标由 [AppBackButton] 保证）。
 *
 * 【为什么要有它】二级页顶栏在工程里被手写了十来遍，写法分两族：
 *  - A 族：`AppBackButton` + 12dp + 标题（工具审计 / 自定义页面 ×2 / 背景音乐 / 账号）；
 *  - B 族：42dp 实心圆返回 + 16dp×10dp 内边距（关于 / 工作区 / 倒数日·题库·相册）。
 * 两族**视觉本来就不同**（A 是无底图标，B 是描边实心圆），所以没有合成一个组件，
 * 而是两个函数共用同一套几何：[AppTopBar] 收 A 族，[AppTopBarSolid] 收 B 族。
 * 二者行内边距、按钮后间距、标题字号字重完全同源（16dp×10dp / 12dp / 17sp Medium），
 * 只有返回按钮和标题起点不同（A 的按钮自带 16dp 起始内边距 → 标题 92dp；B 没有 → 标题 76dp）。
 *
 * A 族的每个数字都从现有页面量出来固化在这里：行内边距 16dp × 10dp；返回按钮的盒子是 64dp × 68dp
 * （48dp 触控目标 + 它自带的 16dp 起始 / 12dp 上 / 8dp 下内边距）；按钮后留 12dp，所以标题从 92dp 处起排；
 * 标题 17sp Medium；标题下可挂一行说明；行尾放 actions。顶栏总高 88dp（68 + 上下各 10）。
 * 这套数字半点没改 —— 换组件前后同一页的顶栏像素位置一致。
 *
 * 【为什么标题不直接 `style = LiyanType.title`】整份 TextStyle 带 `lineHeight = 24sp` 与
 * `letterSpacing = 0.2sp`，而现有 A 族页面只写了 `fontSize` + `fontWeight`（行高走字体默认 ≈1.2 倍）。
 * 换成整份 style 会让标题行盒高 1.2–3.6sp，标题基线在 68dp 高的行内容里上移约 1–2dp —— 那是"改视觉"。
 * 所以这里从令牌里只取字号与字重，行高/字距保持现状；将来要统一行高，改这一处即可。
 *
 * 【故意不做的三件事】
 *  1. 不加 `statusBarsPadding()`：各页在自己的 Column 上已经加过，重复加会多顶一层。
 *  2. 不画背景：顶栏是透明的，底色由页面给（有的页顶栏下面紧接着就是列表）。
 *  3. 不改语义：本次是纯结构收口，读屏朗读结果与改动前逐字一致（要不要把标题标成
 *     heading() 是另一件事，会改变读屏的跳读顺序，需单独确认）。
 *
 * @param title 标题文字（必填，字号/字重取自 [LiyanType.title]）
 * @param onBack 返回动作；为 null 时不画返回按钮，标题直接贴 16dp 起始内边距
 * @param subtitle 标题下方的说明行插槽。**故意不统一字号**：现有三页分别是 11sp、12sp、
 *                 12sp + 单行省略，写死一个字号必然改视觉，所以样式由调用点给，这里只统一"在标题下面"这个结构
 * @param actions 行尾操作区（"新建""添加"等），原有元素原样搬进来，不删不缩
 */
@Composable
fun AppTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: (@Composable ColumnScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = TopBarVerticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            AppBackButton(onBack = onBack)
            Spacer(Modifier.width(Spacing.md))
        }
        // 标题列吃满剩余宽度：原来各页要么写 Column(Modifier.weight(1f))，要么写
        // "Column + Spacer(weight(1f))" 两个节点。两种在视觉上等价（文字起始对齐、行尾元素贴右），
        // 这里统一成前者，少一个占位节点。
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = LiyanType.title.fontSize,
                fontWeight = LiyanType.title.fontWeight
            )
            subtitle?.invoke(this)
        }
        actions()
    }
}

/**
 * 实心圆返回按钮的**视觉直径**（B 族历史值 42dp）。
 *
 * 为什么不塞进 `Sizes` 令牌：那里 `iconButtonVisual` 是 40dp（A 族在用），没有 42dp 这一档。
 * 42dp 不是"新的全站标准"，而是 B 族三处页面长期以来的实际值 —— 本次任务是**复刻现状**，
 * 不是统一尺寸。收成组件内私有常量，是为了让本文件里"42"只出现一次；
 * 真要在全站统一（40 或 42），得同时改 A 族 5 个页面，那是视觉决策，不在本次范围。
 *
 * 触控目标仍是 48dp：视觉小、可点区域大，由 [AppIconButton] 内部的 `a11yTarget()` 撑开。
 */
private val TopBarSolidBackVisual = 42.dp

/**
 * 二级页顶栏 · 实心圆返回变体（B 族）。
 *
 * 规范依据：05 §8.1（Composite 组件分级）、§9.7（Slot API）、§10.1（何时应该抽象）、
 *          §10.2（何时不应该抽象 —— A/B 两族外观与语义都不同，所以是**两个函数**而不是一个 `variant` 参数）、
 *          07 §4.1（返回按钮 48dp 触控目标）、§5.1（语义四要素）。
 *
 * 【它复刻的是谁】B 族原本在三个地方各手写一遍，本次按"只收口、不动像素"合并到这里：
 *  - `ui/AboutScreen.kt` 的顶栏 Row（标题「关于理砚」，无 actions）；
 *  - `ui/WorkspaceScreen.kt` 的顶栏 Row（标题「工作区」+ 路径副标题 + 刷新按钮）；
 *  - `ui/ExtraScreens.kt` 的 `ScreenHeader`（倒数日 / 题库 / 相册三页共用）。
 *
 * 【量到的实际值，一个都没改】
 *  - 行内边距：水平 16dp（[Spacing.lg]）× 垂直 10dp（[TopBarVerticalPadding]，与 A 族同一档）；
 *  - 返回按钮：视觉 42dp 实心圆（`surface` 底 + `outlineSubtle` 描边 + 居中 `ArrowBack`），
 *    触控盒 48dp（`a11yTarget()`）—— 所以**行内容高 48dp**，顶栏总高 = 48 + 10 + 10 = **68dp**；
 *    肉眼看到的"圆 + 上下留白"这一带是 42 + 20 = 62dp（同一件事的两种量法，别当成两个值）；
 *  - 按钮后间距：12dp（[Spacing.md]）；
 *  - 标题起点 x = 16 + 48 + 12 = **76dp**（按圆左沿算则是 16 + 3dp 居中余量 = 19dp；按 42dp 圆宽算的
 *    "70dp" 是漏掉了触控盒比视觉圆宽 6dp 的居中余量）；
 *  - 标题：`LiyanType.title` 的**字号 17sp + 字重 Medium**，行高/字距**不取**整份 style
 *    （理由与 [AppTopBar] 完全相同：整份 style 带 lineHeight 24sp / letterSpacing 0.2sp，
 *    会让标题行盒高 1.2–3.6sp，属于"改视觉"）；
 *  - 语义：`contentDescription = "返回上一级"`，与原三处逐字一致。
 *
 * 【为什么另开一个函数，而不是给 [AppTopBar] 加 `variant`】两族差别不只是"有没有底"：
 * A 族的按钮自带 16dp 起始内边距、标题从 92dp 起排。做成 `variant` 参数会让 A 族的 5 个页面
 * （工具审计 / 自定义页面 ×2 / 背景音乐 / 账号）也一起卷进同一条代码路径 —— 本次任务是"只替换 B 族三处"，
 * 一旦 A 族出现 1dp 漂移就是回归。所以两族各自一个函数，几何数字同源、注释互相指认。
 *
 * 【故意不做的三件事】（与 [AppTopBar] 同一套理由）
 *  1. 不加 `statusBarsPadding()`：三个调用页自己的 Column 上已经有了，重复加会多顶一层。
 *  2. 不画背景：顶栏透明，底色由页面给。
 *  3. 不给标题加 `heading()`：会改变读屏跳读顺序，需单独决策。
 *
 * @param title 标题文字（字号/字重取自 [LiyanType.title]，与 B 族现状一致）
 * @param onBack 返回动作；为 null 时不画返回按钮，标题直接贴 16dp 起始内边距（与 [AppTopBar] 同义）
 * @param subtitle 标题下方的说明行插槽，**样式由调用点给**：B 族里只有工作区用到（10sp + 单行省略）
 * @param actions 行尾操作区（工作区的"刷新"按钮），原有元素原样搬进来，不删不缩
 */
@Composable
fun AppTopBarSolid(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: (@Composable ColumnScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = TopBarVerticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            // 与 AppBackButton 同一控件（48dp 触控 + Role.Button + "返回上一级"），
            // 只是不叠它内置的 16dp 起始内边距（外层 Row 已经给了 16dp），并换成实心圆外观
            AppIconButton(
                // 文案走资源（中英各一份）：组件里写死中文会让"跟随系统语言"在英文机上露出中文
                contentDescription = stringResource(R.string.settings_back),
                onClick = onBack,
                visualSize = TopBarSolidBackVisual,
                background = colors.surface,
                borderColor = colors.outlineSubtle,
                tint = colors.textPrimary
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = colors.textPrimary)
            }
            Spacer(Modifier.width(Spacing.md))
        }
        // 标题列吃满剩余宽度：原 B 族三处要么"Text + Spacer(weight(1f))"、要么"Column(weight(1f))"，
        // 在"标题起始对齐、行尾元素贴右"上等价，统一成后者（Column 吃权重），少一个占位节点
        // （与 [AppTopBar] 同一处理）。
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = LiyanType.title.fontSize,
                fontWeight = LiyanType.title.fontWeight
            )
            subtitle?.invoke(this)
        }
        actions()
    }
}
