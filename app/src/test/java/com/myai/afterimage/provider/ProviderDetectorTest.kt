/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 厂商识别单测。
 *
 * 这里的每一条都对应一个真实坑：
 *  - 带子域（api.deepseek.com / 代理.deepseek.com）都要认；
 *  - 用户填 `https://api.openai.com/v1/` 末尾带斜杠；
 *  - 自建网关不命中时**不能报错**，要退化成自定义；
 *  - 用户显式选了某家时，识别不应覆盖他的选择。
 */
class ProviderDetectorTest {

    @Test
    fun `域名命中 deepseek`() {
        assertEquals("deepseek", ProviderDetector.detectByUrl("https://api.deepseek.com").id)
    }

    @Test
    fun `带路径与尾斜杠也能命中`() {
        assertEquals("openai", ProviderDetector.detectByUrl("https://api.openai.com/v1/").id)
    }

    @Test
    fun `子域名命中`() {
        assertEquals("deepseek", ProviderDetector.detectByUrl("https://proxy.api.deepseek.com").id)
    }

    @Test
    fun `anthropic 与 gemini 区分`() {
        assertEquals("anthropic", ProviderDetector.detectByUrl("https://api.anthropic.com").id)
        assertEquals(
            "gemini",
            ProviderDetector.detectByUrl("https://generativelanguage.googleapis.com").id
        )
    }

    @Test
    fun `本机地址识别为 ollama`() {
        assertEquals("ollama", ProviderDetector.detectByUrl("http://127.0.0.1:11434/v1").id)
        assertEquals("ollama", ProviderDetector.detectByUrl("http://localhost:11434/v1").id)
    }

    @Test
    fun `未知域名退化为自定义而不是报错`() {
        assertEquals("custom", ProviderDetector.detectByUrl("https://llm.my-company.internal/v1").id)
    }

    @Test
    fun `空地址为自定义`() {
        assertEquals("custom", ProviderDetector.detectByUrl("").id)
        assertEquals("custom", ProviderDetector.detectByUrl("   ").id)
    }

    @Test
    fun `显式预设优先于域名识别`() {
        // 把 anthropic 的 key 配到自建网关：用户选了 anthropic 就该按 anthropic 走
        val resolved = ProviderDetector.resolve("anthropic", "https://my-gateway.example.com")
        assertEquals("anthropic", resolved.id)
    }

    @Test
    fun `选择自定义时才走域名兜底`() {
        val resolved = ProviderDetector.resolve("custom", "https://api.deepseek.com")
        assertEquals("deepseek", resolved.id)
    }

    @Test
    fun `地址规范化：缺 v1 补齐，已有不重复`() {
        assertEquals(
            "https://api.deepseek.com/v1",
            ProviderFactory.normalizeBase(Presets.DEEPSEEK, "https://api.deepseek.com/")
        )
        assertEquals(
            "https://api.openai.com/v1",
            ProviderFactory.normalizeBase(Presets.OPENAI, "https://api.openai.com/v1/")
        )
        // Anthropic 的路径自带 /v1，补了会变成 /v1/v1/messages
        assertEquals(
            "https://api.anthropic.com",
            ProviderFactory.normalizeBase(Presets.ANTHROPIC, "https://api.anthropic.com")
        )
        // Gemini 走 /v1beta，不该补 /v1
        assertEquals(
            "https://generativelanguage.googleapis.com",
            ProviderFactory.normalizeBase(Presets.GEMINI, "https://generativelanguage.googleapis.com/")
        )
    }
}
