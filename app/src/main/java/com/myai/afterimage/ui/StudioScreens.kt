/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsSuggest
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.ActivityEventEntity
import com.myai.afterimage.data.db.InboxItemEntity
import com.myai.afterimage.data.db.StudioExtensionEntity
import com.myai.afterimage.data.db.StudioSearchHit
import com.myai.afterimage.domain.studio.ExtensionKind
import com.myai.afterimage.domain.studio.ExtensionManifest
import com.myai.afterimage.domain.studio.McpClient
import com.myai.afterimage.domain.studio.RemoteExtensionImport
import com.myai.afterimage.domain.Skills
import com.myai.afterimage.provider.RiskLevel
import com.myai.afterimage.provider.ToolSpec
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InboxScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val capturedText = stringResource(R.string.studio_inbox_captured)
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<InboxItemEntity>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var draft by remember { mutableStateOf("") }
    var reload by remember { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<InboxItemEntity?>(null) }

    LaunchedEffect(reload) {
        items = runCatching { AppGraph.studio.inbox() }.getOrDefault(emptyList())
    }

    fun capture() {
        val text = draft.trim()
        if (text.isBlank()) return
        scope.launch {
            runCatching { AppGraph.studio.addInbox("", text) }
                .onSuccess {
                    draft = ""
                    feedback = capturedText
                    reload++
                }
                .onFailure { feedback = it.message }
        }
    }

    StudioPage(
        title = stringResource(R.string.studio_inbox_title),
        subtitle = null,
        onBack = onBack,
        actionText = null,
        onAction = null
    ) {
        item {
            StudioCard {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 200_000) draft = it },
                    placeholder = {
                        Text(
                            stringResource(R.string.studio_inbox_placeholder),
                            color = colors.textTertiary,
                            fontSize = LiyanType.body.fontSize
                        )
                    },
                    minLines = 3,
                    maxLines = 7,
                    colors = studioFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextButton(
                        text = stringResource(R.string.studio_inbox_capture),
                        onClick = ::capture,
                        emphasized = true,
                        enabled = draft.isNotBlank()
                    )
                    Text(
                        stringResource(R.string.studio_inbox_local_note),
                        color = colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
        }
        item {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.studio_inbox_search)
            )
        }
        val filtered = items.filter {
            query.isBlank() || it.title.contains(query, true) || it.content.contains(query, true)
        }
        if (filtered.isEmpty()) {
            item {
                StudioEmpty(
                    icon = Icons.Rounded.Inbox,
                    title = stringResource(if (query.isBlank()) R.string.studio_inbox_empty else R.string.studio_search_empty),
                    body = stringResource(if (query.isBlank()) R.string.studio_inbox_empty_body else R.string.studio_search_empty_body)
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                InboxCard(
                    item = item,
                    onPin = {
                        scope.launch {
                            AppGraph.studio.updateInbox(item.copy(pinned = !item.pinned))
                            reload++
                        }
                    },
                    onArchive = {
                        scope.launch {
                            AppGraph.studio.updateInbox(item.copy(archived = !item.archived))
                            reload++
                        }
                    },
                    onDelete = { pendingDelete = item }
                )
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }

    feedback?.let {
        LaunchedEffect(it) {
            delay(2200)
            feedback = null
        }
        AppToast(it, Modifier.padding(bottom = 28.dp))
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.studio_delete_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = { Text(item.title, fontSize = LiyanType.label.fontSize) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AppGraph.studio.deleteInbox(item)
                        pendingDelete = null
                        reload++
                    }
                }) { Text(stringResource(R.string.settings_delete), color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.settings_delete_cancel), color = colors.textTertiary)
                }
            }
        )
    }
}

