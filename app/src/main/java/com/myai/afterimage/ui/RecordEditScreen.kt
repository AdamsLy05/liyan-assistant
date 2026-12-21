/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.DailyRecordEntity
import com.myai.afterimage.ui.components.AppBackButton
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.components.InkSeal
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.Easings
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.WindowClass
import com.myai.afterimage.ui.theme.rememberWindowClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/**
 * 写/改一天的记录（从旧版理砚搬过来的完整表单）。
 *
 * 分组照旧版：睡眠状态 / 行为流水 / 资源环境 / 情绪反思。
 * 常用四项（心情、睡眠、支出、速记）直接摊开，其余收在「更多」里 ——
 * 旧版 21 题一次铺开，填一次要滑三屏，实际用起来只会填前两题。
 *
 * 合并语义照旧版：**只覆盖这次填了的字段**；支出是累加，不是替换。
 */
@Composable
fun RecordEditScreen(onBack: () -> Unit, initialDate: LocalDate = LocalDate.now()) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    // LocalDate 本身不是 Saveable 类型；存 epochDay，既保持日期语义，也避免字符串解析分支。
    var dateEpoch by rememberSaveable(initialDate) { mutableLongStateOf(initialDate.toEpochDay()) }
    val date = remember(dateEpoch) { LocalDate.ofEpochDay(dateEpoch) }

    // 常用
    var mood by rememberSaveable { mutableStateOf<Int?>(null) }
    var sleepHours by rememberSaveable { mutableStateOf<Double?>(null) }
    var expenseText by rememberSaveable { mutableStateOf("") }
    var expenseDetail by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }

    // 更多
    var sleepQuality by rememberSaveable { mutableStateOf<Int?>(null) }
    var energy by rememberSaveable { mutableStateOf<Int?>(null) }
    var stepsText by rememberSaveable { mutableStateOf("") }
    var phoneHoursText by rememberSaveable { mutableStateOf("") }
    var weather by rememberSaveable { mutableStateOf<String?>(null) }
    var doneText by rememberSaveable { mutableStateOf("") }
    var delayText by rememberSaveable { mutableStateOf("") }
    var dietText by rememberSaveable { mutableStateOf("") }
    var sportText by rememberSaveable { mutableStateOf("") }
    var redoText by rememberSaveable { mutableStateOf("") }
    var moreOpen by rememberSaveable { mutableStateOf(false) }

    var loaded by rememberSaveable { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var hadContent by rememberSaveable { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    // 进程重建时 Saveable 草稿会先恢复；记住"这个日期已经载入过"可避免 Load 再用库值覆盖草稿。
    var lastLoadedEpoch by rememberSaveable { mutableLongStateOf(Long.MIN_VALUE) }

    LaunchedEffect(dateEpoch) {
        if (lastLoadedEpoch == dateEpoch) return@LaunchedEffect
        loaded = false
        val row = withContext(Dispatchers.IO) {
            runCatching { AppGraph.records.byDate(date.toString()) }.getOrNull()
        }
        mood = row?.mood
        sleepHours = row?.sleepHours
        sleepQuality = row?.sleepQuality
        energy = row?.energy
        stepsText = row?.steps?.toString().orEmpty()
        phoneHoursText = row?.phoneHours?.let { trimNum(it) } ?: ""
        weather = row?.weather
        doneText = row?.done.orEmpty()
        delayText = row?.delay.orEmpty()
        dietText = row?.diet.orEmpty()
        sportText = row?.sport.orEmpty()
        redoText = row?.redo.orEmpty()
        note = row?.note.orEmpty()
        expenseText = ""
        expenseDetail = ""
        hadContent = row != null && row.hasContent()
        lastLoadedEpoch = dateEpoch
        loaded = true
    }

    fun save() {
        val addExpense = expenseText.trim().toDoubleOrNull()
        /**
         * 【5.0.0】合并规则统一到 [RecordMerge]：
         * 以前这里和 ToolRegistry.date_write 各写一套"只覆盖填了的字段 + 支出累加 + 明细用；拼"，
         * 两处已经出现细节差异。现在两边都只构造 [RecordPatch]，规则只有一份（06 §2.5 / §14.4）。
         */
        val patch = com.myai.afterimage.domain.RecordPatch(
            mood = mood,
            sleepHours = sleepHours,
            sleepQuality = sleepQuality,
            energy = energy,
            expenseToAdd = addExpense,
            expenseDetailSegment = expenseDetail.trim().ifBlank { null },
            steps = stepsText.toIntOrNull(),
            phoneHours = phoneHoursText.toDoubleOrNull(),
            weather = weather,
            done = doneText,
            delay = delayText,
            diet = dietText,
            sport = sportText,
            redo = redoText,
            note = note,
            status = DailyRecordEntity.STATUS_DONE
        )
        if (patch.isEmpty) {
            toast = context.getString(R.string.record_edit_empty_warning)
            return
        }
        scope.launch {
            // 读写都下沉到 IO，并且**看结果**：以前 upsert 失败也提示"已保存"并自动返回，
            // 用户以为存住了，实际什么都没写进去（06 §12.1 错误必须在合适层级处理）。
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val existing = AppGraph.records.byDate(date.toString())
                    val merged = com.myai.afterimage.domain.RecordMerge.merge(
                        existing = existing,
                        date = date.toString(),
                        patch = patch,
                        now = System.currentTimeMillis()
                    )
                    AppGraph.records.upsert(merged)
                }
            }
            if (result.isSuccess) {
                saved = true
                toast = context.getString(R.string.record_edit_saved, date.toString())
            } else {
                saved = false
                val why = result.exceptionOrNull()?.javaClass?.simpleName
                    ?: context.getString(R.string.record_edit_unknown_error)
                toast = context.getString(R.string.record_edit_save_failed, why)
            }
        }
    }
    LaunchedEffect(saved) {
        if (saved) {
            kotlinx.coroutines.delay(450)
            onBack()
        }
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        // imePadding：横屏 / 小高度 + 键盘弹起时，把内容视口抬到键盘之上，
        // 而不是让保存按钮被输入法挡住（审计 G7）
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppBackButton(onBack = onBack)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        if (hadContent) stringResource(R.string.record_edit_title_edit)
                        else stringResource(R.string.record_edit_title_write),
                        color = colors.textPrimary, fontSize = LiyanType.title.fontSize, fontWeight = FontWeight.Medium
                    )
                    Text(date.toString(), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                }
            }

            val windowClass = rememberWindowClass()
            // Medium 及以上才分两栏：Compact（手机竖屏）保持原来的单列纵向填写，行为不变
            val twoColumn = windowClass != WindowClass.Compact

            // 字段区抽成一个片段：单栏与两栏渲染同一份代码，避免同一套表单抄两遍后两栏版本先坏
            val fields: @Composable ColumnScope.() -> Unit = {
                DatePickerRow(date) { newDate ->
                    if (!newDate.isAfter(LocalDate.now())) dateEpoch = newDate.toEpochDay()
                }

                Spacer(Modifier.height(16.dp))
                SectionLabel(stringResource(R.string.record_edit_mood))
                Spacer(Modifier.height(8.dp))
                ScaleRow(value = mood, onPick = { mood = it })

                Spacer(Modifier.height(16.dp))
                SectionLabel(stringResource(R.string.record_edit_sleep))
                Spacer(Modifier.height(8.dp))
                StepperRow(
                    text = sleepHours?.let { formatHours(context, it) }
                        ?: stringResource(R.string.record_edit_sleep_unset),
                    onMinus = {
                        sleepHours = ((sleepHours ?: 0.0) - 0.5).coerceAtLeast(0.0).takeIf { it > 0 }
                    },
                    onPlus = { sleepHours = ((sleepHours ?: 0.0) + 0.5).coerceAtMost(24.0) }
                )

                Spacer(Modifier.height(16.dp))
                SectionLabel(stringResource(R.string.record_edit_money))
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniField(
                        value = expenseText,
                        onChange = { s -> expenseText = s.filter { it.isDigit() || it == '.' }.take(8) },
                        hint = stringResource(R.string.record_edit_amount_hint),
                        numeric = true, modifier = Modifier.weight(1f)
                    )
                    MiniField(
                        value = expenseDetail,
                        onChange = { expenseDetail = it.take(20) },
                        hint = stringResource(R.string.record_edit_amount_on_hint),
                        numeric = false, modifier = Modifier.weight(1.4f)
                    )
                }
                if (expenseText.isNotBlank() && expenseText.toDoubleOrNull() == null) {
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.record_edit_amount_invalid), color = colors.danger, fontSize = LiyanType.caption.fontSize)
                }

                Spacer(Modifier.height(16.dp))
                SectionLabel(stringResource(R.string.record_edit_note))
                Spacer(Modifier.height(8.dp))
                MultiField(
                    value = note,
                    onChange = { note = it },
                    hint = stringResource(R.string.record_edit_note_hint)
                )

                Spacer(Modifier.height(18.dp))
                MoreToggle(open = moreOpen) { moreOpen = !moreOpen }

                // 统一走 Reveal：和聊天页的展开是同一套时序，不在这里各写一份
                com.myai.afterimage.ui.components.Reveal(open = moreOpen) {
                    Column {
                        Spacer(Modifier.height(14.dp))

                        SectionLabel(stringResource(R.string.record_edit_sleep_quality))
                        Spacer(Modifier.height(8.dp))
                        ScaleRow(value = sleepQuality, onPick = { sleepQuality = it })

                        Spacer(Modifier.height(16.dp))
                        SectionLabel(stringResource(R.string.record_edit_energy))
                        Spacer(Modifier.height(8.dp))
                        ScaleRow(value = energy, onPick = { energy = it })

                        Spacer(Modifier.height(16.dp))
                        SectionLabel(stringResource(R.string.record_edit_steps_phone))
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniField(
                                value = stepsText,
                                onChange = { s -> stepsText = s.filter { it.isDigit() }.take(6) },
                                hint = stringResource(R.string.record_edit_steps_hint),
                                numeric = true, modifier = Modifier.weight(1f)
                            )
                            MiniField(
                                value = phoneHoursText,
                                onChange = { s -> phoneHoursText = s.filter { it.isDigit() || it == '.' }.take(5) },
                                hint = stringResource(R.string.record_edit_phone_hint),
                                numeric = true, modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        SectionLabel(stringResource(R.string.record_edit_weather))
                        Spacer(Modifier.height(8.dp))
                        WeatherRow(weather) { weather = it }

                        Spacer(Modifier.height(16.dp))
                        SectionLabel(stringResource(R.string.record_edit_done))
                        Spacer(Modifier.height(8.dp))
                        MultiField(doneText, { doneText = it }, stringResource(R.string.record_edit_done_hint))

                        Spacer(Modifier.height(12.dp))
                        SectionLabel(stringResource(R.string.record_edit_delay))
                        Spacer(Modifier.height(8.dp))
                        MultiField(delayText, { delayText = it }, stringResource(R.string.record_edit_delay_hint))

                        Spacer(Modifier.height(12.dp))
                        SectionLabel(stringResource(R.string.record_edit_diet_sport))
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniField(
                                dietText, { dietText = it.take(30) },
                                stringResource(R.string.record_edit_diet_hint), false, Modifier.weight(1f)
                            )
                            MiniField(
                                sportText, { sportText = it.take(30) },
                                stringResource(R.string.record_edit_sport_hint), false, Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        SectionLabel(stringResource(R.string.record_edit_redo))
                        Spacer(Modifier.height(8.dp))
                        MultiField(redoText, { redoText = it }, stringResource(R.string.record_edit_redo_hint))
                    }
                }

                Spacer(Modifier.height(24.dp))
            }

            // 保存动作单独成块：两栏时它落在右列顶部，不用滚到表单结尾去找（审计 G7）。
            // 按钮本身（渐变底、Check 图标、save() 调用）一字未改
            val saveBlock: @Composable () -> Unit = {
                Box(
                    Modifier.fillMaxWidth()
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(colors.brand, colors.brandDim)))
                        .bounceClick(scaleDown = 0.97f) { save() }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Check, null, tint = colors.bg, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(stringResource(R.string.settings_save), color = colors.bg, fontSize = LiyanType.bodyLarge.fontSize)
                    }
                }
            }

            Column(
                // 表单限宽 880dp：两栏在超大屏上不被拉成两条相距很远的长条（手机 <600dp 无影响）
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.wide)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)
            ) {
                if (twoColumn) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1.35f), content = fields)
                        Column(Modifier.weight(1f)) {
                            saveBlock()
                            Spacer(Modifier.height(18.dp))
                            RecordPreviewCard(
                                date = date,
                                mood = mood,
                                sleepHours = sleepHours,
                                expenseText = expenseText.takeIf { it.toDoubleOrNull() != null },
                                note = note
                            )
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                } else {
                    fields()
                    Spacer(Modifier.height(24.dp))
                    saveBlock()
                    Spacer(Modifier.height(40.dp))
                }
            }
        }

        toast?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(1500)
                toast = null
            }
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = 36.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceRaised)
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                Text(msg, color = colors.textPrimary, fontSize = LiyanType.label.fontSize)
            }
        }
    }
}

