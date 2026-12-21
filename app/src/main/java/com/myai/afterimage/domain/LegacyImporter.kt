/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import com.myai.afterimage.data.db.DailyRecordEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ImportResult(
    val records: List<DailyRecordEntity>,
    val source: String,
    val skipped: Int = 0
)

/**
 * 旧版备份导入器。
 *
 * 格式以旧工程 `ExportManager` / `BackupManager` 的代码为准（不是猜的）：
 *
 * ```
 * 理砚-backup-YYYY-MM-DD.zip
 * ├── backup.json          ← 权威数据：records[] 每条 30+ 字段
 * ├── daily/YYYY-MM-DD.md  ← 人类可读（backup.json 缺失时的兜底）
 * ├── photos/             ← 配图（P3 不迁，等图片能力一起做）
 * └── summary.csv / README.txt
 * ```
 *
 * 【只取用户亲手填的字段】手机使用时长、通知条数、步数这些旧版是自动采集的，
 * 新 App 没有对应权限，迁过来也没有意义；完整原始 JSON 仍原样存进 rawJson，
 * 将来要做"旧数据只读查看"时不用重新导入。
 */
object LegacyImporter {

    fun import(input: InputStream, fileName: String): ImportResult {
        return when {
            fileName.endsWith(".zip", true) -> importZip(input, fileName)
            fileName.endsWith(".json", true) -> {
                val text = input.bufferedReader(Charsets.UTF_8).readText()
                ImportResult(parseBackupJson(text), "json")
            }
            fileName.endsWith(".md", true) -> {
                val text = input.bufferedReader(Charsets.UTF_8).readText()
                ImportResult(parseSingleMarkdown(text, fileName), "md")
            }
            else -> ImportResult(emptyList(), "unsupported")
        }
    }

    // ---------------------------------------------------------------- zip

    private fun importZip(input: InputStream, fileName: String): ImportResult {
        var backupJson: String? = null
        val mdEntries = mutableListOf<Pair<String, String>>()

        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                when {
                    name.equals("backup.json", ignoreCase = true) ->
                        backupJson = zip.readBytes().toString(Charsets.UTF_8)

                    name.startsWith("daily/") && name.endsWith(".md", true) ->
                        mdEntries += name to zip.readBytes().toString(Charsets.UTF_8)
                }
                zip.closeEntry()
            }
        }

        backupJson?.let { json ->
            val records = parseBackupJson(json)
            if (records.isNotEmpty()) return ImportResult(records, "zip/backup.json")
        }
        // 没有 json（或解析不出）→ 用 md 兜底
        val fromMd = mdEntries.flatMap { (path, text) -> parseSingleMarkdown(text, path) }
        return ImportResult(fromMd, "zip/daily-md", skipped = if (backupJson == null) 0 else 1)
    }

    // ---------------------------------------------------------------- json

    /**
     * `backup.json` → 记录表。
     *
     * 逐条容错：任何一条字段异常都只影响它自己，不整体失败。
     * 导入这种事最怕"第 300 条有个 null 导致全量回滚"。
     */
    private fun parseBackupJson(text: String): List<DailyRecordEntity> {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return emptyList()
        val arr: JSONArray = root.optJSONArray("records") ?: return emptyList()
        val now = System.currentTimeMillis()
        val out = ArrayList<DailyRecordEntity>(arr.length())

        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val date = o.optString("date").trim()
            if (!isIsoDate(date)) continue

            out += DailyRecordEntity(
                date = date,
                mood = o.optIntOrNull("mood"),
                sleepHours = o.optDoubleOrNull("sleepHours"),
                energy = o.optIntOrNull("energy"),
                expense = o.optDoubleOrNull("expense"),
                expenseDetail = o.optString("expenseDetail").ifBlank { null },
                note = o.optString("quickNote").ifBlank {
                    o.optString("info").ifBlank { null }
                },
                weather = o.optString("weather").ifBlank { null },
                rawJson = o.toString(),
                importedAt = now
            )
        }
        return out
    }

    // ---------------------------------------------------------------- md

    /**
     * 单日 md。
     *
     * 只做"能拿到日期就收、正文进 note"这一档：
     * 旧 md 的字段是给人看的排版，不同版本格式有差异，硬解析字段反而容易导入错数字。
     */
    private fun parseSingleMarkdown(text: String, pathHint: String): List<DailyRecordEntity> {
        val date = extractDate(text, pathHint) ?: return emptyList()
        val body = text.lines()
            .filterNot { it.startsWith("---") || it.startsWith("#") && it.contains("理砚") }
            .joinToString("\n")
            .trim()
            .ifBlank { null }

        return listOf(
            DailyRecordEntity(
                date = date,
                note = body,
                rawJson = null,
                importedAt = System.currentTimeMillis()
            )
        )
    }

    private fun extractDate(text: String, pathHint: String): String? {
        // 优先文件名里的 yyyy-MM-dd（旧工程就是按日期命名）
        Regex("(\\d{4}-\\d{2}-\\d{2})").find(pathHint)?.let { return it.value }
        // 其次正文里第一次出现的日期
        Regex("(\\d{4}-\\d{2}-\\d{2})").find(text)?.let { return it.value }
        return null
    }

    private fun isIsoDate(s: String): Boolean =
        s.length == 10 && runCatching { java.time.LocalDate.parse(s) }.isSuccess

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key) else null
}
