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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.AssistantProfileEntity
import com.myai.afterimage.data.db.ProviderConfigEntity
import com.myai.afterimage.domain.Skills
import com.myai.afterimage.provider.ToolSpec
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.UUID

@Composable
fun AssistantCenterScreen(
    onBack: () -> Unit,
    onOpenChat: () -> Unit,
    initialAssistants: List<AssistantProfileEntity>? = null
) {
    val colors = LocalLiyanColors.current
    val scope = rememberCoroutineScope()
    var assistants by remember { mutableStateOf(initialAssistants.orEmpty()) }
    var editing by remember { mutableStateOf<AssistantProfileEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<AssistantProfileEntity?>(null) }

    // Seed and take an explicit first snapshot so the screen never flashes a false
    // empty state while Room's cold Flow is starting. The Flow remains authoritative.
    LaunchedEffect(Unit) {
        AppGraph.assistants.ensureBuiltins()
        if (initialAssistants == null) assistants = AppGraph.assistants.all()
        AppGraph.assistants.observeAll().collect { assistants = it }
    }

    Box(Modifier.fillMaxSize().liyanThemeBackground(colors)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AppTopBarSolid(
                title = stringResource(R.string.assistant_center_title),
                onBack = onBack,
                actions = {
                    AppIconButton(
                        contentDescription = stringResource(R.string.assistant_create),
                        onClick = {
                            editing = AssistantProfileEntity(
                                id = "assistant.custom.${UUID.randomUUID()}",
                                name = "",
                                description = "",
                                systemPrompt = ""
                            )
                        },
                        visualSize = 36.dp,
                        background = colors.surface,
                        borderColor = colors.outlineSubtle
                    ) { Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.brand) }
                }
            )
            LazyColumn(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading),
                contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(assistants, key = { it.id }) { assistant ->
                    AssistantCard(
                        assistant = assistant,
                        selected = AppGraph.prefs.selectedAssistantId() == assistant.id,
                        onUse = {
                            AppGraph.prefs.setSelectedAssistantId(assistant.id)
                            onOpenChat()
                        },
                        onEdit = { editing = assistant },
                        onDelete = { pendingDelete = assistant }
                    )
                }
            }
        }
    }

    editing?.let { assistant ->
        AssistantEditor(
            initial = assistant,
            onDismiss = { editing = null },
            onSave = { updated ->
                scope.launch {
                    AppGraph.assistants.save(updated)
                    editing = null
                }
            }
        )
    }

    pendingDelete?.let { assistant ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.assistant_delete_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = { Text(stringResource(R.string.assistant_delete_body, assistant.name), fontSize = LiyanType.label.fontSize) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        AppGraph.assistants.delete(assistant.id)
                        if (AppGraph.prefs.selectedAssistantId() == assistant.id) {
                            AppGraph.prefs.setSelectedAssistantId("assistant.liyan.default")
                        }
                        pendingDelete = null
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
private fun AssistantCard(
    assistant: AssistantProfileEntity,
    selected: Boolean,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card))
            .background(if (selected) colors.brandContainer else colors.surface.copy(alpha = if (colors.isDark) 0.76f else 0.82f))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.brand) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(assistant.name, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize, fontWeight = FontWeight.Medium)
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.success, modifier = Modifier.size(15.dp))
                    }
                }
                Text(
                    assistant.description,
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextButton(text = stringResource(R.string.assistant_use), onClick = onUse, emphasized = !selected)
            AppTextButton(text = stringResource(R.string.assistant_edit), onClick = onEdit)
            if (!assistant.builtin) {
                AppTextButton(text = stringResource(R.string.settings_delete), onClick = onDelete)
            }
        }
    }
}

