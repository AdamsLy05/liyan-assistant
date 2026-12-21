/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.theme

import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 动效令牌的"不会自己调用自己"回归锁。
 *
 * 真实事故（5.0.0 装机闪退）：`LiyanMotion.tween()` 内部写 `tween(...)`，
 * 解析到了**成员自身**而不是 Compose 顶层函数 → 无限递归 → 首帧 StackOverflowError。
 * 这类 bug 编译能过、单测不写就发现不了，所以这里直接断言"调用能返回、类型对"。
 */
class LiyanMotionTest {

    @Test
    fun `tween 能正常返回而不是递归`() {
        val spec = DefaultMotion.tween<Float>(200)
        assertTrue("应为 TweenSpec，实际 ${spec::class.simpleName}", spec is TweenSpec)
    }

    @Test
    fun `enterTween 与 exitTween 可用`() {
        assertTrue(DefaultMotion.enterTween<Float>() is TweenSpec)
        assertTrue(DefaultMotion.exitTween<Float>() is TweenSpec)
    }

    @Test
    fun `弹簧令牌能正常返回`() {
        SpringToken.entries.forEach { token ->
            val spec = DefaultMotion.spring<Float>(token)
            assertTrue("${token.name} 应返回弹簧 spec", spec is androidx.compose.animation.core.SpringSpec)
        }
    }

    @Test
    fun `减动效时统一退化为瞬变`() {
        assertTrue(ReducedMotion.tween<Float>(300) is SnapSpec)
        assertTrue(ReducedMotion.spring<Float>(SpringToken.Bouncy) is SnapSpec)
        assertTrue(ReducedMotion.enterTween<Float>() is SnapSpec)
    }

    @Test
    fun `减动效时不做错峰延迟`() {
        assertTrue(ReducedMotion.stagger(9) == 0)
        assertTrue(DefaultMotion.stagger(9) > 0)
        assertTrue("上限必须受控", DefaultMotion.stagger(100) <= 180)
    }

    @Test
    fun `距离越远时长越长但受控`() {
        val near = DefaultMotion.distanceScaled(300, 16.dp)
        val far = DefaultMotion.distanceScaled(300, 320.dp)
        assertTrue("远位移不应短于近位移", far >= near)
        assertTrue("不应无限增长", far <= 400)
    }
}