@Composable
fun GlobalSearchScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val colors = LocalLiyanColors.current
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<StudioSearchHit>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(260)
        results = runCatching { AppGraph.studio.search(query) }.getOrDefault(emptyList())
        searching = false
    }

    StudioPage(
        title = stringResource(R.string.studio_search_title),
        subtitle = null,
        onBack = onBack,
        actionText = null,
        onAction = null
    ) {
        item {
            SearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(R.string.studio_search_placeholder)
            )
        }
        if (query.isBlank()) {
            item {
                StudioEmpty(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.studio_search_ready),
                    body = stringResource(R.string.studio_search_ready_body)
                )
            }
        } else if (searching) {
            item {
                Text(
                    stringResource(R.string.studio_search_running),
                    color = colors.textTertiary,
                    fontSize = LiyanType.label.fontSize,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else if (results.isEmpty()) {
            item {
                StudioEmpty(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.studio_search_empty),
                    body = stringResource(R.string.studio_search_empty_body)
                )
            }
        } else {
            items(results, key = { "${it.module}:${it.ref}:${it.createdAt}" }) { hit ->
                StudioCard(
                    modifier = Modifier.bounceClick(scaleDown = 0.99f) { onNavigate(hit.route) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            moduleLabel(hit.module),
                            color = colors.brand,
                            fontSize = LiyanType.caption.fontSize
                        )
                        Spacer(Modifier.weight(1f))
                        Text(stamp(hit.createdAt), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(hit.title, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                    Text(
                        hit.snippet,
                        color = colors.textSecondary,
                        fontSize = LiyanType.caption.fontSize,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
fun ExtensionCenterScreen(
    kind: ExtensionKind,
    onBack: () -> Unit,
    initialItems: List<StudioExtensionEntity>? = null
) {
    val colors = LocalLiyanColors.current
    val testFailedText = stringResource(R.string.studio_extension_test_failed)
    val installedText = stringResource(R.string.studio_extension_installed)
    val installFailedText = stringResource(R.string.studio_extension_install_failed)
    val scope = rememberCoroutineScope()
    var items by remember {
        mutableStateOf(initialItems.orEmpty().filter { it.kind == kind.name })
    }
    var reload by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(initialItems == null) }
    var installing by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<StudioExtensionEntity?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var testingId by remember { mutableStateOf<String?>(null) }
    var urlImport by remember { mutableStateOf(false) }
    var mcpImport by remember { mutableStateOf(false) }

    LaunchedEffect(reload) {
        loading = true
        runCatching { AppGraph.studio.ensureBuiltins() }
        if (initialItems == null || reload > 0) {
            items = runCatching { AppGraph.studio.extensions() }
                .getOrDefault(emptyList())
                .filter { it.kind == kind.name }
        }
        loading = false
    }

    StudioPage(
        title = stringResource(
            if (kind == ExtensionKind.CONNECTOR) R.string.studio_connectors_title else R.string.studio_plugins_title
        ),
        subtitle = null,
        onBack = onBack,
        actionText = stringResource(R.string.studio_extension_add),
        onAction = { installing = true }
    ) {
        item {
            StudioInfoBanner(
                icon = Icons.Rounded.Extension,
                title = stringResource(R.string.studio_extension_security_title),
                body = stringResource(R.string.studio_extension_security_body)
            )
        }
        item {
            AppTextButton(
                text = stringResource(R.string.studio_import_url),
                onClick = { urlImport = true }
            )
        }
        if (kind == ExtensionKind.CONNECTOR) {
            item {
                AppTextButton(
                    text = stringResource(R.string.studio_mcp_add),
                    onClick = { mcpImport = true }
                )
            }
        }
        if (loading) {
            item {
                Text(stringResource(R.string.studio_extension_loading), color = colors.textTertiary, modifier = Modifier.padding(24.dp))
            }
        } else if (items.isEmpty()) {
            item {
                StudioEmpty(
                    icon = Icons.Rounded.Extension,
                    title = stringResource(R.string.studio_extension_empty),
                    body = stringResource(R.string.studio_extension_empty_body)
                )
            }
        } else {
            items(items, key = { it.id }) { ext ->
                ExtensionCard(
                    ext = ext,
                    testing = testingId == ext.id,
                    onEnabled = { enabled ->
                        scope.launch {
                            if (AppGraph.studio.setExtensionEnabled(ext.id, enabled)) {
                                items = items.map { if (it.id == ext.id) it.copy(enabled = enabled) else it }
                            }
                        }
                    },
                    onTest = {
                        scope.launch {
                            testingId = ext.id
                            val result = runCatching { AppGraph.studioTools.test(ext.id) }.getOrNull()
                            feedback = result?.summary ?: testFailedText
                            testingId = null
                            reload++
                        }
                    },
                    onDelete = { pendingDelete = ext }
                )
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }

    if (installing) {
        ExtensionEditorDialog(
            kind = kind,
            onDismiss = { installing = false },
            onInstall = { json, token, enable ->
                scope.launch {
                    val result = AppGraph.studio.install(json, enable, token)
                    installing = false
                    feedback = result.fold(
                        onSuccess = { installedText },
                        onFailure = { it.message ?: installFailedText }
                    )
                    reload++
                }
            }
        )
    }

    if (urlImport) {
        ExtensionUrlImportDialog(
            onDismiss = { urlImport = false },
            onInstalled = {
                urlImport = false
                feedback = installedText
                reload++
            }
        )
    }

    if (mcpImport) {
        McpImportDialog(
            onDismiss = { mcpImport = false },
            onInstalled = {
                mcpImport = false
                feedback = installedText
                reload++
            }
        )
    }

    feedback?.let {
        LaunchedEffect(it) {
            delay(2400)
            feedback = null
        }
        AppToast(it, Modifier.padding(bottom = 28.dp))
    }

    pendingDelete?.let { ext ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.studio_extension_delete_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = { Text(stringResource(R.string.studio_extension_delete_body, ext.name), fontSize = LiyanType.label.fontSize) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AppGraph.studio.deleteExtension(ext.id)
                        pendingDelete = null
                        reload++
                    }
                }) { Text(stringResource(R.string.settings_delete), color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.settings_delete_cancel), color = colors.textTertiary)
                }
            }
        )
    }
}

@Composable
private fun McpImportDialog(
    onDismiss: () -> Unit,
    onInstalled: () -> Unit
) {
    val colors = LocalLiyanColors.current
    val scope = rememberCoroutineScope()
    var endpoint by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.studio_mcp_title), fontSize = LiyanType.bodyLarge.fontSize) },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(R.string.studio_mcp_body),
                    color = colors.textSecondary,
                    fontSize = LiyanType.label.fontSize
                )
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it.take(2048); error = null },
                    label = { Text(stringResource(R.string.studio_mcp_url)) },
                    singleLine = true,
                    enabled = !busy,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.brand,
                        unfocusedBorderColor = colors.outlineSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it.take(8192); error = null },
                    label = { Text(stringResource(R.string.studio_mcp_token)) },
                    singleLine = true,
                    enabled = !busy,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.brand,
                        unfocusedBorderColor = colors.outlineSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.studio_mcp_security),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
                error?.let { Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && endpoint.isNotBlank(),
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        McpClient.discover(endpoint, token)
                            .mapCatching { info ->
                                val manifest = McpClient.toManifest(endpoint, info, token.isNotBlank())
                                AppGraph.studio.install(
                                    manifest.toJson(),
                                    enable = true,
                                    credential = token.ifBlank { null }
                                ).getOrThrow()
                            }
                            .onSuccess { onInstalled() }
                            .onFailure { error = it.message ?: it.javaClass.simpleName }
                        busy = false
                    }
                }
            ) {
                Text(
                    stringResource(if (busy) R.string.studio_mcp_connecting else R.string.studio_mcp_connect),
                    color = if (busy) colors.textTertiary else colors.brand
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text(stringResource(R.string.settings_cancel), color = colors.textTertiary)
            }
        }
    )
}

