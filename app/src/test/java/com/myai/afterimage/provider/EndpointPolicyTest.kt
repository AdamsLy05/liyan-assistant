/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 接口地址策略测试（09 §5.1 传输安全）。
 *
 * 这组用例锁住三件事：
 *  1. 云端厂商必须是 https；http 的公网地址一律拒绝；
 *  2. 本机 / 局域网（本地模型服务）允许 http，否则 Ollama 之类直接不可用；
 *  3. URL 里带账号密码要拒绝（会进日志与审计）。
 */
class EndpointPolicyTest {

    @Test
    fun `https 公网地址通过`() {
        assertNull(EndpointPolicy.checkBaseUrl("https://api.deepseek.com"))
        assertNull(EndpointPolicy.checkBaseUrl("https://api.openai.com/v1"))
    }

    @Test
    fun `http 公网地址被拒绝`() {
        val msg = EndpointPolicy.checkBaseUrl("http://api.deepseek.com")
        assertNotNull(msg)
        assertTrue("提示应说明要用 https", msg!!.contains("https"))
    }

    @Test
    fun `本机与局域网的 http 允许`() {
        listOf(
            "http://localhost:11434/v1",
            "http://127.0.0.1:11434",
            "http://10.0.2.2:1234/v1",
            "http://192.168.1.8:11434/v1",
            "http://10.1.2.3:8080",
            "http://172.16.0.5:1234",
            "http://172.31.255.254:1234",
            "http://mac-mini.local:11434"
        ).forEach { url ->
            assertNull("应放行：$url", EndpointPolicy.checkBaseUrl(url))
        }
    }

    @Test
    fun `非私有网段的 http 被拒绝`() {
        listOf(
            "http://8.8.8.8/v1",
            "http://172.32.0.1:1234",   // 172.32 不在 172.16-31 之内
            "http://11.0.0.1/v1"
        ).forEach { url ->
            assertNotNull("应拒绝：$url", EndpointPolicy.checkBaseUrl(url))
        }
    }

    @Test
    fun `带账号密码的地址被拒绝`() {
        val msg = EndpointPolicy.checkBaseUrl("https://user:pass@api.example.com/v1")
        assertNotNull(msg)
        assertTrue(msg!!.contains("账号密码"))
    }

    @Test
    fun `空地址与错误协议有明确文案`() {
        assertEquals("还没填接口地址", EndpointPolicy.checkBaseUrl("   "))
        assertNotNull(EndpointPolicy.checkBaseUrl("api.openai.com"))
        assertNotNull(EndpointPolicy.checkBaseUrl("ftp://example.com"))
    }

    @Test
    fun `isLocalHost 覆盖回环 私有段与 mDNS`() {
        assertTrue(EndpointPolicy.isLocalHost("127.0.0.1"))
        assertTrue(EndpointPolicy.isLocalHost("::1"))
        assertTrue(EndpointPolicy.isLocalHost("10.0.0.7"))
        assertTrue(EndpointPolicy.isLocalHost("192.168.31.2"))
        assertTrue(EndpointPolicy.isLocalHost("172.20.1.1"))
        assertTrue(EndpointPolicy.isLocalHost("printer.local"))
        assertEquals(false, EndpointPolicy.isLocalHost("example.com"))
        assertEquals(false, EndpointPolicy.isLocalHost("172.32.1.1"))
    }
}
