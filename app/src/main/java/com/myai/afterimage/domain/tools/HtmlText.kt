/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.tools

import java.net.URLDecoder

/** 一条搜索结果 */
data class SearchHit(val title: String, val url: String, val snippet: String)

/**
 * 纯字符串的 HTML 处理（不碰 Android API，所以能直接在 JVM 单测里跑）。
 *
 * 【为什么自己撸而不用 Jsoup】只做两件事：把网页正文抠出来、把搜索结果列表拆出来。
 * 为这两件事引一个 400KB 的解析器不划算，而且网页里 90% 的体积是 script/style/内联 svg，
 * 正则先删掉它们再退化成纯文本，对"给模型看内容"这个用途足够。
 */
object HtmlText {

    private val DROP = listOf(
        Regex("(?is)<script[^>]*>.*?</script>"),
        Regex("(?is)<style[^>]*>.*?</style>"),
        Regex("(?is)<noscript[^>]*>.*?</noscript>"),
        Regex("(?is)<svg[^>]*>.*?</svg>"),
        Regex("(?is)<!--.*?-->")
    )

    private val BREAK = Regex("(?i)</?(br|p|div|li|tr|h[1-6]|section|article|header|footer|blockquote)\\b[^>]*>")
    private val TAG = Regex("<[^>]+>")
    private val BLANK_LINES = Regex("\n{3,}")
    private val SPACES = Regex("[ \\t\\x0B\\f\\r]{2,}")

    fun title(html: String): String? =
        Regex("(?is)<title[^>]*>(.*?)</title>").find(html)
            ?.groupValues?.get(1)?.let { decodeEntities(it).trim() }
            ?.takeIf { it.isNotEmpty() }

    /** HTML → 可读纯文本 */
    fun toText(html: String): String {
        var s = html
        DROP.forEach { s = it.replace(s, " ") }
        s = BREAK.replace(s, "\n")
        s = TAG.replace(s, "")
        s = decodeEntities(s)
        s = s.replace('\u00A0', ' ')
        s = SPACES.replace(s, " ")
        s = s.lines().joinToString("\n") { it.trim() }
        s = BLANK_LINES.replace(s, "\n\n")
        return s.trim()
    }

    fun decodeEntities(raw: String): String {
        if (raw.isEmpty() || raw.indexOf('&') < 0) return raw
        var s = raw
        NAMED.forEach { (k, v) -> s = s.replace(k, v) }
        s = Regex("&#[xX]([0-9a-fA-F]+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull(16)?.let { String(Character.toChars(it)) } ?: m.value
        }
        s = Regex("&#(\\d+);").replace(s) { m ->
            m.groupValues[1].toIntOrNull()?.let { String(Character.toChars(it)) } ?: m.value
        }
        return s
    }

    /**
     * DuckDuckGo 的跳转链接还原。
     *
     * `//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com&rut=...` → `https://example.com`
     * 直接给模型裸的 uddg 链接也能用，但看起来像钓鱼，还原掉更干净。
     */
    fun decodeDdgHref(href: String): String {
        var h = href.trim()
        if (h.startsWith("//")) h = "https:$h"
        val i = h.indexOf("uddg=")
        if (i < 0) return h
        val tail = h.substring(i + 5)
        val end = tail.indexOf('&').let { if (it < 0) tail.length else it }
        val enc = tail.substring(0, end)
        return runCatching { URLDecoder.decode(enc, "UTF-8") }.getOrDefault(h)
    }

    /** html.duckduckgo.com/html 结果页 */
    fun parseDdg(html: String, limit: Int = 5): List<SearchHit> {        val titles = Regex("(?is)<a([^>]*class=\"[^\"]*result__a[^\"]*\"[^>]*)>(.*?)</a>")
            .findAll(html).toList()
        val snippets = Regex("(?is)<a([^>]*class=\"[^\"]*result__snippet[^\"]*\"[^>]*)>(.*?)</a>")
            .findAll(html).map { toText(it.groupValues[2]) }.toList()

        return titles.mapIndexedNotNull { idx, m ->
            val url = hrefOf(m.groupValues[1])?.let { decodeDdgHref(it) } ?: return@mapIndexedNotNull null
            val title = toText(m.groupValues[2])
            if (title.isBlank() || url.isBlank()) return@mapIndexedNotNull null
            SearchHit(title, url, snippets.getOrElse(idx) { "" })
        }.distinctBy { it.url }.take(limit)
    }

