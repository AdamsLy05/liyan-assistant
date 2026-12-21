/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.linux.EngineCatalog
import com.myai.afterimage.linux.EngineCategory
import com.myai.afterimage.linux.EngineComponent
import com.myai.afterimage.linux.EngineOperation
import com.myai.afterimage.ui.components.AppGroupDivider
import com.myai.afterimage.ui.components.AppGroupRow
import com.myai.afterimage.ui.components.AppGroupSurface
import com.myai.afterimage.ui.components.AppSectionTitle
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Spacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun isEnglish(): Boolean = Locale.getDefault().language == "en"
private fun text(zh: String, en: String): String = if (isEnglish()) en else zh

private fun bytesLabel(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> String.format(Locale.US, "%.2f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format(Locale.US, "%.0f MB", bytes / 1024.0 / 1024)
    else -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}

@Composable
fun EnginePackagesSection(enabled: Boolean) {
    val colors = LocalLiyanColors.current
    val records by AppGraph.enginePackages.records.collectAsStateWithLifecycle()
    val operation by AppGraph.enginePackages.operation.collectAsStateWithLifecycle()
    var pendingInstall by remember { mutableStateOf<EngineComponent?>(null) }
    var pendingRemove by remember { mutableStateOf<EngineComponent?>(null) }
    var showFullPack by remember { mutableStateOf(false) }
    val running = operation is EngineOperation.Running

    LaunchedEffect(enabled) {
        if (enabled) AppGraph.enginePackages.ensureBase()
    }

    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        AppSectionTitle(
            title = text("按需组件", "Optional components"),
            supporting = text(
                "安装前显示预估大小；依赖自动补齐，下载由 APT 校验并记录 SHA-256。",
                "Estimated size is shown first. APT verifies downloads and the app records SHA-256."
            )
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AppTextButton(
                text = text("完善引擎", "Complete engine"),
                enabled = enabled && !running,
                emphasized = true,
                onClick = { showFullPack = true }
            )
            AppTextButton(
                text = text("刷新清单", "Reload manifest"),
                enabled = !running,
                onClick = AppGraph.enginePackages::reload
            )
        }

        val base = EngineCatalog.base
        val baseRecord = records[base.id]
        AppGroupSurface {
            AppGroupRow(
                title = base.title,
                subtitle = "${base.description}\n" + if (baseRecord != null) {
                    text("已安装 · ${bytesLabel(baseRecord.sizeBytes)}", "Installed · ${bytesLabel(baseRecord.sizeBytes)}")
                } else {
                    text("基础包会在 Linux 就绪后自动安装", "The base package installs automatically after Linux is ready")
                },
                trailingText = if (baseRecord == null) text("安装", "Install") else text("管理", "Manage"),
                showChevron = false,
                onClick = if (enabled && !running) {
                    {
                        if (baseRecord == null) AppGraph.enginePackages.install(setOf(base.id))
                        else pendingRemove = base
                    }
                } else null
            )
        }

        when (val op = operation) {
            EngineOperation.Idle -> Unit
            is EngineOperation.Running -> AppGroupSurface {
                Column(Modifier.padding(Spacing.md)) {
                    Text(
                        text("正在处理：${op.label}", "Working: ${op.label}"),
                        color = colors.textPrimary,
                        style = LiyanType.subtitle
                    )
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        op.output.takeLast(1200).ifBlank { text("准备下载…", "Preparing download…") },
                        color = colors.textTertiary,
                        style = LiyanType.caption,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(Modifier.height(Spacing.sm))
                    AppTextButton(
                        text = text("取消", "Cancel"),
                        onClick = AppGraph.enginePackages::cancel
                    )
                }
            }
            is EngineOperation.Completed -> AppGroupSurface {
                Column(Modifier.padding(Spacing.md)) {
                    Text(op.message, color = colors.success, style = LiyanType.body)
                    AppTextButton(text = text("关闭", "Close"), onClick = AppGraph.enginePackages::clearResult)
                }
            }
            is EngineOperation.Failed -> AppGroupSurface {
                Column(Modifier.padding(Spacing.md)) {
                    Text(op.message, color = colors.danger, style = LiyanType.body)
                    AppTextButton(text = text("关闭", "Close"), onClick = AppGraph.enginePackages::clearResult)
                }
            }
        }

        EngineCategory.entries.filter { it != EngineCategory.BASE }.forEach { category ->
            val items = EngineCatalog.components.filter { it.category == category }
            Column {
                Text(
                    text(category.zh, category.en),
                    color = colors.textSecondary,
                    style = LiyanType.label
                )
                Spacer(Modifier.height(Spacing.xs))
                AppGroupSurface {
                    items.forEachIndexed { index, component ->
                        val record = records[component.id]
                        val state = when {
                            record != null -> text(
                                "已安装 ${record.version} · ${bytesLabel(record.sizeBytes)}",
                                "Installed ${record.version} · ${bytesLabel(record.sizeBytes)}"
                            )
                            else -> text("未安装 · 约 ${bytesLabel(component.estimatedBytes)}", "Not installed · ~${bytesLabel(component.estimatedBytes)}")
                        }
                        AppGroupRow(
                            title = component.title,
                            subtitle = "${component.description}\n$state",
                            trailingText = if (record != null) text("管理", "Manage") else text("安装", "Install"),
                            onClick = {
                                if (!enabled || running) return@AppGroupRow
                                if (record == null) pendingInstall = component else pendingRemove = component
                            }
                        )
                        if (index < items.lastIndex) AppGroupDivider()
                    }
                }
            }
        }
    }

    pendingInstall?.let { component ->
        AlertDialog(
            onDismissRequest = { pendingInstall = null },
            containerColor = colors.surface,
            title = { Text(text("安装 ${component.title}？", "Install ${component.title}?")) },
            text = {
                Column {
                    Text(component.description, color = colors.textSecondary, style = LiyanType.body)
                    Spacer(Modifier.height(Spacing.sm))
                    Text(
                        text(
                            "预估下载：约 ${bytesLabel(component.estimatedBytes)}\n依赖：${component.dependencies.ifEmpty { listOf("无") }.joinToString()}",
                            "Estimated download: ~${bytesLabel(component.estimatedBytes)}\nDependencies: ${component.dependencies.ifEmpty { listOf("none") }.joinToString()}"
                        ),
                        color = colors.textTertiary,
                        style = LiyanType.caption
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingInstall = null
                    AppGraph.enginePackages.install(setOf(component.id))
                }) { Text(text("确认安装", "Install"), color = colors.brand) }
            },
            dismissButton = {
                TextButton(onClick = { pendingInstall = null }) {
                    Text(text("取消", "Cancel"), color = colors.textTertiary)
                }
            }
        )
    }

    pendingRemove?.let { component ->
        val record = records[component.id]
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            containerColor = colors.surface,
            title = { Text(text("管理 ${component.title}", "Manage ${component.title}")) },
            text = {
                Column {
                    Text(
                        record?.let {
                            val installedAt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                                .format(Date(it.installedAt))
                            text(
                                "版本：${it.version}\n安装时间：$installedAt\n已安装 ${bytesLabel(it.sizeBytes)}\n来源：${it.source}\nSHA-256：${it.sha256.take(16)}…",
                                "Version: ${it.version}\nInstalled: $installedAt\nSize: ${bytesLabel(it.sizeBytes)}\nSource: ${it.source}\nSHA-256: ${it.sha256.take(16)}…"
                            )
                        } ?: "",
                        color = colors.textSecondary,
                        style = LiyanType.caption
                    )
                    Spacer(Modifier.height(Spacing.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppTextButton(text = text("更新", "Update"), onClick = {
                            pendingRemove = null
                            AppGraph.enginePackages.update(component.id)
                        })
                        AppTextButton(text = text("卸载", "Uninstall"), onClick = {
                            pendingRemove = null
                            AppGraph.enginePackages.uninstall(component.id)
                        })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingRemove = null }) {
                    Text(text("关闭", "Close"), color = colors.brand)
                }
            }
        )
    }

    if (showFullPack) {
        var selected by remember { mutableStateOf(EngineCatalog.fullSelection) }
        val resolved = EngineCatalog.resolveSelection(selected)
        val total = resolved.sumOf { it.estimatedBytes }
        AlertDialog(
            onDismissRequest = { showFullPack = false },
            containerColor = colors.surface,
            title = { Text(text("完善引擎", "Complete engine")) },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text(
                            "可取消不需要的子项。预估总计：${bytesLabel(total)}。",
                            "Uncheck anything you do not need. Estimated total: ${bytesLabel(total)}."
                        ),
                        color = colors.textSecondary,
                        style = LiyanType.body
                    )
                    Spacer(Modifier.height(Spacing.md))
                    EngineCatalog.components.filterNot { it.id == "base" }.forEach { component ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Checkbox) {
                                    selected = if (component.id in selected) selected - component.id
                                    else selected + component.id
                                }
                                .padding(vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = component.id in selected,
                                onCheckedChange = {
                                    selected = if (it) selected + component.id else selected - component.id
                                }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(component.title, color = colors.textPrimary, style = LiyanType.body)
                                Text(
                                    "${component.description} · ${bytesLabel(component.estimatedBytes)}",
                                    color = colors.textTertiary,
                                    style = LiyanType.caption
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = selected.isNotEmpty(),
                    onClick = {
                        showFullPack = false
                        AppGraph.enginePackages.install(selected)
                    }
                ) {
                    Text(text("安装所选", "Install selected"), color = colors.brand)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFullPack = false }) {
                    Text(text("取消", "Cancel"), color = colors.textTertiary)
                }
            }
        )
    }
}

