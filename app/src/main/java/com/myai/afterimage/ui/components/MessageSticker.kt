/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myai.afterimage.provider.ChatAttachment
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Spacing

enum class SemanticKind(
    val label: String,
    val detail: String,
    val icon: ImageVector
) {
    VIDEO("视频创作", "识别到视频生成或镜头叙事意图", Icons.Rounded.Movie),
    IMAGE("图像创作", "识别到图片、海报或视觉生成意图", Icons.Rounded.Image),
    CODE("代码任务", "识别到编程、调试或终端任务", Icons.Rounded.Code),
    RESEARCH("资料研究", "识别到搜索、整理或资料分析", Icons.Rounded.Search),
    TABLE("结构化内容", "识别到表格、方案或报告任务", Icons.Rounded.TableChart),
    DOCUMENT("文档附件", "消息包含用户选择的文档", Icons.Rounded.Description),
    FILE("文件附件", "消息包含用户选择的文件", Icons.Rounded.Description),
    CREATIVE("创作任务", "识别到开放式内容创作", Icons.Rounded.AutoAwesome)
}

object MessageIntent {
    /**
     * Weighted intent routing. Attachments outrank text because MIME is concrete;
     * text only produces a sticker when a task verb is present.
     */
    fun classify(content: String, attachments: List<ChatAttachment>): SemanticKind? {
        val mime = attachments.map { it.mimeType.lowercase() }
        if (mime.any { it.startsWith("video/") }) return SemanticKind.VIDEO
        if (mime.any { it.startsWith("image/") }) return SemanticKind.IMAGE
        if (mime.any { it.startsWith("text/") || it == "application/pdf" }) return SemanticKind.DOCUMENT
        if (attachments.isNotEmpty()) return SemanticKind.FILE

        val text = content.lowercase()
        fun any(vararg words: String) = words.any(text::contains)
        return when {
            any("视频", "镜头", "分镜", "影片", "video", "film") -> SemanticKind.VIDEO
            any("图片", "海报", "插画", "视觉", "image", "poster") -> SemanticKind.IMAGE
            any("代码", "编程", "调试", "运行程序", "终端", "code", "debug", "terminal", "python", "kotlin") ->
                SemanticKind.CODE
            any("搜索", "查资料", "调研", "整理信息", "research", "search") -> SemanticKind.RESEARCH
            any("表格", "方案", "报告", "ppt", "幻灯片", "table", "report") -> SemanticKind.TABLE
            any("写一篇", "创作", "故事", "文案", "剧本", "script", "write") -> SemanticKind.CREATIVE
            else -> null
        }
    }
}

@Composable
fun MessageSticker(kind: SemanticKind) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    var expanded by remember(kind) { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (expanded) 1.02f else 1f,
        animationSpec = motion.spring(),
        label = "stickerScale"
    )
    val tint: Color = when (kind) {
        SemanticKind.VIDEO -> colors.creative
        SemanticKind.IMAGE -> colors.warning
        SemanticKind.CODE -> colors.info
        SemanticKind.RESEARCH -> colors.success
        SemanticKind.TABLE -> colors.brand
        SemanticKind.DOCUMENT, SemanticKind.FILE -> colors.textSecondary
        SemanticKind.CREATIVE -> colors.creative
    }
    Row(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.10f))
            .border(0.8.dp, tint.copy(alpha = 0.34f), CircleShape)
            .semantics {
                role = Role.Button
                onClick(label = kind.label) { expanded = !expanded; true }
            }
            .clickable(role = Role.Button, onClickLabel = kind.label) { expanded = !expanded }
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Icon(kind.icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(kind.label, color = tint, style = LiyanType.caption)
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(motion.tween(motion.feedback)) + scaleIn(
                motion.tween(motion.feedback),
                initialScale = 0.92f
            ),
            exit = fadeOut(motion.tween(motion.feedback)) + scaleOut(
                motion.tween(motion.feedback),
                targetScale = 0.96f
            )
        ) {
            Text(
                kind.detail,
                color = colors.textSecondary,
                style = LiyanType.caption,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