@Composable
private fun AssistantEditor(
    initial: AssistantProfileEntity,
    onDismiss: () -> Unit,
    onSave: (AssistantProfileEntity) -> Unit
) {
    val colors = LocalLiyanColors.current
    var name by remember { mutableStateOf(initial.name) }
    var description by remember { mutableStateOf(initial.description) }
    var prompt by remember { mutableStateOf(initial.systemPrompt) }
    var defaultModel by remember { mutableStateOf(initial.defaultModel.orEmpty()) }
    var providerId by remember { mutableStateOf(initial.defaultProviderId) }
    var selectedTools by remember { mutableStateOf(parseAssistantNames(initial.toolAllowlistJson)) }
    var selectedSkills by remember { mutableStateOf(parseAssistantNames(initial.skillAllowlistJson)) }
    var toolSpecs by remember { mutableStateOf<List<ToolSpec>>(emptyList()) }
    var providerOptions by remember { mutableStateOf<List<ProviderConfigEntity>>(emptyList()) }
    val skillFiles = remember { Skills.allFiles().map { it.nameWithoutExtension } }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        toolSpecs = runCatching { AppGraph.tools.specs() }.getOrDefault(emptyList())
        providerOptions = runCatching { AppGraph.providers.all() }.getOrDefault(emptyList())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(if (initial.builtin) R.string.assistant_edit else R.string.assistant_create), fontSize = LiyanType.bodyLarge.fontSize) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AssistantField(stringResource(R.string.assistant_name), name, { name = it.take(32) }, true)
                AssistantField(stringResource(R.string.assistant_description), description, { description = it.take(160) }, true)
                AssistantField(stringResource(R.string.assistant_prompt), prompt, { prompt = it.take(8000) }, false)
                AssistantField(
                    stringResource(R.string.assistant_default_model),
                    defaultModel,
                    { defaultModel = it.take(120) },
                    true
                )
                if (providerOptions.isNotEmpty()) {
                    Text(
                        stringResource(R.string.assistant_default_provider),
                        color = colors.textSecondary,
                        fontSize = LiyanType.label.fontSize,
                        fontWeight = FontWeight.Medium
                    )
                    AppTextButton(
                        text = stringResource(R.string.assistant_provider_follow_current),
                        onClick = { providerId = null },
                        emphasized = providerId == null
                    )
                    providerOptions.forEach { provider ->
                        AppTextButton(
                            text = provider.label,
                            onClick = {
                                providerId = provider.id
                                if (defaultModel.isBlank()) defaultModel = provider.model
                            },
                            emphasized = providerId == provider.id
                        )
                    }
                }
                AssistantScopeList(
                    title = stringResource(R.string.assistant_tools_scope),
                    hint = stringResource(R.string.assistant_tools_hint),
                    names = toolSpecs.map { it.name },
                    selected = selectedTools,
                    onToggle = { name ->
                        selectedTools = if (name in selectedTools) selectedTools - name else selectedTools + name
                    },
                    label = { name -> toolSpecs.firstOrNull { it.name == name }?.description ?: name }
                )
                AssistantScopeList(
                    title = stringResource(R.string.assistant_skills_scope),
                    hint = stringResource(R.string.assistant_skills_hint),
                    names = skillFiles,
                    selected = selectedSkills,
                    onToggle = { name ->
                        selectedSkills = if (name in selectedSkills) selectedSkills - name else selectedSkills + name
                    },
                    label = { it }
                )
                Text(stringResource(R.string.assistant_config_note), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                error?.let { Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank() || description.isBlank() || prompt.isBlank()) {
                    error = "请填写名称、简介与行为说明"
                } else {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            description = description.trim(),
                            systemPrompt = prompt.trim(),
                            toolAllowlistJson = JSONArray(selectedTools.toList()).toString(),
                            skillAllowlistJson = JSONArray(selectedSkills.toList()).toString(),
                            defaultProviderId = providerId,
                            defaultModel = defaultModel.trim().ifBlank { null }
                        )
                    )
                }
            }) { Text(stringResource(R.string.profile_save), color = colors.brand) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) }
        }
    )
}

@Composable
private fun AssistantScopeList(
    title: String,
    hint: String,
    names: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    label: (String) -> String
) {
    val colors = LocalLiyanColors.current
    Text(title, color = colors.textSecondary, fontSize = LiyanType.label.fontSize, fontWeight = FontWeight.Medium)
    Text(hint, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
    names.forEach { name ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable { onToggle(name) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = name in selected, onCheckedChange = { onToggle(name) })
            Text(
                label(name).take(100),
                color = colors.textPrimary,
                fontSize = LiyanType.label.fontSize,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun parseAssistantNames(json: String): Set<String> = runCatching {
    val arr = JSONArray(json)
    (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
}.getOrDefault(emptySet())

@Composable
private fun AssistantField(label: String, value: String, onChange: (String) -> Unit, singleLine: Boolean) {
    val colors = LocalLiyanColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 4,
        maxLines = if (singleLine) 1 else 10,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedBorderColor = colors.brandDim,
            unfocusedBorderColor = colors.outlineSubtle,
            cursorColor = colors.brand
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
