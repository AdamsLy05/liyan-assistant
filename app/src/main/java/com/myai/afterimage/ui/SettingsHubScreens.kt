/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.linux.LinuxState
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.AppGroupDivider
import com.myai.afterimage.ui.components.AppGroupRow
import com.myai.afterimage.ui.components.AppGroupSurface
import com.myai.afterimage.ui.components.AppSectionTitle
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.Accent
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Palette
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.ThemeMode
import com.myai.afterimage.ui.theme.Spacing
import com.myai.afterimage.ui.theme.darkColors
import com.myai.afterimage.ui.theme.duskColors
import com.myai.afterimage.ui.theme.lightColors
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun SettingsHubScreen(onBack: () -> Unit, onRoute: (String) -> Unit) {
    val colors = LocalLiyanColors.current
    val categories = listOf(
        SettingsCategory(Icons.Rounded.AutoAwesome, R.string.settings_hub_ai, "settings-ai"),
        SettingsCategory(Icons.Rounded.Palette, R.string.settings_hub_personalization, "settings-personalization"),
        SettingsCategory(Icons.Rounded.Storage, R.string.settings_hub_engine, "engine"),
        SettingsCategory(Icons.Rounded.Extension, R.string.settings_hub_extensions, "extensions-hub"),
        SettingsCategory(Icons.Rounded.Security, R.string.settings_hub_data, "data-privacy"),
        SettingsCategory(Icons.Rounded.Info, R.string.settings_hub_general, "settings-general")
    )
    Box(Modifier.fillMaxSize().liyanThemeBackground(colors)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AppTopBarSolid(title = stringResource(R.string.settings_title), onBack = onBack)
            LazyColumn(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.standard),
                contentPadding = PaddingValues(20.dp, 10.dp, 20.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AppGroupSurface {
                        categories.forEachIndexed { index, category ->
                            AppGroupRow(
                                title = stringResource(category.title),
                                icon = category.icon,
                                iconTint = when (category.route) {
                                    "settings-ai" -> colors.brand
                                    "settings-personalization" -> colors.creative
                                    "engine" -> colors.info
                                    "extensions-hub" -> colors.success
                                    "data-privacy" -> colors.warning
                                    else -> colors.textSecondary
                                },
                                onClick = { onRoute(category.route) }
                            )
                            if (index < categories.lastIndex) AppGroupDivider()
                        }
                    }
                }
            }
        }
    }
}

private data class SettingsCategory(val icon: ImageVector, val title: Int, val route: String)

@Composable
fun PersonalizationSettingsScreen(
    onBack: () -> Unit,
    onThemeChanged: () -> Unit,
    onOpenDashboard: () -> Unit
) {
    val colors = LocalLiyanColors.current
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    var themeDialog by remember { mutableStateOf(false) }
    var accentDialog by remember { mutableStateOf(false) }
    var dockDialog by remember { mutableStateOf(false) }
    var backgroundDialog by remember { mutableStateOf(false) }
    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                AppGraph.prefs.setWallpaperUri(uri.toString())
            }
            onThemeChanged()
        }
    }

    Column(Modifier.fillMaxSize().liyanThemeBackground(colors).statusBarsPadding()) {
        AppTopBarSolid(title = stringResource(R.string.settings_hub_personalization), onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.standard),
            contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                Column {
                    AppSectionTitle(stringResource(R.string.personalization_appearance))
                    AppGroupSurface {
                        AppGroupRow(stringResource(R.string.settings_theme), subtitle = themeLabel(AppGraph.prefs.themeMode())) { themeDialog = true }
                        AppGroupDivider()
                        AppGroupRow(stringResource(R.string.settings_accent), subtitle = accentLabel(Accent.of(AppGraph.prefs.accentId()))) { accentDialog = true }
                        AppGroupDivider()
                        AppGroupRow(
                            stringResource(R.string.settings_wallpaper),
                            subtitle = stringResource(if (AppGraph.prefs.wallpaperUri() == null) R.string.settings_wallpaper_none else R.string.settings_wallpaper_set)
                        ) { wallpaperPicker.launch(arrayOf("image/*")) }
                        AppGroupDivider()
                        AppGroupRow(stringResource(R.string.settings_background_style), subtitle = backgroundLabel(AppGraph.prefs.backgroundStyle())) { backgroundDialog = true }
                    }
                }
            }
            item {
                Column {
                    AppSectionTitle(stringResource(R.string.personalization_interaction))
                    AppGroupSurface {
                        AppGroupRow(stringResource(R.string.settings_dock), subtitle = dockLabel(AppGraph.prefs.dockStyle())) { dockDialog = true }
                        AppGroupDivider()
                        AppGroupRow(stringResource(R.string.studio_dashboard_title), onClick = onOpenDashboard)
                    }
                }
            }
        }
    }
    if (themeDialog) ThemeDialog(AppGraph.prefs.themeMode(), { themeDialog = false }, {
        AppGraph.prefs.setThemeMode(it)
        Palette.apply(it, systemDark, Accent.of(AppGraph.prefs.accentId()))
        onThemeChanged()
        themeDialog = false
    })
    if (accentDialog) AccentDialog(Accent.of(AppGraph.prefs.accentId()), { accentDialog = false }, {
        AppGraph.prefs.setAccentId(it.id)
        Palette.apply(AppGraph.prefs.themeMode(), systemDark, it)
        onThemeChanged()
        accentDialog = false
    })
    if (dockDialog) DockSettingsDialog({ dockDialog = false }, onThemeChanged)
    if (backgroundDialog) BackgroundStyleDialog({ backgroundDialog = false }, onThemeChanged)
}

