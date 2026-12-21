/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.domain.Skills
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
import java.io.File

@Composable
fun SkillsCenterScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember { mutableStateOf(Skills.allFiles()) }
    var editing by remember { mutableStateOf<File?>(null) }
    var pendingDelete by remember { mutableStateOf<File?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("无法读取文件")
                    require(text.length <= 100_000) { "Skill 文件不能超过 100KB" }
                    val name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.endsWith(".md", true) }
                        ?: "导入-${System.currentTimeMillis()}.md"
                    val target = File(Skills.dir(), name)
                    target.writeText(text)
                    target
                }
            }
            result.onSuccess { files = Skills.allFiles(); feedback = context.getString(R.string.skills_imported, it.name) }
                .onFailure { feedback = it.message }
        }
    }

    Column(Modifier.fillMaxSize().liyanThemeBackground(colors).statusBarsPadding()) {
        AppTopBarSolid(
            title = stringResource(R.string.skills_title),
            onBack = onBack,
            actions = {
                AppIconButton(
                    contentDescription = stringResource(R.string.skills_import),
                    onClick = { importer.launch(arrayOf("text/markdown","text/plain","application/octet-stream")) },
                    visualSize = 36.dp,
                    background = colors.surface,
                    borderColor = colors.outlineSubtle
                ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.brand) }
            }
        )
        LazyColumn(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading),
            contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.skills_safety_note),
                    color = colors.textSecondary,
                    fontSize = LiyanType.caption.fontSize
                )
            }
            feedback?.let { item { Text(it, color = colors.brand, fontSize = LiyanType.caption.fontSize) } }
            if (files.isEmpty()) {
                item { Text(stringResource(R.string.skills_empty), color = colors.textTertiary, modifier = Modifier.padding(24.dp)) }
            } else {
                items(files, key = { it.absolutePath }) { file ->
                    val enabled = file.name !in AppGraph.prefs.disabledSkills()
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card)).background(colors.surface)
                            .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(Radius.card)).padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.brand)
                            Spacer(Modifier.size(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(file.nameWithoutExtension, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize, fontWeight = FontWeight.Medium)
                                Text("${file.length()} B · ${stringResource(R.string.skills_local_source)}", color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                            }
                            Switch(
                                checked = enabled,
                                onCheckedChange = { AppGraph.prefs.setSkillEnabled(file.name, it); files = Skills.allFiles() },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppTextButton(stringResource(R.string.skills_preview_edit), { editing = file })
                            AppTextButton(stringResource(R.string.settings_delete), { pendingDelete = file })
                        }
                    }
                }
            }
        }
    }

    editing?.let { file ->
        SkillEditor(file, { editing = null }, {
            editing = null
            files = Skills.allFiles()
            feedback = context.getString(R.string.skills_saved)
        })
    }
    pendingDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.skills_delete_title)) },
            text = { Text(stringResource(R.string.skills_delete_body, file.name)) },
            confirmButton = { TextButton(onClick = { file.delete(); pendingDelete = null; files = Skills.allFiles() }) { Text(stringResource(R.string.settings_delete), color = colors.danger) } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) } }
        )
    }
}

@Composable
private fun SkillEditor(file: File, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val colors = LocalLiyanColors.current
    var text by remember { mutableStateOf(runCatching { file.readText() }.getOrDefault("")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(file.nameWithoutExtension) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 100_000) text = it },
                minLines = 10,
                maxLines = 18,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    focusedBorderColor = colors.brandDim,
                    unfocusedBorderColor = colors.outlineSubtle,
                    cursorColor = colors.brand
                ),
                modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)
            )
        },
        confirmButton = { TextButton(onClick = { runCatching { file.writeText(text) }; onSaved() }) { Text(stringResource(R.string.journal_save), color = colors.brand) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) } }
    )
}
