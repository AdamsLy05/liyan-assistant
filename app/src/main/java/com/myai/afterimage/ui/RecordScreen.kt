/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.ui.text.font.FontWeight

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.viewmodel.LegacyBackupSource
import com.myai.afterimage.viewmodel.RecordListViewModel

/**
 * 记录页（P3）。
 *
 * 两件事：看已有记录、从旧版备份导入。
 * 刻意没做的：手动逐条编辑（聊天里说一句就能写，再摆一个表单等于两套入口）。
 * 删除也不在这里 —— 删除类操作要单独设计确认流程，P4 再做。
 *
 * 【数据从哪来】列表、搜索过滤、按月分组、账单预览的合计，全部由
 * [RecordListViewModel] 在 IO 线程算完；这里只订阅 `uiState` 并把点击转出去
 * （06 §5.1：Composable 只呈现与转发）。原来的 `AppGraph.records` 直连已删除。
 */
@Composable
fun RecordScreen(onBack: () -> Unit, onAdd: () -> Unit = {}, onEdit: (String) -> Unit = {}) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current

    val vm: RecordListViewModel = viewModel(
        factory = viewModelFactory {
            initializer { RecordListViewModel(AppGraph.records) }
        }
    )
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    // 进页面读一次列表（改前是 remember + LaunchedEffect(Unit)，时机一致）
    LaunchedEffect(Unit) { vm.onEnter() }

    // 弹窗开关是纯界面状态，留在页面
    var importMenu by remember { mutableStateOf(false) }

    // 账单 CSV：支付宝 / 微信导出的都能认（表头自动识别）
    // 页面只负责用 SAF 打开文件；读文本 + 解析 + 按天合并都在 ViewModel 的 IO 线程上做
    val billPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        vm.previewBillCsv(
            read = {
                context.contentResolver.openInputStream(uri)?.use {
                    it.reader(Charsets.UTF_8).readText()
                }
            }
        )
    }

    // 旧版备份：文件名要问 ContentResolver，流的打开也在 IO 线程上（lambda 由 ViewModel 调用）
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        vm.importLegacyBackup(
            open = {
                val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
                } ?: "backup"
                context.contentResolver.openInputStream(uri)?.let { LegacyBackupSource(name, it) }
            }
        )
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏收口到 AppTopBarSolid：标题下的天数说明走 subtitle 插槽、写一天与导入走 actions 插槽，
            // 元素与间距（16×10 行内、按钮后 12dp、行尾 8dp）原样搬运，功能一个没增没减
            AppTopBarSolid(
                title = stringResource(R.string.drawer_record),
                onBack = onBack,
                subtitle = {
                    Text(
                        if (uiState.isEmpty) stringResource(R.string.record_subtitle_empty)
                        else stringResource(R.string.record_subtitle_days, uiState.records.size),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                    )
                },
                actions = {
                    // 手动写一天：这是旧版最主要的功能，新版之前只有"导入"，等于没有录入口
                    Box(
                        Modifier.size(34.dp).clip(CircleShape)
                            .background(colors.brand)
                            .bounceClick(scaleDown = 0.9f, onClick = onAdd),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            androidx.compose.material.icons.Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.record_add_day),
                            tint = colors.bg,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (uiState.importing) stringResource(R.string.record_importing)
                        else stringResource(R.string.record_import),
                        color = colors.brand,
                        fontSize = LiyanType.label.fontSize,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !uiState.importing) { importMenu = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            )

            uiState.notice?.let { msg ->
                // 07 §5.2/§7：导入结果这类反馈要走 liveRegion，不能只是"闪一下就没了"
                AppToast(
                    text = msg,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (uiState.isEmpty) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.record_subtitle_empty), color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.record_empty_hint),
                            color = colors.textTertiary, fontSize = LiyanType.label.fontSize
                        )
                    }
                }
            } else {
                // 搜索：内容、备注、金额说明、日期都能命中（过滤与分组在 ViewModel 里做）
                OutlinedTextField(
                    value = uiState.query,
                    onValueChange = vm::onQueryChange,
                    placeholder = { Text(stringResource(R.string.record_search_hint), color = colors.textTertiary, fontSize = LiyanType.label.fontSize) },
                    leadingIcon = {
                        Icon(
                            androidx.compose.material.icons.Icons.Rounded.Search,
                            contentDescription = null, tint = colors.textTertiary,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(Radius.md),
                    textStyle = androidx.compose.ui.text.TextStyle(color = colors.textPrimary, fontSize = LiyanType.body.fontSize),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.brandDim.copy(alpha = 0.7f),
                        unfocusedBorderColor = colors.outlineSubtle.copy(alpha = 0.7f),
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        cursorColor = colors.brand
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )

                if (uiState.hasNoMatches) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.record_no_match, uiState.query), color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
                    }
                } else {
                    LazyColumn(
                        // 大屏列表限宽 720dp 并居中（07 §6.1）；手机（<600dp）布局与改动前一致
                        Modifier.fillMaxSize().contentMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 原来的 remember(filtered) + groupBy 两步计算已在 ViewModel 完成
                        uiState.groups.forEach { group ->
                            item(key = "m_${group.month}") {
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        monthLabel(context, group.month),
                                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, letterSpacing = 0.8.sp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        stringResource(
                                            R.string.record_group_summary,
                                            group.records.size,
                                            trim(group.expenseTotal)
                                        ),
                                        color = colors.textTertiary.copy(alpha = 0.8f), fontSize = LiyanType.caption.fontSize
                                    )
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                            itemsIndexed(group.records, key = { _, r -> r.date }) { i, r ->
                                com.myai.afterimage.ui.components.StaggeredAppear(index = i.coerceAtMost(6)) {
                                    RecordCard(r) { onEdit(r.date) }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(24.dp)) }
                    }
                }
            }
        }

        // 导入菜单
        if (importMenu) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { importMenu = false },
                containerColor = colors.surface,
                titleContentColor = colors.textPrimary,
                textContentColor = colors.textSecondary,
                title = { Text(stringResource(R.string.record_import), fontSize = LiyanType.bodyLarge.fontSize) },
                text = {
                    Column {
                        ImportRow(
                            stringResource(R.string.record_import_legacy),
                            stringResource(R.string.record_import_legacy_note)
                        ) {
                            importMenu = false
                            picker.launch(arrayOf("application/zip", "application/json", "text/*", "*/*"))
                        }
                        ImportRow(
                            stringResource(R.string.record_import_bill),
                            stringResource(R.string.record_import_bill_note)
                        ) {
                            importMenu = false
                            billPicker.launch(arrayOf("text/*", "text/csv", "application/csv", "*/*"))
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { importMenu = false }) {
                        Text(stringResource(R.string.chat_close), color = colors.textTertiary)
                    }
                }
            )
        }

        // 账单预览：先看清楚再入库，不默默改账
        uiState.billPreview?.let { preview ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = vm::dismissBillPreview,
                containerColor = colors.surface,
                titleContentColor = colors.textPrimary,
                textContentColor = colors.textSecondary,
                title = { Text(stringResource(R.string.record_bill_title), fontSize = LiyanType.bodyLarge.fontSize) },
                text = {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                        Text(
                            stringResource(
                                R.string.record_bill_summary,
                                preview.count,
                                preview.days.size,
                                trim(preview.total)
                            ),
                            color = colors.textPrimary, fontSize = LiyanType.body.fontSize
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.record_bill_note),
                            color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        preview.days.take(40).forEach { d ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                                Text(d.date.toString(), color = colors.textSecondary, fontSize = LiyanType.caption.fontSize, modifier = Modifier.width(96.dp))
                                Text(
                                    stringResource(R.string.record_amount_yuan, trim(d.total)),
                                    color = colors.brandDim, fontSize = LiyanType.caption.fontSize, modifier = Modifier.width(72.dp)
                                )
                                Text(d.detail, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, maxLines = 1)
                            }
                        }
                        if (preview.days.size > 40) {
                            Text(
                                stringResource(R.string.record_bill_more_days, preview.days.size - 40),
                                color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                            )
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { vm.importBillPreview() }) {
                        Text(stringResource(R.string.record_import), color = colors.brand)
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = vm::dismissBillPreview) {
                        Text(stringResource(R.string.settings_cancel), color = colors.textTertiary)
                    }
                }
            )
        }
    }
}