/* ---------------------------------- 零件 ---------------------------------- */

@Composable
internal fun RecordPreviewCard(
    date: LocalDate,
    mood: Int?,
    sleepHours: Double?,
    expenseText: String?,
    note: String
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val motion = LocalMotion.current
    val context = LocalContext.current
    val hasContent = mood != null || sleepHours != null || !expenseText.isNullOrBlank() || note.isNotBlank()

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.panel))
            .background(colors.surface.copy(alpha = 0.72f))
            .border(0.8.dp, colors.hairline, RoundedCornerShape(Radius.panel))
            .padding(16.dp)
            .animateContentSize(motion.tween(motion.standard, Easings.standard))
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InkSeal(date.dayOfMonth.toString())
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    stringResource(R.string.record_preview_title),
                    color = colors.textPrimary,
                    fontSize = LiyanType.body.fontSize,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    date.toString(),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        if (!hasContent) {
            Text(
                stringResource(R.string.record_preview_empty),
                color = colors.textTertiary,
                fontSize = LiyanType.label.fontSize,
                lineHeight = LiyanType.label.lineHeight
            )
            return@Column
        }

        mood?.let {
            Text(
                stringResource(R.string.record_preview_mood, it),
                color = colors.textSecondary,
                fontSize = LiyanType.body.fontSize
            )
            Spacer(Modifier.height(8.dp))
        }
        sleepHours?.let {
            Text(
                stringResource(R.string.record_preview_sleep, formatHours(context, it)),
                color = colors.textSecondary,
                fontSize = LiyanType.body.fontSize
            )
            Spacer(Modifier.height(8.dp))
        }
        expenseText?.let {
            Text(
                stringResource(R.string.record_preview_expense, it),
                color = colors.textSecondary,
                fontSize = LiyanType.body.fontSize
            )
            Spacer(Modifier.height(8.dp))
        }
        if (note.isNotBlank()) {
            Text(
                stringResource(R.string.record_preview_note, note.take(140)),
                color = colors.textPrimary,
                fontSize = LiyanType.bodyLarge.fontSize,
                lineHeight = LiyanType.bodyLarge.lineHeight
            )
        }
    }
}