@Composable
private fun themeLabel(mode: ThemeMode): String = stringResource(
    when (mode) {
        ThemeMode.FOLLOW -> R.string.settings_theme_follow
        ThemeMode.DAY -> R.string.settings_theme_day
        ThemeMode.DUSK -> R.string.settings_theme_dusk
        ThemeMode.NIGHT -> R.string.settings_theme_night
    }
)

@Composable
private fun accentLabel(accent: Accent): String = stringResource(
    when (accent) {
        Accent.AMBER -> R.string.accent_amber
        Accent.CLAY -> R.string.accent_clay
        Accent.OLIVE -> R.string.accent_olive
        Accent.ROSE -> R.string.accent_rose
        Accent.BLUE -> R.string.accent_blue
        Accent.TEAL -> R.string.accent_teal
        Accent.VIOLET -> R.string.accent_violet
        Accent.MOSS -> R.string.accent_moss
    }
)

@Composable
private fun backgroundLabel(value: String): String = stringResource(
    when (value.lowercase()) {
        "clean" -> R.string.background_clean
        "gradient" -> R.string.background_gradient
        else -> R.string.background_paper
    }
)

@Composable
private fun dockLabel(value: String): String = stringResource(
    when (value.lowercase()) {
        "glass" -> R.string.dock_style_glass
        "compact" -> R.string.dock_style_compact
        else -> R.string.dock_style_floating
    }
)

@Composable
private fun ThemeDialog(current: ThemeMode, onDismiss: () -> Unit, onPick: (ThemeMode) -> Unit) {
    val colors = LocalLiyanColors.current
    val accent = Accent.of(AppGraph.prefs.accentId())
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.settings_theme)) },
        text = {
            AppGroupSurface {
                listOf(
                    ThemeMode.FOLLOW to R.string.settings_theme_follow,
                    ThemeMode.DAY to R.string.settings_theme_day,
                    ThemeMode.DUSK to R.string.settings_theme_dusk,
                    ThemeMode.NIGHT to R.string.settings_theme_night
                ).forEach { (mode, label) ->
                    val preview = when (mode) {
                        ThemeMode.DAY -> lightColors(accent)
                        ThemeMode.DUSK -> duskColors(accent)
                        ThemeMode.NIGHT -> darkColors(accent)
                        ThemeMode.FOLLOW -> colors
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { onPick(mode) }
                            .padding(horizontal = Spacing.md, vertical = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(preview.bg)
                                .border(0.8.dp, preview.outlineStrong, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                Modifier.size(13.dp).clip(CircleShape).background(preview.brand)
                            )
                        }
                        Spacer(Modifier.size(Spacing.md))
                        Text(
                            stringResource(label),
                            color = colors.textPrimary,
                            fontSize = LiyanType.body.fontSize,
                            modifier = Modifier.weight(1f)
                        )
                        if (mode == current) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand)
                        }
                    }
                    if (mode != ThemeMode.NIGHT) AppGroupDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close), color = colors.brand) } }
    )
}

@Composable
private fun AccentDialog(current: Accent, onDismiss: () -> Unit, onPick: (Accent) -> Unit) {
    val colors = LocalLiyanColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(stringResource(R.string.settings_accent)) },
        text = {
            AppGroupSurface {
                Accent.entries.forEach { accent ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(accent) }
                            .padding(horizontal = Spacing.md, vertical = Spacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(24.dp).clip(CircleShape).background(accent.dark))
                        Spacer(Modifier.size(Spacing.md))
                        Text(
                            accentLabel(accent),
                            color = colors.textPrimary,
                            fontSize = LiyanType.body.fontSize,
                            modifier = Modifier.weight(1f)
                        )
                        if (accent == current) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brand)
                        }
                    }
                    if (accent != Accent.entries.last()) AppGroupDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close), color = colors.brand) } }
    )
}

