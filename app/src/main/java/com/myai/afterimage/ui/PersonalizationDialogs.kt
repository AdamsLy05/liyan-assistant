/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius

@Composable
fun DockSettingsDialog(onDismiss: () -> Unit, onChanged: () -> Unit) {
    val colors = LocalLiyanColors.current
    var style by remember {
        mutableStateOf(
            runCatching { DockStyle.valueOf(AppGraph.prefs.dockStyle().uppercase()) }
                .getOrDefault(DockStyle.FLOATING)
        )
    }
    var labels by remember { mutableStateOf(AppGraph.prefs.dockShowLabels()) }
    var visible by remember {
        mutableStateOf(AppGraph.prefs.dockTabs().mapNotNull(::tabOf).ifEmpty { HomeTab.entries })
    }

    fun persist() {
        AppGraph.prefs.setDockStyle(style.name.lowercase())
        AppGraph.prefs.setDockShowLabels(labels)
        AppGraph.prefs.setDockTabs(visible.map(::tabId))
        onChanged()
    }

    AlertDialog(
        onDismissRequest = { persist(); onDismiss() },
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(stringResource(R.string.personalization_dock_title), fontSize = LiyanType.title.fontSize) },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.personalization_dock_style), color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DockStyle.entries.forEach { item ->
                        val selected = style == item
                        Text(
                            stringResource(
                                when (item) {
                                    DockStyle.FLOATING -> R.string.dock_style_floating
                                    DockStyle.GLASS -> R.string.dock_style_glass
                                    DockStyle.COMPACT -> R.string.dock_style_compact
                                }
                            ),
                            color = if (selected) colors.bg else colors.textSecondary,
                            fontSize = LiyanType.label.fontSize,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(Radius.chip))
                                .background(if (selected) colors.brand else colors.surfaceRaised)
                                .clickable {
                                    style = item
                                    persist()
                                }
                                .semantics { this.selected = selected }
                                .padding(vertical = 9.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.personalization_dock_labels), color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                        Text(stringResource(R.string.personalization_dock_labels_hint), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                    }
                    Switch(
                        checked = labels,
                        onCheckedChange = {
                            labels = it
                            persist()
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
                    )
                }

                Text(stringResource(R.string.personalization_dock_items), color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                HomeTab.entries.forEach { tab ->
                    val index = visible.indexOf(tab)
                    val on = index >= 0
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
                            .background(colors.surfaceRaised.copy(alpha = 0.55f))
                            .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(Radius.md))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(tabIcon(tab), contentDescription = null, tint = colors.brand, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(9.dp))
                        Text(tabLabel(tab), color = colors.textPrimary, fontSize = LiyanType.label.fontSize, modifier = Modifier.weight(1f))
                        if (on) {
                            Text(
                                stringResource(R.string.personalization_move_up),
                                color = if (index > 0) colors.textSecondary else colors.disabledContent,
                                fontSize = LiyanType.caption.fontSize,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(enabled = index > 0) {
                                        visible = visible.toMutableList().also {
                                            val v = it.removeAt(index)
                                            it.add(index - 1, v)
                                        }
                                        persist()
                                    }
                                    .padding(6.dp)
                            )
                            Text(
                                stringResource(R.string.personalization_move_down),
                                color = if (index in 0 until visible.lastIndex) colors.textSecondary else colors.disabledContent,
                                fontSize = LiyanType.caption.fontSize,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(enabled = index in 0 until visible.lastIndex) {
                                        visible = visible.toMutableList().also {
                                            val v = it.removeAt(index)
                                            it.add(index + 1, v)
                                        }
                                        persist()
                                    }
                                    .padding(6.dp)
                            )
                        }
                        Switch(
                            checked = on,
                            enabled = tab != HomeTab.HOME,
                            onCheckedChange = { checked ->
                                if (tab == HomeTab.HOME) return@Switch
                                if (checked) {
                                    if (tab !in visible) visible = visible + tab
                                } else if (visible.size > 2) {
                                    visible = visible - tab
                                }
                                persist()
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.brand)
                        )
                    }
                }
                Text(
                    stringResource(R.string.personalization_dock_minimum),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { persist(); onDismiss() }) {
                Text(stringResource(R.string.settings_done), color = colors.brand)
            }
        }
    )
}

@Composable
fun BackgroundStyleDialog(onDismiss: () -> Unit, onChanged: () -> Unit) {
    val colors = LocalLiyanColors.current
    var selected by remember {
        mutableStateOf(
            runCatching { HomeBackgroundStyle.valueOf(AppGraph.prefs.backgroundStyle().uppercase()) }
                .getOrDefault(HomeBackgroundStyle.PAPER)
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        title = { Text(stringResource(R.string.personalization_background), fontSize = LiyanType.title.fontSize) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeBackgroundStyle.entries.forEach { style ->
                    val active = selected == style
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
                            .background(if (active) colors.brand.copy(alpha = 0.10f) else colors.surfaceRaised.copy(alpha = 0.5f))
                            .border(0.8.dp, if (active) colors.brand.copy(alpha = 0.55f) else colors.outlineSubtle, RoundedCornerShape(Radius.md))
                            .clickable {
                                selected = style
                                AppGraph.prefs.setBackgroundStyle(style.name.lowercase())
                                onChanged()
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(
                                    when (style) {
                                        HomeBackgroundStyle.PAPER -> R.string.background_paper
                                        HomeBackgroundStyle.CLEAN -> R.string.background_clean
                                        HomeBackgroundStyle.GRADIENT -> R.string.background_gradient
                                    }
                                ),
                                color = colors.textPrimary,
                                fontSize = LiyanType.subtitle.fontSize
                            )
                            Text(
                                stringResource(
                                    when (style) {
                                        HomeBackgroundStyle.PAPER -> R.string.background_paper_hint
                                        HomeBackgroundStyle.CLEAN -> R.string.background_clean_hint
                                        HomeBackgroundStyle.GRADIENT -> R.string.background_gradient_hint
                                    }
                                ),
                                color = colors.textTertiary,
                                fontSize = LiyanType.caption.fontSize
                            )
                        }
                        Text(
                            if (active) stringResource(R.string.settings_in_use) else "",
                            color = colors.success,
                            fontSize = LiyanType.caption.fontSize
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_done), color = colors.brand) }
        }
    )
}

private fun tabId(tab: HomeTab): String = when (tab) {
    HomeTab.HOME -> "home"
    HomeTab.CHAT -> "chat"
    HomeTab.DISCOVER -> "discover"
    HomeTab.PROFILE -> "profile"
}

private fun tabOf(id: String): HomeTab? = HomeTab.entries.firstOrNull { tabId(it) == id }

private fun tabIcon(tab: HomeTab) = when (tab) {
    HomeTab.HOME -> Icons.Rounded.SpaceDashboard
    HomeTab.CHAT -> Icons.AutoMirrored.Rounded.Chat
    HomeTab.DISCOVER -> Icons.Rounded.Explore
    HomeTab.PROFILE -> Icons.Rounded.Person
}

@Composable
private fun tabLabel(tab: HomeTab): String = stringResource(
    when (tab) {
        HomeTab.HOME -> R.string.nav_home
        HomeTab.CHAT -> R.string.nav_chat
        HomeTab.DISCOVER -> R.string.nav_discover
        HomeTab.PROFILE -> R.string.nav_profile
    }
)
