/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 内容最大宽度（自适应第一步）。
 *
 * 规范依据：07 §6.1（按窗口空间设计，而不是按设备型号）、§6.2（大屏应提高信息组织效率，
 * 而不是"只把手机布局拉宽"）；提案见 `文档\理砚助手\设计与研究\设计提案-2026-12-08.md` §2.6（P1 单栏居中）。
 *
 * 为什么需要这一条：手机上一行排 20~30 个汉字是舒服的，970dp 的平板把 LazyColumn 拉满，
 * 一行能排到 60 个字，回行会丢行 —— 这时"变宽"不是升级，是降级。所以先只做一件事：
 * 让**内容**有行宽上限，并在容器里居中。
 *
 * 【为什么不是 BoxWithConstraints】
 * 本函数的签名返回 `Modifier`，是要贴在现有列表上的；`BoxWithConstraints` 是"包住内容"的组件，
 * 需要一个 `content: @Composable` 槽 —— 用它就得在每个调用点外面再套一层 Box 并改写列表的父子结构，
 * 与"只加一个修饰符、不改调用点结构"的目标冲突。
 *
 * 【为什么用 layout 而不是 widthIn(max).padding(两侧等宽)】
 * 两者都能"限宽 + 居中"，区别在**用什么宽度算两侧留白**：
 *  - 用 `LocalConfiguration.screenWidthDp` 算：拿到的是整个窗口宽度，一旦这段修饰符被放进比窗口窄的
 *    容器（抽屉、分栏、弹层），留白会按窗口算 → 把内容挤成一条；而且窗口宽度与真实可用宽度不是一回事。
 *  - 用 `LayoutModifier` 算：测到的就是**当前父容器真正给到的宽度**（`constraints`），
 *    留白 = (可用宽度 − 上限) / 2，任何嵌套层级都成立。
 * 所以这里取了后者：语义上就是"widthIn(max) + 居中"，只是把"max"落在真实可用宽度上而不是窗口宽度上。
 *
 * 【手机（<600dp）行为完全不变】
 * 可用宽度 ≤ [max] 时走**原样透传**分支：用原封不动的 `constraints` 测量、偏移 0，
 * 既不插留白也不改测量约束 —— 与没加这个修饰符时的布局完全一致。
 *
 * 用法：
 * ```
 * LazyColumn(modifier = Modifier.fillMaxSize().contentMaxWidth()) { … }
 * ```
 * @param max 内容最大宽度，默认 720dp（15sp 正文约一行 40 个汉字，仍在舒适阅读区间内）。
 */
@Composable
fun Modifier.contentMaxWidth(max: Dp = 720.dp): Modifier = this.layout { measurable, constraints ->
    val maxPx = max.roundToPx()
    /**
     * 【6.1.0 修正：这里的判断原来是反的】
     * 旧写法是 `if (maxWidth != Constraints.Infinity || maxWidth <= maxPx) { 透传 }`。
     * `Constraints.Infinity == Int.MAX_VALUE`，而 `fillMaxSize()` 之后的任何列表拿到的都是**有界**宽度，
     * 于是 `!= Infinity` 恒真 → 永远走透传，限宽分支根本不可达 —— 这个修饰符从写下来那天起就是 no-op。
     * 正确条件是"**无界**（画不出来，别硬限）或本来就窄于上限 → 原样透传"，
     * 其余（有界且宽于上限）才进入限宽 + 居中。
     */
    if (constraints.maxWidth == androidx.compose.ui.unit.Constraints.Infinity || constraints.maxWidth <= maxPx) {
        // 手机 / 任何窄于上限的容器 / 无界约束：原样透传，行为与没加这个修饰符完全一致
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.placeRelative(0, 0)
        }
    } else {
        // 大屏：内容最多 maxPx，父容器仍占满可用宽度，内容水平居中
        val placeable = measurable.measure(
            constraints.copy(
                minWidth = minOf(constraints.minWidth, maxPx),
                maxWidth = maxPx
            )
        )
        layout(constraints.maxWidth, placeable.height) {
            placeable.placeRelative((constraints.maxWidth - placeable.width) / 2, 0)
        }
    }
}
