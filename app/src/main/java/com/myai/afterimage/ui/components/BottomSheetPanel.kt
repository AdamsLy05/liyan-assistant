/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.myai.afterimage.R
import com.myai.afterimage.ui.theme.LiyanShapes
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing

/**
 * 底部弹层（全站统一的那一种）。
 *
 * 【为什么不各自用 AlertDialog】模型切换、消息菜单都是"对当前对象做一件事"的动作面板 ——
 * 属于同一类交互，各写各的会导致出场方式、圆角、遮罩深浅全不一样。
 *
 * 【为什么从底部】动作面板是拇指要够的东西；从下往上滑入，关闭反向滑出（退出比进入快）。
 *
 * 【5.0.0 无障碍与返回修复】（依据 03 §5.1 返回优先级、07 §5.4 焦点与朗读）
 *  - **补 `BackHandler`**：以前弹层开着时按返回，事件会漏到抽屉/路由栈，出现"一次返回关两层"；
 *    现在最上层弹层优先消费返回（03 §5.1 第 1 条）。
 *  - **补 `paneTitle`**：读屏进入弹层时先报"这是什么面板"。
 *  - **补焦点**：打开时把焦点移进面板，而不是留在背后的列表上。
 *  - 遮罩从 `pointerInput` 改为 `clickable` + `clearAndSetSemantics`：点外部关闭依然有效，
 *    但读屏不会停在一个"没有名字的空节点"上（07 §2.3）。
 */
@Composable
fun BoxScope.BottomSheetPanel(
    visible: Boolean,
    onDismiss: () -> Unit,
    /** 面板标题：给读屏用（例如"模型切换"）。空串表示纯动作面板 */
    title: String = "",
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    val focusRequester = remember { FocusRequester() }
    val closeScrimLabel = stringResource(R.string.sheet_close)

    // 返回优先级：最上层临时界面先关（03 §5.1）
    BackHandler(enabled = visible) { onDismiss() }

    // 焦点进入面板，关闭后由触发控件重新获得焦点（这里只做进入，避免抢焦点崩溃）
    LaunchedEffect(visible) {
        if (visible) runCatching { focusRequester.requestFocus() }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(motion.tween(motion.standard)),
        exit = fadeOut(motion.tween(motion.feedback))
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClickLabel = closeScrimLabel,
                    onClick = onDismiss
                )
                .clearSemanticsForScrim()
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = motion.tween(motion.emphasized),
            initialOffsetY = { it }
        ),
        exit = slideOutVertically(
            animationSpec = motion.tween(motion.standard),
            targetOffsetY = { it }
        ),
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(LiyanShapes.sheetTop)
                .background(colors.surface)
                .focusRequester(focusRequester)
                .focusable()
                .semantics { if (title.isNotBlank()) paneTitle = title }
                .navigationBarsPadding()
                .padding(
                    start = Spacing.gutter,
                    end = Spacing.gutter,
                    top = Spacing.sm,
                    bottom = Spacing.lg
                )
        ) {
            // 抓手条：告诉用户"这块可以往下拖走"（纯装饰，不朗读）
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = Spacing.md)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.outlineSubtle)
                    .clearSemanticsForScrim()
            )
            if (title.isNotBlank()) {
                Text(
                    title,
                    style = LiyanType.title,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = Spacing.sm)
                )
            }
            content()
        }
    }
}

/** 纯装饰节点：从语义树里摘掉，避免读屏读到空节点（07 §3.3） */
private fun Modifier.clearSemanticsForScrim(): Modifier =
    this.then(Modifier.clearAndSetSemantics {})
