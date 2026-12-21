/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import com.myai.afterimage.AppGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * 连接自检。
 *
 * 【为什么要有它】聊天失败时界面只有一句中文，用户（和我）没法判断是
 * DNS、代理、Key 还是地址写错了。这里直接打一次最小的 HTTP 请求，
 * 把**原始结果**摊开：HTTP 状态码、服务端原话、或者具体异常。
 *
 * 用 `GET {baseUrl}/models`：OpenAI 兼容接口基本都有，比发一次对话便宜得多，
 * 而且能顺带验证 Key 是否被接受（401 会明确回来说 Key 不对）。
 *
 * 返回值从 `String` 换成了 [ProbeResult]：**通没通是类型**（[ProbeResult.Ok] /
 * [ProbeResult.Failed]），界面用 `when` 判色；[ProbeResult.text] 仍是原来那段多行原文，
 * 一个字都没改 —— 这个对话框的价值就是"原样摊开"，不做友好化加工。
 */
object ConnProbe {

    suspend fun test(): ProbeResult = withContext(Dispatchers.IO) {
        val active = runCatching { AppGraph.providers.active() }.getOrNull()
            ?: return@withContext ProbeResult.Failed(
                ProviderError.NoKey,
                text = "还没配置模型。先去设置里加一个接口地址和 Key。"
            )

        val base = active.config.baseUrl.trim().trimEnd('/')
        if (base.isBlank()) return@withContext ProbeResult.Failed(
            ProviderError.Unknown("EmptyBaseUrl"),
            text = "接口地址是空的。"
        )
        val url = "$base/models"

        val request = runCatching {
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${active.apiKey}")
                .header("Accept", "application/json")
                .get()
                .build()
        }.getOrElse { e ->
            return@withContext ProbeResult.Failed(
                ProviderError.Unknown(e.javaClass.simpleName),
                text = "地址不合法：${e.message?.take(80)}"
            )
        }

        runCatching {
            Net.client.newCall(request).execute().use { resp ->
                val body = runCatching {
                    resp.body?.string()?.replace("\n", " ")?.take(160)
                }.getOrNull().orEmpty()
                when {
                    resp.isSuccessful -> ProbeResult.Ok(
                        "通的了。\nHTTP ${resp.code}\n$url\n${body.ifBlank { "(空响应体)" }}"
                    )
                    resp.code == 401 || resp.code == 403 -> ProbeResult.Failed(
                        ProviderError.Http(resp.code, body),
                        text = "服务器能连上，但 Key 被拒。\nHTTP ${resp.code}\n${body}"
                    )
                    resp.code == 404 -> ProbeResult.Failed(
                        ProviderError.Http(resp.code, body),
                        text = "服务器能连上，但 $url 不存在。\n多半是接口地址写错了——\n要填到 /v1 这一层。\nHTTP 404"
                    )
                    else -> ProbeResult.Failed(
                        ProviderError.Http(resp.code, body),
                        text = "服务器能连上。\nHTTP ${resp.code}\n${body}"
                    )
                }
            }
        }.getOrElse { e ->
            // 这里就是聊天时那句"网络连不上"的真正来源，直接摊开
            val error = Net.toProviderError(e)
            ProbeResult.Failed(error, text = "连不上。\n${error.userMessage}\n目标：$url")
        }
    }
}
