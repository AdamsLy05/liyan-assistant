/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import okhttp3.OkHttpClient
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 网络与错误码的统一处理。
 *
 * 【错误码为什么用负数】它们不会和 HTTP 状态码撞车：
 *   -1 网络/连接失败、-2 超时、-3 响应为空、-4 鉴权配置缺失。
 * 这样 UI 只需一张表就能把「HTTP 401」和「连不上」都翻成中文。
 */
object Net {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        // 读超时给足：长回复可能几十秒才吐完，但每有增量就会重置计时
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.MINUTES)
        .retryOnConnectionFailure(false)   // 重试交给 Repository，避免重复计费
        .build()

    const val ERR_NETWORK = -1
    const val ERR_TIMEOUT = -2
    const val ERR_EMPTY = -3
    const val ERR_NO_KEY = -4
    const val ERR_DNS = -5
    const val ERR_TLS = -6
    const val ERR_REFUSED = -7

    /**
     * 异常 → 错误码。
     *
     * 【为什么要分这么细】以前所有 IOException 一律叫"网络连不上"，
     * 于是"DNS 解析不到""代理拦了 TLS""端口不对"在界面上长得一模一样 ——
     * 用户（和我）都无从判断该改什么。现在按异常类型分开，并把原始信息附在末尾。
     */
    fun mapThrowable(e: Throwable): StreamEvent.Failed {
        val code = when (e) {
            is java.net.SocketTimeoutException -> ERR_TIMEOUT
            is java.net.UnknownHostException -> ERR_DNS
            is javax.net.ssl.SSLException -> ERR_TLS
            is java.net.ConnectException -> ERR_REFUSED
            is IOException -> ERR_NETWORK
            else -> ERR_NETWORK
        }
        return StreamEvent.Failed(code, messageOf(code, describe(e)))
    }

    /**
     * 异常 → 类型化错误（[ProviderError]）。
     *
     * 与 [mapThrowable] 的分工：那条老路还要给流式事件用（`StreamEvent.Failed` 带负数码），
     * 这条新路给"自检 / 界面判色"用 —— 文案完全一样，只是把"成功/失败"从字符串里拿出来。
     */
    fun toProviderError(e: Throwable): ProviderError {
        val failed = mapThrowable(e)
        return ProviderError.fromCode(failed.code, failed.message)
    }

    /** 原始异常的可读描述：类名 + message，够定位但不至于刷屏 */
    private fun describe(e: Throwable): String {
        val msg = e.message?.take(90)?.replace("\n", " ") ?: ""
        val name = e.javaClass.simpleName
        return if (msg.isBlank()) name else "$name: $msg"
    }

    fun messageOf(code: Int, detail: String? = null): String = when (code) {
        401 -> "Key 无效或已过期，请到设置里重新填写"
        402 -> "账户余额不足，请先充值"
        403 -> "该 Key 没有访问此模型的权限"
        404 -> "接口地址不对，或这个模型不存在"
        429 -> "请求太频繁或额度用尽，稍后再试"
        in 500..599 -> "服务端出错（$code），稍后重试"
        ERR_DNS -> "域名解析失败：找不到服务器" + tail(detail)
        ERR_TLS -> "TLS 握手失败（代理拦截或证书问题）" + tail(detail)
        ERR_REFUSED -> "连接被拒绝（地址或端口不对）" + tail(detail)
        ERR_NETWORK -> "网络连不上" + tail(detail)
        ERR_TIMEOUT -> "等了太久没有回应，已中断" + tail(detail)
        ERR_EMPTY -> "服务端没有返回内容"
        ERR_NO_KEY -> "还没配置 API Key"
        else -> detail?.take(120) ?: "请求失败（$code）"
    }

    /** 把原始信息缀在中文说明后面：界面上能一眼看出到底是哪一类失败 */
    private fun tail(detail: String?): String =
        if (detail.isNullOrBlank()) "" else "（$detail）"
}
