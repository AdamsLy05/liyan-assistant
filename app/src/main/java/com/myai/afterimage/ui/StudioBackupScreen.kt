/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.domain.studio.StudioBackup
import com.myai.afterimage.domain.studio.StudioBackupPackage
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun StudioBackupScreen(onBack: () -> Unit, onChanged: () -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var feedback by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<StudioBackupPackage?>(null) }

    fun export(uri: android.net.Uri) {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val records = AppGraph.records.recent(100_000)
                    val inbox = AppGraph.studio.inbox(100_000)
                    val extensions = AppGraph.studio.extensions()
                    val activity = AppGraph.studio.activity(100_000)
                    val journalEntries = AppGraph.journals.allEntries()
                    val journalAttachments = AppGraph.journals.allAttachments()
                    val assistants = AppGraph.assistants.all()
                    val preferences = AppGraph.prefs.exportPortable()
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("无法打开目标文件")
                    out.use {
                        StudioBackup.exportTo(
                            it, records, inbox, extensions, activity,
                            journalEntries, journalAttachments, assistants, preferences
                        )
                    }
                    AppGraph.studio.recordActivity(
                        module = "backup",
                        action = "export",
                        summary = "完整本地备份",
                        riskLevel = "READ",
                        ok = true
                    )
                    listOf(records.size, inbox.size, extensions.size, journalEntries.size, assistants.size)
                }
            }
            busy = false
            feedback = result.fold(
                onSuccess = { context.getString(R.string.studio_backup_export_done_v3, it[0], it[1], it[2], it[3], it[4]) },
                onFailure = { context.getString(R.string.studio_backup_failed, it.message?.take(100) ?: it.javaClass.simpleName) }
            )
        }
    }

    fun load(uri: android.net.Uri) {
        scope.launch {
            busy = true
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error("无法读取备份文件")
                    input.use { StudioBackup.parse(it).getOrThrow() }
                }
            }
            busy = false
            parsed.onSuccess { pendingRestore = it }
                .onFailure {
                    feedback = context.getString(
                        R.string.studio_backup_invalid,
                        it.message?.take(100) ?: it.javaClass.simpleName
                    )
                }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) export(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) load(uri) }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AppTopBarSolid(
                title = stringResource(R.string.studio_backup_title),
                onBack = onBack
            )
            LazyColumn(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.standard),
                contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card))
                            .background(colors.surface).padding(16.dp)
                    ) {
                        Text(
                            stringResource(R.string.studio_backup_intro_title),
                            color = colors.textPrimary,
                            fontSize = LiyanType.title.fontSize,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.studio_backup_intro_body),
                            color = colors.textSecondary,
                            fontSize = LiyanType.caption.fontSize
                        )
                    }
                }
                item {
                    BackupActionCard(
                        icon = Icons.Rounded.CloudUpload,
                        title = stringResource(R.string.studio_backup_export),
                        body = stringResource(R.string.studio_backup_export_body),
                        action = stringResource(R.string.studio_backup_export_action),
                        enabled = !busy
                    ) {
                        exportLauncher.launch("理砚助手-backup-${java.time.LocalDate.now()}.zip")
                    }
                }
                item {
                    BackupActionCard(
                        icon = Icons.Rounded.CloudDownload,
                        title = stringResource(R.string.studio_backup_import),
                        body = stringResource(R.string.studio_backup_import_body),
                        action = stringResource(R.string.studio_backup_import_action),
                        enabled = !busy
                    ) {
                        importLauncher.launch(arrayOf("application/zip", "application/json"))
                    }
                }
                item {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
                            .background(colors.brandContainer.copy(alpha = 0.48f)).padding(12.dp)
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = colors.brand)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.studio_backup_secrets_title),
                            color = colors.textPrimary,
                            fontSize = LiyanType.label.fontSize,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            stringResource(R.string.studio_backup_secrets_body),
                            color = colors.textSecondary,
                            fontSize = LiyanType.caption.fontSize
                        )
                    }
                }
                if (busy) {
                    item {
                        Text(
                            stringResource(R.string.studio_backup_running),
                            color = colors.textTertiary,
                            fontSize = LiyanType.label.fontSize
                        )
                    }
                }
            }
        }

        feedback?.let {
            LaunchedEffect(it) {
                delay(2600)
                feedback = null
            }
            AppToast(it, Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp))
        }
    }

    pendingRestore?.let { pack ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.studio_backup_restore_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = {
                Text(
                    stringResource(
                        R.string.studio_backup_restore_body,
                        pack.records.size,
                        pack.inbox.size,
                        pack.extensions.size,
                        pack.activity.size,
                        pack.journalEntries.size,
                        pack.assistants.size
                    ),
                    fontSize = LiyanType.label.fontSize
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        busy = true
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                AppGraph.records.upsertAll(pack.records)
                                val inbox = AppGraph.studio.restoreInbox(pack.inbox)
                                val ext = AppGraph.studio.restoreExtensions(pack.extensions)
                                val activity = AppGraph.studio.restoreActivity(pack.activity)
                                val journal = AppGraph.journals.restore(pack.journalEntries, pack.journalAttachments)
                                pack.assistants.forEach { AppGraph.assistants.save(it) }
                                val prefs = AppGraph.prefs.importPortable(pack.preferences)
                                AppGraph.studio.recordActivity(
                                    module = "backup",
                                    action = "restore",
                                    summary = "记录 ${pack.records.size} / 收件箱 $inbox / 扩展 $ext / 手记 $journal",
                                    riskLevel = "WRITE",
                                    ok = true
                                )
                                listOf(inbox, ext, activity, journal, pack.assistants.size, prefs)
                            }
                        }
                        busy = false
                        pendingRestore = null
                        onChanged()
                        feedback = result.fold(
                            onSuccess = {
                                context.getString(
                                    R.string.studio_backup_restore_done_v3,
                                    it[0], it[1], it[2], it[3], it[4]
                                )
                            },
                            onFailure = {
                                context.getString(R.string.studio_backup_failed, it.message?.take(100) ?: it.javaClass.simpleName)
                            }
                        )
                    }
                }) {
                    Text(stringResource(R.string.studio_backup_restore_confirm), color = colors.brand)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text(stringResource(R.string.settings_cancel), color = colors.textTertiary)
                }
            }
        )
    }
}

@Composable
private fun BackupActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    action: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card))
            .background(colors.surface).padding(16.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.brand)
        Spacer(Modifier.height(8.dp))
        Text(title, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
        Text(body, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        Spacer(Modifier.height(10.dp))
        AppTextButton(text = action, onClick = onClick, enabled = enabled, emphasized = true)
    }
}
