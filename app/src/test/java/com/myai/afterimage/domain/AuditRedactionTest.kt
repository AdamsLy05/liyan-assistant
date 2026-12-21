/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 审计脱敏测试（09 §6：日志/审计不得写入隐私正文）。
 *
 * 真实缺陷背景：`file_write` 会把正文前 2000 字原样写入审计表，`shell_exec` 会写整条命令；
 * 而审计表会在「工具审计」页展示、也可能被用户导出。这里用小样本锁住脱敏行为。
 */
class AuditRedactionTest {

    @Test
    fun `正文类字段只留字数`() {
        val out = AuditRedaction.redactArgs(
            "file_write",
            """{"path":"/sdcard/Documents/a.txt","content":"这是不该被记录的秘密正文"}"""
        )
        assertFalse("正文不应出现在审计里", out.contains("秘密正文"))
        assertTrue("应说明省略了多少字", out.contains("已省略"))
        assertTrue("路径本身是审计对象，应保留", out.contains("/sdcard/Documents/a.txt"))
    }

    @Test
    fun `命令类字段只保留可辨认前缀`() {
        val command = "rm -rf /sdcard/Download/tmp && echo " + "x".repeat(200)
        val out = AuditRedaction.redactArgs("shell_exec", """{"command":"$command"}""")
        assertTrue(out.contains("rm -rf"))
        assertTrue("应折叠超长命令", out.contains("其余已省略"))
        assertFalse("不应保留完整命令", out.contains("x".repeat(200)))
    }

    @Test
    fun `疑似密钥字段被完全遮蔽`() {
        val out = AuditRedaction.redactArgs("web_fetch", """{"token":"sk-abcdefg","url":"https://a.com"}""")
        assertFalse(out.contains("sk-abcdefg"))
        assertTrue(out.contains("已省略"))
    }

    @Test
    fun `非 JSON 参数不会原样落库`() {
        val out = AuditRedaction.redactArgs("shell_exec", "这不是 JSON 但里面有很长的一段用户内容")
        assertFalse(out.contains("很长的一段用户内容"))
        assertTrue(out.contains("非 JSON"))
    }

    @Test
    fun `参数过多时只保留前若干项并标注`() {
        val json = (1..12).joinToString(",", "{", "}") { "\"k$it\":\"v$it\"" }
        val out = AuditRedaction.redactArgs("file_write", json)
        assertTrue(out.contains("_more"))
    }

    @Test
    fun `结果摘要压成单行且不超过 200 字`() {
        val raw = "第一行\n第二行\n" + "y".repeat(500)
        val out = AuditRedaction.redactResult(raw)
        assertFalse(out.contains("\n"))
        assertTrue(out.length <= 200)
        assertEquals(200, out.length)
    }

    @Test
    fun `空参数返回空对象`() {
        assertEquals("{}", AuditRedaction.redactArgs("file_list", "   "))
    }
}
