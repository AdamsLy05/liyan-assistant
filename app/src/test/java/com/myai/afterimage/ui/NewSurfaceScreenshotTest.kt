package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.myai.afterimage.AppGraph
import com.myai.afterimage.data.LocalProfile
import com.myai.afterimage.domain.StatSummary
import com.myai.afterimage.ui.theme.AfterImageTheme
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Palette
import com.myai.afterimage.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.time.LocalDate
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "zh-rCN-w411dp-h891dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
@Suppress("DEPRECATION")
class NewSurfaceScreenshotTest {

    @Test
    fun `记录实时预览`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        RenderPng.render("record_live_preview.png") {
            AfterImageTheme(reduceMotionOverride = true) { PreviewSheet(wide = false) }
        }
    }

    @Test
    @Config(sdk = [33], qualifiers = "zh-rCN-w840dp-h900dp-xhdpi")
    fun `统计主视觉与洞察双列`() {
        Palette.apply(ThemeMode.DAY, systemDark = false)
        RenderPng.render("stats_hero_w840.png") {
            AfterImageTheme(reduceMotionOverride = true) { PreviewSheet(wide = true) }
        }
    }

    @Test
    @Config(sdk = [33], qualifiers = "zh-rCN-w840dp-h900dp-xhdpi")
    fun `设置页宽屏双列`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        AppGraph.init(ApplicationProvider.getApplicationContext())
        RenderPng.render("settings_two_column.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                SettingsScreen(onBack = {})
            }
        }
    }

    @Test
    fun `Linux 引擎按需组件`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        AppGraph.init(ApplicationProvider.getApplicationContext())
        RenderPng.render("engine_packages_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                EngineScreen(onBack = {})
            }
        }
    }

    @Test
    @Config(sdk = [33], qualifiers = "zh-rCN-w840dp-h900dp-xhdpi")
    fun `记录编辑页宽屏实时预览`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        AppGraph.init(ApplicationProvider.getApplicationContext())
        RenderPng.render("record_edit_two_column.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                RecordEditScreen(onBack = {}, initialDate = LocalDate.of(2026, 12, 9))
            }
        }
    }

    @Test
    fun `我的与远程电脑新界面`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        AppGraph.init(ApplicationProvider.getApplicationContext())
        runBlocking { withContext(Dispatchers.IO) { AppGraph.db.clearAllTables() } }
        AppGraph.profile.save("理砚用户", "liyan_preview", null, completed = false)
        RenderPng.render("account_remote_new.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                Column(
                    Modifier.fillMaxSize().background(LocalLiyanColors.current.bg),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(Modifier.weight(1f)) {
                        AccountScreen(
                            onBack = {},
                            onOpenWorkspace = {},
                            onOpenAbout = {}
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        RemoteScreen(onBack = {})
                    }
                }
            }
        }
    }

    @Test
    fun `头像同步到我的页面`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        AppGraph.init(ApplicationProvider.getApplicationContext())
        val profile = profileWithPreviewAvatar()
        RenderPng.render("profile_avatar_account_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                AccountScreen(
                    onBack = {},
                    profileOverride = profile
                )
            }
        }
    }

    @Test
    fun `头像同步到资料编辑页`() {
        Palette.apply(ThemeMode.NIGHT, systemDark = true)
        AppGraph.init(ApplicationProvider.getApplicationContext())
        val profile = profileWithPreviewAvatar()
        RenderPng.render("profile_avatar_edit_dark.png") {
            AfterImageTheme(reduceMotionOverride = true) {
                LocalProfileScreen(
                    reopen = true,
                    onDone = {},
                    onBack = {},
                    profileOverride = profile
                )
            }
        }
    }

    @Composable
    private fun PreviewSheet(wide: Boolean) {
        val colors = LocalLiyanColors.current
        Column(
            Modifier.fillMaxSize().background(colors.bg).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            RecordPreviewCard(
                date = LocalDate.of(2026, 12, 9),
                mood = 7,
                sleepHours = 6.5,
                expenseText = "28.50",
                note = "项目终于收口了。回家路上买了碗馄饨，睡前把明天要做的三件事写下来。"
            )
            StatsHero(
                StatSummary(
                    days = 18,
                    currentStreak = 6,
                    avgMood = 7.4,
                    avgSleep = 6.7,
                    weekExpense = 286.5,
                    monthExpense = 1320.0,
                    totalExpense = 8420.0,
                    topExpenseDays = emptyList(),
                    rangeFrom = "2026-11-22",
                    rangeTo = "2026-12-09"
                )
            )
            if (wide) {
                InsightRow()
            }
        }
    }

    private fun profileWithPreviewAvatar(): LocalProfile {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val file = File(context.cacheDir, "profile-avatar-preview.png")
        val bitmap = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.rgb(38, 76, 68))
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(242, 204, 137)
            textSize = 128f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText("理", 128f, 166f, paint)
        FileOutputStream(file).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        return LocalProfile(
            nickname = "AdamsLy",
            accountId = "liyan_avatar_demo",
            avatarUri = file.toURI().toString(),
            completed = true
        )
    }

    @Composable
    private fun InsightRow() {
        // 两张卡片直接复用截图同色语义；这里只作为双列视觉证据，不再绑定页面数据。
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.material3.Text(
                "记录正在从“流水账”变成“能看懂的生活线索”。",
                modifier = Modifier.weight(1f),
                color = LocalLiyanColors.current.textSecondary
            )
            androidx.compose.material3.Text(
                "本周支出低于月均，睡眠与心情同步回升。",
                modifier = Modifier.weight(1f),
                color = LocalLiyanColors.current.textSecondary
            )
        }
    }
}
