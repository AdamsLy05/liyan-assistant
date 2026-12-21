/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 自适应基座（07 §6.1：按窗口空间设计，而不是按设备型号）。
 *
 * 【为什么这个文件必须存在】
 * 审计 G1：`WindowBreaks` / `WindowClass` 在 5.0.9 里只有定义、**全工程零引用** ——
 * 断点是"文档性存在"，运行时没有任何页面按窗口宽度重排。大屏上每一页都只是被拉宽：
 * 聊天正文一行 45 字、设置页标签与值分列两端、统计页两格各自 380dp 而数字孤零零漂在中间。
 *
 * 这里补三件最小必要的东西，不加任何依赖（R2：不引 material3-window-size-class）：
 *  1. [rememberWindowClass]：把 `LocalConfiguration.screenWidthDp` 折成三档；
 *  2. [ContentWidth] + [ContentColumn]：**内容**有行宽上限并居中（容器仍占满，背景不被切断）；
 *  3. [columnsFor]：同一份网格在不同档位给不同列数。
 *
 * 【为什么用 `LocalConfiguration` 而不是 `BoxWithConstraints`】
 * `LocalConfiguration.screenWidthDp` 在窗口尺寸变化时（分屏拖动、折叠屏展开、旋转）会刷新并触发重组，
 * 语义正是"这个窗口现在有多宽"；而 `BoxWithConstraints` 拿到的是**父容器**给的约束，
 * 在抽屉/弹层里会得到"容器宽"而不是"窗口宽"，用它做断点会把嵌套组件误判成小屏。
 * 代价是 `screenWidthDp` 是整数 dp（不精确到像素），对断点判断完全够用。
 *
 * 【为什么不在断点里改"信息架构"】
 * Expanded 下的"抽屉常驻侧栏"需要动导航栈与返回语义（审计 P5 红线），
 * 不属于本轮；本轮只做**同一套信息架构下的重排**（行宽、列数、分栏），风险可控、可逐页回退。
 */
@Composable
fun rememberWindowClass(): WindowClass {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return remember(widthDp) { WindowBreaks.classOf(widthDp.dp) }
}

/**
 * 内容宽度语义。
 *
 * 三个值不是"随手拍的三个数"，而是按**中文阅读行长**倒推的：
 * 15sp 正文一行 34–40 个汉字约 640–760dp；超过 40 字回扫就开始丢行（审计 C1）。
 *  - [reading] 长文/聊天正文：640dp（约 34 字/行）；
 *  - [standard] 列表与设置：720dp（列表项左右两端距离仍在一次眼跳内）；
 *  - [form] 表单/编辑：560dp（单列输入，视线不横跨）；
 *  - [wide] 图表：880dp（图表需要横向空间，但不应无限拉宽）。
 */
object ContentWidth {
    val reading: Dp = 640.dp
    val standard: Dp = 720.dp
    val form: Dp = 560.dp
    val wide: Dp = 880.dp
}

/**
 * 同一份网格在不同窗口档位下的列数。
 *
 * 为什么给默认值：大多数调用点只关心"手机上 2 列"，中/大屏的合理值几乎总是递增，
 * 不必每次都写三遍（写了也只是重复同一个数字）。
 */
fun columnsFor(
    windowClass: WindowClass,
    compact: Int,
    medium: Int = compact + 1,
    expanded: Int = medium + 1
): Int = when (windowClass) {
    WindowClass.Compact -> compact
    WindowClass.Medium -> medium
    WindowClass.Expanded -> expanded
}.coerceAtLeast(1)

/**
 * 内容列：**内容**限宽居中，容器仍占满可用宽度。
 *
 * 与 `Modifier.contentMaxWidth`（`ui/components/ResponsiveWidth.kt`）的分工：
 *  - 那个是**修饰符**，贴到 `LazyColumn` 上，不改变调用点的父子结构（滚动列表用它）；
 *  - 这个是**容器**，用于固定高度/表单类页面（关于、编辑记录、设置分组），
 *    它自己会居中，调用点不必再包一层 Box。
 *
 * 注意：不要在 [ContentColumn] 里再放一个 `LazyColumn` 而不给高度 —— 嵌套滚动容器会得到
 * 无界高度约束并抛异常。滚动页面请直接用 `Modifier.contentMaxWidth()`。
 */
@Composable
fun ContentColumn(
    modifier: Modifier = Modifier,
    maxWidth: Dp = ContentWidth.standard,
    horizontal: Dp = Spacing.gutter,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .fillMaxWidth()
                .padding(horizontal = horizontal),
            verticalArrangement = verticalArrangement,
            horizontalAlignment = horizontalAlignment,
            content = content
        )
    }
}
