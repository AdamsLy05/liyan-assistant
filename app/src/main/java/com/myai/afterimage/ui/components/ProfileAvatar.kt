/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.myai.afterimage.data.LocalProfile
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors

@Composable
fun ProfileAvatar(
    profile: LocalProfile,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    contentDescription: String? = profile.nickname
) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val bitmap = remember(profile.avatarUri, size) {
        profile.avatarUri?.let { raw ->
            runCatching {
                val uri = Uri.parse(raw)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                val target = 256
                while (bounds.outWidth / sample > target || bounds.outHeight / sample > target) sample *= 2
                BitmapFactory.decodeStream(
                    context.contentResolver.openInputStream(uri),
                    null,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                )?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        modifier.size(size).clip(CircleShape)
            .background(colors.brand.copy(alpha = 0.14f))
            .border(0.8.dp, colors.brandDim.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(bitmap, contentDescription = contentDescription, modifier = Modifier.fillMaxSize())
        } else {
            Text(
                profile.initial,
                color = colors.brand,
                fontSize = if (size >= 64.dp) LiyanType.headline.fontSize else LiyanType.title.fontSize,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
