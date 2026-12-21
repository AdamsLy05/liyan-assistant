/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
@file:Suppress("ProduceStateDoesNotAssignValue") // 赋值写在 if 分支里，检测器只认无条件赋值；运行时一定赋值
package com.myai.afterimage.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.composed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.myai.afterimage.ui.theme.Easings
import com.myai.afterimage.ui.theme.LiyanMotion
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.LocalExperience
import com.myai.afterimage.ui.liyanThemeBackground
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.SpringToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

/**
 * 动效积木（重写于 5.0.0）。
 *
 * 改造依据 02《Motion Design》：
 *  - §九.2 禁止"所有页面统一淡入 + 上移" → 这里提供 [EntranceStyle] 五种**语义不同**的入场，
 *    由页面按内容关系选择（列表=位移、标题=擦入、徽章=弹入、抽屉项=侧向）；
 *  - §4.4 / §九.8 禁止忽略减动效 → 全部走 [LiyanMotion]；系统关闭动画时**瞬变且不改布局**；
 *  - §1.2 不得让装饰动画阻塞操作 → 入场一律带"最坏情况直显"兜底，且不参与可点击性判断；
 *  - §3.2 手势释放用弹簧 → 提供 [SpringToken]（Pop 风格用 Snappy）。
 *
 * 保留旧 API 名称（`StaggeredAppear` / `bounceClick` / `TypingCursor` …），
 * 调用方零改动即可获得新行为；新增 `style` 参数按需选择。
 */

/** 入场语义（不是"换个方向"，而是表达不同的内容关系） */
enum class EntranceStyle {
    /** 列表/消息从下方轻微升起：表达"新内容加入序列" */
    Rise,

    /** 只做透明度：用于密集信息、二次进入的页面，避免整页演示稿感 */
    Fade,

    /** 轻微弹入：用于徽章、头像、独立强调块 */
    Pop,

    /** 从起始边侧向进入：用于抽屉项、分栏内容 */
    SlideFromStart,

    /** 擦入（横向展开）：用于标题、分隔线等线性元素 */
    Wipe,
}

/**
 * 错峰入场。
 *
 * @param index 第几项（用于计算 stagger 延迟，上限受 MotionToken 控制）
 * @param style 入场语义，默认 [EntranceStyle.Rise]（保持旧行为）
 * @param rise  位移距离（dp），只对 Rise / SlideFromStart 生效
 */
@Composable
fun StaggeredAppear(
    index: Int,
    modifier: Modifier = Modifier,
    style: EntranceStyle = EntranceStyle.Rise,
    rise: Float = 20f,
    content: @Composable () -> Unit
) {
    val motion = LocalMotion.current
    val experience = LocalExperience.current

    // 减动效：直接可见，不延迟、不变形
    if (motion.reduceMotion) {
        Box(modifier) { content() }
        return
    }

    var started by remember(style) { mutableStateOf(false) }
    // 【硬兜底】入场动效只是装饰，不能当"内容可见"的前提（真踩过：帧时钟没跑起来 → 整屏全空）
    var forced by remember(style) { mutableStateOf(false) }

    LaunchedEffect(style, index) {
        delay(motion.stagger(index).toLong())
        started = true
    }
    /**
     * 硬兜底：入场只是装饰，不能当"内容可见"的前提（真踩过：帧时钟没跑起来 → 整屏全空）。
     *
     * 【6.0 修正】原来固定 `emphasized + 600` = 1020ms，而实际最长路径是
     * `stagger(≤180ms) + (emphasized + 40ms)` ≈ 640ms —— 兜底比动画晚 380ms 才到，
     * 万一动画卡住，用户要对着空白等 1 秒；而且它会在动画**正在播**的时候把 alpha 钉成 1，
     * 观感是"突然闪一下完整内容"（审计 E7）。
     * 现在按真实最坏路径算：`stagger + emphasized + 200ms 余量`。
     */
    LaunchedEffect(style, index) {
        delay((motion.stagger(index) + motion.emphasized + 200).toLong())
        forced = true
    }

    val enterSpec = motion.tween<Float>(motion.emphasized + 40, Easings.enter)
    val alpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = enterSpec,
        label = "entranceAlpha"
    )
    val shift by animateFloatAsState(
        targetValue = if (started) 0f else rise * experience.cardMotion,
        animationSpec = enterSpec,
        label = "entranceShift"
    )
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else if (style == EntranceStyle.Pop) 0.86f else 0.99f,
        animationSpec = if (style == EntranceStyle.Pop) {
            motion.spring<Float>(SpringToken.Snappy)
        } else {
            enterSpec
        },
        label = "entranceScale"
    )
    val wipeScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.92f,
        animationSpec = enterSpec,
        label = "entranceScaleX"
    )

    Box(
        modifier.graphicsLayer {
            this.alpha = if (forced) 1f else alpha
            translationY = if (forced) 0f else when (style) {
                EntranceStyle.Rise -> shift
                else -> 0f
            }
            translationX = if (forced) 0f else when (style) {
                EntranceStyle.SlideFromStart -> -shift * 1.6f
                else -> 0f
            }
            val s = if (forced) 1f else scale
            scaleX = if (forced) 1f else if (style == EntranceStyle.Wipe) wipeScale else s
            scaleY = if (forced) 1f else if (style == EntranceStyle.Wipe) 1f else s
            transformOrigin = when (style) {
                EntranceStyle.Wipe -> TransformOrigin(0f, 0.5f)
                EntranceStyle.SlideFromStart -> TransformOrigin(1f, 0.5f)
                else -> TransformOrigin(0.5f, 0f)
            }
        }
    ) { content() }
}