@Composable
private fun DatePickerRow(date: LocalDate, onDate: (LocalDate) -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).bounceClick(scaleDown = 0.9f) {
                onDate(date.minusDays(1))
            },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, stringResource(R.string.record_edit_prev_day), tint = colors.textSecondary)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(date.toString(), color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize)
            Text(
                when (date) {
                    LocalDate.now() -> stringResource(R.string.record_edit_today)
                    LocalDate.now().minusDays(1) -> stringResource(R.string.record_edit_yesterday)
                    else -> weekdayOf(context, date)
                },
                color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
            )
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).bounceClick(scaleDown = 0.9f) {
                if (date.isBefore(LocalDate.now())) onDate(date.plusDays(1))
            },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight, stringResource(R.string.record_edit_next_day),
                tint = if (date.isBefore(LocalDate.now())) colors.textSecondary else colors.textTertiary.copy(alpha = 0.35f)
            )
        }
    }
}

@Composable
private fun ScaleRow(value: Int?, onPick: (Int?) -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        (1..10).forEach { i ->
            val active = value == i
            Box(
                Modifier
                    .weight(1f)
                    // 07 §4.1：格子宽度被 10 等分，靠高度撑到触控下限
                    .heightIn(min = 48.dp)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(if (active) colors.brand else colors.surfaceRaised)
                    // 07 §2.2：选中态除底色外再加 1dp 描边（形状通道，不只靠颜色）
                    .then(
                        if (active) Modifier.border(1.dp, colors.bg, CircleShape) else Modifier
                    )
                    // 07 §5.1：1–10 是一组单选，暴露 RadioButton 角色与选中状态
                    .selectable(
                        selected = active,
                        role = Role.RadioButton,
                        onClick = { onPick(if (active) null else i) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text("$i", color = if (active) colors.bg else colors.textTertiary, fontSize = LiyanType.caption.fontSize)
            }
        }
    }
}

@Composable
private fun StepperRow(text: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
            .background(colors.surface).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 07 §3.3/§4.1：不能再靠一个"−"字当按钮 —— 给可访问名称，40dp 视觉 + 48dp 触控
        AppIconButton(contentDescription = stringResource(R.string.record_edit_minus_half), onClick = onMinus) {
            Text("−", color = colors.textSecondary, fontSize = LiyanType.number.fontSize)
        }
        Text(
            text, color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize,
            modifier = Modifier.weight(1f), textAlign = TextAlign.Center
        )
        AppIconButton(contentDescription = stringResource(R.string.record_edit_plus_half), onClick = onPlus) {
            Text("+", color = colors.textSecondary, fontSize = LiyanType.number.fontSize)
        }
    }
}

