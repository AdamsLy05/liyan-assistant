/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing

/**
 * 纸面组件（P1「Ink & Paper」的材质与分区语法）。
 *
 * 【这一组为什么存在】
 * 审计 B1：全站 80 处 `RoundedCornerShape` + 0.6dp 描边 + surface 底 = **唯一卡片语法**，
 * 于是五页第一屏看起来是同一个模板换了内容。取消卡片之后，版面靠三件事分区：
 *  1. **极轻的横线**（[Hairline] / [SectionRule]）——不是描边，是"折痕"；
 *  2. **材质**（[paperGrain]）——让大片底色不空，但看不出图案；
 *  3. **印记**（[DateRule] / [InkSeal]）——日期与状态落在纸上的方式。
 *
 * 【材质为什么这么做】
 * 不用图片、不引依赖（R4）：一次生成 72dp 见方的**确定性噪点**位图，然后用
 * `TileMode.Repeated` 平铺。整屏只多一个 draw call；噪点是静态的，不与动画抢帧，
 * 也不影响截图回归的稳定性（同一 seed → 同一张图）。
 *
 * 【亮暗两套是分别设计的】（01 §3.5）
 * 亮色用**墨点**（近黑，4.5% 透明度）——像纸的纤维；
 * 暗色用**亮点**（白，3% 透明度）——像夜里的颗粒。直接照抄同一套会得到"脏"而不是"纸"。
 */

/** 纸纹平铺单元边长（dp）。太小会看出重复，太大浪费显存 */
private const val GRAIN_TILE_DP = 72

/** 噪点密度：按单元面积折算的点数系数（决定"颗粒感"浓不浓，与透明度是两件事） */
private const val GRAIN_DENSITY = 0.9f

/**
 * 在绘制内容**背后**铺一层纸纹。
 *
 * 绘制顺序：本修饰符要写在 `background()` **之后** ——
 * `Modifier.background(colors.bg).paperGrain()`。反过来写会把噪点盖在底色下面，看不见。
 *
 * @param intensity 强度倍率（1 = 主题默认）。0 表示不画（截图对比、低性能场景可用）。
 */
@Composable
fun Modifier.paperGrain(intensity: Float = 1f): Modifier {
    val colors = LocalLiyanColors.current
    val alpha = colors.paperGrainAlpha * intensity
    if (alpha <= 0.001f) return this
    val density = LocalDensity.current
    val brush: Brush = remember(density.density, colors.isDark, alpha) {
        grainBrush(
            dark = colors.isDark,
            alpha = alpha,
            cellPx = (GRAIN_TILE_DP * density.density).toInt()
        )
    }
    return this.drawWithCache {
        onDrawBehind { drawRect(brush) }
    }
}

/**
 * 造一张"噪点瓦片"并包成可平铺的画刷。
 *
 * 为什么用线性同余伪随机而不是 `Random`：必须**确定性**。截图回归里同一处像素每次都得一样，
 * 否则每跑一次都是"有差异"，回归就废了（提案 §9 K7）。
 */
private fun grainBrush(dark: Boolean, alpha: Float, cellPx: Int): Brush {
    val size = cellPx.coerceIn(48, 192)
    val bitmap = ImageBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply {
        // 亮点在暗底上才是"纸"，墨点在亮底上才是"纤维"
        color = if (dark) Color.White else Color.Black
        this.alpha = alpha
    }
    var seed = 0x9E3779B9.toInt()
    fun next(): Int {
        seed = seed * 1664525 + 1013904223
        return seed and 0x7FFFFFFF
    }
    val count = (size * size * GRAIN_DENSITY / 1000f).toInt().coerceIn(120, 2400)
    repeat(count) {
        // 1/16px 的坐标精度：细到看不出是圆点，只留下"不匀"
        val x = (next() % (size * 16)) / 16f
        val y = (next() % (size * 16)) / 16f
        val r = 0.35f + (next() % 8) / 10f
        canvas.drawCircle(Offset(x, y), r, paint)
    }
    return ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
}

