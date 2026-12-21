/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider.sse

/** 一个完整的 SSE 事件块（收到空行时派发） */
data class SseFrame(val event: String?, val data: String)

/**
 * SSE 行解析器（纯逻辑，无 IO，可单测）。
 *
 * 只做三件事：认 `event:` / `data:`、空行派发、忽略注释行（`:` 开头的心跳）。
 *
 * 【为什么不用 okhttp-sse】它只认 OpenAI 那种「只有 data 行」的形状；
 * Anthropic 靠 `event:` 区分 content_block_delta / message_delta，
 * Gemini 的 data 又是一个数组元素。手写这一层反而更短。
 *
 * 【必须按行喂】调用方要用 `readUtf8Line()` 逐行读，不要自己攒 byte 再 decode ——
 * 中文在 UTF-8 里是多字节，按字节切会切出半个字。
 */
class SseParser {

    private val data = StringBuilder()
    private var event: String? = null

    /**
     * 有没有收到过 data 行。
     *
     * 【为什么需要这个标记】`data` 行可以合法地为空值（就写一个 `data`）。
     * 用 `data.isEmpty()` 判断「没有数据」会把这种情况误判成空块，
     * 表现是最末一个事件被吞掉 —— 真机上就是"最后一句没吐出来"。
     */
    private var hasData = false

    /** 喂一行（不含换行符）。返回非 null 表示一个事件块结束，可以派发。 */
    fun feed(line: String): SseFrame? {
        if (line.isEmpty()) return dispatch()

        // 注释行 / 心跳（": ping"）：不参与数据
        if (line.startsWith(":")) return null

        val idx = line.indexOf(':')
        val field = if (idx < 0) line else line.substring(0, idx)
        val raw = if (idx < 0) "" else line.substring(idx + 1)
        val value = if (raw.startsWith(" ")) raw.substring(1) else raw

        when (field) {
            "event" -> event = value
            "data" -> {
                if (hasData) data.append('\n')
                data.append(value)
                hasData = true
            }
            // id / retry 用不到，忽略
        }
        return null
    }

    /** 流结束时若最后一个事件块没有以空行收尾，用它兜底派发 */
    fun flush(): SseFrame? = dispatch()

    private fun dispatch(): SseFrame? {
        if (!hasData && event == null) return null
        val frame = SseFrame(event, data.toString())
        data.setLength(0)
        event = null
        hasData = false
        return frame
    }
}
