/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

/**
 * 自动识别是哪家厂商。
 *
 * 【为什么不做"探测 key 前缀"】
 * `sk-` 现在 DeepSeek / OpenAI / Moonshot / OpenRouter 都在用，前缀不构成区分度；
 * 真正稳定的信号只有 **base_url 的域名**。所以识别规则是：
 *
 *   1. 用户显式选了预设 → 尊重用户（本函数不覆盖）
 *   2. 域名命中预设 → 判定为该家
 *   3. 都不命中 → 按自定义（OpenAI 兼容）处理，而不是报错
 *
 * 第 3 条很重要：自建 vLLM、公司内网网关、OneAPI 这类都能用，硬报错只会挡住用户。
 * 需要"确认真的是哪家"时，用设置页的「测试连接」去 `/models` 探一次，那是显式动作。
 */
object ProviderDetector {

    fun detectByUrl(baseUrl: String): ProviderPreset {
        val host = hostOf(baseUrl)
        if (host.isBlank()) return Presets.CUSTOM

        // 先精确匹配（含子域），再退化到"包含"匹配，避免误判
        Presets.all.firstOrNull { p -> p.hosts.any { it.equals(host, ignoreCase = true) } }
            ?.let { return it }

        Presets.all.firstOrNull { p ->
            p.hosts.any { h -> host.endsWith(".$h", ignoreCase = true) }
        }?.let { return it }

        return Presets.CUSTOM
    }

    /**
     * 保存配置时的最终判定：预设优先，域名兜底。
     *
     * 用户选了 `custom` 时才尝试自动识别；选了具体某家就完全信任用户
     * （有人确实会把 Anthropic 的 key 配到自建网关上，这时不该把他改回 anthropic）。
     */
    fun resolve(presetId: String, baseUrl: String): ProviderPreset {
        val chosen = Presets.byId(presetId)
        if (chosen.id != Presets.CUSTOM.id) return chosen
        val byUrl = detectByUrl(baseUrl)
        return if (byUrl.id != Presets.CUSTOM.id) byUrl else Presets.CUSTOM
    }

    /** 给界面用的一句话结论 */
    fun describe(preset: ProviderPreset, baseUrl: String): String {
        return when {
            preset.id != Presets.CUSTOM.id -> "识别为 ${preset.label}"
            baseUrl.isBlank() -> "未填写地址"
            else -> "按 OpenAI 兼容接口处理（自定义）"
        }
    }

    private fun hostOf(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        val noScheme = trimmed.substringAfter("://", trimmed)
        val hostPort = noScheme.substringBefore('/')
        return hostPort.substringBefore(':')
    }
}
