/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.ToolAuditEntity
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.AppTopBar
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 清理粒度：全清 / 只留近 30 天。用枚举而不是布尔，避免"false 指哪一个"的歧义 */
private enum class Cleanup { ALL, KEEP_30 }

/** 只保留近 N 天那条入口用的天数 */
private const val KEEP_DAYS = 30

/**
 * 工具审计日志。
 *
 * 只读列表：谁、什么时候、调了什么、参数、结果、有没有经过你确认。
 * 这是"模型到底动了什么"的唯一证据，所以不做任何美化加工，原样列。
 *
 * 【5.0.2 起多了清理入口】这张表原来只增不减 —— 对"当证据"是优点，对隐私是缺点：
 * 早期版本落库的 argsJson / resultSummary 里可能含未脱敏正文，长期留着等于持续保存个人内容
 * （09 §6 日志保留周期、§7.3 删除能力）。所以给出两个**必须二次确认**的操作，
 * 并且不提供"自动清理"：什么时候删、删多少，由用户自己决定。
 */
@Composable
fun AuditScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<ToolAuditEntity>>(emptyList()) }
    var reload by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Cleanup?>(null) }

    LaunchedEffect(reload) {
        rows = runCatching { AppGraph.audits.recent(200) }.getOrDefault(emptyList())
    }

    fun runCleanup(kind: Cleanup) {
        scope.launch {
            try {
                val deleted = withContext(Dispatchers.IO) {
                    when (kind) {
                        Cleanup.ALL -> AppGraph.audits.clearAll()
                        Cleanup.KEEP_30 -> AppGraph.audits.clearOlderThan(KEEP_DAYS)
                    }
                }
                feedback = when (kind) {
                    Cleanup.ALL ->
                        if (deleted == 0) context.getString(R.string.audit_toast_cleared)
                        else context.getString(R.string.audit_toast_cleared_n, deleted)
                    Cleanup.KEEP_30 ->
                        if (deleted == 0) context.getString(R.string.audit_toast_keep_none, KEEP_DAYS)
                        else context.getString(R.string.audit_toast_keep_n, deleted, KEEP_DAYS)
                }
                reload++
            } catch (e: Exception) {
                // 失败必须说出来：不能吞掉异常还提示"已清理"（09 §7.3）
                feedback = context.getString(R.string.audit_toast_failed, e.javaClass.simpleName)
            }
        }
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏统一到 AppTopBar：原来手写 Row + AppBackButton + 12dp + 标题/副标题两行，
            // 组件内部复刻同一套数字（16dp × 10dp、间距 12dp、17sp Medium），副标题走 subtitle 插槽
            AppTopBar(
                title = stringResource(R.string.settings_audit),
                onBack = onBack,
                subtitle = {
                    Text(
                        stringResource(R.string.audit_subtitle, rows.size),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                    )
                }
            )

            // 清理入口（09 §7.3）：只有这两个；没有自动清理，也没有"隐藏即删除"
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CleanupAction(
                    text = stringResource(R.string.audit_keep30, KEEP_DAYS),
                    danger = false
                ) { pending = Cleanup.KEEP_30 }
                Spacer(Modifier.width(4.dp))
                CleanupAction(text = stringResource(R.string.audit_clear_all), danger = true) {
                    pending = Cleanup.ALL
                }
                Spacer(Modifier.weight(1f))
            }
            Text(
                stringResource(R.string.audit_note),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                lineHeight = 15.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )

            if (rows.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.audit_empty), color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rows, key = { it.id }) { a -> AuditCard(a) }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }

        feedback?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(2000)
                feedback = null
            }
            AppToast(
                text = msg,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 40.dp)
            )
        }
    }

    pending?.let { kind ->
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    if (kind == Cleanup.ALL) stringResource(R.string.audit_dialog_clear_title)
                    else stringResource(R.string.audit_dialog_keep_title, KEEP_DAYS),
                    fontSize = LiyanType.bodyLarge.fontSize
                )
            },
            text = {
                Text(
                    // 这句是这条清理入口的**依据与后果**，不许改写、不许省（09 §7.3）
                    if (kind == Cleanup.ALL) {
                        stringResource(R.string.audit_dialog_clear_body, rows.size)
                    } else {
                        stringResource(R.string.audit_dialog_keep_body, KEEP_DAYS, rows.size, KEEP_DAYS)
                    },
                    fontSize = LiyanType.label.fontSize,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    runCleanup(kind)
                }) {
                    Text(
                        if (kind == Cleanup.ALL) stringResource(R.string.audit_confirm_clear)
                        else stringResource(R.string.audit_confirm_keep),
                        color = colors.danger
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) {
                    Text(stringResource(R.string.settings_delete_cancel), color = colors.textTertiary)
                }
            }
        )
    }
}

/**
 * 清理操作（与 AppTextButton 同一套尺寸与触控规范：≥48dp + Role.Button + 点击提示）。
 *
 * 单独一个而不是直接用 AppTextButton：**破坏性操作必须有视觉区分**（05 §5.4），
 * 而 AppTextButton 只支持强调色/次级色两种，没有"危险"这一档。
 */
@Composable
private fun CleanupAction(text: String, danger: Boolean, onClick: () -> Unit) {
    val colors = LocalLiyanColors.current
    Box(
        Modifier
            .heightIn(min = Sizes.touchTarget)
            .widthIn(min = 56.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = text, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = LiyanType.label,
            color = if (danger) colors.danger else colors.textSecondary
        )
    }
}

@Composable
private fun AuditCard(a: ToolAuditEntity) {
    val colors = LocalLiyanColors.current
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(a.toolName, color = colors.textPrimary, fontSize = LiyanType.label.fontSize, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(8.dp))
            Text(
                if (a.ok) stringResource(R.string.audit_ok) else stringResource(R.string.audit_fail),
                color = if (a.ok) colors.success else colors.danger,
                fontSize = LiyanType.caption.fontSize
            )
            if (a.riskLevel != "READ") {
                Spacer(Modifier.width(6.dp))
                Text(
                    if (a.confirmed) stringResource(R.string.audit_confirmed)
                    else stringResource(R.string.audit_cancelled),
                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                )
            }
            Spacer(Modifier.weight(1f))
            Text(stamp(a.createdAt), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        }
        Spacer(Modifier.height(6.dp))
        Text(a.argsJson.take(180), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp)
        Spacer(Modifier.height(3.dp))
        Text(a.resultSummary.take(120), color = colors.textSecondary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp)
    }
}

private val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA)
private fun stamp(ms: Long) = fmt.format(Date(ms))
