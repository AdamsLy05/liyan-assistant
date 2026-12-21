/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.myai.afterimage.system.SensoryEvent
import com.myai.afterimage.system.SensoryOrchestrator
import com.myai.afterimage.R
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing

/**
 * 基础控件层（Primitives / Basic Components）。
 *
 * 规范依据：05 §8（组件分级与职责）、§9（组件 API 与状态设计）、§9.6（Modifier 约定）；
 *          07 §4（触控目标）、§5（语义）、§2.2（不只用颜色表达状态）。
 *
 * 为什么要有这一层：审计发现全工程 `semantics` / `role` / `minimumInteractiveComponentSize`
 * **零命中** —— 不是某几个按钮漏了标签，而是"语义层"根本没建。所以先把这些基础控件补齐，
 * 页面再逐个换过来；比在每个页面手写一遍断言可靠得多。
 */

/**
 * 触控目标下限（07 §4.1：48dp）。
 *
 * 用法：视觉尺寸可以小，但**可点区域**必须够大 ——
 * 加在可点容器上，而不是加在图标的 `size()` 上。
 */
@Composable
fun Modifier.a11yTarget(): Modifier = this.minimumInteractiveComponentSize()

/**
 * 图标按钮（全站统一）。
 *
 * - 触控目标 ≥ 48dp（07 §4.1）
 * - 必填 [contentDescription]：图标按钮是"操作性图标"，不许为空（07 §3.3）
 * - 暴露 `Role.Button` 与点击提示（07 §5.1）
 */
@Composable
fun AppIconButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    visualSize: Dp = Sizes.iconButtonVisual,
    background: Color? = null,
    borderColor: Color? = null,
    tint: Color? = null,
    content: @Composable () -> Unit
) {
    val colors = LocalLiyanColors.current
    Box(
        modifier
            .a11yTarget()
            .size(visualSize)
            .clip(CircleShape)
            .then(if (background != null) Modifier.background(background) else Modifier)
            .then(
                if (borderColor != null) Modifier.border(BorderStroke(Sizes.hairline, borderColor), CircleShape)
                else Modifier
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides (tint ?: colors.textPrimary)
        ) { content() }
    }
}

/** 二级页统一返回按钮：42dp 视觉 + 48dp 触控，语义"返回上一级" */
@Composable
fun AppBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null
) {
    val colors = LocalLiyanColors.current
    val backDesc = description ?: stringResource(R.string.settings_back)
    AppIconButton(
        contentDescription = backDesc,
        onClick = onBack,
        modifier = modifier.padding(start = Spacing.lg, top = Spacing.md, bottom = Spacing.sm),
        tint = colors.textPrimary
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(Sizes.iconLg))
    }
}

/**
 * 文字按钮（胶囊形）。
 *
 * 替代全工程 `Text(...).clickable{}` 的写法：那种写法既没有角色，也常常只有 24–34dp 高。
 */
@Composable
fun AppTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    contentDescription: String? = null
) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val fg = when {
        !enabled -> colors.disabledContent
        emphasized -> colors.brand
        else -> colors.textSecondary
    }
    val shape = if (emphasized) CircleShape else androidx.compose.foundation.shape.RoundedCornerShape(Radius.sm)
    Box(
        modifier
            .heightIn(min = Sizes.touchTarget)
            .widthIn(min = 56.dp)
            .clip(shape)
            .then(
                if (emphasized) Modifier.background(colors.brandContainer) else Modifier
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription ?: text,
                onClick = {
                    SensoryOrchestrator.emit(context, SensoryEvent.CONFIRM)
                    onClick()
                }
            )
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = LiyanType.label, color = fg)
    }
}

/**
 * 设置开关行（替代"文字当开关"）。
 *
 * 状态由 `Switch` + `toggleable(role = Switch)` 双重表达：语义与视觉都有，
 * 不再只靠强调色深浅（07 §2.2 / §7）。
 */
@Composable
fun AppSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.sm))
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = {
                    SensoryOrchestrator.emit(context, SensoryEvent.TOGGLE)
                    onCheckedChange(it)
                }
            )
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = LiyanType.subtitle,
                color = if (enabled) colors.textPrimary else colors.disabledContent
            )
            if (subtitle != null) {
                Spacer(Modifier.size(Spacing.xxs))
                Text(subtitle, style = LiyanType.caption, color = colors.textTertiary)
            }
        }
        Spacer(Modifier.size(Spacing.md))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.bg,
                checkedTrackColor = colors.brand,
                uncheckedThumbColor = colors.textTertiary,
                uncheckedTrackColor = colors.surfaceRaised,
                uncheckedBorderColor = colors.outlineStrong
            )
        )
    }
}

/**
 * 区块标题。
 *
 * `heading()` 让读屏可以按标题跳读（07 §5.4 朗读顺序）。
 */
@Composable
fun AppSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val colors = LocalLiyanColors.current
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.gutter, vertical = Spacing.sm)
            .semantics(mergeDescendants = true) { heading() }
    ) {
        Text(title, style = LiyanType.title, color = colors.textPrimary)
        if (subtitle != null) {
            Spacer(Modifier.size(Spacing.xxs))
            Text(subtitle, style = LiyanType.caption, color = colors.textTertiary)
        }
    }
}

/**
 * 轻提示（Toast 的语义版）。
 *
 * 用 `liveRegion = Polite` 让读屏播报结果，而不是"画面上闪了一下就没了"（07 §5.2 / §7）。
 * 需要用户决策的反馈不用这个，用可撤销的 Snackbar 形态。
 */
@Composable
fun AppToast(
    text: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiyanColors.current
    Box(
        modifier
            .clip(CircleShape)
            .background(colors.surfaceRaised)
            .border(BorderStroke(Sizes.hairline, colors.outlineSubtle), CircleShape)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
            .semantics { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = LiyanType.label, color = colors.textPrimary)
    }
}

/**
 * 进度条语义包装（07 §5.2：加载要能被读屏理解）。
 * 手绘进度条一律用这个包一层，别让读屏只读到一个空 Box。
 */
fun Modifier.progressSemantics(progress: Float, label: String): Modifier =
    this.semantics(mergeDescendants = true) {
        contentDescription = "$label ${(progress.coerceIn(0f, 1f) * 100).toInt()}%"
    }

/** 水平排布的小间距工具，避免页面各写 Spacer(Modifier.size(...)) 时数字乱飞 */
@Composable
fun HGap(width: Dp = Spacing.sm) = Spacer(Modifier.size(width))

@Composable
fun VGap(height: Dp = Spacing.sm) = Spacer(Modifier.size(height))

/** 行内小标签（用于"·"分隔的元信息） */
@Composable
fun MetaRow(vararg parts: String, color: Color? = null) {
    val colors = LocalLiyanColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        parts.filter { it.isNotBlank() }.forEachIndexed { i, s ->
            if (i > 0) Text("·", style = LiyanType.caption, color = colors.textTertiary)
            Text(s, style = LiyanType.caption, color = color ?: colors.textTertiary)
        }
    }
}
