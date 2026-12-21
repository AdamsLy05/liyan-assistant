/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.AppSwitchRow
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius

@Composable
fun PermissionOnboardingScreen(
    reopen: Boolean = false,
    onDone: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var filesGranted by remember { mutableStateOf(AppGraph.filesAllowed()) }
    val experience by AppGraph.experience.profile.collectAsStateWithLifecycle()

    fun refresh() {
        filesGranted = AppGraph.filesAllowed()
    }

    val storageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { filesGranted = it }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(Modifier.fillMaxSize().liyanThemeBackground(colors).statusBarsPadding()) {
        if (reopen && onBack != null) {
            AppTopBarSolid(
                title = stringResource(R.string.settings_permissions_guide),
                onBack = onBack
            )
        }
        Column(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = if (reopen) 8.dp else 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.size(58.dp).clip(RoundedCornerShape(20.dp)).background(colors.brand.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = colors.brand, modifier = Modifier.size(30.dp))
            }
            Text(
                stringResource(R.string.onboarding_title),
                color = colors.textPrimary,
                fontSize = LiyanType.headline.fontSize,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.onboarding_subtitle),
                color = colors.textSecondary,
                fontSize = LiyanType.body.fontSize,
                lineHeight = LiyanType.body.lineHeight
            )

            PermissionCard(
                icon = Icons.Rounded.Folder,
                title = stringResource(R.string.onboarding_files_title),
                note = stringResource(R.string.onboarding_files_note),
                granted = filesGranted,
                onGrant = {
                    val legacy = context.applicationInfo.targetSdkVersion < 30
                    if (legacy) {
                        storageLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }
                    }
                }
            )
            AppSwitchRow(
                title = "触觉反馈",
                subtitle = "选择、发送、吸附和完成时提供轻量触觉",
                checked = experience.hapticsEnabled,
                onCheckedChange = {
                    AppGraph.experience.setHapticsEnabled(it)
                    AppGraph.prefs.setHapticEnabled(it)
                }
            )
            AppSwitchRow(
                title = "声音反馈",
                subtitle = "默认关闭；开启后使用本地短音效",
                checked = experience.soundsEnabled,
                onCheckedChange = {
                    AppGraph.experience.setSoundsEnabled(it)
                    AppGraph.prefs.setSoundEnabled(it)
                }
            )
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
                    .background(colors.surfaceSunken.copy(alpha = 0.55f)).padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = colors.success, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Text(
                    stringResource(R.string.onboarding_privacy),
                    color = colors.textSecondary,
                    fontSize = LiyanType.caption.fontSize,
                    lineHeight = LiyanType.caption.lineHeight
                )
            }
            Text(
                stringResource(R.string.onboarding_permission_reminder),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!reopen) {
                    AppTextButton(
                        text = stringResource(R.string.onboarding_skip_all),
                        onClick = onDone
                    )
                }
                AppTextButton(
                    text = stringResource(R.string.onboarding_finish),
                    emphasized = true,
                    onClick = {
                        onDone()
                    }
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    note: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surface)
            .border(0.8.dp, if (granted) colors.success.copy(alpha = 0.45f) else colors.outlineSubtle, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(colors.brand.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.brand, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
            Text(note, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = LiyanType.caption.lineHeight)
        }
        Spacer(Modifier.width(8.dp))
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.success, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.onboarding_granted), color = colors.success, fontSize = LiyanType.caption.fontSize)
            }
        } else {
            Text(
                stringResource(R.string.onboarding_open_settings),
                color = colors.brand,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier.clip(CircleShape).bounceClick(scaleDown = 0.96f, onClick = onGrant)
                    .background(colors.brand.copy(alpha = 0.10f)).padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}
