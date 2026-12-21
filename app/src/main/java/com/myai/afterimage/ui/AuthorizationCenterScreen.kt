/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.data.db.ConversationEntity
import com.myai.afterimage.ui.components.AppGroupDivider
import com.myai.afterimage.ui.components.AppGroupRow
import com.myai.afterimage.ui.components.AppGroupSurface
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Spacing
import java.util.Locale

private fun bi(zh: String, en: String): String =
    if (Locale.getDefault().language == "en") en else zh

@Composable
fun AuthorizationCenterScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val sessionGrants by AppGraph.chat.sessionAuthorizations.collectAsStateWithLifecycle()
    val taskGrants by AppGraph.chat.taskAuthorizations.collectAsStateWithLifecycle()
    val conversations by AppGraph.conversations.observeConversations()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val titles = conversations.associate { it.id to it.title }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AppTopBarSolid(title = bi("当前生效授权", "Active authorizations"), onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.standard),
            contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            if (taskGrants.isEmpty() && sessionGrants.isEmpty()) {
                item {
                    Text(
                        bi(
                            "当前没有会话级授权。每次操作仍会单独确认。",
                            "No conversation-level grants are active. Each operation still asks separately."
                        ),
                        color = colors.textTertiary,
                        style = LiyanType.body
                    )
                }
            } else {
                taskGrants.forEach { (conversationId, list) ->
                    if (list.isEmpty()) return@forEach
                    item {
                        AppGroupSurface {
                            AppGroupRow(
                                title = bi("本轮任务 · ", "Current task · ") +
                                    (titles[conversationId] ?: "#$conversationId"),
                                subtitle = list.joinToString("\n") { "${it.label} · ${it.riskClass.label}" },
                                showChevron = false
                            )
                            AppGroupDivider()
                            Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                                AppTextButton(
                                    text = bi("撤销本轮任务全部授权", "Revoke all for this task"),
                                    onClick = {
                                        AppGraph.chat.revokeTaskAuthorizations(conversationId)
                                    }
                                )
                            }
                        }
                    }
                }
                sessionGrants.forEach { (conversationId, list) ->
                    if (list.isEmpty()) return@forEach
                    item {
                        AppGroupSurface {
                            AppGroupRow(
                                title = bi("本次对话 · ", "This conversation · ") +
                                    (titles[conversationId] ?: "#$conversationId"),
                                subtitle = list.joinToString("\n") { "${it.label} · ${it.riskClass.label}" },
                                showChevron = false
                            )
                            AppGroupDivider()
                            Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                                AppTextButton(
                                    text = bi("撤销该对话全部授权", "Revoke all for this conversation"),
                                    onClick = {
                                        AppGraph.chat.revokeSessionAuthorizations(conversationId)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