@Composable
private fun WeatherRow(current: String?, onPick: (String?) -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val options = listOf("晴", "多云", "阴", "雨", "雪", "风")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { w ->
            val active = current == w
            // semantics 的 lambda 不是 @Composable，文案先取好
            val weatherState = if (active) stringResource(R.string.record_edit_weather_selected, w)
            else stringResource(R.string.record_edit_weather_unselected)
            Box(
                Modifier.weight(1f)
                    // 07 §4.1
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(if (active) colors.brand else colors.surfaceRaised)
                    // 07 §2.2：选中态加描边，不只靠底色
                    .then(
                        if (active) Modifier.border(1.dp, colors.bg, RoundedCornerShape(Radius.sm)) else Modifier
                    )
                    // 07 §5.1/§5.2：6 格天气是一组单选，并把"已选哪一项"直接念出来
                    .selectable(
                        selected = active,
                        role = Role.RadioButton,
                        onClick = { onPick(if (active) null else w) }
                    )
                    .semantics { stateDescription = weatherState }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(w, color = if (active) colors.bg else colors.textTertiary, fontSize = LiyanType.caption.fontSize)
            }
        }
    }
}

@Composable
private fun MoreToggle(open: Boolean, onClick: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val motion = LocalMotion.current
    val arrow by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = motion.tween(motion.standard, Easings.standard),
        label = "moreArrow"
    )
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (open) stringResource(R.string.record_edit_more_expanded)
            else stringResource(R.string.record_edit_more_collapsed),
            color = colors.textSecondary, fontSize = LiyanType.label.fontSize, modifier = Modifier.weight(1f)
        )
        Icon(
            if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Text(text, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, letterSpacing = 0.8.sp)
}