@Composable
fun ActivityCenterScreen(onBack: () -> Unit, onOpenToolAudit: () -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<ActivityEventEntity>>(emptyList()) }
    var reload by remember { mutableStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(reload) {
        rows = runCatching { AppGraph.studio.activity() }.getOrDefault(emptyList())
    }

    StudioPage(
        title = stringResource(R.string.studio_activity_title),
        subtitle = null,
        onBack = onBack,
        actionText = stringResource(R.string.studio_activity_clear),
        onAction = { confirmClear = true }
    ) {
        item {
            StudioInfoBanner(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.studio_activity_scope_title),
                body = stringResource(R.string.studio_activity_scope_body)
            )
        }
        item {
            AppTextButton(
                text = stringResource(R.string.studio_activity_open_audit),
                onClick = onOpenToolAudit
            )
        }
        if (rows.isEmpty()) {
            item {
                StudioEmpty(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.studio_activity_empty),
                    body = stringResource(R.string.studio_activity_empty_body)
                )
            }
        } else {
            items(rows, key = { it.id }) { row ->
                StudioCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(row.module, color = colors.brand, fontSize = LiyanType.caption.fontSize)
                        Spacer(Modifier.width(6.dp))
                        Text(row.action, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                        Spacer(Modifier.weight(1f))
                        Text(stamp(row.createdAt), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(row.summary, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                    if (!row.ok) {
                        Text(stringResource(R.string.audit_fail), color = colors.danger, fontSize = LiyanType.caption.fontSize)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.studio_activity_clear_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = { Text(stringResource(R.string.studio_activity_clear_body), fontSize = LiyanType.label.fontSize) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        val deleted = AppGraph.studio.clearActivity()
                        confirmClear = false
                        feedback = context.getString(R.string.studio_activity_cleared, deleted)
                        reload++
                    }
                }) { Text(stringResource(R.string.studio_activity_clear_confirm), color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.settings_cancel), color = colors.textTertiary)
                }
            }
        )
    }

    feedback?.let {
        LaunchedEffect(it) {
            delay(2200)
            feedback = null
        }
        AppToast(it, Modifier.padding(bottom = 28.dp))
    }
}

