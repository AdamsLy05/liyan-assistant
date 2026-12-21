/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

/**
 * provider 层的**错误协议**：失败只有这几种，界面靠类型判色，不靠字符串。
 *
 * 【为什么要有它】以前失败一律是一个中文长串，界面只能拿
 * `text.startsWith("连接正常")` 这种前缀去猜"到底成没成"——
 * 文案改一个字就静默失效，而且"连不上"和"Key 被拒"在代码里长得一模一样。
 * 现在失败是类型（[Network] / [Timeout] / [Http] / [Parse] / [NoKey] / [Unknown]），
 * 文案仍由 [userMessage] 给出，且**沿用 Net.messageOf 的既有说法**（不新造词）。
 *
 * 【分层】provider 层只负责"把失败归类 + 给一句人话"；
 * 要不要重试、要不要落库、界面用什么颜色，都由上层决定（06 §12.1 / §12.3）。
 */
sealed interface ProviderError {

    /** 面向用户的中文文案（沿用既有说法，不新造词） */
    val userMessage: String

    /** 连不上的四种成因：以前一律叫"网络连不上"，用户（和我）都无从判断该改什么 */
    enum class NetworkKind { Unreachable, Dns, Tls, Refused }

    /**
     * 连不上。
     *
     * [detail] 是原始异常的可读描述（类名 + message）；
     * 文案已经由上层拼好时（例如 [fromCode]）直接传 [userMessage]，避免重复拼接。
     */
    data class Network(
        val kind: NetworkKind = NetworkKind.Unreachable,
        val detail: String = "",
        override val userMessage: String = networkText(kind) + tailText(detail)
    ) : ProviderError

    /** 超时：等了太久没有回应 */
    data class Timeout(
        val detail: String = "",
        override val userMessage: String = "等了太久没有回应，已中断" + tailText(detail)
    ) : ProviderError

    /** 服务器回了非 2xx：[code] 是 HTTP 状态码，[bodyPrefix] 留响应体前缀（够定位又不刷屏） */
    data class Http(
        val code: Int,
        val bodyPrefix: String = "",
        override val userMessage: String = httpText(code)
    ) : ProviderError

    /** 拿到响应但解析不出内容：空流、没有增量、或者没有可用模型 */
    data class Parse(
        val detail: String = "",
        override val userMessage: String = "服务端没有返回内容" + tailText(detail)
    ) : ProviderError

    /** 还没配 Key（以前靠 -4 这个负数判断） */
    data object NoKey : ProviderError {
        override val userMessage: String get() = "还没配置 API Key"
    }

    /** 兜底：归不了类时只留异常类名，别把堆栈甩给用户 */
    data class Unknown(
        val causeClassName: String = "",
        override val userMessage: String = "请求失败（$causeClassName）"
    ) : ProviderError

    companion object {

        /**
         * 把「旧协议」（Net 的负数码 + 已经拼好的中文串）翻成类型。
         *
         * [message] 原样保留为 [userMessage]：这一趟改造只换承载方式，不改文案，
         * 免得用户在升级后看到一句自己没见过的说法。
         */
        fun fromCode(code: Int, message: String): ProviderError = when (code) {
            Net.ERR_NO_KEY -> NoKey
            Net.ERR_TIMEOUT -> Timeout(userMessage = message)
            Net.ERR_DNS -> Network(NetworkKind.Dns, userMessage = message)
            Net.ERR_TLS -> Network(NetworkKind.Tls, userMessage = message)
            Net.ERR_REFUSED -> Network(NetworkKind.Refused, userMessage = message)
            Net.ERR_NETWORK -> Network(userMessage = message)
            Net.ERR_EMPTY -> Parse(userMessage = message)
            in 400..599 -> Http(code, userMessage = message)
            else -> Unknown("code=$code", userMessage = message)
        }
    }
}

/**
 * 连接自检的结果。
 *
 * 【为什么不用 `String`】自检对话框只需要把原始信息摊开，但"这次到底通没通"
 * 必须是个类型：界面要用 `when (result)` 上色，而不是拿前缀去猜。
 *
 * 与任务书里的 `data object Ok` 的差异：通过时要把 HTTP 码 / URL / 服务端原话
 * 一并显示，所以 [Ok] 带一个 [text]（文案与改造前逐字相同）。
 */
sealed interface ProbeResult {

    /** 摊开给人看的多行原文（成功是"通的了…"，失败是"连不上…"） */
    val text: String

    /** 自检通过 */
    data class Ok(override val text: String) : ProbeResult

    /** 自检失败：带上类型化错误；[text] 省略时用错误的 [ProviderError.userMessage] */
    data class Failed(
        val error: ProviderError,
        override val text: String = error.userMessage
    ) : ProbeResult
}

/** 连不上的四种中文说法（与 Net.messageOf 逐字一致） */
private fun networkText(kind: ProviderError.NetworkKind): String = when (kind) {
    ProviderError.NetworkKind.Dns -> "域名解析失败：找不到服务器"
    ProviderError.NetworkKind.Tls -> "TLS 握手失败（代理拦截或证书问题）"
    ProviderError.NetworkKind.Refused -> "连接被拒绝（地址或端口不对）"
    ProviderError.NetworkKind.Unreachable -> "网络连不上"
}

/** HTTP 状态码的中文说法（与 Net.messageOf 逐字一致） */
private fun httpText(code: Int): String = when (code) {
    401 -> "Key 无效或已过期，请到设置里重新填写"
    402 -> "账户余额不足，请先充值"
    403 -> "该 Key 没有访问此模型的权限"
    404 -> "接口地址不对，或这个模型不存在"
    429 -> "请求太频繁或额度用尽，稍后再试"
    in 500..599 -> "服务端出错（$code），稍后重试"
    else -> "请求失败（$code）"
}

/** 把原始信息缀在中文说明后面（与 Net.tail 同形） */
private fun tailText(detail: String): String =
    if (detail.isBlank()) "" else "（$detail）"
