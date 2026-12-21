/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** 账单里的一笔支出 */
data class BillRow(
    val time: String,
    val date: LocalDate,
    val amount: Double,
    val merchant: String,
    val note: String
)

/**
 * 账单 CSV 解析（从旧版 BillParser 搬过来，做减法后的版本）。
 *
 * 【它解决什么问题】每个月手动把几十笔支出抄进记录是不可能的；
 * 支付宝/微信都能导出 CSV，把它们读成"某天花了多少"才是能坚持的做法。
 *
 * 【怎么认】不写死列号 —— 两家格式、甚至同家不同版本列顺序都不一样。
 * 先找表头行（含"交易时间"和"金额"），再按列名找需要的四列。
 *
 * 【只认支出】收入行跳过（记的是"花了多少"，不是流水账）。
 * 退款/转账也跳过 —— 它们不是同一种东西，混进来会让统计失真。
 */
object BillCsv {

    private val DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val DATE_ONLY = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun parse(text: String): List<BillRow> {
        val lines = text.lineSequence()
            .map { it.trim('\uFEFF', ' ', '\t') }
            .filter { it.isNotBlank() }
            .toList()
        if (lines.isEmpty()) return emptyList()

        // 表头：第一行同时含"交易时间"和"金额"的
        val headerIndex = lines.indexOfFirst {
            it.contains("交易时间") && it.contains("金额")
        }
        if (headerIndex < 0) return emptyList()

        val header = splitCsv(lines[headerIndex])
        val idxTime = header.indexOfFirst { it.contains("交易时间") }
        val idxAmount = header.indexOfFirst { it.contains("金额") }
        val idxParty = header.indexOfFirst {
            it.contains("交易对方") || it.contains("对方") || it.contains("商户")
        }
        val idxNote = header.indexOfFirst {
            it.contains("商品说明") || it.contains("商品") || it.contains("备注")
        }
        val idxFlow = header.indexOfFirst { it.contains("收/支") || it == "收/支" || it.contains("收支") }
        if (idxTime < 0 || idxAmount < 0) return emptyList()

        val out = mutableListOf<BillRow>()
        for (i in headerIndex + 1 until lines.size) {
            val cols = splitCsv(lines[i])
            if (cols.size <= maxOf(idxTime, idxAmount)) continue

            // 收/支列存在时只留支出；没有这一列就靠金额正负判断
            if (idxFlow >= 0 && cols.size > idxFlow) {
                val flow = cols[idxFlow]
                if (flow.contains("收入") || flow.contains("不计")) continue
                if (flow.isNotBlank() && !flow.contains("支出")) continue
            }

            val rawAmount = cols[idxAmount]
                .replace("¥", "").replace("￥", "").replace(",", "")
                .replace("\"", "").trim()
            val amount = rawAmount.toDoubleOrNull() ?: continue
            if (amount <= 0) continue

            val rawTime = cols[idxTime].trim()
            val date = parseDate(rawTime) ?: continue

            out += BillRow(
                time = rawTime,
                date = date,
                amount = amount,
                merchant = cols.getOrElse(idxParty) { "" }.trim(),
                note = cols.getOrElse(idxNote) { "" }.trim()
            )
        }
        return out
    }

    /**
     * 把明细按天合并成"这天一共花了多少、买了什么"。
     *
     * 明细只留前三笔的商家，免得把一整天的备注塞爆（金额是准的，说明是摘要）。
     */
    fun summarize(rows: List<BillRow>): List<BillDay> =
        rows.groupBy { it.date }
            .toSortedMap()
            .map { (date, list) ->
                BillDay(
                    date = date,
                    total = list.sumOf { it.amount },
                    count = list.size,
                    detail = list.take(3).joinToString("、") {
                        (it.merchant.ifBlank { it.note }).take(8)
                    } + if (list.size > 3) " 等 ${list.size} 笔" else ""
                )
            }

    private fun parseDate(raw: String): LocalDate? {
        val t = raw.trim()
        return runCatching { LocalDateTime.parse(t, DATE_TIME).toLocalDate() }.getOrNull()
            ?: runCatching { LocalDate.parse(t.take(10), DATE_ONLY) }.getOrNull()
            ?: runCatching { LocalDate.parse(t.replace('/', '-').take(10)) }.getOrNull()
    }

    /** 极简 CSV：支持双引号包裹与引号内逗号（账单里商家名带逗号很常见） */
    internal fun splitCsv(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"'); i++
                    } else inQuotes = !inQuotes
                }
                c == ',' && !inQuotes -> {
                    out += sb.toString().trim()
                    sb.clear()
                }
                else -> sb.append(c)
            }
            i++
        }
        out += sb.toString().trim()
        return out
    }
}

/** 一天的账单汇总 */
data class BillDay(
    val date: LocalDate,
    val total: Double,
    val count: Int,
    val detail: String
)
