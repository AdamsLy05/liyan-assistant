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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.experience.ExperiencePreset
import com.myai.afterimage.data.experience.ExperienceProfile
import com.myai.afterimage.data.experience.VisualMaterial
import com.myai.afterimage.system.SensoryEvent
import com.myai.afterimage.system.SensoryOrchestrator
import com.myai.afterimage.ui.components.AppGroupDivider
import com.myai.afterimage.ui.components.AppGroupSurface
import com.myai.afterimage.ui.components.AppSectionTitle
import com.myai.afterimage.ui.components.AppSwitchRow
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.LiquidGlassSurface
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.components.rememberExperienceMaterial
import com.myai.afterimage.ui.theme.Borders
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun BeyondLabScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val profile by AppGraph.experience.profile.collectAsStateWithLifecycle()
    val store = AppGraph.experience
    val context = LocalContext.current

    Column(Modifier.fillMaxSize().liyanThemeBackground(colors, strong = true)) {
        AppTopBarSolid(title = stringResource(R.string.beyond_home_title), onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading),
            contentPadding = PaddingValues(18.dp, 8.dp, 18.dp, 42.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                ExperiencePreview(profile)
            }
            item {
                AppSectionTitle("体验预设")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExperiencePreset.entries.forEach { preset ->
                        AppTextButton(
                            text = presetLabel(preset),
                            emphasized = profile.preset == preset,
                            onClick = { store.setPreset(preset) }
                        )
                    }
                }
            }
            item {
                AppSectionTitle("视觉与空间")
                AppGroupSurface {
                    AppSwitchRow(
                        title = "全局视觉材质",
                        checked = profile.visualsEnabled,
                        onCheckedChange = store::setVisualsEnabled
                    )
                    AppGroupDivider()
                    LabSlider("视觉效果", profile.visualIntensity, store::setVisualIntensity)
                    LabSlider("材质光影", profile.materialStrength, store::setMaterialStrength)
                    LabSlider("空间深度", profile.spatialDepth, store::setSpatialDepth)
                }
            }
            item {
                AppSectionTitle("环境材质")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VisualMaterial.entries.forEach { material ->
                        AppTextButton(
                            text = materialLabel(material),
                            emphasized = profile.material == material,
                            onClick = { store.setMaterial(material) }
                        )
                    }
                }
            }
            item {
                AppSectionTitle("动效节奏")
                AppGroupSurface {
                    AppSwitchRow(
                        title = "应用内动效",
                        checked = profile.motionEnabled,
                        onCheckedChange = store::setMotionEnabled
                    )
                    AppGroupDivider()
                    LabSlider("动效强度", (profile.motionScale - 0.35f) / 1f, {
                        store.setMotionScale(0.35f + it)
                    })
                    LabSlider("节奏速度", (profile.motionSpeed - 0.65f) / 0.8f, {
                        store.setMotionSpeed(0.65f + it * 0.8f)
                    })
                    LabSlider("页面转场", profile.pageMotion, store::setPageMotion)
                    LabSlider("卡片与弹层", profile.cardMotion, store::setCardMotion)
                }
            }
            item {
                AppSectionTitle("触觉反馈")
                AppGroupSurface {
                    AppSwitchRow(
                        title = "触觉总开关",
                        checked = profile.hapticsEnabled,
                        onCheckedChange = store::setHapticsEnabled
                    )
                    AppGroupDivider()
                    LabSlider("触觉强度", profile.hapticIntensity, store::setHapticIntensity)
                    AppSwitchRow(
                        title = "导航切换",
                        checked = profile.hapticNavigation,
                        onCheckedChange = store::setHapticNavigation
                    )
                    AppSwitchRow(
                        title = "选择与展开",
                        checked = profile.hapticSelection,
                        onCheckedChange = store::setHapticSelection
                    )
                    AppSwitchRow(
                        title = "发送与完成",
                        checked = profile.hapticOutcome,
                        onCheckedChange = store::setHapticOutcome
                    )
                }
            }
            item {
                AppSectionTitle("音效反馈")
                AppGroupSurface {
                    AppSwitchRow(
                        title = "音效总开关",
                        checked = profile.soundsEnabled,
                        onCheckedChange = {
                            store.setSoundsEnabled(it)
                            if (it) SensoryOrchestrator.preload(context)
                        }
                    )
                    AppGroupDivider()
                    LabSlider("音效强度", profile.soundIntensity, store::setSoundIntensity)
                    AppSwitchRow(
                        title = "AI 完成提示",
                        checked = profile.soundMessages,
                        onCheckedChange = store::setSoundMessages
                    )
                    AppSwitchRow(
                        title = "重要结果提示",
                        checked = profile.soundOutcome,
                        onCheckedChange = store::setSoundOutcome
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextButton("试触反馈", enabled = profile.hapticsEnabled, onClick = {
                        SensoryOrchestrator.emit(context, SensoryEvent.REVEAL)
                    })
                    AppTextButton(
                        "试听 AI 完成提示",
                        enabled = profile.soundsEnabled && profile.soundMessages,
                        onClick = {
                            SensoryOrchestrator.preload(context)
                            SensoryOrchestrator.emit(context, SensoryEvent.MESSAGE_COMPLETE)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExperiencePreview(profile: ExperienceProfile) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    val material = rememberExperienceMaterial(profile, colors)
    val phase = if (!profile.motionEnabled || motion.reduceMotion) 0.28f else {
        val transition = rememberInfiniteTransition(label = "experiencePreview")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(motion.ambient, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "previewPhase"
        ).value
    }
    Box(
        Modifier.fillMaxWidth().height(272.dp).clip(RoundedCornerShape(Radius.xl))
            .background(colors.bg)
            .border(Borders.hairline, colors.brand.copy(alpha = 0.28f), RoundedCornerShape(Radius.xl))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.linearGradient(
                    listOf(colors.atmosphereTop, colors.bg, colors.atmosphereBottom),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            )
            if (material != null && profile.visualsEnabled) {
                val scale = 1.16f + profile.spatialDepth * 0.10f
                drawImage(
                    image = material,
                    dstOffset = androidx.compose.ui.unit.IntOffset(
                        (-size.width * (scale - 1f) / 2f).toInt(),
                        (-size.height * (scale - 1f) / 2f).toInt()
                    ),
                    dstSize = androidx.compose.ui.unit.IntSize(
                        (size.width * scale).toInt(),
                        (size.height * scale).toInt()
                    ),
                    alpha = 0.22f + profile.materialStrength * 0.38f
                )
            }
            val angle = phase * (2f * PI.toFloat())
            repeat(3) { index ->
                val radius = size.minDimension * (0.28f + index * 0.09f)
                drawCircle(
                    color = listOf(colors.brand, colors.info, colors.creative)[index]
                        .copy(alpha = 0.10f * profile.visualIntensity),
                    radius = radius,
                    center = Offset(
                        size.width * (0.28f + index * 0.21f) + sin(angle + index) * size.width * 0.035f,
                        size.height * (0.42f + cos(angle * 0.7f + index) * 0.08f)
                    )
                )
            }
        }
        val turn = if (profile.motionEnabled && !motion.reduceMotion) sin(phase * Math.PI.toFloat() * 2f) * 7f else 0f
        LiquidGlassSurface(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.70f)
                .graphicsLayer {
                    rotationY = turn * profile.spatialDepth
                    rotationX = (8f + turn * 0.25f) * profile.spatialDepth
                    cameraDistance = 18f * density
                },
            cornerRadius = Radius.xl
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = colors.brand, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.experience_preview_title), style = LiyanType.title, color = colors.textPrimary)
                }
                Text(
                    stringResource(
                        R.string.experience_preview_summary,
                        materialLabel(profile.material),
                        (profile.spatialDepth * 100).toInt()
                    ),
                    style = LiyanType.body,
                    color = colors.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PreviewMetric(Icons.Rounded.Gesture, "动效", profile.motionScale)
                    PreviewMetric(Icons.Rounded.SpatialAudio, "触觉", profile.hapticIntensity)
                    PreviewMetric(Icons.Rounded.GraphicEq, "音效", profile.soundIntensity)
                }
            }
        }
    }
}