    /** lite.duckduckgo.com 结果页（html 版被拦时的降级） */
    fun parseDdgLite(html: String, limit: Int = 5): List<SearchHit> {
        val links = Regex("(?is)<a([^>]*class=\"[^\"]*result-link[^\"]*\"[^>]*)>(.*?)</a>")
            .findAll(html).toList()
        val snippets = Regex("(?is)<td[^>]*class=\"[^\"]*result-snippet[^\"]*\"[^>]*>(.*?)</td>")
            .findAll(html).map { toText(it.groupValues[1]) }.toList()
        return links.mapIndexedNotNull { idx, m ->
            val url = hrefOf(m.groupValues[1])?.let { decodeDdgHref(it) } ?: return@mapIndexedNotNull null
            val title = toText(m.groupValues[2])
            if (title.isBlank() || url.isBlank()) return@mapIndexedNotNull null
            SearchHit(title, url, snippets.getOrElse(idx) { "" })
        }.distinctBy { it.url }.take(limit)
    }

    private fun hrefOf(attrs: String): String? =
        Regex("(?i)href=\"([^\"]*)\"").find(attrs)?.groupValues?.get(1)
            ?: Regex("(?i)href='([^']*)'").find(attrs)?.groupValues?.get(1)

    // ------------------------------------------------------------ Bing

    /**
     * cn.bing.com / www.bing.com 的结果页。
     *
     * 【为什么加它】DuckDuckGo 在用户所在的网络里连不上（本机实测直接"无法连接远程服务器"）。
     * 一个永远拿不到结果的搜索工具等于没有 —— 所以主用 Bing，DDG 只当兜底。
     *
     * 结构：`<li class="b_algo">…<a href="URL"><h2>标题</h2></a>…<p class="b_lineclamp…">摘要</p>`
     * 注意锚点在 h2 **外面**，写成 `<a><h2>` 才匹配得中（一开始按 `<h2><a>` 写，一条都抓不到）。
     */
    fun parseBing(html: String, limit: Int = 5): List<SearchHit> {
        val titles = Regex("(?is)<a[^>]*href=\"([^\"]+)\"[^>]*>\\s*<h2[^>]*>(.*?)</h2>")
            .findAll(html).toList()
        val snippets = Regex("(?is)<p[^>]*class=\"[^\"]*b_lineclamp[^\"]*\"[^>]*>(.*?)</p>")
            .findAll(html).map { toText(it.groupValues[1]) }.toList()

        return titles.mapIndexedNotNull { idx, m ->
            val url = m.groupValues[1].trim()
            val title = toText(m.groupValues[2])
            if (title.isBlank()) return@mapIndexedNotNull null
            if (!url.startsWith("http")) return@mapIndexedNotNull null
            SearchHit(title, url, snippets.getOrElse(idx) { "" })
        }.distinctBy { it.url }.take(limit)
    }

    private val NAMED = listOf(
        "&nbsp;" to " ", "&amp;" to "&", "&lt;" to "<", "&gt;" to ">",
        "&quot;" to "\"", "&apos;" to "'", "&#39;" to "'",
        "&mdash;" to "—", "&ndash;" to "–", "&hellip;" to "…",
        "&ldquo;" to "“", "&rdquo;" to "”", "&lsquo;" to "‘", "&rsquo;" to "’",
        "&middot;" to "·", "&copy;" to "©", "&times;" to "×",
        "&laquo;" to "«", "&raquo;" to "»", "&deg;" to "°", "&plusmn;" to "±"
    )
}
