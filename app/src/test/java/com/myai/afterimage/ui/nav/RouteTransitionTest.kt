/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.nav

import com.myai.afterimage.ui.theme.DefaultMotion
import com.myai.afterimage.ui.theme.ReducedMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 转场契约测试（02 §2.1 方向一致 / §4.4 减动效 / §1.3 不喧宾夺主）。
 *
 * 【为什么这些参数值得写成断言】
 * 审计 E1/E2 的两条问题都不是"参数不好看"，而是**没人能验证**：
 *  - 洗色遮罩 560ms、安全阀 1s —— 只能靠肉眼记；
 *  - 双滑转场"两页一起糊过去" —— 只能靠描述。
 * 现在参数在 [RouteTransition] 里，测试就能回答三件事：
 *  1. 系统关动画时，位移是不是真的 0（不是"变快"，是"不动"）；
 *  2. 方向感是否只由新页表达（旧页无位移 → 无需断言，结构上就没有位移参数）；
 *  3. 主题过渡是否真的比旧的 560ms 短（E1 的"喧宾夺主"）。
 */
class RouteTransitionTest {

    private val screenPx = 1080

    @Test
    fun `减动效时所有转场参数归零`() {
        val m = ReducedMotion
        assertEquals("位移必须为 0", 0, RouteTransition.offsetPx(m, screenPx))
        assertEquals("缩放必须为 1", 1f, RouteTransition.enterScale(m), 0.0001f)
        assertEquals("进入时长必须为 0", 0, RouteTransition.enterMs(m))
        assertEquals("退出时长必须为 0", 0, RouteTransition.exitMs(m))
        assertEquals("主题交叉淡必须为 0", 0, RouteTransition.themeFadeMs(m))
    }

    @Test
    fun `正常动效时位移是一屏的十二分之一`() {
        val expected = (screenPx * RouteTransition.FORWARD_FRACTION).toInt()
        assertEquals(expected, RouteTransition.offsetPx(DefaultMotion, screenPx))
        // 不能又回到 1/5 屏（那是审计 E2 里"平行世界"的横移量）
        assertTrue(
            "位移应小于一屏的 1/8",
            RouteTransition.offsetPx(DefaultMotion, screenPx) < screenPx / 8
        )
    }

    @Test
    fun `进入比退出慢`() {
        // "让位要快、落位要稳"：进入 300ms（spatial），退出 190ms（standard）
        assertTrue(
            "进入时长应大于退出时长",
            RouteTransition.enterMs(DefaultMotion) > RouteTransition.exitMs(DefaultMotion)
        )
    }

    @Test
    fun `进入缩放小到看不出变形`() {
        // 0.985：只够产生"落下"的错觉，不足以让人以为页面变小了
        assertTrue(RouteTransition.enterScale(DefaultMotion) in 0.97f..0.995f)
    }

    @Test
    fun `主题过渡比旧的洗色遮罩短得多`() {
        // 旧值 560ms + 全屏不透明遮罩；新值是 220ms 的同色淡出
        assertTrue(
            "主题交叉淡应 ≤ 240ms",
            RouteTransition.themeFadeMs(DefaultMotion) in 1..240
        )
    }
}
