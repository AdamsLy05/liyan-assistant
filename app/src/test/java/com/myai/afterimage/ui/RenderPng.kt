/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.myai.afterimage.ui.theme.Palette
import org.junit.Assert.assertTrue
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.io.FileOutputStream
import java.time.Duration

/**
 * 在 JVM 里把 Compose 界面**真画**成 PNG（替代真机截图）。
 *
 * 【为什么不用 Compose 测试框架的 `captureToImage()`】
 * 它内部一定先 `waitForIdle()`，而本项目大量使用"活着"的循环动画（思考点、呼吸环、打字光标）。
 * 只要屏幕上有一个无限动画，空闲判定就永远等不到 settled，直接 `ComposeTimeoutException`
 * —— 旧 `ScreenshotTest` 被 @Ignore 的根因就在这一类（注释写的是"native 图形模式不稳定"）。
 *
 * 这里的做法绕开空闲判定：
 *  1. 真起一个 `ComponentActivity`，挂上 `ComposeView`（Robolectric NATIVE 后端起真实 Canvas）；
 *  2. 手动 measure/layout 到窗口尺寸；
 *  3. 把 View 画进 `Bitmap` 并写 PNG。
 * 代价是拿不到语义查询 —— 那部分交给 `SemanticsTest`，两者互补而不是互相替代。
 *
 * 【口径】这是"代码按此渲染"的证据，不是"真机观感"的证据。
 * 字重、行距手感、动画流畅度、触控热区仍属"未做真机验收"。
 */
object RenderPng {

    /** 输出目录（与 Roborazzi 约定一致，不进版本库） */
    const val OUT_DIR = "build/outputs/roborazzi"
    private const val BASELINE_DIR = "src/test/resources/baselines"

    /** 粗判"画上了东西"：抽样到至少 [minColors] 种颜色才算不是纯色空图 */
    private const val MIN_COLORS = 8

    /**
     * 渲染并落盘。
     *
     * @param fontScale 系统字体缩放（1f 常规、2f = 系统"最大字体"同一路径）
     * @param minBytes 期望的最小文件体积（纯色空图会远小于它）
     */
    fun render(
        name: String,
        fontScale: Float = 1f,
        minBytes: Long = 3_000,
        warmupMillis: Long = 220,
        content: @Composable () -> Unit
    ): File {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val metrics = activity.resources.displayMetrics
        val composeView = ComposeView(activity)
        activity.setContentView(composeView)
        composeView.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                content()
            }
        }
        // 组合 / 布局 / 绘制三趟都跑完（不推进动画时间轴）
        // 有无限循环动画时 idle() 会永远等不到空队列；只推进有限帧。
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(warmupMillis))
        if (warmupMillis > 100) {
            Thread.sleep(minOf(warmupMillis, 1000))
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(warmupMillis))
        }
        val w = metrics.widthPixels
        val h = metrics.heightPixels
        composeView.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        composeView.layout(0, 0, w, h)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(warmupMillis))
        // Room/DataStore initial queries resume on the paused main looper after
        // their IO work completes. Give those real asynchronous snapshots a
        // short, bounded settle window before drawing instead of capturing the
        // loading placeholder and calling it visual evidence.
        if (warmupMillis > 100) {
            Thread.sleep(160)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(160))
        }

        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // ComposeView 自身透明：先铺主题底色，否则 PNG 会是半透明黑
        canvas.drawColor(Palette.colors.bg.toArgb())
        composeView.draw(canvas)

        val dir = File(OUT_DIR).apply { mkdirs() }
        val file = File(dir, name)
        FileOutputStream(file).use { out ->
            assertTrue("PNG 写入失败：$name", bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
        }
        assertTrue("截图文件过小（疑似空图）：$name = ${file.length()}B", file.length() >= minBytes)
        assertTrue("截图内容是纯色（没画上东西）：$name", colorVariety(bitmap) >= MIN_COLORS)
        checkBaseline(file)
        return file
    }

    private fun checkBaseline(actual: File) {
        val baseline = File(BASELINE_DIR, actual.name)
        if (System.getenv("UPDATE_VISUAL_BASELINES") == "1") {
            baseline.parentFile?.mkdirs()
            actual.copyTo(baseline, overwrite = true)
            return
        }
        if (!baseline.exists()) return
        assertTrue(
            "视觉基线与当前渲染不一致：${actual.name}。确认改动后使用 UPDATE_VISUAL_BASELINES=1 重新生成。",
            baseline.readBytes().contentEquals(actual.readBytes())
        )
    }

    private fun colorVariety(bitmap: Bitmap): Int {
        val seen = HashSet<Int>()
        var x = 0
        while (x < bitmap.width) {
            var y = 0
            while (y < bitmap.height) {
                seen.add(bitmap.getPixel(x, y))
                if (seen.size >= MIN_COLORS) return seen.size
                y += 17
            }
            x += 17
        }
        return seen.size
    }
}
