/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

/**
 * 厂商预设。
 *
 * `authStyle` 决定请求头怎么带 key：
 *  - BEARER：`Authorization: Bearer xxx`（OpenAI 兼容系全部）
 *  - ANTHROPIC：`x-api-key: xxx` + `anthropic-version`
 *  - GEMINI：`x-goog-api-key: xxx`
 *
 * `hosts` 用于「自动识别」：保存配置时按域名兜底判断是哪家。
 * 把域名写进预设，比"猜 key 前缀"可靠得多 —— `sk-` 现在三家都在用。
 */
enum class AuthStyle { BEARER, ANTHROPIC, GEMINI }

enum class ApiFlavor {
    /** OpenAI 兼容：POST {base}/chat/completions */
    OPENAI,
    /** Anthropic Messages：POST {base}/v1/messages */
    ANTHROPIC,
    /** Gemini：POST {base}/v1beta/models/{model}:streamGenerateContent */
    GEMINI
}

data class ProviderPreset(
    val id: String,
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val auth: AuthStyle,
    val flavor: ApiFlavor,
    val hosts: List<String> = emptyList(),
    /** 是否能在设置页拉模型列表（Ollama 之类可以，Anthropic 需要额外 header 也行） */
    val supportsModelList: Boolean = true
)

object Presets {

    val DEEPSEEK = ProviderPreset(
        "deepseek", "DeepSeek", "https://api.deepseek.com", "deepseek-flash",
        AuthStyle.BEARER, ApiFlavor.OPENAI, listOf("api.deepseek.com")
    )

    val OPENAI = ProviderPreset(
        "openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini",
        AuthStyle.BEARER, ApiFlavor.OPENAI, listOf("api.openai.com")
    )

    val KIMI = ProviderPreset(
        "kimi", "Kimi / Moonshot", "https://api.moonshot.cn/v1", "moonshot-v1-8k",
        AuthStyle.BEARER, ApiFlavor.OPENAI, listOf("api.moonshot.cn")
    )

    val QWEN = ProviderPreset(
        "qwen", "通义千问", "https://dashscope.aliyuncs.com/compatible-mode/v1", "qwen-plus",
        AuthStyle.BEARER, ApiFlavor.OPENAI, listOf("dashscope.aliyuncs.com")
    )

    val ZHIPU = ProviderPreset(
        "zhipu", "智谱 GLM", "https://open.bigmodel.cn/api/paas/v4", "glm-4-flash",
        AuthStyle.BEARER, ApiFlavor.OPENAI, listOf("open.bigmodel.cn")
    )

    val OPENROUTER = ProviderPreset(
        "openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "deepseek/deepseek-chat",
        AuthStyle.BEARER, ApiFlavor.OPENAI, listOf("openrouter.ai")
    )

    val OLLAMA = ProviderPreset(
        "ollama", "Ollama（本机）", "http://127.0.0.1:11434/v1", "qwen2.5:7b",
        AuthStyle.BEARER, ApiFlavor.OPENAI, listOf("127.0.0.1", "localhost")
    )

    val ANTHROPIC = ProviderPreset(
        "anthropic", "Anthropic Claude", "https://api.anthropic.com", "claude-sonnet-4-20250514",
        AuthStyle.ANTHROPIC, ApiFlavor.ANTHROPIC, listOf("api.anthropic.com")
    )

    val GEMINI = ProviderPreset(
        "gemini", "Google Gemini", "https://generativelanguage.googleapis.com", "gemini-2.0-flash",
        AuthStyle.GEMINI, ApiFlavor.GEMINI, listOf("generativelanguage.googleapis.com")
    )

    val CUSTOM = ProviderPreset(
        "custom", "自定义（OpenAI 兼容）", "", "",
        AuthStyle.BEARER, ApiFlavor.OPENAI
    )

    /** 设置页的预设下拉顺序：常用的排前面 */
    val all: List<ProviderPreset> = listOf(
        DEEPSEEK, OPENAI, KIMI, QWEN, ZHIPU, ANTHROPIC, GEMINI, OPENROUTER, OLLAMA, CUSTOM
    )

    fun byId(id: String): ProviderPreset = all.firstOrNull { it.id == id } ?: CUSTOM
}