/** 按下缩放：手指一碰就有反应（反馈类 ≤160ms，02 §3.1） */
@Composable
fun pressScale(interaction: MutableInteractionSource): Float {
    val motion = LocalMotion.current
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.955f else 1f,
        animationSpec = motion.tween(motion.feedback, Easings.standard),
        label = "press"
    )
    return scale
}

/**
 * 点击即回弹。
 *
 * 【为什么不用默认 ripple】默认水波纹是方形扩散，落在胶囊/圆钮上会露出直角；
 * 这里只做缩放，形状永远跟内容一致。
 *
 * 【无障碍】`indication = null` 时点击态没有视觉波纹，但仍需保留：
 *  - 语义角色（由调用方给 `semantics { role = Role.Button }`，见 [AppIconButton]）；
 *  - 按下缩放本身是视觉反馈（02 §2.3 允许），且减动效时不缩放但仍会触发 onClick。
 */
fun Modifier.bounceClick(
    enabled: Boolean = true,
    scaleDown: Float = 0.96f,
    /** 无障碍：读屏会播报"按钮"而不是"空白"（07 §5.1） */
    role: androidx.compose.ui.semantics.Role = androidx.compose.ui.semantics.Role.Button,
    /** 无障碍：点击前播报动作含义，例如"打开设置"（07 §5.2） */
    onClickLabel: String? = null,
    onClick: () -> Unit
): Modifier = composed {
    val motion = LocalMotion.current
    val experience = LocalExperience.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && !motion.reduceMotion) {
            1f - (1f - scaleDown) * experience.cardMotion
        } else 1f,
        animationSpec = motion.tween(motion.feedback, Easings.standard),
        label = "bounceScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin.Center
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = role,
            onClickLabel = onClickLabel,
            onClick = onClick
        )
}

/**
 * 上下边缘渐隐。
 *
 * 列表贴边滚动时，最上面一行会硬生生被输入框/状态栏切断 —— 那是最显"廉价"的一处。
 * 这里用 DstIn 在两端抹掉 26dp，内容像是从雾里进出。
 */
fun Modifier.fadeEdges(size: Dp = 26.dp): Modifier = drawWithContent {
    drawContent()
    val h = size.toPx()
    val total = this.size.height
    if (total <= 0f || h <= 0f) return@drawWithContent
    val f = (h / total).coerceIn(0f, 0.45f)
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color.Transparent,
            f to Color.Black,
            (1f - f) to Color.Black,
            1f to Color.Transparent
        ),
        blendMode = BlendMode.DstIn
    )
}

/**
 * 聊天页底色：**纯色**。
 *
 * 试过渐变、月晕、漂移光斑，结论是都脏。对话页底色是不带任何图案的，
 * 层次全靠气泡与卡片的明度差。这里就一条纯色。
 */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, dim: Float = 1f) {
    val colors = LocalLiyanColors.current
    Box(modifier.fillMaxSize().liyanThemeBackground(colors, strong = false))
}

/**
 * 聊天页背景（可换成用户自己的照片）。
 *
 * 关键不是"能放图"，而是**放了图还读得清字**：图上面永远压一层
 * 可调的底色遮罩，默认 55% —— 选一张花里胡哨的照片也不会把文字吃掉。
 * 图像本身是装饰（`contentDescription = null`），信息由前景文字承载（07 §5.3）。
 */