@Composable
private fun presetLabel(preset: ExperiencePreset): String = stringResource(
    when (preset) {
        ExperiencePreset.RESTRAINED -> R.string.experience_preset_restrained
        ExperiencePreset.BALANCED -> R.string.experience_preset_balanced
        ExperiencePreset.IMMERSIVE -> R.string.experience_preset_immersive
    }
)

@Composable
private fun materialLabel(material: VisualMaterial): String = stringResource(
    when (material) {
        VisualMaterial.AUTO -> R.string.experience_material_auto
        VisualMaterial.PAPER_LIGHT -> R.string.experience_material_paper
        VisualMaterial.DUSK_GLASS -> R.string.experience_material_dusk
        VisualMaterial.INK_DEPTH -> R.string.experience_material_ink
        VisualMaterial.CRYSTAL_CYAN -> R.string.experience_material_cyan
        VisualMaterial.AURORA_VEIL -> R.string.experience_material_aurora
        VisualMaterial.EMBER_SIGNAL -> R.string.experience_material_ember
        VisualMaterial.JADE_MIST -> R.string.experience_material_jade
        VisualMaterial.SILVER_TIDE -> R.string.experience_material_silver
        VisualMaterial.ROSE_QUARTZ -> R.string.experience_material_rose
        VisualMaterial.SOLAR_BRASS -> R.string.experience_material_solar
    }
)

@Composable
private fun PreviewMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: Float
) {
    val colors = LocalLiyanColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.textTertiary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.size(4.dp))
        Text("$label ${(value * 100).toInt()}", style = LiyanType.caption, color = colors.textTertiary)
    }
}

@Composable
private fun LabSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = LiyanType.label, color = colors.textSecondary, modifier = Modifier.width(86.dp))
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${(value.coerceIn(0f, 1f) * 100).toInt()}%",
            style = LiyanType.caption,
            color = colors.textTertiary,
            modifier = Modifier.width(42.dp)
        )
    }
}
