/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.provider

import org.json.JSONArray
import org.json.JSONObject

data class ChatAttachment(
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val base64: String? = null,
    val textContent: String? = null
) {
    val isImage: Boolean get() = mimeType.startsWith("image/")

    fun toJson(): String = JSONObject()
        .put("name", name)
        .put("mimeType", mimeType)
        .put("sizeBytes", sizeBytes)
        .put("base64", base64 ?: "")
        .put("textContent", textContent ?: "")
        .toString()

    companion object {
        fun listToJson(items: List<ChatAttachment>): String =
            JSONArray().apply { items.forEach { put(JSONObject(it.toJson())) } }.toString()

        fun parseList(raw: String?): List<ChatAttachment> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(raw)
                (0 until array.length()).mapNotNull { index ->
                    val o = array.optJSONObject(index) ?: return@mapNotNull null
                    val mime = o.optString("mimeType")
                    if (mime.isBlank()) return@mapNotNull null
                    ChatAttachment(
                        name = o.optString("name", "附件"),
                        mimeType = mime,
                        sizeBytes = o.optLong("sizeBytes", 0),
                        base64 = o.optString("base64").takeIf { it.isNotBlank() },
                        textContent = o.optString("textContent").takeIf { it.isNotBlank() }
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}
