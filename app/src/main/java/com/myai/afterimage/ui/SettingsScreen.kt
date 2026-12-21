/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.ProviderConfigEntity
import com.myai.afterimage.domain.Exporter
import com.myai.afterimage.provider.Presets
import com.myai.afterimage.provider.ProbeResult
import com.myai.afterimage.provider.ProviderDetector
import com.myai.afterimage.provider.ProviderError
import com.myai.afterimage.provider.ProviderFactory
import com.myai.afterimage.provider.ProviderPreset
import com.myai.afterimage.ui.components.AppSwitchRow
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.Hairline
import com.myai.afterimage.ui.components.SectionRule
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Palette
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.WindowClass
import com.myai.afterimage.ui.theme.rememberWindowClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FilterOutputStream
import java.io.OutputStream

enum class SettingsPage { AI, GENERAL, ALL }

/**
 * 设置页（P1 只有"模型接入"这一块）。
 *
 * 三件事：看有哪些配置、加/改一条、测一次连通性。
 *
 * 「自动识别」在保存时给出结论并允许手动改预设 —— 识别基于域名，猜错时人一眼能看出来，
 * 但不要让它悄悄改掉用户的选择。
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenAbout: () -> Unit = {},
    onOpenAudit: () -> Unit = {},
    onOpenCustomPages: () -> Unit = {},
    onOpenWorkspace: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    startExpanded: Boolean = false,
    onThemeChanged: () -> Unit = {},
    page: SettingsPage = SettingsPage.ALL
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = AppGraph.providers
    val keys = AppGraph.keys
    val scope = rememberCoroutineScope()

    var configs by remember { mutableStateOf<List<ProviderConfigEntity>>(emptyList()) }
    var activeId by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<ProviderConfigEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<ProviderConfigEntity?>(null) }
    var hasAllFiles by remember { mutableStateOf(AppGraph.filesAllowed()) }
    var appLockEnabled by remember { mutableStateOf(AppGraph.prefs.appLock()) }
    var exportRecords by remember { mutableStateOf(false) }
    var modulesSheet by remember { mutableStateOf(false) }
    var reminderDialog by remember { mutableStateOf(false) }
    var accentSheet by remember { mutableStateOf(false) }
    var themePicker by remember { mutableStateOf(false) }
    var dockDialog by remember { mutableStateOf(false) }
    var backgroundDialog by remember { mutableStateOf(false) }
    /** 默认只显示模型 + 外观；其余收进「显示全部设置」 */
    var showAll by remember { mutableStateOf(if (page == SettingsPage.AI) false else startExpanded) }
    var probeRunning by remember { mutableStateOf(false) }
    /** 自检结果：类型化（通没通是 Ok / Failed），文案仍在 .text 里原样摊开 */
    var probeResult by remember { mutableStateOf<ProbeResult?>(null) }

    LaunchedEffect(Unit) {
        configs = store.all()
        activeId = store.activeId()
        hasAllFiles = AppGraph.filesAllowed()
    }

    /**
     * 文件权限要分两套要法：
     *  - targetSdk ≥ 30：`MANAGE_EXTERNAL_STORAGE`，只能去系统设置页手动开；
     *  - targetSdk ≤ 28（2.0 起为了能 exec 自带的 proot）：退回旧版运行时权限，
     *    弹框即可。两套混用会出现"点了没反应"，所以这里按 targetSdk 分流而不是按系统版本。
     */
    val filePermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAllFiles = granted
        toast = if (granted) context.getString(R.string.settings_files_granted) else context.getString(R.string.settings_files_denied)
    }

    fun askFiles() {
        val legacy = context.applicationInfo.targetSdkVersion < 30
        if (legacy) {
            filePermLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            requestAllFiles(context)
        }
    }

    // 壁纸：需要长期读权限，否则重启后那张图就"不见了"
    val wallpaperPick = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // 长期读权限拿不到 = 重启后这张图就"不见了"。原来是静默忽略，照样报"背景已换"
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }.isSuccess
        AppGraph.prefs.setWallpaperUri(uri.toString())
        onThemeChanged()
        toast = if (persisted) context.getString(R.string.settings_wallpaper_changed) else context.getString(R.string.settings_wallpaper_changed_limited)
    }

    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            // 导出是"写文件"，失败必须说出来：原来是写挂了也照样提示"已导出"
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: throw java.io.IOException(context.getString(R.string.settings_export_open_failed))
                    val counted = CountingOutputStream(out)
                    counted.use {
                        Exporter.exportTo(it, AppGraph.records.recent(2000))
                        it.count
                    }
                }
            }
            toast = result.fold(
                onSuccess = { size -> context.getString(R.string.settings_export_done, size / 1024) },
                onFailure = { e -> context.getString(R.string.settings_export_failed, e.message?.take(60) ?: e.javaClass.simpleName) }
            )
        }
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            // 顶栏收口到 AppTopBarSolid（B 族）：原来手写的 42dp 实心圆返回 + 16×10 内边距 + 12dp
            // 与组件内的取值逐项相同；「添加」只是从行尾换成 actions 插槽，位置与样式不变。
            AppTopBarSolid(
                title = stringResource(
                    when (page) {
                        SettingsPage.AI -> R.string.settings_hub_ai
                        SettingsPage.GENERAL -> R.string.settings_hub_general
                        SettingsPage.ALL -> R.string.settings_title
                    }
                ),
                onBack = onBack,
                actions = {
                    if (page != SettingsPage.GENERAL) {
                        AppTextButton(
                            text = stringResource(R.string.settings_add),
                            onClick = { adding = true },
                            contentDescription = stringResource(R.string.settings_add)
                        )
                    }
                }
            )

            val wideSettings = rememberWindowClass() != WindowClass.Compact
            LazyVerticalGrid(
                // 【大屏限宽】平板/横屏下设置清单不超过 720dp 并居中（07 §6.1/§6.2）；
                // Compact 一列；Medium/Expanded 两列。分组标题和大块内容仍横跨整行。
                columns = GridCells.Fixed(if (wideSettings) 2 else 1),
                Modifier.fillMaxSize().contentMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    horizontal = 16.dp, vertical = 6.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (page == SettingsPage.GENERAL) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = stringResource(R.string.settings_reminder),
                            note = if (AppGraph.prefs.reminderEnabled())
                                stringResource(
                                    R.string.settings_reminder_note,
                                    AppGraph.prefs.reminderHour(),
                                    AppGraph.prefs.reminderMinute()
                                )
                            else stringResource(R.string.settings_reminder_off_note),
                            onClick = { reminderDialog = true }
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = stringResource(R.string.settings_modules),
                            note = null,
                            onClick = { modulesSheet = true }
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = stringResource(R.string.settings_custom_pages),
                            note = null,
                            onClick = onOpenCustomPages
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = stringResource(R.string.settings_permissions_guide),
                            note = null,
                            onClick = onOpenPermissions
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = stringResource(R.string.settings_app_lock),
                            note = stringResource(
                                if (appLockEnabled) R.string.settings_app_lock_on
                                else R.string.settings_app_lock_off
                            ),
                            onClick = {
                                val km = context.getSystemService(android.app.KeyguardManager::class.java)
                                if (km == null || km.isDeviceSecure != true) {
                                    toast = context.getString(R.string.settings_app_lock_need_password)
                                } else {
                                    appLockEnabled = !appLockEnabled
                                    AppGraph.prefs.setAppLock(appLockEnabled)
                                    toast = if (appLockEnabled) {
                                        context.getString(R.string.settings_app_lock_enabled)
                                    } else {
                                        context.getString(R.string.settings_app_lock_disabled)
                                    }
                                }
                            }
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = stringResource(R.string.settings_about),
                            note = null,
                            onClick = onOpenAbout
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(28.dp)) }
                    return@LazyVerticalGrid
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    // 分区标题改用 SectionRule（章节小标 + 极轻横线）：卡片取消后靠"版面上的字 + 一条折痕"分区
                    SectionRule(
                        stringResource(R.string.settings_section_models),
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                if (configs.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surface)
                                .padding(18.dp)
                        ) {
                            Text(stringResource(R.string.settings_no_models), color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(R.string.settings_no_models_hint),
                                color = colors.textTertiary,
                                fontSize = LiyanType.label.fontSize,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }

                items(
                    if (showAll || configs.size <= 1) configs
                    else configs.filter { it.id == activeId }.ifEmpty { listOf(configs.first()) },
                    key = { it.id },
                    span = { GridItemSpan(maxLineSpan) }
                ) { cfg ->
                    ProviderCard(
                        cfg = cfg,
                        active = cfg.id == activeId,
                        keyMask = keys.mask(keys.get(cfg.id)),
                        onUse = {
                            store.setActive(cfg.id)
                            activeId = cfg.id
                            toast = context.getString(R.string.settings_switched_to, cfg.label)
                        },
                        onEdit = { editing = cfg },
                        onDelete = { pendingDelete = cfg }
                    )
                }

                // 折叠时只露当前那条：「管理全部」把其余的展开
                if (!showAll && configs.size > 1) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = stringResource(R.string.settings_manage_all, configs.size),
                            note = stringResource(R.string.settings_manage_all_note, configs.size - 1),
                            onClick = { showAll = true }
                        )
                    }
                }

                if (page == SettingsPage.AI) {
                    item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(12.dp)) }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = stringResource(R.string.settings_probe),
                            note = if (probeRunning) stringResource(R.string.settings_probe_running) else null,
                            onClick = {
                                if (probeRunning) return@SettingRow
                                probeRunning = true
                                scope.launch {
                                    probeResult = com.myai.afterimage.provider.ConnProbe.test()
                                    probeRunning = false
                                }
                            }
                        )
                    }
                    return@LazyVerticalGrid
                }

                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(12.dp)) }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionRule(stringResource(R.string.settings_section_personalization))
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_theme),
                        note = when (AppGraph.prefs.themeMode()) {
                            com.myai.afterimage.ui.theme.ThemeMode.NIGHT -> stringResource(R.string.settings_theme_night_note)
                            com.myai.afterimage.ui.theme.ThemeMode.DUSK -> stringResource(R.string.settings_theme_dusk_note)
                            com.myai.afterimage.ui.theme.ThemeMode.DAY -> stringResource(R.string.settings_theme_day_note)
                            com.myai.afterimage.ui.theme.ThemeMode.FOLLOW -> stringResource(R.string.settings_theme_follow_note)
                        },
                        onClick = { themePicker = true }
                    )
                }

                item {
                    SettingRow(
                        title = stringResource(R.string.settings_wallpaper),
                        note = if (AppGraph.prefs.wallpaperUri() == null)
                            stringResource(R.string.settings_wallpaper_none)
                        else stringResource(R.string.settings_wallpaper_set),
                        onClick = { wallpaperPick.launch(arrayOf("image/*")) }
                    )
                }

                if (AppGraph.prefs.wallpaperUri() != null) {
                    item {
                        SettingRow(
                            title = stringResource(R.string.settings_wallpaper_clear),
                            note = stringResource(R.string.settings_wallpaper_clear_note),
                            onClick = {
                                AppGraph.prefs.setWallpaperUri(null)
                                onThemeChanged()
                                toast = context.getString(R.string.settings_wallpaper_cleared)
                            }
                        )
                    }
                }

                item {
                    SettingRow(
                        title = stringResource(R.string.settings_accent),
                        note = stringResource(
                            R.string.settings_background_note,
                            accentLabel(com.myai.afterimage.ui.theme.Accent.of(AppGraph.prefs.accentId()))
                        ),
                        onClick = { accentSheet = true }
                    )
                }

                item {
                    SettingRow(
                        title = stringResource(R.string.settings_dock),
                        note = stringResource(R.string.settings_dock_note),
                        onClick = { dockDialog = true }
                    )
                }

                item {
                    SettingRow(
                        title = stringResource(R.string.settings_background_style),
                        note = stringResource(
                            R.string.settings_accent_note,
                            when (AppGraph.prefs.backgroundStyle()) {
                                "clean" -> stringResource(R.string.background_clean)
                                "gradient" -> stringResource(R.string.background_gradient)
                                else -> stringResource(R.string.background_paper)
                            }
                        ),
                        onClick = { backgroundDialog = true }
                    )
                }

                item {
                    SettingRow(
                        title = stringResource(R.string.settings_permissions_guide),
                        note = stringResource(R.string.settings_permissions_guide_note),
                        onClick = onOpenPermissions
                    )
                }

                /*
                 * 【精简】默认只留"模型 + 外观"这几行（真正常改的），
                 * 其余（提醒、模块、自定义页、审计、Linux、工作区、导出、
                 * 全屏权限、采集授权）收进"显示全部设置"。
                 * 之前一页四段十几行，找任何一项都得滚半天。
                 */
                if (!startExpanded) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SettingRow(
                            title = if (showAll) stringResource(R.string.settings_hide_advanced) else stringResource(R.string.settings_show_all),
                            note = if (showAll) stringResource(R.string.settings_hide_advanced_note)
                            else stringResource(R.string.settings_show_all_note),
                            onClick = { showAll = !showAll }
                        )
                    }
                }

                if (showAll) {

                // 自检：聊天失败时，让用户自己就能看到是 DNS / 代理 / Key 哪一环
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_probe),
                        note = if (probeRunning) stringResource(R.string.settings_probe_running) else stringResource(R.string.settings_probe_note),
                        onClick = {
                            if (probeRunning) return@SettingRow
                            probeRunning = true
                            scope.launch {
                                probeResult = com.myai.afterimage.provider.ConnProbe.test()
                                probeRunning = false
                            }
                        }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_reminder),
                        note = if (AppGraph.prefs.reminderEnabled())
                            stringResource(
                                R.string.settings_reminder_note,
                                AppGraph.prefs.reminderHour(), AppGraph.prefs.reminderMinute()
                            )
                        else stringResource(R.string.settings_reminder_off_note),
                        onClick = { reminderDialog = true }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_modules),
                        note = stringResource(R.string.settings_modules_note),
                        onClick = { modulesSheet = true }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_custom_pages),
                        note = stringResource(R.string.settings_custom_pages_note),
                        onClick = onOpenCustomPages
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_audit),
                        note = stringResource(R.string.settings_audit_note),
                        onClick = onOpenAudit
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(12.dp)) }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionRule(stringResource(R.string.settings_section_capability))
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    // 09 §5.2：下载并执行一个可执行环境属于高影响操作，默认**不**自动进行
                    var autoLinux by remember { mutableStateOf(AppGraph.prefs.autoInstallLinux()) }
                    AppSwitchRow(
                        title = stringResource(R.string.settings_auto_linux),
                        subtitle = if (autoLinux) stringResource(R.string.settings_auto_linux_on)
                        else stringResource(R.string.settings_auto_linux_off),
                        checked = autoLinux,
                        onCheckedChange = { on ->
                            autoLinux = on
                            AppGraph.prefs.setAutoInstallLinux(on)
                        }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    LinuxSection(
                        onOpenWorkspace = onOpenWorkspace,
                        toast = { toast = it }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_workspace),
                        note = stringResource(R.string.settings_workspace_note),
                        onClick = onOpenWorkspace
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(12.dp)) }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionRule(stringResource(R.string.settings_section_data))
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.studio_backup_title),
                        note = stringResource(R.string.studio_backup_intro_title),
                        onClick = onOpenBackup
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_export),
                        note = stringResource(R.string.settings_export_note),
                        onClick = {
                            exportRecords = true
                        }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_all_files),
                        note = if (hasAllFiles) stringResource(R.string.settings_all_files_on)
                        else stringResource(R.string.settings_all_files_off),
                        onClick = { askFiles() }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    SettingRow(
                        title = stringResource(R.string.settings_app_lock),
                        note = if (AppGraph.prefs.appLock())
                            stringResource(R.string.settings_app_lock_on)
                        else stringResource(R.string.settings_app_lock_off),
                        onClick = {
                            val km = context.getSystemService(android.app.KeyguardManager::class.java)
                            if (km == null || km.isDeviceSecure != true) {
                                toast = context.getString(R.string.settings_app_lock_need_password)
                            } else {
                                appLockEnabled = !appLockEnabled
                                AppGraph.prefs.setAppLock(appLockEnabled)
                                toast = if (appLockEnabled) context.getString(R.string.settings_app_lock_enabled)
                                else context.getString(R.string.settings_app_lock_disabled)
                            }
                        }
                    )
                }

                item {
                    SettingRow(
                        title = stringResource(R.string.settings_about),
                        note = stringResource(R.string.settings_about_note),
                        onClick = onOpenAbout
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.settings_footer_hint),
                        color = colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier.padding(top = 10.dp, bottom = 30.dp)
                    )
                }
                }   // ← if (showAll) 收口
            }
        }

        toast?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(1800)
                toast = null
            }
            AppToast(
                text = msg,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 40.dp)
            )
        }
    }

    LaunchedEffect(exportRecords) {
        if (exportRecords) {
            exportRecords = false
            exportLauncher.launch(Exporter.fileName())
        }
    }

    if (themePicker) {
        ThemePickerDialog(
            current = AppGraph.prefs.themeMode(),
            onDismiss = { themePicker = false },
            onPick = { mode ->
                AppGraph.prefs.setThemeMode(mode)
                val systemDark = (
                    context.resources.configuration.uiMode and
                        android.content.res.Configuration.UI_MODE_NIGHT_MASK
                    ) == android.content.res.Configuration.UI_MODE_NIGHT_YES
                val darkNow = when (mode) {
                    com.myai.afterimage.ui.theme.ThemeMode.FOLLOW -> systemDark
                    com.myai.afterimage.ui.theme.ThemeMode.DAY -> false
                    com.myai.afterimage.ui.theme.ThemeMode.NIGHT -> true
                    com.myai.afterimage.ui.theme.ThemeMode.DUSK -> true
                }
                Palette.apply(mode, darkNow)
                onThemeChanged()
                themePicker = false
                toast = context.getString(R.string.settings_theme_switched)
            }
        )
    }

    if (dockDialog) {
        DockSettingsDialog(
            onDismiss = { dockDialog = false },
            onChanged = onThemeChanged
        )
    }

    if (backgroundDialog) {
        BackgroundStyleDialog(
            onDismiss = { backgroundDialog = false },
            onChanged = onThemeChanged
        )
    }

    if (adding || editing != null) {
        val target = editing
        ProviderEditor(
            initial = target,
            onDismiss = {
                adding = false
                editing = null
            },
            onSave = { id, preset, label, baseUrl, model, key ->
                scope.launch {
                    // 看结果再决定文案：key 没进密钥库时不许说"已保存"（见 ProviderConfigStore.save 的返回值说明）
                    val saved = store.save(id, preset.id, label, baseUrl, model, key)
                    configs = store.all()
                    activeId = store.activeId()
                    adding = false
                    editing = null
                    toast = if (saved) context.getString(R.string.settings_saved) else context.getString(R.string.settings_key_not_saved)
                }
            }
        )
    }

    // 自检结果：原样摊开，不做"友好化"加工 —— 要的就是原始信息
    probeResult?.let { result ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { probeResult = null },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            title = { Text(stringResource(R.string.settings_probe_dialog_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        // 通 / 不通由类型决定，正文仍是原来的多行原文
                        result.text,
                        color = colors.textSecondary,
                        fontSize = LiyanType.caption.fontSize,
                        lineHeight = 18.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { probeResult = null }) {
                    Text(stringResource(R.string.settings_probe_dialog_ok), color = colors.brand)
                }
            }
        )
    }

    if (reminderDialog) {
        var hour by remember { mutableStateOf(AppGraph.prefs.reminderHour().toString()) }
        var minute by remember { mutableStateOf(AppGraph.prefs.reminderMinute().toString()) }
        var on by remember { mutableStateOf(AppGraph.prefs.reminderEnabled()) }
        AlertDialog(
            onDismissRequest = { reminderDialog = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            title = { Text(stringResource(R.string.settings_reminder), fontSize = LiyanType.bodyLarge.fontSize) },
            text = {
                Column {
                    // 状态描述用在 semantics lambda（非 @Composable）里，必须先取出来
                    val onStateDesc = stringResource(
                        if (on) R.string.settings_state_on else R.string.settings_state_off
                    )
                    // 原来是"点一下灰字就切换"：没有角色、没有开关状态，可点区只有一行小字。
                    // 对话框里的这一行自带"开启 + 已开/已关"的标题布局，所以保留原视觉、只补控件语义
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.touchTarget)
                            .toggleable(value = on, role = Role.Switch, onValueChange = { on = it })
                            .semantics(mergeDescendants = true) { stateDescription = onStateDesc },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.settings_reminder_switch), color = colors.textPrimary, fontSize = LiyanType.body.fontSize, modifier = Modifier.weight(1f))
                        Text(
                            if (on) stringResource(R.string.settings_state_on) else stringResource(R.string.settings_state_off),
                            color = if (on) colors.success else colors.textTertiary, fontSize = LiyanType.caption.fontSize,
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row {
                        OutlinedTextField(
                            value = hour, onValueChange = { hour = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text(stringResource(R.string.settings_hour), fontSize = LiyanType.caption.fontSize) }, singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.textPrimary, unfocusedTextColor = colors.textPrimary,
                                focusedBorderColor = colors.brandDim, unfocusedBorderColor = colors.outlineSubtle,
                                focusedLabelColor = colors.brandDim, unfocusedLabelColor = colors.textTertiary,
                                cursorColor = colors.brand
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(10.dp))
                        OutlinedTextField(
                            value = minute, onValueChange = { minute = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text(stringResource(R.string.settings_minute), fontSize = LiyanType.caption.fontSize) }, singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = colors.textPrimary, unfocusedTextColor = colors.textPrimary,
                                focusedBorderColor = colors.brandDim, unfocusedBorderColor = colors.outlineSubtle,
                                focusedLabelColor = colors.brandDim, unfocusedLabelColor = colors.textTertiary,
                                cursorColor = colors.brand
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.settings_reminder_dialog_note),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    AppGraph.prefs.setReminderEnabled(on)
                    AppGraph.prefs.setReminderTime(hour.toIntOrNull() ?: 22, minute.toIntOrNull() ?: 30)
                    com.myai.afterimage.system.Reminder.schedule(context)
                    reminderDialog = false
                    toast = if (on) context.getString(R.string.settings_reminder_enabled) else context.getString(R.string.settings_reminder_disabled)
                }) { Text(stringResource(R.string.settings_save), color = colors.brand) }
            },
            dismissButton = {
                TextButton(onClick = { reminderDialog = false }) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) }
            }
        )
    }

    if (accentSheet) {
        val current = com.myai.afterimage.ui.theme.Accent.of(AppGraph.prefs.accentId())
        AlertDialog(
            onDismissRequest = { accentSheet = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            title = { Text(stringResource(R.string.settings_accent), fontSize = LiyanType.bodyLarge.fontSize) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.settings_accent_dialog_note),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    com.myai.afterimage.ui.theme.Accent.entries.forEach { a ->
                        val active = a.id == current.id
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.sm))
                                .clickable {
                                    AppGraph.prefs.setAccentId(a.id)
                                    val dark = (context.resources.configuration.uiMode and
                                        android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                                        android.content.res.Configuration.UI_MODE_NIGHT_YES
                                    Palette.apply(AppGraph.prefs.themeMode(), dark, a)
                                    onThemeChanged()
                                    accentSheet = false
                                }
                                .padding(vertical = 9.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(22.dp).clip(CircleShape)
                                    .background(if (Palette.isDark) a.dark else a.light)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(accentLabel(a), color = colors.textPrimary, fontSize = LiyanType.body.fontSize, modifier = Modifier.weight(1f))
                            if (active) {
                                Text(stringResource(R.string.settings_in_use), color = colors.success, fontSize = LiyanType.caption.fontSize)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { accentSheet = false }) { Text(stringResource(R.string.settings_done), color = colors.brand) }
            }
        )
    }

    if (modulesSheet) {        val all = listOf("ring" to stringResource(R.string.drawer_ring), "stats" to stringResource(R.string.drawer_stats), "record" to stringResource(R.string.drawer_record))
        AlertDialog(
            onDismissRequest = { modulesSheet = false },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.settings_modules), fontSize = LiyanType.bodyLarge.fontSize) },
            text = {
                Column {
                    Text(stringResource(R.string.settings_modules_dialog_note), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                    Spacer(Modifier.height(10.dp))
                    all.forEach { (key, label) ->
                        val visible = AppGraph.prefs.isVisible(key)
                        // 状态描述用在 semantics lambda（非 @Composable）里，必须先取出来
                        val visibleDesc = stringResource(
                            if (visible) R.string.settings_state_visible else R.string.settings_state_hidden
                        )
                        Row(
                            Modifier.fillMaxWidth()
                                .heightIn(min = Sizes.touchTarget)
                                .toggleable(
                                    value = visible,
                                    role = Role.Switch,
                                    onValueChange = { on ->
                                        AppGraph.prefs.setModuleVisible(key, on)
                                        modulesSheet = false
                                    }
                                )
                                .semantics(mergeDescendants = true) { stateDescription = visibleDesc }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = colors.textPrimary, fontSize = LiyanType.body.fontSize, modifier = Modifier.weight(1f))
                            Text(
                                if (visible) stringResource(R.string.settings_state_visible) else stringResource(R.string.settings_state_hidden),
                                color = if (visible) colors.success else colors.textTertiary,
                                fontSize = LiyanType.caption.fontSize
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { modulesSheet = false }) { Text(stringResource(R.string.settings_done), color = colors.brand) }
            }
        )
    }

    pendingDelete?.let { cfg ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.settings_delete_config_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = { Text(stringResource(R.string.settings_delete_config_message, cfg.label), fontSize = LiyanType.label.fontSize) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        store.delete(cfg.id)
                        configs = store.all()
                        activeId = store.activeId()
                        pendingDelete = null
                    }
                }) { Text(stringResource(R.string.settings_delete), color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.settings_delete_cancel), color = colors.textTertiary) }
            }
        )
    }
}

