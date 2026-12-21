/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain.tools

import com.myai.afterimage.data.RecordRepository
import com.myai.afterimage.domain.Stats
import com.myai.afterimage.provider.RiskLevel
import com.myai.afterimage.provider.ToolCall
import com.myai.afterimage.provider.ToolSpec
import com.myai.afterimage.domain.studio.StudioTools
import org.json.JSONObject
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 一次工具执行的结果：给人看的一句话 + 回灌给模型的事实 */
data class ToolOutcome(
    val ok: Boolean,
    val summary: String,
    val modelText: String,
    /** 写操作的可撤销信息（date），非写操作为 null */
    val undoDate: String? = null
)

/**
 * 内置工具表。
 *
 * 【工具是分组挂载的】记录/倒数日/题库这一组是"理砚自己的数据"，
 * 文件、联网、Linux 是"这台手机的能力"，各自作为子执行器传进来（可以为 null）。
 * 这样设置里关掉某块能力时，模型看到的是**真的少了一个工具**，而不是调了之后被拒 ——
 * 后者会让它反复重试同一个动作。
 *
 * 【本类只做两件事：注册表 + 分发】（06 §2.2 单一职责、§13.3 文件职责集中）
 *  - 注册表：[specs] 决定"这一轮模型能看见哪些工具"（按传入的依赖决定是否挂载）；
 *  - 分发：[execute] 先把调用交给子执行器（文件/Shell/联网），剩下的按名字路由。
 * 具体实现按"一件事一个文件"放在旁边：
 *  - `liyan_add_record` → [DateWriteTool]（参数校验 / 合并计算 / 落库 / 撤销快照）；
 *  - `ui_create_page`   → [PageCreateTool]（结构校验 / 清洗行 / 落本地偏好）；
 *  - 统计、列表、倒数日、题库：只读、无状态，留在这里的对应小函数里。
 * 拆出去的两个类**不回抛、不改签名**，所以 [execute] 的调用方式和返回值与拆分前完全一致。
 *
 * 所有参数都当作不可信输入重新校验：日期必须是合法 ISO、金额范围 0~100000、
 * mood 1~10、sleep 0~24。模型给错就返回错误说明，不让脏数据进库。
 */