@Composable
private fun MiniField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    numeric: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(hint, color = colors.textTertiary, fontSize = LiyanType.body.fontSize) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text
        ),
        textStyle = TextStyle(color = colors.textPrimary, fontSize = LiyanType.body.fontSize),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.brandDim,
            unfocusedBorderColor = colors.outlineSubtle,
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            cursorColor = colors.brand
        ),
        shape = RoundedCornerShape(Radius.md),
        modifier = modifier
    )
}

@Composable
private fun MultiField(value: String, onChange: (String) -> Unit, hint: String) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(500)) },
        placeholder = { Text(hint, color = colors.textTertiary, fontSize = LiyanType.body.fontSize) },
        minLines = 2,
        maxLines = 5,
        textStyle = TextStyle(color = colors.textPrimary, fontSize = LiyanType.body.fontSize, lineHeight = 22.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.brandDim,
            unfocusedBorderColor = colors.outlineSubtle,
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            cursorColor = colors.brand
        ),
        shape = RoundedCornerShape(Radius.md),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun formatHours(context: android.content.Context, h: Double): String =
    if (h % 1.0 == 0.0) context.getString(R.string.record_edit_hours_int, h.toInt())
    else context.getString(R.string.record_edit_hours_dec, "%.1f".format(h))

private fun trimNum(d: Double): String =
    if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

private fun weekdayOf(context: android.content.Context, d: LocalDate): String = context.getString(
    when (d.dayOfWeek.value) {
        1 -> R.string.record_edit_weekday_mon
        2 -> R.string.record_edit_weekday_tue
        3 -> R.string.record_edit_weekday_wed
        4 -> R.string.record_edit_weekday_thu
        5 -> R.string.record_edit_weekday_fri
        6 -> R.string.record_edit_weekday_sat
        else -> R.string.record_edit_weekday_sun
    }
)
