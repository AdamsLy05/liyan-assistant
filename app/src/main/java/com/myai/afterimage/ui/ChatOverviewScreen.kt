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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.LocalProfile
import com.myai.afterimage.data.ProviderStatus
import com.myai.afterimage.data.db.ConversationEntity
import com.myai.afterimage.data.db.ProviderConfigEntity
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.AppGroupDivider
import com.myai.afterimage.ui.components.AppGroupRow
import com.myai.afterimage.ui.components.AppGroupSurface
import com.myai.afterimage.ui.components.AppSectionTitle
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.ProfileAvatar
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius

/**
 * 对话一级页面：管理会话、模型与进入点，不再直接渲染聊天详情。
 */
@Composable
fun ChatOverviewScreen(
    profile: LocalProfile,
    conversations: List<ConversationEntity>,
    provider: ProviderStatus,
    onModelChanged: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit,
    onOpenConversation: (Long) -> Unit,
    onNewConversation: () -> Unit
) {
    val colors = LocalLiyanColors.current
    var query by rememberSaveable { mutableStateOf("") }
    var modelDialog by remember { mutableStateOf(false) }
    var modelQuery by remember { mutableStateOf("") }
    var providers by remember { mutableStateOf<List<ProviderConfigEntity>>(emptyList()) }
    var activeProviderId by remember { mutableStateOf("") }
    val filtered = remember(conversations, query) {
        if (query.isBlank()) conversations
        else conversations.filter { it.title.contains(query, ignoreCase = true) }
    }

    LaunchedEffect(modelDialog) {
        if (modelDialog) {
            providers = runCatching { AppGraph.providers.all() }.getOrDefault(emptyList())
            activeProviderId = AppGraph.providers.activeId().orEmpty()
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().contentMaxWidth(ContentWidth.standard),
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 118.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onOpenAccount),
                    contentAlignment = Alignment.Center
                ) {
                    ProfileAvatar(profile = profile, size = 38.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.chat_overview_title),
                        color = colors.textPrimary,
                        fontSize = LiyanType.headline.fontSize,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        profile.nickname,
                        color = colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize
                    )
                }
                AppIconButton(
                    contentDescription = stringResource(R.string.home_settings),
                    onClick = onOpenSettings,
                    visualSize = 42.dp,
                    background = colors.surface,
                    borderColor = colors.outlineSubtle
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = colors.textPrimary)
                }
            }
        }

        item {
            AppGroupSurface {
                AppGroupRow(
                    title = stringResource(R.string.chat_overview_new),
                    icon = Icons.Rounded.Add,
                    iconTint = colors.brand,
                    onClick = onNewConversation
                )
            }
        }

        item {
            AppGroupSurface {
                AppGroupRow(
                    title = provider.displayModel.ifBlank { stringResource(R.string.chat_overview_model_unset) },
                    subtitle = provider.label.ifBlank { modelStatusText(provider) },
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = statusColor(provider),
                    trailingText = stringResource(R.string.chat_overview_switch_model),
                    onClick = { modelDialog = true }
                )
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.chat_overview_search), color = colors.textTertiary) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textTertiary) },
                singleLine = true,
                shape = RoundedCornerShape(Radius.field),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.brandDim,
                    unfocusedBorderColor = colors.outlineSubtle,
                    focusedContainerColor = colors.surface.copy(alpha = 0.82f),
                    unfocusedContainerColor = colors.surface.copy(alpha = 0.64f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            AppSectionTitle(
                title = stringResource(R.string.chat_overview_recent),
                supporting = if (filtered.isEmpty()) null else stringResource(R.string.chat_overview_recent_count, filtered.size)
            )
        }

        if (filtered.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 44.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(if (query.isBlank()) R.string.chat_overview_empty else R.string.chat_overview_no_match),
                        color = colors.textSecondary,
                        fontSize = LiyanType.body.fontSize
                    )
                }
            }
        } else {
            item {
                AppGroupSurface {
                    filtered.forEachIndexed { index, conversation ->
                        ChatOverviewRow(conversation) { onOpenConversation(conversation.id) }
                        if (index < filtered.lastIndex) AppGroupDivider()
                    }
                }
            }
        }
    }

    if (modelDialog) {
        AlertDialog(
            onDismissRequest = { modelDialog = false },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.chat_switch_model)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = modelQuery,
                        onValueChange = { modelQuery = it },
                        placeholder = { Text(stringResource(R.string.chat_search_models)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    providers.filter {
                        modelQuery.isBlank() || it.label.contains(modelQuery, true) || it.model.contains(modelQuery, true)
                    }.take(12).forEach { config ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
                                .clickable {
                                    AppGraph.providers.setActive(config.id)
                                    onModelChanged()
                                    modelDialog = false
                                }.padding(11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(config.label, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                                Text(config.model, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                            }
                            if (config.id == activeProviderId) {
                                Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.chat_current_in_use), tint = colors.brand)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { modelDialog = false }) {
                    Text(stringResource(R.string.common_close), color = colors.brand)
                }
            },
            dismissButton = {
                TextButton(onClick = { modelDialog = false; onOpenSettings() }) {
                    Text(stringResource(R.string.chat_manage_configs), color = colors.textTertiary)
                }
            }
        )
    }
}

@Composable
private fun ChatOverviewRow(conversation: ConversationEntity, onClick: () -> Unit) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.11f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = colors.brand, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                conversation.title,
                color = colors.textPrimary,
                fontSize = LiyanType.body.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                relativeTime(conversation.updatedAt),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize
            )
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(17.dp))
    }
}
