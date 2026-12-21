/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

/**
 * 按配置造适配器。
 *
 * 唯一容易出错的地方是 `baseUrl` 的写法差异：
 *  - OpenAI 官方给的是 `https://api.openai.com/v1`（**带** /v1）；
 *  - DeepSeek 官方给的是 `https://api.deepseek.com`（**不带** /v1，两种都接受）；
 *  - 用户从文档里复制的地址经常带不带尾斜杠都有。
 * 所以这里统一 `trimEnd('/')`，并把缺少的 `/v1` 补齐（Anthropic 除外：
 * 它的路径本身就以 /v1 开头，重复补会变成 /v1/v1/messages）。
 */
object ProviderFactory {

    fun create(
        preset: ProviderPreset,
        baseUrl: String,
        apiKey: String,
        model: String
    ): Provider {
        val base = normalizeBase(preset, baseUrl.ifBlank { preset.defaultBaseUrl })
        return when (preset.flavor) {
            ApiFlavor.OPENAI -> OpenAiCompatProvider(preset, base, apiKey)
            ApiFlavor.ANTHROPIC -> AnthropicProvider(base, apiKey)
            ApiFlavor.GEMINI -> GeminiProvider(base, apiKey)
        }
    }

    /** 设置页「测试连接」预检：地址与模型是否填全，以及地址是否安全（见 [EndpointPolicy]） */
    fun validate(preset: ProviderPreset, baseUrl: String, model: String): String? {
        val base = baseUrl.ifBlank { preset.defaultBaseUrl }
        if (base.isBlank()) return "还没填接口地址"
        EndpointPolicy.checkBaseUrl(base)?.let { return it }
        if (model.isBlank()) return "还没填模型名"
        return null
    }

    internal fun normalizeBase(preset: ProviderPreset, raw: String): String {
        var base = raw.trim().trimEnd('/')
        if (preset.flavor == ApiFlavor.ANTHROPIC) return base
        // Gemini 走 /v1beta，不需要补 /v1
        if (preset.flavor == ApiFlavor.GEMINI) return base
        // 已经是 xxx/v1 或 xxx/v1beta 之类的不动
        if (Regex("/v\\d+[a-z]*$").containsMatchIn(base)) return base
        return "$base/v1"
    }
}
