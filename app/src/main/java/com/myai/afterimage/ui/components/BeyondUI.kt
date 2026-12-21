/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.myai.afterimage.system.SensoryEvent
import com.myai.afterimage.system.SensoryOrchestrator
import com.myai.afterimage.ui.theme.Borders
import com.myai.afterimage.ui.theme.LocalExperience
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient generative layer used by the experimental shell. One transition drives
 * every moving element so the background reads as one material rather than a pile
 * of independent effects.
 */
@Composable
fun BeyondAmbientLayer(
    modifier: Modifier = Modifier,
    intensity: Float = 1f
) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    val experience = LocalExperience.current
    val material = rememberExperienceMaterial(experience, colors)
    val phase = if (motion.reduceMotion) {
        0.42f
    } else {
        val transition = rememberInfiniteTransition(label = "beyondAmbient")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(motion.ambient * 4, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "beyondPhase"
        ).value
    }

    Canvas(modifier.fillMaxSize()) {
        val k = intensity.coerceIn(0f, 1f) * experience.visualIntensity
        if (k <= 0.001f) return@Canvas
        drawRect(
            Brush.linearGradient(
                listOf(
                    colors.atmosphereTop,
                    colors.bg,
                    colors.atmosphereBottom
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
            )
        )

        val angle = phase * (2f * PI.toFloat())
        if (material != null && experience.visualsEnabled) {
            val over = 0.08f + experience.spatialDepth * 0.08f
            val dx = (sin(angle) * size.width * over * 0.35f).toInt()
            val dy = (-size.height * over * 0.5f).toInt()
            drawImage(
                image = material,
                dstOffset = IntOffset(dx, dy),
                dstSize = IntSize(
                    (size.width * (1f + over * 2f)).toInt(),
                    (size.height * (1f + over * 2f)).toInt()
                ),
                alpha = (0.10f + experience.materialStrength * 0.28f) * k
            )
            drawRect(colors.bg.copy(alpha = 0.38f - experience.materialStrength * 0.14f))
        }

        repeat(4) { index ->
            val orbit = angle + index * 1.47f
            val cx = size.width * (0.22f + index * 0.18f) + sin(orbit) * size.width * 0.11f
            val cy = size.height * (0.12f + (index % 2) * 0.23f) + cos(orbit * 0.8f) * size.height * 0.06f
            val radius = size.minDimension * (0.20f + index * 0.035f)
            val color = when (index) {
                0 -> colors.brand
                1 -> colors.info
                2 -> colors.warning
                else -> colors.creative
            }
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(color.copy(alpha = 0.10f * k), color.copy(alpha = 0.001f)),
                    center = Offset(cx, cy),
                    radius = radius
                ),
                radius = radius,
                center = Offset(cx, cy)
            )
        }

        val path = Path().apply {
            moveTo(-size.width * 0.08f, size.height * 0.72f)
            cubicTo(
                size.width * 0.22f,
                size.height * (0.63f + sin(angle) * 0.025f),
                size.width * 0.54f,
                size.height * (0.82f + cos(angle) * 0.02f),
                size.width * 1.08f,
                size.height * 0.66f
            )
        }
        drawPath(
            path,
            color = colors.brand.copy(alpha = 0.10f * k),
            style = Stroke(width = size.minDimension * 0.012f, cap = StrokeCap.Round)
        )

        repeat(18) { index ->
            val seed = index * 0.618f
            val x = ((seed * 1.73f + phase * 0.035f) % 1f) * size.width
            val y = ((seed * 2.31f + 0.08f) % 0.72f) * size.height
            val radius = size.minDimension * (0.0018f + (index % 3) * 0.0011f)
            drawCircle(
                colors.atmosphereMist.copy(alpha = (0.08f + (index % 4) * 0.018f) * k),
                radius = radius,
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Radius.xl,
    contentPadding: Dp = Spacing.xs,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalLiyanColors.current
    val experience = LocalExperience.current
    val shape = RoundedCornerShape(cornerRadius)
    val elevation = (1.5f + experience.spatialDepth * 7f).dp
    Box(
        modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = colors.brand.copy(alpha = 0.18f * experience.spatialDepth),
                spotColor = colors.info.copy(alpha = 0.20f * experience.spatialDepth)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.surfaceRaised.copy(alpha = (if (colors.isDark) 0.80f else 0.90f) + experience.materialStrength * 0.06f),
                        colors.surface.copy(alpha = 0.68f + experience.materialStrength * 0.10f),
                        colors.brand.copy(alpha = (if (colors.isDark) 0.06f else 0.035f) + experience.materialStrength * 0.07f)
                    )
                )
            )
            .border(Borders.hairline, colors.brand.copy(alpha = 0.24f), shape)
    ) {
        Column(Modifier.padding(vertical = contentPadding), content = content)
    }
}