@Composable
fun DashboardSettingsScreen(onBack: () -> Unit, onChanged: () -> Unit) {
    val colors = LocalLiyanColors.current
    var cards by remember { mutableStateOf(AppGraph.prefs.dashboardCards()) }
    val all = listOf("hero", "prompt", "quick", "current", "recent", "studio")

    StudioPage(
        title = stringResource(R.string.studio_dashboard_title),
        subtitle = null,
        onBack = onBack,
        actionText = stringResource(R.string.studio_dashboard_save),
        onAction = {
            AppGraph.prefs.setDashboardCards(cards)
            onChanged()
            onBack()
        }
    ) {
        items(all, key = { it }) { id ->
            val index = cards.indexOf(id)
            val visible = index >= 0
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(dashboardCardLabel(id), color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                        Text(
                            if (visible) stringResource(R.string.studio_dashboard_visible)
                            else stringResource(R.string.studio_dashboard_hidden),
                            color = colors.textTertiary,
                            fontSize = LiyanType.caption.fontSize
                        )
                    }
                    if (visible) {
                        Text(
                            stringResource(R.string.personalization_move_up),
                            color = if (index > 0) colors.textSecondary else colors.disabledContent,
                            fontSize = LiyanType.caption.fontSize,
                            modifier = Modifier
                                .clickable(enabled = index > 0) {
                                    cards = cards.toMutableList().also {
                                        val value = it.removeAt(index)
                                        it.add(index - 1, value)
                                    }
                                }
                                .padding(6.dp)
                        )
                        Text(
                            stringResource(R.string.personalization_move_down),
                            color = if (index in 0 until cards.lastIndex) colors.textSecondary else colors.disabledContent,
                            fontSize = LiyanType.caption.fontSize,
                            modifier = Modifier
                                .clickable(enabled = index in 0 until cards.lastIndex) {
                                    cards = cards.toMutableList().also {
                                        val value = it.removeAt(index)
                                        it.add(index + 1, value)
                                    }
                                }
                                .padding(6.dp)
                        )
                    }
                    Switch(
                        checked = visible,
                        onCheckedChange = { checked ->
                            cards = if (checked) cards + id else cards - id
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
                    )
                }
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
fun ToolRegistryScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    var specs by remember { mutableStateOf<List<ToolSpec>>(emptyList()) }
    LaunchedEffect(Unit) {
        specs = withContext(Dispatchers.IO) { AppGraph.tools.specs() }
    }
    StudioPage(
        title = stringResource(R.string.studio_tool_registry_title),
        subtitle = null,
        onBack = onBack,
        actionText = null,
        onAction = null
    ) {
        item {
            StudioInfoBanner(
                icon = Icons.Rounded.Extension,
                title = stringResource(R.string.studio_tool_registry_count, specs.size),
                body = stringResource(R.string.studio_tool_registry_body)
            )
        }
        items(specs, key = { it.name }) { spec ->
            StudioCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(spec.name, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize, modifier = Modifier.weight(1f))
                    Text(
                        when (spec.risk) {
                            RiskLevel.READ -> stringResource(R.string.studio_tool_risk_read)
                            RiskLevel.WRITE -> stringResource(R.string.studio_tool_risk_write)
                            RiskLevel.DANGER -> stringResource(R.string.studio_tool_risk_danger)
                        },
                        color = when (spec.risk) {
                            RiskLevel.READ -> colors.success
                            RiskLevel.WRITE -> colors.warning
                            RiskLevel.DANGER -> colors.danger
                        },
                        fontSize = LiyanType.caption.fontSize
                    )
                }
                Text(spec.description, color = colors.textSecondary, fontSize = LiyanType.caption.fontSize, lineHeight = 17.sp)
                Text(
                    stringResource(R.string.studio_tool_schema_chars, spec.parametersJson.length),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
            }
        }
        item { Spacer(Modifier.height(28.dp)) }
    }
}

@Composable
private fun StudioPage(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    actionText: String?,
    onAction: (() -> Unit)?,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    val colors = LocalLiyanColors.current
    Box(Modifier.fillMaxSize().liyanThemeBackground(colors)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            AppTopBarSolid(
                title = title,
                onBack = onBack,
                actions = {
                    if (actionText != null && onAction != null) {
                        AppTextButton(
                            text = actionText,
                            onClick = onAction,
                            emphasized = true,
                            contentDescription = actionText
                        )
                    }
                }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = colors.textSecondary,
                    fontSize = LiyanType.caption.fontSize,
                    lineHeight = LiyanType.caption.lineHeight,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
            LazyColumn(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.standard),
                contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

@Composable
private fun StudioCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val colors = LocalLiyanColors.current
    Column(
        modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.surface.copy(alpha = if (colors.isDark) 0.76f else 0.82f))
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String) {
    val colors = LocalLiyanColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = colors.textTertiary, fontSize = LiyanType.body.fontSize) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textTertiary) },
        singleLine = true,
        colors = studioFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun studioFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = LocalLiyanColors.current.textPrimary,
    unfocusedTextColor = LocalLiyanColors.current.textPrimary,
    focusedBorderColor = LocalLiyanColors.current.brandDim,
    unfocusedBorderColor = LocalLiyanColors.current.outlineSubtle,
    focusedContainerColor = LocalLiyanColors.current.surface,
    unfocusedContainerColor = LocalLiyanColors.current.surface,
    cursorColor = LocalLiyanColors.current.brand
)

