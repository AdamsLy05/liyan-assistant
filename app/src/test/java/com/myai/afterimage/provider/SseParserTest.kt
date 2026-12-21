/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import com.myai.afterimage.provider.sse.SseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SSE 解析器单测。
 *
 * 这三个形状是真实存在的：OpenAI 只发 data；Anthropic 先发 event 再发 data；
 * 有的网关会在流末尾补心跳注释行。解析错一处，表现是"回复缺字"或"永远不结束"，
 * 极难在现场排查 —— 所以锁在单测里。
 */
class SseParserTest {

    @Test
    fun `openai 形状：空行派发`() {
        val p = SseParser()
        assertNull(p.feed("data: {\"a\":1}"))
        val frame = p.feed("")
        assertEquals("{\"a\":1}", frame?.data)
        assertNull(frame?.event)
    }

    @Test
    fun `多行 data 用换行拼接`() {
        val p = SseParser()
        p.feed("data: line1")
        p.feed("data: line2")
        assertEquals("line1\nline2", p.feed("")?.data)
    }

    @Test
    fun `注释行与心跳被忽略`() {
        val p = SseParser()
        assertNull(p.feed(": ping"))
        assertNull(p.feed(":keep-alive"))
        // 心跳之后紧跟空行也不该派发空事件
        assertNull(p.feed(""))
    }

    @Test
    fun `anthropic 形状：event 与 data 一起派发`() {
        val p = SseParser()
        p.feed("event: content_block_delta")
        p.feed("data: {\"delta\":{\"text\":\"你\"}}")
        val frame = p.feed("")
        assertEquals("content_block_delta", frame?.event)
        assertEquals("{\"delta\":{\"text\":\"你\"}}", frame?.data)
    }

    @Test
    fun `没有尾随空行时 flush 能兜底`() {
        val p = SseParser()
        p.feed("data: tail")
        val frame = p.flush()
        assertEquals("tail", frame?.data)
        assertNull(p.flush())
    }

    @Test
    fun `一行里没有冒号也能解析为字段`() {
        val p = SseParser()
        p.feed("data")
        val frame = p.feed("")
        assertEquals("", frame?.data)
        assertTrue(frame?.event == null)
    }

    @Test
    fun `字段值的前导空格只吃掉一个`() {
        val p = SseParser()
        p.feed("data:  两个空格")
        assertEquals(" 两个空格", p.feed("")?.data)
    }
}