/**
 * 一条分区横线。
 *
 * 厚度取 `Sizes.hairline`（0.8dp）——比 1dp 描边更轻，密集出现时不会把版面切成格子。
 * 它**不承载信息**，所以不加语义节点（读屏用户不需要听到"分隔线"）。
 */
@Composable
fun Hairline(
    modifier: Modifier = Modifier,
    color: Color = LocalLiyanColors.current.hairline
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(Sizes.hairline)
            .background(color)
    )
}

/**
 * 章节小标 + 横线（设置页/统计页去卡片后的分区头）。
 *
 * 与卡片标题的区别：它是**版面上的字**，不是"框里的标题"。
 * 字距放大到 1.4sp、字号用 caption 档、颜色三级 —— 退到背景里，让内容成为主角（01 §3.2）。
 *
 * @param trailing 行尾附加内容（如"共 12 条"、操作按钮），不改变标题基线
 */
@Composable
fun SectionRule(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = LocalLiyanColors.current
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                lineHeight = LiyanType.caption.lineHeight,
                fontWeight = LiyanType.label.fontWeight,
                letterSpacing = 1.4.sp
            )
            Spacer(Modifier.weight(1f))
            trailing?.invoke(this)
        }
        Spacer(Modifier.height(Spacing.sm))
        Hairline()
    }
}

/**
 * 日期分区（书信式）：`———— 12 月 8 日 · 周一 ————`
 *
 * 聊天页的日期分隔用它，而不是"一个居中的灰色胶囊"：胶囊是卡片语法的残余，
 * 而一条压在文字里的日期线，是纸面版式的自然结果（提案 §2.6）。
 *
 * 线的两侧各自 `weight(1f)`：日期居中的方式由线长决定，而不是靠 `textAlign` 猜。
 */
@Composable
fun DateRule(
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiyanColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Hairline(Modifier.weight(1f), colors.hairline)
        Text(
            text = label,
            color = colors.textTertiary,
            fontSize = LiyanType.caption.fontSize,
            lineHeight = LiyanType.caption.lineHeight,
            letterSpacing = 1.2.sp,
            modifier = Modifier.padding(horizontal = Spacing.md)
        )
        Hairline(Modifier.weight(1f), colors.hairline)
    }
}

/**
 * 印记（小方章）：`今天` / `未读` / `已完成`。
 *
 * 为什么不是胶囊：胶囊已经被全站用作"筛选 chip"，再做状态标记就分不清
 * "这是可点的筛选"还是"这是不可点的状态"（审计 B5：一个圆点背了 5 种含义）。
 * 方章 + 极小圆角 + 1dp 底，读起来是"盖上去的"，不是"可点的"。
 */
@Composable
fun InkSeal(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = LocalLiyanColors.current.mark
) {
    Box(
        modifier
            .background(color.copy(alpha = 0.10f), RoundedCornerShape(Radius.xs / 3))
            .padding(horizontal = Spacing.sm, vertical = Spacing.xxs)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = LiyanType.caption.fontSize,
            lineHeight = LiyanType.caption.lineHeight,
            fontWeight = LiyanType.label.fontWeight,
            letterSpacing = 0.6.sp
        )
    }
}

/** 一组竖排内容，统一节奏（大区块之间用 24，条目之间用 12） */
@Composable
fun PaperGroup(
    spacing: Dp = Spacing.md,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing), content = content)
}

/*
 * 行内/竖排留白沿用 AppControls.kt 的 `HGap` / `VGap`（同一包里已有，不重复定义）。
 * 这里只补一个"纸面留白"的语义包装，用它标记"这一处留白是版式节奏，不是控件间距"。
 */

/** 版式留白（纸面节奏）：区块之间 24、条目之间 12 */
@Composable
fun PaperGap(height: Dp = Spacing.xl) {
    Spacer(Modifier.height(height))
}
