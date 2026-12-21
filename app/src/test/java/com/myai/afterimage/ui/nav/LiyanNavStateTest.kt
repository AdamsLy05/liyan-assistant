/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 导航状态的行为锁（03 §11 导航与交互验收测试的可自动化部分）。
 *
 * 这些断言对应真实缺陷：
 *  - 以前栈是 `remember`，旋转屏幕后掉回聊天页 → 现在必须能从 Saver 还原（见 restore 用例）；
 *  - 以前连续点两下同一个入口会叠两层，返回要按两次 → 现在 push 去重；
 *  - 1.0.1 起旧综合抽屉被移除，路由栈只保存真正的层级页面。
 */
class LiyanNavStateTest {

    private fun state() = LiyanNavState(emptyList())

    @Test
    fun `push 后 current 指向新页面`() {
        val nav = state()
        nav.push(Destinations.SETTINGS)
        assertEquals(Destinations.SETTINGS, nav.current)
        assertTrue(nav.canGoBack)
    }

    @Test
    fun `重复点击同一入口不会叠两层`() {
        val nav = state()
        nav.push(Destinations.SETTINGS)
        nav.push(Destinations.SETTINGS)
        assertEquals(1, nav.stack.size)
    }

    @Test
    fun `逐级返回顺序正确`() {
        val nav = state()
        nav.push(Destinations.SETTINGS)
        nav.push(Destinations.ABOUT)
        assertTrue(nav.pop())
        assertEquals(Destinations.SETTINGS, nav.current)
        assertTrue(nav.pop())
        assertEquals(null, nav.current)
    }

    @Test
    fun `根页面 pop 返回 false 交给上层决定退出`() {
        val nav = state()
        assertFalse(nav.pop())
    }

    @Test
    fun `Saver 能还原路由栈`() {
        val nav = state()
        nav.push(Destinations.RECORD)
        nav.push(Destinations.recordEdit("2026-12-08"))

        val snapshot = LiyanNavState.encode(nav)
        val restored = LiyanNavState.decode(snapshot)

        assertEquals(listOf(Destinations.RECORD, "record-edit|2026-12-08"), restored.stack)
        assertEquals("record-edit|2026-12-08", restored.current)
    }

    @Test
    fun `record-edit 路由带日期参数且基名可识别`() {
        val key = Destinations.recordEdit("2026-12-08")
        assertEquals("record-edit|2026-12-08", key)
        assertEquals(Destinations.RECORD_EDIT, Destinations.baseOf(key))
        assertEquals(Destinations.RECORD, Destinations.parentOf(key))
        assertTrue(Destinations.isKnown(key))
    }

    @Test
    fun `未知路由被识别为未知`() {
        assertFalse(Destinations.isKnown("no-such-page"))
    }

    @Test
    fun `backNavigating 只在返回时置真`() {
        val nav = state()
        nav.push(Destinations.SETTINGS)
        assertFalse(nav.backNavigating)
        nav.pop()
        assertTrue(nav.backNavigating)
    }
}