@Composable
fun EngineScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val scope = rememberCoroutineScope()
    val state by AppGraph.linux.state.collectAsStateWithLifecycle()
    var confirmWipe by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) AppGraph.linux.installFromInBackground(uri)
    }

    Column(Modifier.fillMaxSize().liyanThemeBackground(colors).statusBarsPadding()) {
        AppTopBarSolid(
            title = stringResource(R.string.settings_hub_engine),
            onBack = onBack,
            actions = {
                AppIconButton(
                    contentDescription = stringResource(R.string.engine_overview),
                    onClick = { showHelp = true },
                    visualSize = 36.dp
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.textTertiary)
                }
            }
        )
        LazyColumn(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.standard),
            contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                Column {
                    AppSectionTitle(stringResource(R.string.engine_overview))
                    AppGroupSurface {
                        AppGroupRow(
                            title = engineStateText(state),
                            subtitle = "arm64-v8a · ${AppGraph.linux.sizeMb()} MB",
                            icon = Icons.Rounded.Storage,
                            iconTint = if (state == LinuxState.Ready) colors.success else colors.info,
                            showChevron = false
                        )
                    }
                    Spacer(Modifier.height(Spacing.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (state) {
                            is LinuxState.Downloading, is LinuxState.Unpacking, LinuxState.Preparing ->
                                AppTextButton(stringResource(R.string.engine_cancel), { AppGraph.linux.cancelInstall() })
                            else -> AppTextButton(stringResource(if (AppGraph.linux.installed()) R.string.engine_reinstall else R.string.engine_install), {
                                AppGraph.linux.installInBackground()
                            }, emphasized = true)
                        }
                        AppTextButton(stringResource(R.string.engine_import), { importLauncher.launch(arrayOf("application/gzip","application/x-gzip","*/*")) })
                        if (AppGraph.linux.installed()) AppTextButton(stringResource(R.string.engine_clean), { confirmWipe = true })
                    }
                }
            }
            item {
                EnginePackagesSection(enabled = state == LinuxState.Ready)
            }
        }
    }
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.settings_hub_engine)) },
            text = { Text(stringResource(R.string.engine_security_note), style = LiyanType.body) },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text(stringResource(R.string.common_close), color = colors.brand)
                }
            }
        )
    }
    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.engine_clean_title)) },
            text = { Text(stringResource(R.string.engine_clean_body), fontSize = LiyanType.label.fontSize) },
            confirmButton = { TextButton(onClick = { AppGraph.linux.wipe(); confirmWipe = false }) { Text(stringResource(R.string.engine_clean_confirm), color = colors.danger) } },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) } }
        )
    }
}

@Composable
fun ExtensionsHubScreen(onBack: () -> Unit, onRoute: (String) -> Unit) {
    HubRouteList(
        title = stringResource(R.string.settings_hub_extensions),
        onBack = onBack,
        items = listOf(
            HubRoute(R.string.studio_plugins_title, "plugins"),
            HubRoute(R.string.skills_title, "skills"),
            HubRoute(R.string.studio_connectors_title, "connectors"),
            HubRoute(R.string.studio_tool_registry_title, "tool-registry"),
            HubRoute(R.string.studio_activity_title, "studio-activity")
        ),
        onRoute = onRoute
    )
}

@Composable
fun DataPrivacySettingsScreen(onBack: () -> Unit, onRoute: (String) -> Unit) {
    HubRouteList(
        title = stringResource(R.string.settings_hub_data),
        onBack = onBack,
        items = listOf(
            HubRoute(R.string.settings_permissions_guide, "permissions"),
            HubRoute(R.string.settings_active_authorizations, "authorization-center"),
            HubRoute(R.string.studio_backup_title, "studio-backup"),
            HubRoute(R.string.settings_audit, "audit"),
            HubRoute(R.string.studio_activity_title, "studio-activity"),
            HubRoute(R.string.home_tile_workspace, "workspace")
        ),
        onRoute = onRoute
    )
}

private data class HubRoute(val title: Int, val route: String)

@Composable
private fun HubRouteList(title: String, onBack: () -> Unit, items: List<HubRoute>, onRoute: (String) -> Unit) {
    val colors = LocalLiyanColors.current
    Column(Modifier.fillMaxSize().liyanThemeBackground(colors).statusBarsPadding()) {
        AppTopBarSolid(title = title, onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.standard),
            contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            item {
                AppGroupSurface {
                    items.forEachIndexed { index, item ->
                        AppGroupRow(
                            title = stringResource(item.title),
                            onClick = { onRoute(item.route) }
                        )
                        if (index < items.lastIndex) AppGroupDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun engineStateText(state: LinuxState): String = when (state) {
    LinuxState.Uninstalled -> stringResource(R.string.engine_uninstalled)
    LinuxState.Preparing -> stringResource(R.string.engine_preparing)
    is LinuxState.Downloading -> stringResource(R.string.engine_downloading, state.percent)
    is LinuxState.Unpacking -> stringResource(R.string.engine_unpacking, state.done)
    LinuxState.Ready -> stringResource(R.string.engine_ready)
    is LinuxState.Failed -> stringResource(R.string.engine_failed, state.message)
}