@Composable
fun ChatBackground(
    uriString: String?,
    dim: Float,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiyanColors.current
    if (uriString.isNullOrBlank()) {
        AuroraBackground(modifier)
        return
    }
    val context = LocalContext.current
    val bitmap by produceState<android.graphics.Bitmap?>(null, uriString) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val uri = android.net.Uri.parse(uriString)
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
                context.contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(
                        it, null,
                        android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
                    )
                }
            }.getOrNull()
        }
    }

    Box(modifier.fillMaxSize().liyanThemeBackground(colors, strong = false)) {
        bitmap?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(Modifier.fillMaxSize().background(colors.bg.copy(alpha = dim.coerceIn(0f, 0.9f))))
    }
}

/**
 * 空态背景：月晕呼吸 + 三圈错相位涟漪 + 一条缓慢扫过的斜光。
 * 透明度峰值 < 0.15，周期 2.6s，属于"背景在动但你没意识到它在动"。
 *
 * 减动效时**完全静止**（画一帧固定相位），不是"变慢"—— 持续运动本身就该被关掉（07 §3.4）。
 */
@Composable
fun AmbientBackdrop(modifier: Modifier = Modifier) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current

    val breath: Float
    val sweep: Float
    if (motion.reduceMotion) {
        breath = 0.5f
        sweep = 0.35f
    } else {
        val transition = rememberInfiniteTransition(label = "ambient")
        breath = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(motion.ambient, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breath"
        ).value
        sweep = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(motion.ambient * 2, easing = LinearEasing)),
            label = "sweep"
        ).value
    }

    Canvas(modifier.fillMaxSize()) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.34f
        val maxR = size.minDimension * 0.62f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colors.brand.copy(alpha = 0.05f + 0.05f * breath),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = maxR * (0.85f + 0.12f * breath)
            ),
            radius = maxR * (0.85f + 0.12f * breath),
            center = Offset(cx, cy)
        )

        repeat(3) { i ->
            val phase = ((sweep + i / 3f) % 1f)
            drawCircle(
                color = colors.brandDim.copy(alpha = (1f - phase) * 0.10f),
                radius = maxR * (0.18f + 0.82f * phase),
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        val shift = sin(sweep * 6.28318f) * size.width * 0.12f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, colors.glow.copy(alpha = 0.18f), Color.Transparent),
                start = Offset(-size.width * 0.2f + shift, size.height),
                end = Offset(size.width * 0.8f + shift, size.height * 0.55f)
            )
        )
    }
}

/**
 * 打字光标：胶囊形 + 呼吸，而不是一根硬闪的方条。
 * 减动效时改为恒定亮度（不闪），仍然表达"正在输出"。
 */
@Composable
fun TypingCursor() {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    val alpha = if (motion.reduceMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "cursor")
        transition.animateFloat(
            initialValue = 0.15f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(680, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cursorAlpha"
        ).value
    }
    Box(
        Modifier
            .size(width = 3.dp, height = 16.dp)
            .alpha(alpha)
            .background(
                brush = Brush.verticalGradient(listOf(colors.brand, colors.brandDim)),
                shape = CircleShape
            )
    )
}

/**
 * 思考中的三点呼吸，比"思考中…"的文字更像在干活。
 *
 * 无障碍：三点是纯装饰，语义由外层文字/`stateDescription` 提供（07 §3.3、§5.2）。
 * 减动效时三点静止但**亮度不同**，仍然看得出"在处理"。
 */
@Composable
fun ThinkingDots(modifier: Modifier = Modifier) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    val phase = if (motion.reduceMotion) {
        0f
    } else {
        val t = rememberInfiniteTransition(label = "thinking")
        t.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(1100, easing = LinearEasing)),
            label = "thinkingPhase"
        ).value
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val local = ((phase + i * 0.18f) % 1f)
            // 0→0.45 上升，0.45→1 回落
            val k = if (local < 0.45f) local / 0.45f else 1f - (local - 0.45f) / 0.55f
            val a = if (motion.reduceMotion) 0.35f + 0.25f * i else 0.25f + 0.7f * k
            val lift = if (motion.reduceMotion) 0f else 2.4f * k
            Box(
                Modifier
                    .graphicsLayer { alpha = a; translationY = -lift }
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(colors.brandDim)
            )
            if (i < 2) Spacer(Modifier.width(4.dp))
        }
    }
}

/** 距离感知的位移（02 §3.3）：给需要"大位移不闪烁"的地方用 */
internal fun LiyanMotion.shiftSpec(from: Dp): androidx.compose.animation.core.FiniteAnimationSpec<Float> =
    tween(distanceScaled(emphasized, from), Easings.enter)
