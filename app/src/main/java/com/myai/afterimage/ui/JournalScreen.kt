/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.JournalDraft
import com.myai.afterimage.data.db.JournalAttachmentEntity
import com.myai.afterimage.data.db.JournalEntryEntity
import com.myai.afterimage.data.db.JournalWithAttachmentCount
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun JournalScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    initialEntries: List<JournalWithAttachmentCount>? = null
) {
    val colors = LocalLiyanColors.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<JournalWithAttachmentCount?>(null) }
    var entries by remember { mutableStateOf(initialEntries.orEmpty()) }
    val filtered = remember(entries, query) {
        entries.filter {
            query.isBlank() || it.title.contains(query, true) || it.body.contains(query, true)
        }
    }

    LaunchedEffect(Unit) {
        AppGraph.journals.ensureExamples()
        if (initialEntries == null) entries = AppGraph.journals.timeline()
        AppGraph.journals.observeTimeline().collect { entries = it }
    }

    Box(Modifier.fillMaxSize().liyanThemeBackground(colors)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AppTopBarSolid(
                title = stringResource(R.string.journal_title),
                onBack = onBack,
                actions = {
                    AppIconButton(
                        contentDescription = stringResource(R.string.journal_new),
                        onClick = { onEdit(0) },
                        visualSize = 36.dp,
                        background = colors.surface,
                        borderColor = colors.outlineSubtle
                    ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.brand) }
                }
            )
            LazyColumn(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading),
                contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(colors.brandContainer).padding(18.dp)
                    ) {
                        Text(
                            stringResource(R.string.journal_hero_title),
                            color = colors.textPrimary,
                            fontSize = LiyanType.headline.fontSize,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            stringResource(R.string.journal_hero_body),
                            color = colors.textSecondary,
                            fontSize = LiyanType.body.fontSize
                        )
                        Spacer(Modifier.height(10.dp))
                        AppTextButton(
                            text = stringResource(R.string.journal_write),
                            onClick = { onEdit(0) },
                            emphasized = true
                        )
                    }
                }
                item {
                    JournalSearch(query, { query = it })
                }
                if (filtered.isEmpty()) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Book, contentDescription = null, tint = colors.brandDim, modifier = Modifier.size(42.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(if (query.isBlank()) R.string.journal_empty else R.string.journal_no_match),
                                color = colors.textPrimary,
                                fontSize = LiyanType.title.fontSize
                            )
                            Text(
                                stringResource(if (query.isBlank()) R.string.journal_empty_body else R.string.journal_no_match_body),
                                color = colors.textTertiary,
                                fontSize = LiyanType.caption.fontSize
                            )
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { entry ->
                        JournalCard(
                            entry = entry,
                            onOpen = { onEdit(entry.id) },
                            onDelete = { pendingDelete = entry }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.journal_delete_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = { Text(stringResource(R.string.journal_delete_body, entry.title), fontSize = LiyanType.label.fontSize) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { AppGraph.journals.deleteEntry(entry.id); pendingDelete = null }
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
fun JournalEditScreen(entryId: Long, onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(entryId == 0L) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf(false) }
    var isExample by remember { mutableStateOf(false) }
    var attachments by remember { mutableStateOf<List<JournalAttachmentEntity>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(entryId) {
        if (entryId != 0L) {
            val entry = AppGraph.journals.byId(entryId)
            if (entry != null) {
                title = entry.title
                body = entry.body
                pinned = entry.pinned
                draft = entry.draft
                isExample = entry.isExample
                attachments = AppGraph.journals.attachments(entryId)
            }
        }
        loaded = true
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val added = uris.mapNotNull { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            attachmentFrom(context, uri)
        }
        attachments = attachments + added
    }

    fun save() {
        if (title.isBlank() && body.isBlank() && attachments.isEmpty()) {
            error = context.getString(R.string.journal_need_content)
            return
        }
        scope.launch {
            runCatching {
                AppGraph.journals.save(
                    JournalDraft(entryId, title, body, pinned, draft),
                    attachments
                )
            }.onSuccess { onBack() }
                .onFailure { error = it.message ?: context.getString(R.string.journal_save_failed) }
        }
    }

    Column(Modifier.fillMaxSize().liyanThemeBackground(colors).statusBarsPadding().imePadding()) {
        AppTopBarSolid(
            title = stringResource(if (entryId == 0L) R.string.journal_new else R.string.journal_edit),
            onBack = onBack,
            actions = {
                AppTextButton(text = stringResource(R.string.journal_save), onClick = ::save, emphasized = true)
            }
        )
        if (!loaded) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.journal_loading), color = colors.textTertiary)
            }
            return@Column
        }
        Column(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isExample) {
                Text(
                    stringResource(R.string.journal_example_badge),
                    color = colors.warning,
                    fontSize = LiyanType.caption.fontSize
                )
            }
            JournalField(stringResource(R.string.journal_field_title), title) { title = it.take(80); error = null }
            OutlinedTextField(
                value = body,
                onValueChange = { body = it; error = null },
                placeholder = { Text(stringResource(R.string.journal_field_body), color = colors.textTertiary) },
                minLines = 8,
                maxLines = 24,
                colors = journalFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.journal_pin), color = colors.textPrimary, modifier = Modifier.weight(1f))
                Switch(
                    checked = pinned,
                    onCheckedChange = { pinned = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.journal_draft), color = colors.textPrimary, modifier = Modifier.weight(1f))
                Switch(
                    checked = draft,
                    onCheckedChange = { draft = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
                )
            }
            AppTextButton(
                text = stringResource(R.string.journal_add_attachment),
                onClick = { picker.launch(arrayOf("*/*")) },
                emphasized = attachments.isEmpty()
            )
            attachments.forEach { attachment ->
                AttachmentRow(
                    attachment = attachment,
                    onOpen = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(attachment.uri), attachment.mimeType)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            )
                        }.onFailure {
                            error = context.getString(R.string.journal_attachment_open_failed, attachment.name)
                        }
                    },
                    onRemove = {
                        if (attachment.id != 0L) {
                            scope.launch { AppGraph.journals.deleteAttachment(attachment.id) }
                        }
                        attachments = attachments - attachment
                    }
                )
            }
            error?.let { Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun JournalCard(
    entry: JournalWithAttachmentCount,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card))
            .background(colors.surface.copy(alpha = if (colors.isDark) 0.76f else 0.82f))
            .clickable(onClick = onOpen).padding(17.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (entry.pinned) Icon(Icons.Rounded.PushPin, contentDescription = null, tint = colors.brand, modifier = Modifier.size(15.dp))
            if (entry.pinned) Spacer(Modifier.width(5.dp))
            Text(
                entry.title.ifBlank { stringResource(R.string.journal_untitled) },
                color = colors.textPrimary,
                fontSize = LiyanType.subtitle.fontSize,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.isExample) {
                Text(stringResource(R.string.journal_example), color = colors.warning, fontSize = LiyanType.caption.fontSize)
            }
        }
        if (entry.body.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                entry.body,
                color = colors.textSecondary,
                fontSize = LiyanType.caption.fontSize,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(journalTime(entry.updatedAt), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
            if (entry.attachmentCount > 0) {
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(14.dp))
                Text(entry.attachmentCount.toString(), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
            }
            Spacer(Modifier.weight(1f))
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
private fun AttachmentRow(
    attachment: JournalAttachmentEntity,
    onOpen: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
            .background(colors.surfaceRaised.copy(alpha = 0.55f)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = colors.brand)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(attachment.name, color = colors.textPrimary, fontSize = LiyanType.label.fontSize, maxLines = 1)
            Text("${attachment.mimeType.ifBlank { attachment.kind }} · ${formatBytes(attachment.size)}", color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        }
        TextButton(onClick = onOpen) { Text(stringResource(R.string.journal_open), color = colors.brand) }
        TextButton(onClick = onRemove) { Text(stringResource(R.string.journal_remove), color = colors.danger) }
    }
}

@Composable
private fun JournalSearch(query: String, onQuery: (String) -> Unit) {
    val colors = LocalLiyanColors.current
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(stringResource(R.string.journal_search), color = colors.textTertiary) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textTertiary) },
        singleLine = true,
        colors = journalFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun JournalField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        colors = journalFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun journalFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = LocalLiyanColors.current.textPrimary,
    unfocusedTextColor = LocalLiyanColors.current.textPrimary,
    focusedBorderColor = LocalLiyanColors.current.brandDim,
    unfocusedBorderColor = LocalLiyanColors.current.outlineSubtle,
    focusedContainerColor = LocalLiyanColors.current.surface,
    unfocusedContainerColor = LocalLiyanColors.current.surface,
    cursorColor = LocalLiyanColors.current.brand
)

private fun attachmentFrom(context: android.content.Context, uri: Uri): JournalAttachmentEntity? = runCatching {
    val mime = context.contentResolver.getType(uri).orEmpty().ifBlank { "application/octet-stream" }
    var name = uri.lastPathSegment ?: "附件"
    var size = 0L
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = c.getString(it) ?: name }
            c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { size = c.getLong(it) }
        }
    }
    val kind = when {
        mime.startsWith("image/") -> "image"
        mime.startsWith("video/") -> "video"
        mime.startsWith("audio/") -> "audio"
        mime == "application/pdf" -> "pdf"
        else -> "file"
    }
    JournalAttachmentEntity(entryId = 0, uri = uri.toString(), name = name, mimeType = mime, size = size, kind = kind)
}.getOrNull()

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> "大小未知"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
}

private val journalFmt = SimpleDateFormat("M月d日 HH:mm", Locale.CHINA)
private fun journalTime(ms: Long) = journalFmt.format(Date(ms))