@Composable
private fun InboxCard(
    item: InboxItemEntity,
    onPin: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalLiyanColors.current
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (item.kind == "link") Icons.Rounded.Link else Icons.Rounded.Inbox,
                contentDescription = null,
                tint = if (item.archived) colors.textTertiary else colors.brand,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(item.title, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize, modifier = Modifier.weight(1f))
            if (item.pinned) {
                Icon(Icons.Rounded.PushPin, contentDescription = null, tint = colors.brand, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            item.content,
            color = colors.textSecondary,
            fontSize = LiyanType.caption.fontSize,
            lineHeight = 17.sp,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${item.kind} · ${stamp(item.createdAt)}${if (item.archived) " · " + stringResource(R.string.studio_inbox_archived) else ""}",
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier.weight(1f)
            )
            Text(
                stringResource(if (item.pinned) R.string.studio_inbox_unpin else R.string.studio_inbox_pin),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier.clickable(onClick = onPin).padding(6.dp)
            )
            Text(
                stringResource(if (item.archived) R.string.studio_inbox_restore else R.string.studio_inbox_archive),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier.clickable(onClick = onArchive).padding(6.dp)
            )
            Text(
                stringResource(R.string.settings_delete),
                color = colors.danger,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier.clickable(onClick = onDelete).padding(6.dp)
            )
        }
    }
}

