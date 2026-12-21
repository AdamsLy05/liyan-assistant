/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.myai.afterimage.provider.ChatAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_ATTACHMENT_BYTES = 12L * 1024L * 1024L
private const val MAX_TEXT_CHARS = 120_000

suspend fun loadChatAttachment(context: Context, uri: Uri): Result<ChatAttachment> =
    withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "附件"
            var declaredSize = -1L
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
                }
            }
            require(declaredSize <= MAX_ATTACHMENT_BYTES || declaredSize < 0) {
                "附件超过 12 MB：${displayName}"
            }
            val bytes = resolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArray(MAX_ATTACHMENT_BYTES.toInt() + 1)
                var total = 0
                while (total < buffer.size) {
                    val read = stream.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                require(total <= MAX_ATTACHMENT_BYTES) { "附件超过 12 MB：${displayName}" }
                buffer.copyOf(total)
            } ?: error("无法读取附件：$displayName")
            val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() }
                ?: mimeFromName(displayName)
            val text = if (mime.isTextLike()) {
                bytes.toString(Charsets.UTF_8).take(MAX_TEXT_CHARS)
            } else {
                null
            }
            val base64 = if (mime.startsWith("image/") || mime == "application/pdf" ||
                mime.startsWith("audio/") || mime.startsWith("video/")
            ) {
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            } else {
                null
            }
            ChatAttachment(
                name = displayName,
                mimeType = mime,
                sizeBytes = bytes.size.toLong(),
                base64 = base64,
                textContent = text
            )
        }
    }

private fun String.isTextLike(): Boolean =
    startsWith("text/") ||
        this == "application/json" ||
        this == "application/xml" ||
        this == "application/x-yaml" ||
        this == "application/javascript" ||
        this == "application/x-sh"

private fun mimeFromName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "webp" -> "image/webp"
    "gif" -> "image/gif"
    "pdf" -> "application/pdf"
    "txt", "md", "log", "csv", "json", "xml", "yaml", "yml", "kt", "java", "js", "ts", "html", "css" ->
        "text/plain"
    "mp3" -> "audio/mpeg"
    "wav" -> "audio/wav"
    "mp4" -> "video/mp4"
    "mov" -> "video/quicktime"
    else -> "application/octet-stream"
}

fun formatAttachmentSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024f * 1024f))
    bytes >= 1024L -> "${bytes / 1024L} KB"
    else -> "$bytes B"
}
