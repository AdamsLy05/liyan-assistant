/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.myai.afterimage.ui.components.rememberExperienceMaterial
import com.myai.afterimage.ui.theme.LiyanColors
import com.myai.afterimage.ui.theme.LocalExperience
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.ThemeAtmosphere
import kotlin.math.sin

/**
 * Shared background language. This paints atmospheric layers instead of only
 * swapping a flat ColorScheme.
 */
@Composable
fun Modifier.liyanThemeBackground(
    colors: LiyanColors,
    strong: Boolean = false
): Modifier {
    val experience = LocalExperience.current
    val motion = LocalMotion.current
    val material = rememberExperienceMaterial(experience, colors)
    val phase = if (!experience.visualsEnabled || !experience.motionEnabled || motion.reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "materialParallax")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(motion.ambient, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "materialPhase"
        )
        value
    }
    return drawBehind {
        val strength = (if (strong) 1f else 0.62f) *
            (0.35f + experience.visualIntensity * 0.65f)
        drawRect(
            Brush.linearGradient(
                listOf(colors.atmosphereTop, colors.bg, colors.atmosphereBottom),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        )
        if (material != null && experience.visualsEnabled) {
            val depth = experience.spatialDepth
            val overscan = 0.08f + depth * 0.06f
            val dx = (sin(phase * Math.PI.toFloat() * 2f) * size.width * overscan * 0.32f).toInt()
            val dy = (-size.height * overscan * 0.5f).toInt()
            drawImage(
                image = material,
                dstOffset = IntOffset(dx, dy),
                dstSize = IntSize(
                    (size.width * (1f + overscan * 2f)).toInt(),
                    (size.height * (1f + overscan * 2f)).toInt()
                ),
                alpha = (0.11f + experience.materialStrength * 0.26f) * strength
            )
            drawRect(
                Brush.linearGradient(
                    listOf(colors.bg.copy(alpha = 0.18f), colors.bg.copy(alpha = 0.66f)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
        }
        drawRect(
            brush = Brush.linearGradient(
                listOf(colors.brand.copy(alpha = 0.075f * strength), colors.brand.copy(alpha = 0.001f)),
                start = Offset.Zero,
                end = Offset(size.width * 0.72f, size.height * 0.42f)
            )
        )
        when (colors.atmosphere) {
            ThemeAtmosphere.PAPER -> {
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(colors.atmosphereGlow.copy(alpha = 0.16f * strength), colors.atmosphereGlow.copy(alpha = 0.001f)),
                        start = Offset(size.width, 0f),
                        end = Offset(size.width * 0.38f, size.height * 0.46f)
                    )
                )
                liquidRibbon(colors.info.copy(alpha = 0.06f * strength), size.height * 0.70f, size.height * 0.055f)
                liquidRibbon(colors.brand.copy(alpha = 0.045f * strength), size.height * 0.82f, size.height * 0.035f)
            }

            ThemeAtmosphere.DUSK -> {
                val sun = Offset(size.width * 0.82f, size.height * 0.13f)
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(
                            colors.atmosphereGlow.copy(alpha = 0.20f * strength),
                            colors.creative.copy(alpha = 0.06f * strength),
                            colors.creative.copy(alpha = 0.001f)
                        ),
                        start = sun,
                        end = Offset(size.width * 0.22f, size.height * 0.52f)
                    )
                )
                drawCircle(colors.atmosphereGlow.copy(alpha = 0.52f * strength), size.width * 0.055f, sun)
                liquidRibbon(colors.creative.copy(alpha = 0.10f * strength), size.height * 0.65f, size.height * 0.08f)
                liquidRibbon(colors.warning.copy(alpha = 0.075f * strength), size.height * 0.78f, size.height * 0.055f)
            }

            ThemeAtmosphere.INK -> {
                val lens = Offset(size.width * 0.82f, size.height * 0.15f)
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(
                            colors.brand.copy(alpha = 0.15f * strength),
                            colors.info.copy(alpha = 0.05f * strength),
                            colors.info.copy(alpha = 0.001f)
                        ),
                        start = lens,
                        end = Offset(size.width * 0.20f, size.height * 0.50f)
                    )
                )
                drawCircle(colors.atmosphereMist.copy(alpha = 0.12f * strength), size.width * 0.034f, lens)
                repeat(3) { index ->
                    drawCircle(
                        colors.brand.copy(alpha = (0.10f - index * 0.018f) * strength),
                        radius = size.width * (0.12f + index * 0.055f),
                        center = lens,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                    )
                }
                liquidRibbon(colors.brand.copy(alpha = 0.055f * strength), size.height * 0.72f, size.height * 0.075f)
                liquidRibbon(colors.info.copy(alpha = 0.035f * strength), size.height * 0.84f, size.height * 0.045f)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.liquidRibbon(
    color: androidx.compose.ui.graphics.Color,
    baseline: Float,
    lift: Float
) {
    val path = Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, baseline)
        cubicTo(
            size.width * 0.18f, baseline - lift,
            size.width * 0.34f, baseline + lift * 0.50f,
            size.width * 0.50f, baseline - lift * 0.40f
        )
        cubicTo(
            size.width * 0.68f, baseline - lift * 1.15f,
            size.width * 0.84f, baseline + lift * 0.45f,
            size.width, baseline - lift * 0.25f
        )
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}