@Composable
private fun ExtensionCard(
    ext: StudioExtensionEntity,
    testing: Boolean,
    onEnabled: (Boolean) -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalLiyanColors.current
    val noneLabel = stringResource(R.string.studio_extension_none)
    val manifest = remember(ext.manifestJson) {
        ExtensionManifest.parse(ext.manifestJson).getOrNull()
    }
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(colors.brand.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Extension, contentDescription = null, tint = colors.brand, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(ext.name, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                Text(
                    "${ext.version} · ${ext.author}",
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
            }
            Switch(
                checked = ext.enabled,
                onCheckedChange = onEnabled,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(ext.description, color = colors.textSecondary, fontSize = LiyanType.caption.fontSize, lineHeight = 17.sp)
        manifest?.let {
            Spacer(Modifier.height(7.dp))
            Text(
                stringResource(
                    R.string.studio_extension_permissions,
                    it.permissions.sorted().joinToString("、").ifBlank { noneLabel }
                ),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize
            )
            Text(
                stringResource(R.string.studio_extension_tool, it.tool.name),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize
            )
        }
        ext.lastError?.let {
            Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize, maxLines = 2)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextButton(
                text = if (testing) stringResource(R.string.studio_extension_testing) else stringResource(R.string.studio_extension_test),
                onClick = onTest,
                enabled = !testing
            )
            AppTextButton(
                text = stringResource(R.string.settings_delete),
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun ExtensionUrlImportDialog(
    onDismiss: () -> Unit,
    onInstalled: () -> Unit
) {
    val colors = LocalLiyanColors.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var stagedContent by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.studio_import_url)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioEditorField(stringResource(R.string.studio_import_url_field), url, { url = it })
                StudioEditorField(stringResource(R.string.studio_import_token_optional), token, { token = it })
                stagedContent?.let { content ->
                    Text(
                        stringResource(R.string.studio_import_preview),
                        color = colors.textSecondary,
                        fontSize = LiyanType.label.fontSize
                    )
                    Text(
                        content.take(1_200),
                        color = colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize,
                        maxLines = 14,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    stringResource(R.string.studio_import_security_note),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
                if (busy) Text(stringResource(R.string.studio_importing), color = colors.brand, fontSize = LiyanType.caption.fontSize)
                error?.let { Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && url.isNotBlank(), onClick = {
                scope.launch {
                    busy = true
                    error = null
                    if (stagedContent == null) {
                        RemoteExtensionImport.fetch(url, token.takeIf { it.isNotBlank() })
                            .onSuccess { stagedContent = it }
                            .onFailure { error = it.message }
                    } else {
                        val content = stagedContent.orEmpty()
                        if (content.trimStart().startsWith("#")) {
                            runCatching {
                                val name = url.substringAfterLast('/').ifBlank { "导入-${System.currentTimeMillis()}.md" }
                                java.io.File(Skills.dir(), if (name.endsWith(".md", true)) name else "$name.md")
                                    .writeText(content)
                                onInstalled()
                            }.onFailure { error = it.message }
                        } else {
                            AppGraph.studio.install(content, enable = true, credential = token.takeIf { it.isNotBlank() })
                                .onSuccess { onInstalled() }
                                .onFailure { error = it.message }
                        }
                    }
                    busy = false
                }
            }) {
                Text(
                    stringResource(if (stagedContent == null) R.string.studio_import_action else R.string.studio_import_confirm),
                    color = colors.brand
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) }
        }
    )
}

@Composable
private fun ExtensionEditorDialog(
    kind: ExtensionKind,
    onDismiss: () -> Unit,
    onInstall: (String, String?, Boolean) -> Unit
) {
    val colors = LocalLiyanColors.current
    var id by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("GET") }
    var bearer by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }
    var enable by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val localUser = stringResource(R.string.studio_extension_local_user)
    val fillRequired = stringResource(R.string.studio_extension_fill_required)
    val endpointRequired = stringResource(R.string.studio_extension_endpoint_required)

    fun buildManifest(): String {
        val safeId = id.trim().lowercase()
        val toolName = "ext_" + safeId.replace(Regex("[^a-z0-9_]"), "_").take(50)
        val permission = if (method == "POST") "network.write" else "network.read"
        return JSONObject()
            .put("id", safeId)
            .put("name", name.trim())
            .put("version", "1.0.0")
            .put("author", localUser)
            .put("description", description.trim())
            .put("minAppVersion", "1.0.0")
            .put("apiVersion", 1)
            .put("kind", kind.name.lowercase())
            .put("permissions", JSONArray(listOf(permission)))
            .put("dependencies", JSONArray())
            .put(
                "tool",
                JSONObject()
                    .put("name", toolName)
                    .put("description", description.trim())
                    .put("executor", "http-json")
                    .put("method", method)
                    .put("urlTemplate", endpoint.trim())
                    .put("auth", if (bearer) "bearer" else "none")
            )
            .toString(2)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                stringResource(
                    if (kind == ExtensionKind.CONNECTOR) R.string.studio_connector_add_title
                    else R.string.studio_plugin_add_title
                ),
                fontSize = LiyanType.bodyLarge.fontSize
            )
        },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                StudioEditorField(stringResource(R.string.studio_extension_id), id, { id = it })
                StudioEditorField(stringResource(R.string.studio_extension_name), name, { name = it })
                StudioEditorField(stringResource(R.string.studio_extension_description), description, { description = it }, minLines = 2)
                StudioEditorField(stringResource(R.string.studio_extension_endpoint), endpoint, { endpoint = it })
                StudioEditorField(stringResource(R.string.studio_extension_input_hint), input, { input = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextButton("GET", { method = "GET" }, emphasized = method == "GET")
                    AppTextButton("POST", { method = "POST" }, emphasized = method == "POST")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.studio_extension_bearer), color = colors.textPrimary, fontSize = LiyanType.label.fontSize)
                    Spacer(Modifier.weight(1f))
                    Switch(
                        checked = bearer,
                        onCheckedChange = { bearer = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
                    )
                }
                if (bearer) {
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text(stringResource(R.string.studio_extension_token), fontSize = LiyanType.caption.fontSize) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = studioFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.studio_extension_enable_now), color = colors.textPrimary, fontSize = LiyanType.label.fontSize)
                    Spacer(Modifier.weight(1f))
                    Switch(
                        checked = enable,
                        onCheckedChange = { enable = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
                    )
                }
                Text(
                    stringResource(
                        R.string.studio_extension_endpoint_hint,
                        if (method == "GET") "{input}" else "POST JSON"
                    ),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
                error?.let { Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (id.isBlank() || name.isBlank() || description.length < 4) {
                    error = fillRequired
                } else if (endpoint.isBlank()) {
                    error = endpointRequired
                } else {
                    val json = buildManifest()
                    val manifest = ExtensionManifest.parse(json).getOrNull()
                    val validation = manifest?.let { ExtensionManifestValidation.validate(it) }
                    if (validation != null) error = validation
                    else onInstall(json, token.takeIf { bearer }, enable)
                }
            }) { Text(stringResource(R.string.studio_extension_install), color = colors.brand) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) }
        }
    )
}

