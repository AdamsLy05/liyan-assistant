/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.tools

import com.myai.afterimage.data.PrefsStore
import org.json.JSONArray
import org.json.JSONObject

/**
 * 「让模型造一个自定义页面」（工具名 `ui_create_page`）的**全部实现**：
 * 结构校验 → 清洗行 → 落本地偏好 → 给模型看的文案。
 *
 * 规范依据：06 §2.2（单一职责）、§13.3（文件职责集中）。
 *
 * 【为什么在这里做校验而不是相信模型】只接受"标题 + 若干 label/value 行"这一种结构，
 * 行数上限 30 —— 声明式页面能被模型安全生成，正是因为它简单到没有可执行的部分。
 *
 * 【对外行为一字未改】错误文案、`id` 生成规则（`page_` + title 的 hash，负号换成 `n`）、
 * 写不进去时的"写入失败"分支都与拆分前逐字相同：写不进本地偏好就**不能**回"已新建页面"
 * —— 否则用户抽屉里找不到，模型还以为成功了。
 *
 * `prefs` 可空是刻意保留的：工具被关掉时（`prefs == null`）模型仍可能调到这个名字，
 * 那时必须回同一句"自定义页面未启用"，而不是抛异常或静默成功。
 */
class PageCreateTool(private val prefs: PrefsStore?) {

    fun create(argsJson: String): ToolOutcome {
        val store = prefs ?: return ToolOutcome(false, "不可用", "错误：自定义页面未启用")
        val o = runCatching { JSONObject(argsJson) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")
        val title = o.optString("title").trim()
        if (title.isBlank()) return ToolOutcome(false, "缺少标题", "错误：title 不能为空")
        val rows = o.optJSONArray("rows") ?: return ToolOutcome(false, "缺少内容", "错误：rows 不能为空")
        if (rows.length() == 0) return ToolOutcome(false, "缺少内容", "错误：rows 不能为空")
        if (rows.length() > 30) return ToolOutcome(false, "行数太多", "错误：rows 最多 30 行")

        val clean = JSONArray()
        for (i in 0 until rows.length()) {
            val r = rows.optJSONObject(i) ?: continue
            val label = r.optString("label").trim()
            if (label.isBlank()) continue
            clean.put(JSONObject().put("label", label).put("value", r.optString("value")))
        }
        val id = "page_" + title.hashCode().toString().replace("-", "n")
        val page = JSONObject().put("id", id).put("title", title).put("rows", clean)
        // 写不进去就不能回"已新建页面"：否则用户抽屉里找不到，模型还以为成功了
        if (!store.upsertCustomPage(page)) {
            return ToolOutcome(
                false,
                "写入失败",
                "错误：页面没有写进本地偏好（已有页面数据读不出来）。为避免覆盖你现有的页面，这次没有写入。"
            )
        }
        return ToolOutcome(
            true,
            "已新建页面「$title」",
            "成功：抽屉里新增了页面「$title」，共 ${clean.length()} 行。"
        )
    }
}
