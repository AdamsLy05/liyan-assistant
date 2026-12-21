/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.domain.ChartData
import com.myai.afterimage.domain.DayPoint
import com.myai.afterimage.domain.Series
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.WindowClass
import com.myai.afterimage.ui.theme.columnsFor
import com.myai.afterimage.ui.theme.rememberWindowClass
import com.myai.afterimage.viewmodel.ChartViewModel

/**
 * 图表页（从旧版搬过来的核心三张图）。
 *
 * 支出用柱、睡眠与心情用折线；都是近 30 天，点某一天看那天的数字。
 * 旧版还有缩放、对比区间、命中高亮，这里先给"能看懂趋势"这一层 ——
 * 图表最怕的是花了 900 行做出来没人看，先把最常用的三张做对。
 *
 * 【数据从哪来】取数（`recent(400)`）、四条序列、选中日的记录都在
 * [ChartViewModel] 里；这里只订阅状态、转发 tab 与点选。原来的 `AppGraph.records` 直连已删除。
 */
@Composable
fun ChartScreen(onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current

    val vm: ChartViewModel = viewModel(
        factory = viewModelFactory {
            initializer { ChartViewModel(AppGraph.records) }
        }
    )
    val uiState by vm.uiState.collectAsStateWithLifecycle()

    // 进页面取一次数：时机与窗口（400 天）都和改前的 LaunchedEffect 一致
    LaunchedEffect(Unit) { vm.refresh() }

    // 四条序列的算法没动（仍是 ChartData 的纯函数），只是从 remember 搬进了 ViewModel
    val expense = uiState.expense
    val sleep = uiState.sleep
    val mood = uiState.mood
    val phone = uiState.phone

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏收口到 AppTopBarSolid：行内 16×10、按钮后 12dp 与原手写 Row 一致；
            // 7 天 / 30 天切换原样搬进 actions 插槽（48dp 触控 + Tab 角色都不变）
            AppTopBarSolid(
                title = stringResource(R.string.drawer_chart),
                onBack = onBack,
                actions = {
                    listOf(
                        7 to stringResource(R.string.chart_days_7),
                        30 to stringResource(R.string.chart_days_30)
                    ).forEach { (d, label) ->
                        val active = uiState.days == d
                        Box(
                            Modifier.padding(start = 6.dp)
                                // 07 §4.1：切换是高频操作，触控高度按下限撑开
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(if (active) colors.brand else colors.surface)
                                // 07 §5.1/§5.2：暴露 Tab 角色与"已选中"状态，不只靠底色深浅
                                .selectable(selected = active, role = Role.Tab, onClick = { vm.onDaysChange(d) })
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                color = if (active) colors.bg else colors.textTertiary,
                                fontSize = LiyanType.caption.fontSize
                            )
                        }
                    }
                }
            )

            // 图表区限宽 880dp（图表要横向空间，但不该无限拉宽）；手机 <600dp 走原样透传，布局不变
            Column(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.wide)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
            ) {
                if (!expense.hasData && !sleep.hasData && !mood.hasData) {
                    Spacer(Modifier.height(80.dp))
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.chart_empty_title), color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.chart_empty_hint),
                            color = colors.textTertiary, fontSize = LiyanType.label.fontSize
                        )
                    }
                    return@Column
                }

                // 图表按窗口档位分行：Compact 1 列（原来的竖排）、Medium/Expanded 2 列。
                // 每张卡内部的绘制与点选代码一字未改，这里只决定"一行放几张"。
                val windowClass = rememberWindowClass()
                val chartColumns = columnsFor(windowClass, compact = 1, medium = 2, expanded = 2)
                val chartHeight = if (windowClass == WindowClass.Compact) 110.dp else 150.dp
                // 手机采集是可选数据：没有就不占格子（与改前的 if 一致）
                val cardCount = if (phone.hasData) 4 else 3

                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    (0 until cardCount).chunked(chartColumns).forEach { rowCards ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowCards.forEach { index ->
                                Box(Modifier.weight(1f)) {
                                    when (index) {
                                        0 -> ChartCard(
                                            title = stringResource(R.string.chart_expense),
                                            series = expense,
                                            summary = expense.avg?.let {
                                                stringResource(R.string.chart_expense_summary, money(it), money(expense.max))
                                            } ?: stringResource(R.string.chart_no_expense),
                                            bar = true,
                                            chartHeight = chartHeight
                                        ) { vm.onPick(it) }

                                        1 -> ChartCard(
                                            title = stringResource(R.string.chart_sleep),
                                            series = sleep,
                                            summary = sleep.avg?.let {
                                                stringResource(R.string.chart_sleep_summary, oneDecimal(it))
                                            } ?: stringResource(R.string.chart_no_sleep),
                                            bar = false,
                                            chartHeight = chartHeight
                                        ) { vm.onPick(it) }

                                        2 -> ChartCard(
                                            title = stringResource(R.string.chart_mood),
                                            series = mood,
                                            summary = mood.avg?.let {
                                                stringResource(R.string.chart_mood_summary, oneDecimal(it))
                                            } ?: stringResource(R.string.chart_no_mood),
                                            bar = false,
                                            fixedMax = 10.0,
                                            chartHeight = chartHeight
                                        ) { vm.onPick(it) }

                                        else -> ChartCard(
                                            title = stringResource(R.string.chart_phone),
                                            series = phone,
                                            summary = phone.avg?.let {
                                                stringResource(R.string.chart_phone_summary, oneDecimal(it))
                                            } ?: "",
                                            bar = true,
                                            chartHeight = chartHeight
                                        ) { vm.onPick(it) }
                                    }
                                }
                            }
                        }
                    }
                }

                // 点某一天：把那天记了什么摊开（选中日与那天的记录都在 uiState 里）
                uiState.pickedDate?.let { date ->
                    val row = uiState.pickedRow
                    if (row != null) {
                        Spacer(Modifier.height(16.dp))
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.md))
                                .background(colors.surface)
                                .padding(14.dp)
                        ) {
                            Column {
                                Text(date.toString(), color = colors.brandDim, fontSize = LiyanType.caption.fontSize)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    buildList {
                                        row.mood?.let { add(context.getString(R.string.chart_pick_mood, it.toString())) }
                                        row.sleepHours?.let {
                                            add(context.getString(R.string.chart_pick_sleep, oneDecimal(it)))
                                        }
                                        row.expense?.let {
                                            add(context.getString(R.string.chart_pick_expense, money(it)))
                                        }
                                        row.phoneHours?.let {
                                            add(context.getString(R.string.chart_pick_phone, oneDecimal(it)))
                                        }
                                    }.joinToString(" · ")
                                        .ifBlank { context.getString(R.string.chart_pick_empty) },
                                    color = colors.textSecondary, fontSize = LiyanType.label.fontSize
                                )
                                (row.note ?: row.quickNote)?.takeIf { it.isNotBlank() }?.let {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        stringResource(R.string.chart_note_quote, it.take(60)),
                                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(40.dp))
            }
        }
    }
}