class ToolRegistry(
    private val records: RecordRepository,
    private val files: FileTools? = null,
    private val prefs: com.myai.afterimage.data.PrefsStore? = null,
    private val countdowns: com.myai.afterimage.data.CountdownRepository? = null,
    private val shell: ShellTools? = null,
    private val web: WebTools? = null,
    private val studio: StudioTools? = null
) {

    /** 写某一天：校验、合并、文案、撤销快照都在里面（原 `addRecord` 整体搬走） */
    private val dateWrite = DateWriteTool(records)

    /** 造自定义页面：校验与落偏好都在里面（原 `createPage` 整体搬走） */
    private val pageCreate = PageCreateTool(prefs)

    suspend fun specs(): List<ToolSpec> =
        listOf(STATS, ADD, LIST) +
            (files?.specs ?: emptyList()) +
            (if (prefs != null) listOf(CREATE_PAGE) else emptyList()) +
            (if (countdowns != null) listOf(COUNTDOWN_ADD, COUNTDOWN_LIST) else emptyList()) +
            (shell?.specs ?: emptyList()) +
            (web?.specs ?: emptyList()) +
            (studio?.specs() ?: emptyList())

    /**
     * 执行一次工具调用。
     *
     * [onLine] 只被会产流的执行器用（目前是 shell_exec）：命令每一行输出都实时回抛，
     * 界面据此把任务卡那一步的尾巴滚起来。
     */
    suspend fun execute(call: ToolCall, onLine: (String) -> Unit = {}): ToolOutcome {
        files?.execute(call)?.let { return it }
        shell?.execute(call, onLine)?.let { return it }
        web?.execute(call)?.let { return it }
        studio?.execute(call)?.let { return it }
        return when (call.name) {
            "liyan_stats" -> stats(call.argumentsJson)
            "liyan_add_record" -> dateWrite.addRecord(call.argumentsJson)
            "liyan_list_records" -> listRecords(call.argumentsJson)
            "ui_create_page" -> pageCreate.create(call.argumentsJson)
            "liyan_countdown_add" -> addCountdown(call.argumentsJson)
            "liyan_countdown_list" -> listCountdowns()
            else -> ToolOutcome(false, "未知工具 ${call.name}", "错误：没有名为 ${call.name} 的工具")
        }
    }

    /** 确认框专用：计算路径、操作类别与影响条目数，不执行任何写入。 */
    suspend fun requestDetail(call: ToolCall): String? = withContext(Dispatchers.IO) {
        files?.requestDetail(call.name, call.argumentsJson)
    }

    // ---------------------------------------------------------------- stats

    private suspend fun stats(argsJson: String): ToolOutcome {
        val range = runCatching { JSONObject(argsJson).optString("range", "week") }.getOrDefault("week")
        val today = LocalDate.now()
        val from = when (range) {
            "week" -> today.minusDays(6)
            "month" -> today.withDayOfMonth(1)
            else -> today.minusYears(20)
        }
        val rows = records.between(from, today)
        val s = Stats.summarize(rows, today)

        if (rows.isEmpty()) {
            return ToolOutcome(
                true,
                "这段时间还没有记录",
                "查询范围 $from ~ $today：没有任何记录，不要编造数字。"
            )
        }

        val text = buildString {
            append("范围 $from ~ $today（共 ${s.days} 天有记录）：")
            append("支出合计 ${s.weekExpense} 元；")
            append("平均心情 ${s.avgMood ?: "无数据"}；平均睡眠 ${s.avgSleep ?: "无数据"} 小时；")
            append("连续记录 ${s.currentStreak} 天。")
            if (s.topExpenseDays.isNotEmpty()) {
                append("支出最高的几天：")
                append(s.topExpenseDays.joinToString("、") { "${it.first}（${it.second} 元）" })
                append("。")
            }
        }
        return ToolOutcome(true, "查了 ${s.days} 天记录", text)
    }

    // ---------------------------------------------------------------- list

    private suspend fun listRecords(argsJson: String): ToolOutcome {
        val limit = runCatching { JSONObject(argsJson).optInt("limit", 7) }.getOrDefault(7)
            .coerceIn(1, 30)
        val rows = records.recent(limit)
        if (rows.isEmpty()) {
            return ToolOutcome(true, "还没有任何记录", "没有任何记录，不要编造。")
        }
        val text = rows.joinToString("\n") { r ->
            val parts = buildList {
                r.mood?.let { add("心情$it") }
                r.sleepHours?.let { add("睡眠${it}h") }
                r.expense?.let { add("支出$it 元") }
                r.note?.takeIf { it.isNotBlank() }?.let { add("「${it.take(30)}」") }
            }
            "${r.date}：${parts.joinToString("，").ifBlank { "（无内容）" }}"
        }
        return ToolOutcome(true, "列了 ${rows.size} 天", "最近 ${rows.size} 天：\n$text")
    }

    // ---------------------------------------------------------------- 倒数日 / 题库

    private suspend fun addCountdown(argsJson: String): ToolOutcome {
        val repo = countdowns ?: return ToolOutcome(false, "不可用", "错误：倒数日未启用")
        val o = runCatching { JSONObject(argsJson) }.getOrNull()
            ?: return ToolOutcome(false, "参数错误", "错误：参数必须是 JSON 对象")
        val title = o.optString("title").trim()
        if (title.isBlank()) return ToolOutcome(false, "缺少名称", "错误：title 不能为空")
        val date = o.optString("date").ifBlank { "" }
        if (runCatching { LocalDate.parse(date) }.isFailure) {
            return ToolOutcome(false, "日期格式不对", "错误：date 必须是 yyyy-MM-dd")
        }
        val yearly = o.optBoolean("yearly", false)
        repo.add(title, date, yearly, o.optString("note").ifBlank { null })
        val view = repo.resolve(
            com.myai.afterimage.data.db.CountdownEntity(title = title, date = date, yearly = if (yearly) 1 else 0)
        )
        return ToolOutcome(
            true, "已添加「$title」",
            "成功：已添加倒数日「$title」，目标 $date，还有 ${view.daysLeft} 天。"
        )
    }

    private suspend fun listCountdowns(): ToolOutcome {
        val repo = countdowns ?: return ToolOutcome(false, "不可用", "错误：倒数日未启用")
        val all = repo.all()
        if (all.isEmpty()) return ToolOutcome(true, "没有倒数日", "没有设置任何倒数日。")
        val text = all.joinToString("\n") { c ->
            val v = repo.resolve(c)
            "${c.title}：${v.target}（${v.daysLeft} 天）"
        }
        return ToolOutcome(true, "列了 ${all.size} 个倒计日", "倒数日列表：\n$text")
    }

    // ---------------------------------------------------------------- undo

    /**
     * 撤销最近一次写记录。
     *
     * 语义（与拆分前一致）：恢复成"写入之前那一天的样子"，不是"减掉这次金额" ——
     * 后者在连续写入时会算错，前者永远对。快照现在住在 [DateWriteTool] 里，
     * 因为只有它会写；注册表只负责把它转出去（`ChatViewModel` 的调用点不用改）。
     */
    suspend fun undoLastWrite(): String? = dateWrite.undoLastWrite()

    // ---------------------------------------------------------------- schema

    private companion object {

        val STATS = ToolSpec(
            name = "liyan_stats",
            description = "查询用户某段时间的记录统计：支出合计、平均心情、平均睡眠、连续天数。用户问“这周花了多少”“最近睡得怎么样”时用。",
            parametersJson = """
                {"type":"object","properties":{
                  "range":{"type":"string","enum":["week","month","all"],"description":"week=最近7天，month=本月，all=全部"}
                },"required":["range"]}
            """.trimIndent(),
            risk = RiskLevel.READ
        )

        val ADD = ToolSpec(
            name = "liyan_add_record",
            description = "往某一天写入记录（支出/心情/睡眠/速记）。用户说“帮我记一笔 38 元咖啡”时用。同一天重复调用会累加支出。",
            parametersJson = """
                {"type":"object","properties":{
                  "date":{"type":"string","description":"yyyy-MM-dd，不填为今天"},
                  "expense":{"type":"number","description":"本次支出金额，单位元"},
                  "expense_detail":{"type":"string","description":"花在什么上"},
                  "mood":{"type":"integer","description":"心情 1-10"},
                  "sleep_hours":{"type":"number","description":"睡眠小时数"},
                  "note":{"type":"string","description":"一句话速记"}
                }}
            """.trimIndent(),
            risk = RiskLevel.WRITE
        )

        val COUNTDOWN_ADD = ToolSpec(
            name = "liyan_countdown_add",
            description = "添加一个倒数日（生日/考试/发薪日等）。",
            parametersJson = """{"type":"object","properties":{"title":{"type":"string"},"date":{"type":"string","description":"yyyy-MM-dd"},"yearly":{"type":"boolean"},"note":{"type":"string"}},"required":["title","date"]}""",
            risk = RiskLevel.WRITE
        )

        val COUNTDOWN_LIST = ToolSpec(
            name = "liyan_countdown_list",
            description = "列出所有倒数日与剩余天数。",
            parametersJson = """{"type":"object","properties":{}}""",
            risk = RiskLevel.READ
        )

        val CREATE_PAGE = ToolSpec(
            name = "ui_create_page",
            description = "在抽屉里新建一个自定义页面，用「标题 + 若干 标签/值 行」展示内容。用户说“给我做个页面看…”时用。",
            parametersJson = """{"type":"object","properties":{"title":{"type":"string"},"rows":{"type":"array","items":{"type":"object","properties":{"label":{"type":"string"},"value":{"type":"string"}},"required":["label","value"]}}},"required":["title","rows"]}""",
            risk = RiskLevel.WRITE
        )

        val LIST = ToolSpec(
            name = "liyan_list_records",
            description = "列出最近的每日记录，用于“我昨天记了什么”“最近几天怎么样”这类问题。",
            parametersJson = """
                {"type":"object","properties":{"limit":{"type":"integer","description":"最多几条，默认 7"}}}
            """.trimIndent(),
            risk = RiskLevel.READ
        )
    }
}
