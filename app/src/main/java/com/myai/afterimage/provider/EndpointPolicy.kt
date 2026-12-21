/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import java.net.URI

/**
 * 接口地址策略（Endpoint Policy）。
 *
 * 规范依据：09 §5.1（传输安全：不得在 URL/日志里放敏感信息、不得关闭证书校验）。
 *
 * 为什么要单独一层：这个 App 必须同时服务两类地址 ——
 *  - 云端厂商：`https://api.deepseek.com`，明文绝对不行（API Key 在 Authorization 头里）；
 *  - 本地模型：`http://127.0.0.1:11434`、`http://192.168.1.8:1234`，绝大多数没有证书。
 *
 * 判断规则（**只放行本机与私有网段的明文**）：
 *    https + 任意主机                 → 允许
 *    http  + localhost/127.x/::1      → 允许（本机回环）
 *    http  + 10.x / 172.16-31.x / 192.168.x / 10.0.2.2 → 允许（局域网/模拟器）
 *    http  + *.local / *.localhost    → 允许（mDNS）
 *    其余 http                        → 拒绝（公网明文会把 Key 与对话暴露在同一条链路上）
 *
 * 另外拒绝在 URL 里携带账号密码（`https://user:pass@host`）：这类凭据会进入
 * 日志、崩溃报告和审计表，属于 09 §5.1 明确禁止的写法。
 */
object EndpointPolicy {

    /** 返回 null 表示通过；否则是给用户看的中文原因（表现层直接展示） */
    fun checkBaseUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return "还没填接口地址"
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            return "接口地址要以 http:// 或 https:// 开头"
        }
        val uri = runCatching { URI(value) }.getOrNull() ?: return "地址格式不对，检查有没有多余的空格或中文字符"
        if (!uri.userInfo.isNullOrBlank()) return "地址里不要带账号密码，密钥请填到下面的 Key 栏"

        val host = uri.host?.lowercase() ?: return "地址里没有有效主机名"
        val https = uri.scheme.equals("https", ignoreCase = true)
        if (https) return null
        return if (isLocalHost(host)) null
        else "公网地址请用 https:// —— 明文只允许本机或局域网（Key 会以明文发出）"
    }

    /** 是否属于"本机 / 私有网段 / mDNS" */
    fun isLocalHost(host: String): Boolean {
        val h = host.removePrefix("[").removeSuffix("]").lowercase()
        if (h == "localhost" || h == "::1" || h.endsWith(".local") || h.endsWith(".localhost")) return true
        if (h == "10.0.2.2") return true // Android 模拟器里的宿主机
        val parts = h.split('.')
        if (parts.size != 4) return false
        val nums = parts.map { it.toIntOrNull() ?: return false }
        if (nums.any { it !in 0..255 }) return false
        return when {
            nums[0] == 127 -> true                    // 回环
            nums[0] == 10 -> true                     // 10.0.0.0/8
            nums[0] == 192 && nums[1] == 168 -> true  // 192.168.0.0/16
            nums[0] == 172 && nums[1] in 16..31 -> true // 172.16.0.0/12
            nums[0] == 169 && nums[1] == 254 -> true  // 链路本地
            else -> false
        }
    }
}
