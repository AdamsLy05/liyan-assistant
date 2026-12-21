/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.R
import com.myai.afterimage.ui.theme.Easings
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Spacing
import com.myai.afterimage.viewmodel.ToolStep

/**
 * 任务卡。
 *
 * 之前那一行"执行了 N 步：最后一句"信息量不够：看不出哪步失败、哪步慢。
 * 这里做成分步卡片，默认只露一行（任务进行中时是"最后一步在跑"），
 * 点开才铺开每步的名字、摘要、成败、耗时。
 *
 * 折叠是刻意的：一次任务十几步，全铺开会把整段回答挤到屏幕外。
 */
@Composable
fun TaskCard(
    steps: List<ToolStep>,
    running: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    if (steps.isEmpty() && !running) return
    // 【默认收起】执行中也不自动铺开：一张几十行高的卡片挂在输入栏上方，聊天气泡全被顶走。
    // 想知道细节的点一下；不想知道的，一行"第 3 步 · 执行命令"就够了。
    var open by remember { mutableStateOf(false) }
    val arrow by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = motion.tween(motion.standard, Easings.standard),
        label = "taskArrow"
    )

    val failed = steps.count { !it.ok }
    val last = steps.lastOrNull()

    Column(
        modifier
            .fillMaxWidth()
            // 【去卡片】这一步以前是"渐变底 + 0.6dp 描边 + 圆角"的第三张卡。
            // 纸面版式里它是一条**工具带**：上下各一条分区线，失败时上线变红（状态仍然看得出来，
            // 但不再靠"整块染色"）。横向留白与正文对齐（20dp），看起来像正文的一条注脚。
            .animateContentSize(
                animationSpec = motion.tween(motion.standard, Easings.standard)
            )
    ) {
        Hairline(
            color = if (failed > 0) colors.danger.copy(alpha = 0.55f) else colors.hairline
        )
        Row(
            Modifier
                .fillMaxWidth()
                .bounceClick(scaleDown = 0.99f) { open = !open }
                .padding(horizontal = Spacing.gutter, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusDot(running = running, failed = failed > 0)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    headLine(steps.size, running, last, failed),
                    color = colors.textSecondary,
                    fontSize = LiyanType.caption.fontSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (last != null && !open) {
                    // 收起时也要有信息量：运行中显示它正在输出的那一行，结束后显示结论
                    val tail = if (last.running) {
                        last.output.trimEnd().lines().lastOrNull { it.isNotBlank() } ?: last.summary
                    } else last.summary
                    Text(
                        tail,
                        color = colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = if (open) stringResource(R.string.chat_collapse) else stringResource(R.string.chat_expand),
                tint = colors.brandDim.copy(alpha = 0.8f),
                modifier = Modifier.size(12.dp).rotate(arrow + 180f)
            )
        }

        Reveal(open = open) {
            Column(
                Modifier.padding(start = Spacing.gutter, end = Spacing.gutter, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                steps.forEachIndexed { i, step ->
                    // 照 dsh-Go 的 tool_row：**每一步默认只是一行 32dp**，
                    // 只把"正在跑的那一步"自动摊开——其余全收起，否则一次十几步会糊成一片。
                    StepRow(step, defaultOpen = step.running && i == steps.lastIndex)
                }
            }
        }
        // 收口线：展开时它是"工具带"的下边界；收起时与上线一起把这一行夹住
        Hairline(
            color = if (failed > 0) colors.danger.copy(alpha = 0.35f) else colors.hairline
        )
    }
}

/**
 * 一步工具调用。
 *
 * 解剖照 dsh-Go 的 `tool_row.dart`：
 * ```
 * ▣ 运行 · flutter test                   0.8s  ✓
 * ▣ 编辑 · lib/login.dart                 +18 −4
 * ```
 * 一行放"动作 + 参数摘要 + 耗时 + 成败"，点这一行才在下面长出输出井
 * （最高 200dp，内部可滚 —— 长输出不该把整张卡撑爆）。
 *
 * 默认是否展开由调用方给：**只有正在跑的那一步**自动摊开，
 * 用户点过之后以用户的选择为准（[toggled]）。
 */
@Composable
private fun StepRow(step: ToolStep, defaultOpen: Boolean) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    // 用户手动点过之后记住他的选择；重新跑一轮（index 变）时回到默认
    var toggled by remember(step.index) { mutableStateOf<Boolean?>(null) }
    val open = toggled ?: defaultOpen
    val hasOutput = step.output.isNotBlank()
    val arrow by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = motion.tween(motion.feedback, Easings.standard),
        label = "stepArrow"
    )
    val scroll = rememberScrollState()

    // semantics/clickable 的 lambda 不是 @Composable，文案必须先在这里取好
    val stepStateDesc = when {
        step.running -> stringResource(R.string.task_state_running, step.label)
        step.ok -> stringResource(R.string.task_state_ok, step.label, step.elapsedText)
        else -> stringResource(R.string.task_state_fail, step.label)
    }
    val outputLabel = if (hasOutput) {
        if (open) stringResource(R.string.task_hide_output) else stringResource(R.string.task_show_output)
    } else null

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                // 07 §2.2 / §5.1：每一步的成败不能只靠"勾/叉 + 颜色"表达，必须能被读屏读到
                .semantics(mergeDescendants = true) {
                    stateDescription = stepStateDesc
                }
                .clip(RoundedCornerShape(Radius.xs))
                .clickable(
                    enabled = hasOutput,
                    role = Role.Button,
                    onClickLabel = outputLabel
                ) { toggled = !open }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            step.running -> colors.brand
                            step.ok -> colors.success
                            else -> colors.danger
                        }
                    )
            )
            Spacer(Modifier.width(8.dp))
            Text(step.label, color = colors.textPrimary, fontSize = LiyanType.caption.fontSize)
            Spacer(Modifier.width(6.dp))
            Text(
                step.summary,
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            if (step.running) {
                Text(stringResource(R.string.task_running), color = colors.brandDim, fontSize = LiyanType.caption.fontSize)
            } else {
                Text(step.elapsedText, color = colors.textTertiary.copy(alpha = 0.8f), fontSize = LiyanType.caption.fontSize)
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (step.ok) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    tint = if (step.ok) colors.success else colors.danger,
                    modifier = Modifier.size(11.dp)
                )
            }
            if (hasOutput) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = outputLabel,
                    tint = colors.brandDim.copy(alpha = 0.6f),
                    modifier = Modifier.size(11.dp).rotate(arrow + 180f)
                )
            }
        }

        Reveal(open = open && hasOutput) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 13.dp, top = 3.dp, bottom = 4.dp)
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(colors.bg.copy(alpha = 0.6f))
                    .border(0.5.dp, colors.outlineSubtle.copy(alpha = 0.6f), RoundedCornerShape(Radius.sm))
                    // 长输出在井里自己滚，卡片高度封顶
                    .heightIn(max = 200.dp)
                    .verticalScroll(scroll)
                    .padding(horizontal = 9.dp, vertical = 7.dp)
            ) {
                Text(
                    step.output.trimEnd(),
                    color = colors.textSecondary,
                    fontSize = LiyanType.caption.fontSize,
                    lineHeight = 14.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                )
            }
        }
    }
}

/** 运行中：呼吸的月点；有失败：常亮红点 */
@Composable
private fun StatusDot(running: Boolean, failed: Boolean) {
    val colors = LocalLiyanColors.current
    if (running) {
        val t = rememberInfiniteTransition(label = "taskDot")
        val k by t.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "taskDotAlpha"
        )
        Box(
            Modifier.size(7.dp).clip(CircleShape)
                .background(colors.brand.copy(alpha = k))
        )
    } else {
        Box(
            Modifier.size(7.dp).clip(CircleShape)
                .background(if (failed) colors.danger else colors.success.copy(alpha = 0.9f))
        )
    }
}

@Composable
private fun headLine(count: Int, running: Boolean, last: ToolStep?, failed: Int): String = when {
    count == 0 && running -> stringResource(R.string.task_head_preparing)
    running -> stringResource(R.string.task_head_running, count, last?.label ?: "")
    failed > 0 -> stringResource(R.string.task_head_failed, count, failed)
    else -> stringResource(R.string.task_head_done, count)
}
