/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.R
import com.myai.afterimage.ui.theme.LocalLiyanColors
import kotlinx.coroutines.delay
import com.myai.afterimage.ui.theme.LiyanType

/**
 * 开屏。
 *
 * 【为什么是「涟漪 + 月光」而不是换一张静态图】
 * 图标本身画的就是水面月影，开屏把它拆成三圈从中心荡开的涟漪 + 一轮呼吸的月，
 * 和图标是同一套语言，也不占安装包体积（纯 Canvas，零图片资源）。
 *
 * 时间轴（共 1.55s，之后的交接交给 MainActivity 的淡出）：
 *   0～500ms    月光淡入并轻微呼吸
 *   120～1350ms 三圈涟漪依次荡开，越外圈越淡
 *   700～1250ms 「理 砚」逐字上浮淡入
 */
@Composable
fun SplashScreen(onFinish: () -> Unit) {
    // Canvas 的 DrawScope lambda 不是 @Composable，颜色必须在外面取好再捕获进去
    val colors = LocalLiyanColors.current
    val glow = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val ripple1 = remember { Animatable(0f) }
    val ripple2 = remember { Animatable(0f) }
    val ripple3 = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        glow.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        delay(10)
        glow.animateTo(0.72f, tween(900, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(120); ripple1.animateTo(1f, tween(1230, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(190); ripple2.animateTo(1f, tween(1280, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(260); ripple3.animateTo(1f, tween(1330, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(Unit) {
        delay(700)
        word.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        delay(300)
        onFinish()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.bg),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.42f
            val maxR = size.minDimension * 0.55f

            // 月光：一圈极淡的径向光晕，中心在月亮处
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.brand.copy(alpha = 0.16f * glow.value),
                        colors.bg.copy(alpha = 0f)
                    ),
                    center = Offset(cx, cy),
                    radius = maxR * 1.1f
                ),
                radius = maxR * 1.1f,
                center = Offset(cx, cy)
            )

            // 三圈涟漪：半径从 0.10 → 1.0，透明度随半径衰减
            listOf(ripple1 to 0.55f, ripple2 to 0.40f, ripple3 to 0.28f).forEach { (a, peak) ->
                val r = maxR * (0.10f + 0.90f * a.value)
                val fade = (1f - a.value).coerceIn(0f, 1f)
                drawCircle(
                    color = colors.brandDim.copy(alpha = peak * fade * 0.55f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // 月亮本体：只在最里层画一个实心小圆，给涟漪一个"源头"
            drawCircle(
                color = colors.brand.copy(alpha = 0.85f * glow.value),
                radius = maxR * 0.085f,
                center = Offset(cx, cy)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.alpha(word.value)
        ) {
            Text(
                stringResource(R.string.splash_word),
                color = colors.textPrimary,
                fontSize = LiyanType.display.fontSize,
                fontWeight = FontWeight.Light,
                letterSpacing = 6.sp,
                textAlign = TextAlign.Center
            )
            Box(Modifier.height(14.dp))
            Text(
                "A F T E R I M A G E",
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                letterSpacing = 4.sp
            )
        }

        // 底部一条极细的进度线：给"还在启动"一个可见的交代，不写百分比
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .size(width = 96.dp, height = 1.dp)
                .alpha(0.35f)
                .background(colors.brandDim)
        )
    }
}