/** 图表高度上限：卡片变宽时高度最多到这里，再宽也不继续拉长（避免大屏上"图变一张空白页"） */
private val ChartHeightMax = 160.dp

@Composable
private fun ChartCard(
    title: String,
    series: Series,
    summary: String,
    bar: Boolean,
    fixedMax: Double? = null,
    chartHeight: Dp = 110.dp,
    onPick: (DayPoint?) -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current
    var widthPx by remember { mutableStateOf(0f) }

    // 07 §5.3：自绘图不能只靠颜色和高度传达结论 —— 用现有 summary + 已有序列拼一句趋势摘要
    val chartDescription = remember(title, summary, series, context) {
        val peak = series.points
            .filter { it.value != null }
            .maxByOrNull { it.value ?: Double.NEGATIVE_INFINITY }
        val peakText = peak?.let { p ->
            p.value?.let { v ->
                context.getString(
                    R.string.chart_peak_desc,
                    oneDecimal(v),
                    series.unit,
                    p.date.monthValue,
                    p.date.dayOfMonth
                )
            }
        }
        listOfNotNull(
            context.getString(R.string.chart_trend_desc, title, series.points.size),
            summary.takeIf { it.isNotBlank() },
            peakText
        ).joinToString("；")
    }

    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(0.6.dp, colors.outlineSubtle.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
            Spacer(Modifier.weight(1f))
            Text(summary, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        }
        Spacer(Modifier.height(10.dp))

        // 高度跟着窗口档位走（窄卡 110dp / 宽卡 150dp），并被 ChartHeightMax 封顶；
        // 不再是"卡片多宽图就多高"的等比拉长
        val drawingHeight = chartHeight.coerceAtMost(ChartHeightMax)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(drawingHeight)
                .semantics { contentDescription = chartDescription }
                .pointerInput(series) {
                    detectTapGestures { offset ->
                        widthPx = size.width.toFloat()
                        onPick(ChartData.dayAt(series, offset.x, size.width.toFloat()))
                    }
                }
        ) {
            widthPx = size.width
            val w = size.width
            val h = size.height
            val maxValue = (fixedMax ?: series.max).takeIf { it > 0.0 } ?: 1.0
            val n = series.points.size
            if (n == 0) return@Canvas
            val slot = w / n
            val padding = 2.dp.toPx()

            if (bar) {
                series.points.forEachIndexed { i, p ->
                    val v = p.value
                    val x = i * slot + padding
                    val bw = (slot - padding * 2).coerceAtLeast(1f)
                    if (v == null || v <= 0.0) {
                        // 没数据：一条很矮的底座，让人知道这天是空的，而不是画错了
                        drawRect(
                            color = colors.outlineSubtle.copy(alpha = 0.35f),
                            topLeft = Offset(x, h - 2f),
                            size = androidx.compose.ui.geometry.Size(bw, 2f)
                        )
                    } else {
                        val bh = (v / maxValue * (h - 6f)).toFloat().coerceAtLeast(2f)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(colors.brand, colors.brandDim.copy(alpha = 0.55f))
                            ),
                            topLeft = Offset(x, h - bh),
                            size = androidx.compose.ui.geometry.Size(bw, bh),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f, 3f)
                        )
                    }
                }
            } else {
                // 折线：只连"相邻两天都有值"的段，缺数据不硬连
                val path = Path()
                var started = false
                series.points.forEachIndexed { i, p ->
                    val v = p.value
                    if (v == null) {
                        started = false
                    } else {
                        val cx = i * slot + slot / 2
                        val cy = h - (v / maxValue * (h - 6f)).toFloat() - 3f
                        if (!started) {
                            path.moveTo(cx, cy)
                            started = true
                        } else {
                            path.lineTo(cx, cy)
                        }
                        drawCircle(color = colors.brand, radius = 2.2f, center = Offset(cx, cy))
                    }
                }
                drawPath(
                    path = path,
                    color = colors.brandDim,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                series.points.firstOrNull()?.date?.let { "${it.monthValue}/${it.dayOfMonth}" } ?: "",
                color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
            )
            Text(stringResource(R.string.chart_today), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        }
    }
}

private fun money(v: Double): String =
    if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

private fun oneDecimal(v: Double): String = String.format(java.util.Locale.US, "%.1f", v)