@Composable
private fun StudioEditorField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label, fontSize = LiyanType.caption.fontSize) },
        minLines = minLines,
        maxLines = if (minLines > 1) 4 else 1,
        colors = studioFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun StudioInfoBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
            .background(colors.brandContainer.copy(alpha = 0.48f))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = colors.brand, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(9.dp))
        Column {
            Text(title, color = colors.textPrimary, fontSize = LiyanType.label.fontSize, fontWeight = FontWeight.Medium)
            Text(body, color = colors.textSecondary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun StudioEmpty(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    val colors = LocalLiyanColors.current
    Column(
        Modifier.fillMaxWidth().padding(vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = colors.brandDim, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, color = colors.textPrimary, fontSize = LiyanType.title.fontSize)
        Text(body, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
    }
}

@Composable
private fun moduleLabel(module: String): String = stringResource(
    when (module) {
        "conversation", "message" -> R.string.studio_module_conversation
        "record" -> R.string.studio_module_record
        "inbox" -> R.string.studio_module_inbox
        "plugin" -> R.string.studio_module_plugin
        "connector" -> R.string.studio_module_connector
        "countdown" -> R.string.studio_module_countdown
        else -> R.string.studio_module_other
    }
)

@Composable
private fun dashboardCardLabel(id: String): String = stringResource(
    when (id) {
        "hero" -> R.string.studio_dashboard_hero
        "prompt" -> R.string.studio_dashboard_prompt
        "quick" -> R.string.studio_dashboard_quick
        "current" -> R.string.studio_dashboard_current
        "recent" -> R.string.studio_dashboard_recent
        else -> R.string.studio_dashboard_studio
    }
)

private val studioTime = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
private fun stamp(ms: Long): String = studioTime.format(Date(ms))

private object ExtensionManifestValidation {
    fun validate(manifest: ExtensionManifest): String? =
        com.myai.afterimage.domain.studio.ExtensionManifestValidator.validate(manifest)
}