@Composable
private fun ThemePickerDialog(
    current: com.myai.afterimage.ui.theme.ThemeMode,
    onDismiss: () -> Unit,
    onPick: (com.myai.afterimage.ui.theme.ThemeMode) -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val choices = listOf(
        com.myai.afterimage.ui.theme.ThemeMode.FOLLOW to R.string.settings_theme_follow,
        com.myai.afterimage.ui.theme.ThemeMode.DUSK to R.string.settings_theme_dusk,
        com.myai.afterimage.ui.theme.ThemeMode.DAY to R.string.settings_theme_day,
        com.myai.afterimage.ui.theme.ThemeMode.NIGHT to R.string.settings_theme_night
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(stringResource(R.string.settings_theme_picker_title), fontSize = LiyanType.bodyLarge.fontSize) },
        text = {
            Column {
                choices.forEach { (mode, label) ->
                    val selected = mode == current
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.touchTarget)
                            .clip(RoundedCornerShape(Radius.sm))
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { onPick(mode) })
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(label),
                            color = if (selected) colors.brand else colors.textPrimary,
                            fontSize = LiyanType.body.fontSize,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Text(
                                stringResource(R.string.settings_theme_current),
                                color = colors.brand,
                                fontSize = LiyanType.caption.fontSize
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close), color = colors.brand)
            }
        }
    )
}