@Composable
private fun ImportRow(title: String, note: String, onClick: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Text(title, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
        Spacer(Modifier.height(2.dp))
        Text(note, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
    }
}

private fun monthLabel(context: Context, month: String): String = runCatching {
    val y = month.substring(0, 4)
    val m = month.substring(5, 7).trimStart('0')
    context.getString(R.string.record_month_label, y, m)
}.getOrDefault(month)

@Composable
private fun RecordCard(r: DailyRecordEntity, onClick: () -> Unit = {}) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.date, color = colors.textPrimary, fontSize = LiyanType.body.fontSize, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            r.expense?.let {
                Text(stringResource(R.string.record_card_expense, trim(it)), color = colors.brandDim, fontSize = LiyanType.caption.fontSize)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row {
            r.mood?.let { Chip(stringResource(R.string.record_card_mood, it)) }
            r.sleepHours?.let { Chip(stringResource(R.string.record_card_sleep, trim(it))) }
            r.energy?.let { Chip(stringResource(R.string.record_card_energy, it)) }
        }
        r.note?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(8.dp))
            Text(it.take(120), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun Chip(text: String) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Text(
        text,
        color = colors.textSecondary,
        fontSize = LiyanType.caption.fontSize,
        modifier = Modifier
            .padding(end = 6.dp)
            .clip(CircleShape)
            .background(colors.surfaceRaised)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

private fun trim(v: Double): String =
    if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
