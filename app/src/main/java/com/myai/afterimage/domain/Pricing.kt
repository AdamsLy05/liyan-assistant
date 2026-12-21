/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import java.util.Locale

/**
 * 每次对话的用量与花费。
 *
 * 【为什么是"估算"】厂商计费以账单为准，模型名还可能带日期后缀（`gpt-4o-2024-08-06`），
 * 价格表永远追不全。所以这里只覆盖**确定知道价的主流模型**，认不出来就只显示 token 数，
 * 不猜价格 —— 显示一个错的钱数比不显示更糟。
 *
 * 单位：每百万 token。国内厂商按人民币，国外按美元，[Price.symbol] 决定符号。
 */
data class Price(val inputPerM: Double, val outputPerM: Double, val symbol: String)

object Pricing {

    private val table: List<Pair<String, Price>> = listOf(
        // DeepSeek（人民币）
        "deepseek-chat" to Price(1.0, 2.0, "¥"),
        "deepseek-v3" to Price(1.0, 2.0, "¥"),
        "deepseek-reasoner" to Price(4.0, 16.0, "¥"),
        "deepseek-r1" to Price(4.0, 16.0, "¥"),
        // OpenAI（美元）
        "gpt-4o-mini" to Price(0.15, 0.60, "$"),
        "gpt-4o" to Price(2.50, 10.0, "$"),
        "gpt-4.1-mini" to Price(0.40, 1.60, "$"),
        "gpt-4.1" to Price(2.00, 8.00, "$"),
        "o4-mini" to Price(1.10, 4.40, "$"),
        // Anthropic（美元）
        "claude-3-5-haiku" to Price(0.80, 4.00, "$"),
        "claude-3-5-sonnet" to Price(3.00, 15.0, "$"),
        "claude-sonnet-4" to Price(3.00, 15.0, "$"),
        "claude-opus-4" to Price(15.0, 75.0, "$"),
        // Google（美元）
        "gemini-2.0-flash" to Price(0.10, 0.40, "$"),
        "gemini-1.5-flash" to Price(0.10, 0.40, "$"),
        "gemini-1.5-pro" to Price(1.25, 5.00, "$"),
        // 国内其他（人民币，取常见档位）
        "qwen-plus" to Price(0.80, 2.00, "¥"),
        "qwen-max" to Price(2.40, 9.60, "¥"),
        "glm-4-flash" to Price(0.0, 0.0, "¥"),
        "glm-4" to Price(0.10, 0.10, "¥")
    )

    /** 认出模型就给价，认不出返回 null（界面只显示 token） */
    fun of(model: String): Price? {
        val m = model.lowercase(Locale.US)
        // 先匹配更长的键：gpt-4o-mini 必须先于 gpt-4o 命中
        return table.sortedByDescending { it.first.length }
            .firstOrNull { m.contains(it.first) }
            ?.second
    }

    /** 估算花费；没有价格时返回 null */
    fun cost(model: String, promptTokens: Int, completionTokens: Int): String? {
        if (promptTokens <= 0 && completionTokens <= 0) return null
        val p = of(model) ?: return null
        val money = (promptTokens / 1_000_000.0) * p.inputPerM +
            (completionTokens / 1_000_000.0) * p.outputPerM
        if (money <= 0.0) return null
        return when {
            money >= 1.0 -> String.format(Locale.US, "%s%.2f", p.symbol, money)
            money >= 0.01 -> String.format(Locale.US, "%s%.3f", p.symbol, money)
            else -> String.format(Locale.US, "%s%.4f", p.symbol, money)
        }
    }

    /** 千分位：1234 → 1,234 */
    fun tokens(n: Int): String = String.format(Locale.US, "%,d", n)
}