private class CountingOutputStream(out: OutputStream) : FilterOutputStream(out) {
    var count: Long = 0
        private set

    override fun write(b: Int) {
        out.write(b)
        count++
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        out.write(b, off, len)
        count += len
    }
}

@Composable
private fun ProviderCard(
    cfg: ProviderConfigEntity,
    active: Boolean,
    keyMask: String,
    onUse: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(
                0.5.dp,
                if (active) colors.brandDim.copy(alpha = 0.6f) else colors.outlineSubtle,
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(cfg.label, color = colors.textPrimary, fontSize = LiyanType.body.fontSize, fontWeight = FontWeight.SemiBold)
                    if (active) {
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(colors.brand.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Check, null, tint = colors.brand, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(3.dp))
                            Text(stringResource(R.string.settings_in_use), color = colors.brand, fontSize = LiyanType.caption.fontSize)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(cfg.model, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                Text(cfg.baseUrl, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.settings_key_mask, keyMask), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!active) {
                Text(
                    stringResource(R.string.settings_set_current),
                    color = colors.bg,
                    fontSize = LiyanType.caption.fontSize,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.brand)
                        .clickable(onClick = onUse)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Text(
                stringResource(R.string.settings_edit),
                color = colors.textSecondary,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier
                    .clip(CircleShape)
                    .border(0.5.dp, colors.outlineSubtle, CircleShape)
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            Text(
                stringResource(R.string.settings_delete),
                color = colors.danger,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier
                    .clip(CircleShape)
                    .border(0.5.dp, colors.outlineSubtle, CircleShape)
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * 新增/编辑一条配置。
 *
 * Key 输入框留空 = 不改动已存的 Key（编辑时显示"已保存，留空不改"），
 * 这与「保存时把 key 清掉」是两种不同意图，必须分得开。
 */
@Composable
private fun ProviderEditor(
    initial: ProviderConfigEntity?,
    onDismiss: () -> Unit,
    onSave: (id: String?, preset: ProviderPreset, label: String, baseUrl: String, model: String, key: String?) -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = androidx.compose.ui.platform.LocalContext.current
    var preset by remember { mutableStateOf(Presets.byId(initial?.preset ?: Presets.DEEPSEEK.id)) }
    var label by remember { mutableStateOf(initial?.label ?: preset.label) }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl ?: preset.defaultBaseUrl) }
    var model by remember { mutableStateOf(initial?.model ?: preset.defaultModel) }
    var apiKey by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ProbeResult?>(null) }
    val scope = rememberCoroutineScope()
    val isEdit = initial != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(if (isEdit) stringResource(R.string.settings_edit_model) else stringResource(R.string.settings_add_model), fontSize = LiyanType.bodyLarge.fontSize) },
        text = {
            Column(Modifier.heightInForDialog().verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.settings_preset), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm))
                        .background(colors.surfaceRaised)
                        .clickable {
                            // 简化交互：点一次轮换到下一个预设（P1 先不做下拉列表）
                            val list = Presets.all
                            val next = list[(list.indexOf(preset) + 1) % list.size]
                            preset = next
                            if (!isEdit) {
                                label = next.label
                                baseUrl = next.defaultBaseUrl
                                model = next.defaultModel
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(stringResource(R.string.settings_preset_cycle, preset.label), color = colors.textPrimary, fontSize = LiyanType.label.fontSize)
                }

                Spacer(Modifier.height(12.dp))
                Field(stringResource(R.string.settings_field_base_url), baseUrl, { baseUrl = it }, paste = true)
                Spacer(Modifier.height(10.dp))
                Field(stringResource(R.string.settings_field_model), model, { model = it }, paste = true)
                Spacer(Modifier.height(10.dp))
                Field(
                    if (isEdit) stringResource(R.string.settings_field_key_edit) else stringResource(R.string.settings_field_key),
                    apiKey,
                    { apiKey = it },
                    secret = true,
                    paste = true
                )

                Spacer(Modifier.height(10.dp))
                Text(
                    ProviderDetector.describe(
                        ProviderDetector.resolve(preset.id, baseUrl), baseUrl
                    ),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )

                testResult?.let { result ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        result.text,
                        // 通没通是类型，不再是"文案有没有以某几个字开头"
                        color = when (result) {
                            is ProbeResult.Ok -> colors.success
                            is ProbeResult.Failed -> colors.danger
                        },
                        fontSize = LiyanType.caption.fontSize
                    )
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    if (testing) stringResource(R.string.settings_probe_testing) else stringResource(R.string.settings_probe),
                    color = colors.brand,
                    fontSize = LiyanType.label.fontSize,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !testing) {
                            val err = ProviderFactory.validate(preset, baseUrl, model)
                            if (err != null) {
                                // 配置没填全：算自检失败，文案沿用原句
                                testResult = ProbeResult.Failed(
                                    ProviderError.Unknown("ValidateFailed", userMessage = err)
                                )
                                return@clickable
                            }
                            scope.launch {
                                testing = true
                                testResult = null
                                val key = apiKey.ifBlank {
                                    initial?.let { AppGraph.keys.get(it.id) }.orEmpty()
                                }
                                val provider = ProviderFactory.create(preset, baseUrl, key, model)
                                val models = withContext(Dispatchers.IO) { provider.listModels() }
                                testResult = if (models.isNotEmpty()) {
                                    ProbeResult.Ok(context.getString(R.string.settings_probe_ok, models.size))
                                } else {
                                    ProbeResult.Failed(
                                        ProviderError.Parse(
                                            userMessage = context.getString(R.string.settings_probe_no_models)
                                        )
                                    )
                                }
                                testing = false
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    initial?.id,
                    preset,
                    label,
                    baseUrl,
                    model,
                    if (isEdit && apiKey.isBlank()) null else apiKey
                )
            }) { Text(stringResource(R.string.settings_save), color = colors.brand) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) }
        }
    )
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    secret: Boolean = false,
    /** 显示「粘贴」按钮：剪贴板里的 Key 一键灌进去，不用长按等系统工具条 */
    paste: Boolean = false
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    // 点击回调（非 @Composable）里要用，提前取出
    val clipboardEmptyHint = stringResource(R.string.settings_clipboard_empty)
    var pasteHint by remember { mutableStateOf<String?>(null) }

    OutlinedTextField(
        value = value,
        onValueChange = {
            pasteHint = null
            onChange(it)
        },
        label = { Text(label, fontSize = LiyanType.caption.fontSize) },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (secret) KeyboardType.Password else KeyboardType.Uri,
            imeAction = ImeAction.Next
        ),
        trailingIcon = if (paste) {
            {
                Text(
                    stringResource(R.string.settings_paste),
                    color = colors.brand,
                    fontSize = LiyanType.caption.fontSize,
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(Radius.sm))
                        .clickable {
                            val text = clipboard.getText()?.text?.trim().orEmpty()
                            if (text.isEmpty()) {
                                pasteHint = clipboardEmptyHint
                            } else {
                                pasteHint = null
                                // Key 是一整串，粘贴应该是"替换"而不是"接在后面"
                                onChange(if (secret) text else value + text)
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        } else null,
        supportingText = pasteHint?.let { h ->
            { Text(h, color = colors.danger, fontSize = LiyanType.caption.fontSize) }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedBorderColor = colors.brandDim,
            unfocusedBorderColor = colors.outlineSubtle,
            focusedLabelColor = colors.brandDim,
            unfocusedLabelColor = colors.textTertiary,
            cursorColor = colors.brand
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun Modifier.heightInForDialog(): Modifier =
    this.then(Modifier.height(430.dp))

@Composable
private fun accentLabel(accent: com.myai.afterimage.ui.theme.Accent): String = stringResource(
    when (accent) {
        com.myai.afterimage.ui.theme.Accent.AMBER -> R.string.accent_amber
        com.myai.afterimage.ui.theme.Accent.CLAY -> R.string.accent_clay
        com.myai.afterimage.ui.theme.Accent.OLIVE -> R.string.accent_olive
        com.myai.afterimage.ui.theme.Accent.ROSE -> R.string.accent_rose
        com.myai.afterimage.ui.theme.Accent.BLUE -> R.string.accent_blue
        com.myai.afterimage.ui.theme.Accent.TEAL -> R.string.accent_teal
        com.myai.afterimage.ui.theme.Accent.VIOLET -> R.string.accent_violet
        com.myai.afterimage.ui.theme.Accent.MOSS -> R.string.accent_moss
    }
)

@Composable
private fun SettingRow(title: String, note: String?, onClick: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.surface)
            .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(Radius.card))
            .bounceClick(scaleDown = 0.985f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                if (!note.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(note, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp)
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(colors.surfaceRaised),
                contentAlignment = Alignment.Center
            ) {
                Text("›", color = colors.textTertiary, fontSize = LiyanType.title.fontSize)
            }
        }
    }
}

/** 跳系统设置里本 App 的「所有文件访问」页 */
private fun requestAllFiles(context: android.content.Context) {
    runCatching {
        val intent = android.content.Intent(
            android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            android.net.Uri.parse("package:" + context.packageName)
        )
        context.startActivity(intent)
    }.onFailure {
        runCatching {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}
