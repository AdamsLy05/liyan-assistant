/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.ui.components.AppTopBar
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Radius
import org.json.JSONArray
import org.json.JSONObject

/**
 * 自定义页面（自定义 B 档）。
 *
 * 声明式：页面由一段 JSON 描述，Compose 负责渲染，模型只写 JSON 不写代码。
 * 支持的 schema 刻意很小：
 *
 * ```json
 * { "id": "coffee", "title": "咖啡账", "rows": [ {"label": "本月", "value": "38 元"} ] }
 * ```
 *
 * 【为什么不做脚本】脚本要沙箱、要审计、要防逃逸；而"自定义一个页面"的真实需求
 * 九成是"把几个数字摆出来"。先把这个做对，比塞一个不安全的解释器更有用。
 * 页面上限 20 个、每页 30 行 —— 超出就拒绝，避免模型生成一坨无法阅读的东西。
 */
@Composable
fun CustomPagesScreen(onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current
    val prefs = AppGraph.prefs
    var pages by remember { mutableStateOf(prefs.customPages()) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏统一到 AppTopBar：原来手写 Row + AppBackButton + 12dp + Column（标题/副标题）
            // + Spacer(weight) + 右上「新建」。副标题走 subtitle 槽，右上按钮走 actions 槽，元素一个不删。
            AppTopBar(
                title = stringResource(R.string.settings_custom_pages),
                onBack = onBack,
                subtitle = {
                    Text(
                        stringResource(R.string.settings_custom_pages_note),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                    )
                }
            ) {
                Text(
                    stringResource(R.string.custom_new),
                    color = colors.brand, fontSize = LiyanType.label.fontSize,
                    modifier = Modifier.clip(CircleShape).clickable { creating = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            error?.let {
                Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }

            if (pages.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.custom_empty_title), color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.custom_empty_hint),
                            color = colors.textTertiary, fontSize = LiyanType.label.fontSize
                        )
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(pages, key = { it.optString("id") }) { page ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.md))
                                .background(colors.surface)
                                .clickable { editing = page }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    page.optString("title", stringResource(R.string.custom_unnamed)),
                                    color = colors.textPrimary, fontSize = LiyanType.body.fontSize
                                )
                                Text(
                                    stringResource(R.string.custom_row_count, page.optJSONArray("rows")?.length() ?: 0),
                                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                                )
                            }
                            Box(
                                Modifier.size(30.dp).clip(CircleShape).clickable {
                                    // 删不掉（本地数据读不出来）时别装作删掉了：如实说一句
                                    error = if (prefs.deleteCustomPage(page.optString("id"))) null
                                    else context.getString(R.string.custom_delete_failed)
                                    pages = prefs.customPages()
                                },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.drawer_delete),
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (creating || editing != null) {
        PageEditor(
            initial = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { json ->
                val err = validate(context, json)
                if (err != null) {
                    error = err
                } else if (prefs.upsertCustomPage(json)) {
                    pages = prefs.customPages()
                    creating = false
                    editing = null
                    error = null
                } else {
                    // 读不出已有页面就不写：否则会把用户现有页面整份覆盖掉
                    error = context.getString(R.string.custom_save_failed)
                }
            }
        )
    }
}

/** 渲染一个自定义页面（从抽屉进入） */
@Composable
fun CustomPageView(page: JSONObject, onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
            // 同上一处：标题只有一行，副标题槽不用
            AppTopBar(
                title = page.optString("title", stringResource(R.string.settings_custom_pages)),
                onBack = onBack
            )

            val rows = page.optJSONArray("rows") ?: JSONArray()
            Column(Modifier.padding(horizontal = 18.dp)) {
                for (i in 0 until rows.length()) {
                    val r = rows.optJSONObject(i) ?: continue
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(r.optString("label"), color = colors.textSecondary, fontSize = LiyanType.label.fontSize,
                            modifier = Modifier.weight(1f))
                        Text(r.optString("value"), color = colors.textPrimary, fontSize = LiyanType.body.fontSize,
                            fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
private fun PageEditor(
    initial: JSONObject?,
    onDismiss: () -> Unit,
    onSave: (JSONObject) -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val sample = """{"id":"coffee","title":"咖啡账","rows":[{"label":"本月","value":"38 元"},{"label":"本周","value":"12 元"}]}"""
    var text by remember {
        mutableStateOf(initial?.toString(2) ?: sample)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        title = {
            Text(
                if (initial == null) stringResource(R.string.custom_new_page)
                else stringResource(R.string.custom_edit_page),
                fontSize = LiyanType.bodyLarge.fontSize
            )
        },
        text = {
            Column {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.custom_schema_hint),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, modifier = Modifier.weight(1f)
                    )
                    // 这段 JSON 多半是从别处复制来的，给个明确的粘贴入口
                    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
                    Text(
                        stringResource(R.string.settings_paste),
                        color = colors.brand,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.sm))
                            .bounceClick(scaleDown = 0.92f) {
                                clipboard.getText()?.text?.let { if (it.isNotBlank()) text = it }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    minLines = 6,
                    maxLines = 10,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = colors.textPrimary, fontSize = LiyanType.caption.fontSize,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.brandDim,
                        unfocusedBorderColor = colors.outlineSubtle,
                        cursorColor = colors.brand
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val obj = runCatching { JSONObject(text) }.getOrNull()
                if (obj != null) onSave(obj)
            }) { Text(stringResource(R.string.settings_save), color = colors.brand) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel), color = colors.textTertiary)
            }
        }
    )
}

/** 校验：id/title 必填，rows 不超过 30 行，每行要有 label */
private fun validate(context: android.content.Context, page: JSONObject): String? {
    if (page.optString("id").isBlank()) return context.getString(R.string.custom_err_no_id)
    if (page.optString("title").isBlank()) return context.getString(R.string.custom_err_no_title)
    val rows = page.optJSONArray("rows") ?: return context.getString(R.string.custom_err_no_rows)
    if (rows.length() > 30) return context.getString(R.string.custom_err_rows_limit)
    for (i in 0 until rows.length()) {
        val r = rows.optJSONObject(i)
            ?: return context.getString(R.string.custom_err_row_not_obj, i + 1)
        if (r.optString("label").isBlank()) {
            return context.getString(R.string.custom_err_row_no_label, i + 1)
        }
    }
    return null
}