/**
 * The one authored motion moment on the home screen. It is not an ambient
 * decoration: tapping gives immediate visual and haptic acknowledgement, then
 * settles back into the current model state.
 */
@Composable
fun RefractiveFocusCore(
    active: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    val context = LocalContext.current
    var burst by remember { mutableStateOf(false) }
    val release by animateFloatAsState(
        targetValue = if (burst) 1f else 0f,
        animationSpec = motion.spring(),
        label = "focusCoreRelease"
    )
    val phase = if (motion.reduceMotion) {
        0.28f
    } else {
        val transition = rememberInfiniteTransition(label = "focusCore")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(motion.ambient * 3, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "focusCorePhase"
        ).value
    }
    LaunchedEffect(burst) {
        if (burst) {
            delay(420)
            burst = false
        }
    }

    Canvas(
        modifier
            .size(Sizes.touchTarget * 2)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription
            ) {
                SensoryOrchestrator.emit(context, SensoryEvent.CONFIRM)
                burst = true
            }
            .semantics {
                this.contentDescription = contentDescription
                role = Role.Button
            }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * (0.28f + release * 0.035f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    colors.brand.copy(alpha = 0.26f + release * 0.20f),
                    colors.info.copy(alpha = 0.10f),
                    colors.info.copy(alpha = 0.001f)
                ),
                center = center,
                radius = radius * 1.8f
            ),
            radius = radius * 1.8f,
            center = center
        )
        drawCircle(
            brush = Brush.linearGradient(
                listOf(
                    colors.surfaceRaised.copy(alpha = 0.98f),
                    colors.surface.copy(alpha = 0.72f)
                )
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = if (active) colors.success else colors.warning,
            radius = radius * (0.16f + release * 0.035f),
            center = center
        )
        val angle = phase * 360f
        drawArc(
            brush = Brush.sweepGradient(
                listOf(colors.brand.copy(alpha = 0.001f), colors.brand, colors.info, colors.info.copy(alpha = 0.001f))
            ),
            startAngle = angle,
            sweepAngle = 138f,
            useCenter = false,
            topLeft = Offset(center.x - radius * 0.82f, center.y - radius * 0.82f),
            size = androidx.compose.ui.geometry.Size(radius * 1.64f, radius * 1.64f),
            style = Stroke(width = Borders.emphasis.toPx() * 1.6f, cap = StrokeCap.Round)
        )
        repeat(3) { ring ->
            val p = (phase + ring / 3f) % 1f
            drawCircle(
                color = colors.brand.copy(alpha = (1f - p) * (0.10f + release * 0.08f)),
                radius = radius * (1.02f + p * 0.62f),
                center = center,
                style = Stroke(width = Borders.hairline.toPx())
            )
        }
    }
}

@Composable
fun BoxScope.GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    tint: Color = LocalLiyanColors.current.brand
) {
    Box(
        modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.10f))
            .border(Borders.hairline, tint.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = Spacing.md, vertical = Spacing.xs)
            .align(Alignment.Center),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.Text(
            text,
            color = tint,
            style = com.myai.afterimage.ui.theme.LiyanType.caption
        )
    }
}
