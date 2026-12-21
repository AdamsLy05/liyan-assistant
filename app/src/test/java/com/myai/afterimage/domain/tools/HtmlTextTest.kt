/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 网页文本化与搜索结果的解析。
 *
 * 这两块是"给模型看网页"的唯一入口：转错了模型就看到导航栏和脚本；
 * 搜索结果拆错了，它会把一条都拿不到当成"网上没有这个信息"。
 */
class HtmlTextTest {

    @Test
    fun `去掉脚本样式并保留正文`() {
        val html = """
            <html><head><title>标题 · 站点</title>
            <style>body{color:red}</style>
            <script>var a = "<p>假的</p>";</script>
            </head>
            <body><h1>正文标题</h1><p>第一段</p><p>第二段 <b>加粗</b></p></body></html>
        """.trimIndent()
        val text = HtmlText.toText(html)

        assertFalse("脚本内容不该出现在正文里", text.contains("var a"))
        assertFalse(text.contains("color:red"))
        assertTrue(text.contains("正文标题"))
        assertTrue(text.contains("第一段"))
        assertTrue(text.contains("加粗"))
        assertEquals("标题 · 站点", HtmlText.title(html))
    }

    @Test
    fun `实体解码`() {
        assertEquals("a < b & c > d", HtmlText.decodeEntities("a &lt; b &amp; c &gt; d"))
        assertEquals("引号 ' 和 “中文”", HtmlText.decodeEntities("引号 &#39; 和 &ldquo;中文&rdquo;"))
        assertEquals("中", HtmlText.decodeEntities("&#x4E2D;"))
        assertEquals("…", HtmlText.decodeEntities("&hellip;"))
    }

    @Test
    fun `DuckDuckGo 跳转链接还原`() {
        val href = "//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com%2Fa%3Fb%3D1&rut=abc"
        assertEquals("https://example.com/a?b=1", HtmlText.decodeDdgHref(href))
        assertEquals("https://plain.example/x", HtmlText.decodeDdgHref("https://plain.example/x"))
    }

    @Test
    fun `解析 html 搜索结果`() {
        val html = """
            <div class="result results_links">
              <h2 class="result__title">
                <a rel="nofollow" class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fa.example%2F1&rut=x">第一条 <b>结果</b></a>
              </h2>
              <a class="result__snippet" href="#">第一条的摘要 &amp; 说明</a>
            </div>
            <div class="result results_links">
              <h2 class="result__title">
                <a rel="nofollow" class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fb.example%2F2&rut=y">第二条</a>
              </h2>
              <a class="result__snippet" href="#">第二条摘要</a>
            </div>
        """.trimIndent()
        val hits = HtmlText.parseDdg(html, limit = 5)

        assertEquals(2, hits.size)
        assertEquals("https://a.example/1", hits[0].url)
        assertEquals("第一条 结果", hits[0].title)
        assertTrue(hits[0].snippet.contains("摘要 & 说明"))
        assertEquals("https://b.example/2", hits[1].url)
    }

    @Test
    fun `解析 lite 搜索结果并按上限截断`() {
        val html = (1..4).joinToString("") { i ->
            """<a rel="nofollow" href="https://c.example/$i" class="result-link">条目$i</a>
               <td class="result-snippet">摘要$i</td>"""
        }
        val hits = HtmlText.parseDdgLite(html, limit = 3)
        assertEquals(3, hits.size)
        assertEquals("条目1", hits[0].title)
        assertEquals("摘要2", hits[1].snippet)
    }

    @Test
    fun `解析 Bing 结果`() {
        // 结构照真页抄：锚点在 h2 外面，摘要单独在 p.b_lineclamp 里
        val html = """
            <ol id="b_results">
            <li class="b_algo" data-id iid=SERP.5247>
              <a href="https://developer.android.google.cn/" h="ID=SERP"><h2><strong>Android</strong> 开发者</h2></a>
              <div class="b_caption"><p class="b_lineclamp3" data-rslinkclamp-iid="">摘要一</p></div>
            </li>
            <li class="b_algo">
              <a href="https://example.com/b"><h2>第二条结果</h2></a>
              <div class="b_caption"><p class="b_lineclamp2">摘要二</p></div>
            </li>
            <li class="b_algo">
              <a href="javascript:void(0)"><h2>广告位</h2></a>
            </li>
            </ol>
        """.trimIndent()
        val hits = HtmlText.parseBing(html, limit = 5)

        assertEquals(2, hits.size)
        assertEquals("https://developer.android.google.cn/", hits[0].url)
        assertEquals("Android 开发者", hits[0].title)
        assertEquals("摘要一", hits[0].snippet)
        assertEquals("第二条结果", hits[1].title)
        assertEquals("摘要二", hits[1].snippet)
    }

    @Test
    fun `没有结果时返回空表而不是抛异常`() {
        assertTrue(HtmlText.parseDdg("<html><body>no results</body></html>").isEmpty())
        assertTrue(HtmlText.parseDdg("").isEmpty())
    }
}
