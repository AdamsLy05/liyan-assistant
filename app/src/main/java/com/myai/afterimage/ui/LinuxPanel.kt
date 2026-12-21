/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
@file:Suppress("ProduceStateDoesNotAssignValue") // 赋值写在 if 分支里，检测器只认无条件赋值；运行时一定赋值
package com.myai.afterimage.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.domain.Skills
import com.myai.afterimage.linux.LinuxRuntime
import com.myai.afterimage.linux.LinuxState
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.progressSemantics
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置页里的「Linux 环境」区块。
 *
 * 装好之前，所有需要 shell 的工具都会返回"未安装"，所以这里是**能力开关**，
 * 不是一个可选的花活：装完助手才能跑 python/装包/批量处理。
 *
 * 下载 29MB 走三个镜像（清华 → 南大 → 官方），失败保留已下载的部分，
 * 也可以从本地文件导入（把 tar.gz 先下到手机里，用文件选择器指过来）。
 */
@Composable
fun LinuxSection(onOpenWorkspace: () -> Unit, toast: (String) -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by AppGraph.linux.state.collectAsStateWithLifecycle()
    var confirmWipe by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        // 交给 LinuxRuntime 自己的作用域：这里只是发起，不随页面销毁而中断
        AppGraph.linux.installFromInBackground(uri)
        scope.launch {
            // 只负责把状态变化翻译成一句 toast
            kotlinx.coroutines.delay(400)
            importing = false
            toast(context.getString(R.string.linux_started_import))
        }
    }

    val busy = state is LinuxState.Preparing ||
        state is LinuxState.Downloading ||
        state is LinuxState.Unpacking || importing

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(listOf(colors.surface, colors.surfaceRaised.copy(alpha = 0.45f)))
            )
            .border(0.7.dp, colors.outlineSubtle.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(8.dp).clip(CircleShape).background(
                    when (state) {
                        is LinuxState.Ready -> colors.success
                        is LinuxState.Failed -> colors.danger
                        else -> colors.brandDim
                    }
                )
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.linux_builtin), color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
            Spacer(Modifier.weight(1f))
            Text(AppGraph.linux.describe(), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        }

        Spacer(Modifier.height(6.dp))
        Text(
            if (!LinuxRuntime.archSupported())
                stringResource(R.string.linux_arch_unsupported)
            else stringResource(R.string.linux_intro),
            color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp
        )

        val s = state
        when (s) {
            is LinuxState.Downloading -> {
                Spacer(Modifier.height(10.dp))
                ProgressBar(fraction = if (s.total > 0) s.read.toFloat() / s.total else 0f)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (s.total > 0) "${s.read / 1024 / 1024} / ${s.total / 1024 / 1024} MB · ${s.percent}%"
                    else "${s.read / 1024 / 1024} MB",
                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                )
            }
            is LinuxState.Unpacking -> {
                Spacer(Modifier.height(10.dp))
                ProgressBar(fraction = 0.6f)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.linux_unpacking, s.done),
                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                )
            }
            is LinuxState.Failed -> {
                Spacer(Modifier.height(8.dp))
                Text(s.message, color = colors.danger, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp)
            }
            else -> Unit
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!AppGraph.linux.installed()) {
                PillButton(
                    text = if (busy) stringResource(R.string.linux_busy) else stringResource(R.string.linux_install),
                    enabled = !busy && LinuxRuntime.archSupported(),
                    primary = true
                ) {
                    AppGraph.linux.installInBackground()
                    toast(context.getString(R.string.linux_download_started))
                }
                PillButton(
                    text = if (importing) stringResource(R.string.record_importing)
                    else stringResource(R.string.linux_import_local),
                    enabled = !busy
                ) {
                    picker.launch(arrayOf("application/gzip", "application/x-gzip", "application/octet-stream", "*/*"))
                }
            } else {
                PillButton(text = stringResource(R.string.linux_reinstall), enabled = !busy) {
                    AppGraph.linux.installInBackground()
                    toast(context.getString(R.string.linux_rebuild_started))
                }
                PillButton(text = stringResource(R.string.linux_wipe_rootfs), enabled = !busy) { confirmWipe = true }
            }
            PillButton(
                text = stringResource(R.string.settings_workspace),
                primary = !AppGraph.linux.installed()
            ) { onOpenWorkspace() }
        }

        Spacer(Modifier.height(10.dp))
        // 技能数量：读目录，放 IO，别在重组里做文件系统调用
        val skillCount by androidx.compose.runtime.produceState(-1, state) {
            value = withContext(Dispatchers.IO) { runCatching { Skills.list().size }.getOrDefault(0) }
        }
        val skillLine =
            if (skillCount < 0) stringResource(R.string.linux_skill_loading)
            else stringResource(R.string.linux_skill_count, skillCount)
        Text(
            // 5.0.2：技能目录改到应用私有目录（filesDir/skills），文案不能再写 workspace/skills
            skillLine + stringResource(R.string.linux_skill_note),
            color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
        )
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.linux_wipe_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = {
                Text(
                    stringResource(R.string.linux_wipe_note),
                    fontSize = LiyanType.label.fontSize, lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppGraph.linux.wipe()
                    confirmWipe = false
                    toast(context.getString(R.string.linux_wiped))
                }) { Text(stringResource(R.string.linux_wipe_confirm), color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) {
                    Text(stringResource(R.string.settings_delete_cancel), color = colors.textTertiary)
                }
            }
        )
    }
}

/** 细进度条：Downloading 用真实比例，Unpacking 是"进行中"的占位动画 */
@Composable
private fun ProgressBar(fraction: Float) {
    val colors = LocalLiyanColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(colors.surfaceRaised)
            // 07 §5.2：手绘进度条不能只画颜色，读屏要能念出"下载进度 NN%"
            .progressSemantics(fraction, stringResource(R.string.linux_download_progress))
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                .height(4.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(colors.brand, colors.brandDim)))
        )
    }
}

@Composable
private fun PillButton(
    text: String,
    enabled: Boolean = true,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Box(
        Modifier
            .clip(CircleShape)
            .background(
                when {
                    !enabled -> Brush.horizontalGradient(
                        listOf(colors.surfaceRaised.copy(alpha = 0.4f), colors.surfaceRaised.copy(alpha = 0.4f))
                    )
                    primary -> Brush.horizontalGradient(listOf(colors.brand, colors.brandDim))
                    else -> Brush.horizontalGradient(listOf(colors.surfaceRaised, colors.surface))
                }
            )
            .border(0.6.dp, colors.outlineSubtle.copy(alpha = 0.7f), CircleShape)
            .bounceClick(enabled = enabled, scaleDown = 0.94f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text,
            color = when {
                !enabled -> colors.textTertiary
                primary -> colors.bg
                else -> colors.textSecondary
            },
            fontSize = LiyanType.caption.fontSize
        )
    }
}
