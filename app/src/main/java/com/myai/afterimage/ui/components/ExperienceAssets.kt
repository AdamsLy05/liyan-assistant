/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.myai.afterimage.data.experience.ExperienceProfile
import com.myai.afterimage.data.experience.VisualMaterial
import com.myai.afterimage.ui.theme.LiyanColors
import com.myai.afterimage.ui.theme.ThemeAtmosphere
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads the packaged high-resolution environments on a worker thread and keeps a
 * tiny two-entry cache. The raw assets are intentionally high quality; runtime
 * decode remains bounded and only the active material is retained.
 */
object ExperienceAssets {
    private val cache = LruCache<String, ImageBitmap>(2)

    fun cached(path: String): ImageBitmap? = synchronized(cache) { cache.get(path) }

    suspend fun load(context: Context, path: String): ImageBitmap? {
        cached(path)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(path).use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()?.also { synchronized(cache) { cache.put(path, it) } }
        }
    }
}

fun ExperienceProfile.effectiveMaterial(colors: LiyanColors): VisualMaterial {
    if (material != VisualMaterial.AUTO) return material
    return when (colors.atmosphere) {
        ThemeAtmosphere.PAPER -> VisualMaterial.PAPER_LIGHT
        ThemeAtmosphere.DUSK -> VisualMaterial.DUSK_GLASS
        ThemeAtmosphere.INK -> VisualMaterial.INK_DEPTH
    }
}

@Composable
fun rememberExperienceMaterial(
    profile: ExperienceProfile,
    colors: LiyanColors
): ImageBitmap? {
    val context = LocalContext.current
    val chosen = profile.effectiveMaterial(colors)
    var bitmap by remember(chosen.asset) { mutableStateOf(ExperienceAssets.cached(chosen.asset)) }
    LaunchedEffect(chosen.asset, profile.visualsEnabled) {
        bitmap = if (profile.visualsEnabled) ExperienceAssets.load(context, chosen.asset) else null
    }
    return bitmap
}
