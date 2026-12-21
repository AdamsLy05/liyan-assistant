/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.myai.afterimage.provider.ChatAttachment
import com.myai.afterimage.R
import com.myai.afterimage.ui.formatAttachmentSize
import com.myai.afterimage.ui.theme.Borders
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Spacing
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PendingAttachmentCard(
    attachment: ChatAttachment,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiyanColors.current
    val image = rememberAttachmentImage(attachment)
    val removeLabel = "${stringResource(R.string.chat_remove_attachment)} ${attachment.name}"
    Box(
        modifier
            .width(164.dp)
            .height(96.dp)
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surfaceRaised.copy(alpha = 0.92f))
            .border(Borders.hairline, colors.brand.copy(alpha = 0.28f), RoundedCornerShape(Radius.md))
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = attachment.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to androidx.compose.ui.graphics.Color.Transparent,
                        0.55f to androidx.compose.ui.graphics.Color.Transparent,
                        1f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.72f)
                    )
                )
            )
        } else {
            FileGlyph(attachment, Modifier.align(Alignment.Center))
        }
        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(9.dp)
        ) {
            Text(
                attachment.name,
                color = if (image != null) androidx.compose.ui.graphics.Color.White else colors.textPrimary,
                style = LiyanType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${attachment.mimeType.substringAfter('/').uppercase()} · ${formatAttachmentSize(attachment.sizeBytes)}",
                color = if (image != null) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.72f) else colors.textTertiary,
                style = LiyanType.caption,
                maxLines = 1
            )
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(5.dp).size(28.dp).clip(CircleShape)
                .background(colors.bg.copy(alpha = 0.78f))
                .semantics {
                    role = Role.Button
                    contentDescription = removeLabel
                }
                .clickable(
                    role = Role.Button,
                    onClickLabel = removeLabel,
                    onClick = onRemove
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, null, tint = colors.textPrimary, modifier = Modifier.size(14.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SentAttachmentGrid(
    attachments: List<ChatAttachment>,
    modifier: Modifier = Modifier
) {
    if (attachments.isEmpty()) return
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        maxItemsInEachRow = 2
    ) {
        attachments.forEach { attachment ->
            SentAttachmentCard(attachment)
        }
    }
}

@Composable
private fun SentAttachmentCard(attachment: ChatAttachment) {
    val colors = LocalLiyanColors.current
    val image = rememberAttachmentImage(attachment)
    var viewing by remember(attachment.name) { mutableStateOf(false) }
    if (image != null) {
        Box(
            Modifier.width(152.dp).height(112.dp)
                .clip(RoundedCornerShape(Radius.md))
                .border(Borders.hairline, colors.brand.copy(alpha = 0.22f), RoundedCornerShape(Radius.md))
                .clickable(role = Role.Button, onClickLabel = attachment.name) { viewing = true }
        ) {
            Image(
                bitmap = image,
                contentDescription = attachment.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                attachment.name,
                color = androidx.compose.ui.graphics.Color.White,
                style = LiyanType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                    .padding(6.dp)
            )
        }
        if (viewing) {
            Dialog(
                onDismissRequest = { viewing = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.94f))
                ) {
                    Image(
                        bitmap = image,
                        contentDescription = attachment.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(20.dp)
                    )
                    AppIconButton(
                        contentDescription = stringResource(R.string.chat_close_image_preview),
                        onClick = { viewing = false },
                        modifier = Modifier.align(Alignment.TopEnd).padding(18.dp),
                        tint = androidx.compose.ui.graphics.Color.White
                    ) {
                        Icon(Icons.Rounded.Close, null, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    } else {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(Radius.md))
                .background(colors.surfaceRaised.copy(alpha = 0.78f))
                .border(Borders.hairline, colors.brand.copy(alpha = 0.18f), RoundedCornerShape(Radius.md))
                .padding(9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FileGlyph(attachment, Modifier.size(38.dp))
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    attachment.name,
                    color = colors.textPrimary,
                    style = LiyanType.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${attachment.mimeType.uppercase()} · ${formatAttachmentSize(attachment.sizeBytes)}",
                    color = colors.textTertiary,
                    style = LiyanType.caption,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun FileGlyph(attachment: ChatAttachment, modifier: Modifier = Modifier) {
    val colors = LocalLiyanColors.current
    val icon = when {
        attachment.mimeType == "application/pdf" -> Icons.Rounded.PictureAsPdf
        attachment.mimeType.startsWith("audio/") -> Icons.Rounded.AudioFile
        attachment.mimeType.startsWith("video/") -> Icons.Rounded.Movie
        attachment.isImage -> Icons.Rounded.Image
        else -> Icons.Rounded.Description
    }
    Box(
        modifier.size(46.dp).clip(RoundedCornerShape(Radius.sm))
            .background(colors.brand.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = colors.brand, modifier = Modifier.size(23.dp))
    }
}

@Composable
private fun rememberAttachmentImage(attachment: ChatAttachment): ImageBitmap? {
    val encoded = attachment.base64
    var image by remember(encoded) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(encoded) {
        image = if (!attachment.isImage || encoded.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                runCatching {
                    val bytes = Base64.decode(encoded, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return image
}
