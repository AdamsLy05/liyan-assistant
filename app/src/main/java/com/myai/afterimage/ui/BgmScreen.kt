/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.system.BgmPlayer
import com.myai.afterimage.ui.components.AppTopBar
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Radius

/**
 * 背景音乐页。
 *
 * 只做三件事：挑歌（从手机里选）、放/停、删掉。
 * 不做播放列表拖拽、不做歌词、不做后台常驻 —— 它是"写记录时的背景"，不是音乐播放器。
 */
@Composable
fun BgmScreen(onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current
    var tracks by remember { mutableStateOf(AppGraph.prefs.bgmList()) }
    /** 添加失败的那一句：占用副标题同一行，不新增界面节点 */
    var notice by remember { mutableStateOf<String?>(null) }
    val playing by BgmPlayer.playing.collectAsStateWithLifecycle()
    val current by BgmPlayer.currentTitle.collectAsStateWithLifecycle()

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        // 长期读权限拿不到 = 重启后这首放不出来。原来这里静默忽略，等于假装添加成功
        val persisted = runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }.isSuccess
        val name = runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
            }
        }.getOrNull() ?: context.getString(R.string.bgm_unnamed)
        // addBgm 返回 false = 本地列表读不出来（写进去会把整份列表覆盖），这时不算加成功
        val added = AppGraph.prefs.addBgm(uri.toString(), name.removeSuffix(".mp3").removeSuffix(".flac"))
        tracks = AppGraph.prefs.bgmList()
        notice = when {
            !added -> context.getString(R.string.bgm_add_failed_list)
            !persisted -> context.getString(R.string.bgm_add_failed_perm)
            else -> null
        }
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏统一到 AppTopBar：原来手写 Row + AppBackButton + 12dp + 加权 Column（标题/副标题）
            // + 右侧「添加」。数字与结构逐个搬进组件，右上的「添加」走 actions 槽，不删不缩。
            AppTopBar(
                title = stringResource(R.string.drawer_bgm),
                onBack = onBack,
                subtitle = {
                    Text(
                        // 失败提示优先：添加出问题时不能还显示"正在放：…"当作一切正常
                        notice ?: (if (current.isBlank()) stringResource(R.string.bgm_hint)
                        else if (playing) stringResource(R.string.bgm_now_playing, current)
                        else stringResource(R.string.bgm_paused, current)),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            ) {
                Text(
                    stringResource(R.string.settings_add),
                    color = colors.brand, fontSize = LiyanType.label.fontSize,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { pick.launch(arrayOf("audio/*")) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            if (tracks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Rounded.MusicNote, contentDescription = null,
                            tint = colors.textTertiary.copy(alpha = 0.5f), modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.bgm_empty_title), color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.bgm_empty_hint),
                            color = colors.textTertiary, fontSize = LiyanType.label.fontSize, lineHeight = 19.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(tracks, key = { it.first }) { (uri, title) ->
                        val isCurrent = title == current
                        // semantics 的 lambda 不是 @Composable，状态文案先取好
                        val playState = if (isCurrent && playing) stringResource(R.string.bgm_state_playing)
                        else stringResource(R.string.bgm_state_paused)
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.md))
                                .background(colors.surface)
                                .border(
                                    if (isCurrent) 0.8.dp else 0.6.dp,
                                    if (isCurrent) colors.brandDim.copy(alpha = 0.6f)
                                    else colors.outlineSubtle.copy(alpha = 0.8f),
                                    RoundedCornerShape(Radius.md)
                                )
                                .clickable {
                                    if (isCurrent) {
                                        if (playing) BgmPlayer.pause() else BgmPlayer.resume()
                                    } else {
                                        BgmPlayer.play(context, Uri.parse(uri), title)
                                    }
                                }
                                // 07 §5.2：一整行合成一个语义节点，并把"正在播放/已暂停"直接念出来
                                // （图标本身是装饰，contentDescription 保持 null）
                                .semantics(mergeDescendants = true) {
                                    stateDescription = playState
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(if (isCurrent && playing) colors.brand else colors.surfaceRaised),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (isCurrent && playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isCurrent && playing) colors.bg else colors.brandDim,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                title,
                                color = colors.textPrimary, fontSize = LiyanType.body.fontSize,
                                modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                Modifier.size(32.dp).bounceClick(scaleDown = 0.86f) {
                                    // 删不掉就别装作删掉了
                                    notice = if (AppGraph.prefs.removeBgm(uri)) null
                                    else context.getString(R.string.bgm_delete_failed)
                                    if (isCurrent) BgmPlayer.stop()
                                    tracks = AppGraph.prefs.bgmList()
                                },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.bgm_remove),
                                    tint = colors.textTertiary, modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(30.dp)) }
                }
            }
        }
    }
}
