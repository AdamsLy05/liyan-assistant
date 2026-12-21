/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.LocalProfile
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.ProfileAvatar
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius

@Composable
fun LocalProfileScreen(
    reopen: Boolean,
    onDone: () -> Unit,
    onBack: (() -> Unit)? = null,
    profileOverride: LocalProfile? = null
) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val liveProfile by AppGraph.profile.profile.collectAsStateWithLifecycle()
    val currentProfile = profileOverride ?: liveProfile
    var nickname by remember(currentProfile.accountId) { mutableStateOf(currentProfile.nickname) }
    var accountId by remember(currentProfile.accountId) { mutableStateOf(currentProfile.accountId) }
    var avatar by remember(currentProfile.avatarUri) { mutableStateOf(currentProfile.avatarUri) }
    var error by remember { mutableStateOf<String?>(null) }

    val pickAvatar = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val persisted = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }.isSuccess
            if (persisted) {
                avatar = uri.toString()
                error = null
            } else {
                error = context.getString(R.string.profile_avatar_permission_failed)
            }
        }
    }

    fun save(completed: Boolean) {
        val name = nickname.trim()
        val id = accountId.trim()
        if (name.isBlank()) {
            error = context.getString(R.string.profile_need_nickname)
            return
        }
        if (!id.matches(Regex("^[A-Za-z0-9_-]{4,40}$"))) {
            error = context.getString(R.string.profile_id_invalid)
            return
        }
        if (avatar != null && runCatching {
                context.contentResolver.openInputStream(Uri.parse(avatar))?.use { }
            }.getOrNull() == null
        ) {
            error = context.getString(R.string.profile_avatar_unreadable)
            return
        }
        AppGraph.profile.save(name, id, avatar, completed)
        onDone()
    }

    Column(Modifier.fillMaxSize().liyanThemeBackground(colors).statusBarsPadding()) {
        if (reopen && onBack != null) {
            AppTopBarSolid(title = stringResource(R.string.profile_title), onBack = onBack)
        }
        Column(
            Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading)
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                stringResource(if (reopen) R.string.profile_edit_title else R.string.profile_onboarding_title),
                color = colors.textPrimary,
                fontSize = LiyanType.headline.fontSize,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.profile_local_only_note),
                color = colors.textSecondary,
                fontSize = LiyanType.body.fontSize
            )
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.card))
                    .background(colors.surface).border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(Radius.card))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(
                    profile = currentProfile.copy(nickname = nickname, avatarUri = avatar),
                    size = 72.dp
                )
                Spacer(Modifier.size(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.profile_avatar), color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                    Text(stringResource(R.string.profile_avatar_hint), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                    Spacer(Modifier.height(8.dp))
                    AppTextButton(
                        text = stringResource(R.string.profile_choose_photo),
                        onClick = { pickAvatar.launch(arrayOf("image/*")) }
                    )
                    if (avatar != null) {
                        AppTextButton(
                            text = stringResource(R.string.profile_remove_photo),
                            onClick = { avatar = null; error = null }
                        )
                    }
                }
            }
            ProfileField(
                label = stringResource(R.string.profile_nickname),
                value = nickname,
                onValueChange = { nickname = it.take(32); error = null }
            )
            ProfileField(
                label = stringResource(R.string.profile_account_id),
                value = accountId,
                onValueChange = { accountId = it.take(40); error = null }
            )
            AppTextButton(
                text = stringResource(R.string.profile_copy_id),
                onClick = { clipboard.setText(AnnotatedString(accountId)) }
            )
            Text(
                stringResource(R.string.profile_id_hint),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize
            )
            error?.let { Text(it, color = colors.danger, fontSize = LiyanType.caption.fontSize) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!reopen) {
                    AppTextButton(
                        text = stringResource(R.string.profile_skip),
                        onClick = { save(completed = false) }
                    )
                }
                AppTextButton(
                    text = stringResource(R.string.profile_save),
                    onClick = { save(completed = true) },
                    emphasized = true
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ProfileField(label: String, value: String, onValueChange: (String) -> Unit) {
    val colors = LocalLiyanColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = LiyanType.caption.fontSize) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedBorderColor = colors.brandDim,
            unfocusedBorderColor = colors.outlineSubtle,
            cursorColor = colors.brand
        ),
        modifier = Modifier.fillMaxWidth()
    )
}
