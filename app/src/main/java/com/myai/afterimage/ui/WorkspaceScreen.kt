/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
@file:Suppress("ProduceStateDoesNotAssignValue") // 赋值写在 if 分支里，检测器只认无条件赋值；运行时一定赋值
package com.myai.afterimage.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.myai.afterimage.R
import com.myai.afterimage.domain.Skills
import com.myai.afterimage.domain.Workspace
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.StaggeredAppear
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.Radius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 工作区。
 *
 * 「它到底交付了什么」必须看得见 —— 否则助手说"报告已经生成在工作区"，
 * 用户还得自己开文件管理器去找。这里两页：
 *  - **产物**：workspace 下的文件，点开预览（文本/图片），可以分享出去；
 *  - **技能**：skills 目录里的 md，点开看内容，能一键建一份样板。
 *
 * 不做删除：删文件这件事这个 App 从头到尾没给入口（工具层也没有），
 * 用户真想删就用系统文件管理器。
 */
@Composable
fun WorkspaceScreen(onBack: () -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) }
    var tick by remember { mutableStateOf(0) }
    var preview by remember { mutableStateOf<File?>(null) }
    /** 「建一份样板」写失败过：复用空态里那一行说明，不新增界面节点 */
    var sampleError by remember { mutableStateOf(false) }

    // 目录扫描放 IO：工作区里可能塞了几百个产物，主线程遍历会卡住页面进场
    val items by produceState(emptyList<Workspace.Item>(), tick, tab) {
        value = if (tab == 0) withContext(Dispatchers.IO) { Workspace.list() } else emptyList()
    }
    val skills by produceState(emptyList<File>(), tick, tab) {
        value = if (tab == 1) withContext(Dispatchers.IO) { Skills.list() } else emptyList()
    }

    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Workspace.ensure() } }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏统一到 AppTopBarSolid（B 族：42dp 实心圆返回 + 16dp×10dp 内边距 + 12dp + 17sp Medium）：
            // 路径副标题走 subtitle 插槽、刷新按钮走 actions 插槽，全部原样搬过去，像素位置不变
            AppTopBarSolid(
                title = "工作区",
                onBack = onBack,
                subtitle = {
                    Text(
                        Workspace.root().absolutePath,
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .bounceClick(scaleDown = 0.86f) { tick++ },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.common_refresh),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )

            TabRow(tab = tab, onPick = { tab = it; tick++ })

            Spacer(Modifier.height(6.dp))

            when (tab) {
                0 -> if (items.isEmpty()) {
                    EmptyBox(
                        title = "还没有产物",
                        note = "让助手干点活试试，比如「把 Download 里的截图按日期整理到工作区」。"
                    )
                } else {
                    LazyColumn(
                        // 大屏列表限宽 720dp 并居中（07 §6.1）；手机（<600dp）布局与改动前一致
                        Modifier.fillMaxSize().contentMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items, key = { it.file.absolutePath }) { item ->
                            StaggeredAppear(index = 0, rise = 10f) {
                                ArtifactRow(
                                    item = item,
                                    onOpen = { if (!item.isDir) preview = item.file },
                                    onShare = { share(context, item.file) }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(30.dp)) }
                    }
                }

                else -> if (skills.isEmpty()) {
                    EmptyBox(
                        title = "还没有技能",
                        note = if (sampleError)
                            "样板没写进去：技能目录不可写（可能是存储满了）"
                        else "技能是 skills 里的 md 文件：写清「什么时候、按什么步骤做」，助手照着执行。"
                    ) {
                        Box(
                            Modifier.clip(CircleShape)
                                .background(Brush.horizontalGradient(listOf(colors.brand, colors.brandDim)))
                                .bounceClick(scaleDown = 0.94f) {
                                    scope.launch {
                                        // ensureSample 返回 null = 没写成。原来照样刷新，
                                        // 界面上看起来"点了没反应"，用户不知道是失败
                                        val sample = withContext(Dispatchers.IO) { Skills.ensureSample() }
                                        sampleError = sample == null
                                        tick++
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                        ) {
                            Text(stringResource(R.string.workspace_create_sample), color = colors.bg, fontSize = LiyanType.label.fontSize)
                        }
                    }
                } else {
                    LazyColumn(
                        // 大屏列表限宽 720dp 并居中（07 §6.1）；手机（<600dp）布局与改动前一致
                        Modifier.fillMaxSize().contentMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(
                                "这些 md 会被读进系统提示，最多 12 个、每个 1200 字。",
                                color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp
                            )
                        }
                        items(skills, key = { it.absolutePath }) { f ->
                            StaggeredAppear(index = 0, rise = 10f) {
                                ArtifactRow(
                                    item = Workspace.Item(f, "skills/${f.name}", false, f.length(), f.lastModified()),
                                    onOpen = { preview = f },
                                    onShare = { share(context, f) }
                                )
                            }
                        }
                        item { Spacer(Modifier.height(30.dp)) }
                    }
                }
            }
        }

        preview?.let { file ->
            PreviewDialog(file = file, onDismiss = { preview = null }, onShare = { share(context, file) })
        }
    }
}

/* ---------------------------------- 小组件 ---------------------------------- */

@Composable
private fun TabRow(tab: Int, onPick: (Int) -> Unit) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = 0.7f))
            .padding(3.dp)
    ) {
        listOf("产物", "技能").forEachIndexed { i, label ->
            val active = tab == i
            Box(
                Modifier.weight(1f)
                    .clip(CircleShape)
                    .background(if (active) colors.surfaceRaised else colors.surface.copy(alpha = 0f))
                    // Tab 需要"角色 + 选中状态"一起给全；原来是纯视觉底色（07 §5.1 / §2.2）
                    .selectable(selected = active, role = Role.Tab, onClick = { onPick(i) })
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (active) colors.textPrimary else colors.textTertiary,
                    fontSize = LiyanType.label.fontSize
                )
            }
        }
    }
}

@Composable
private fun ArtifactRow(
    item: Workspace.Item,
    onOpen: () -> Unit,
    onShare: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(
                Brush.verticalGradient(listOf(colors.surface, colors.surfaceRaised.copy(alpha = 0.35f)))
            )
            .border(0.6.dp, colors.outlineSubtle.copy(alpha = 0.6f), RoundedCornerShape(Radius.md))
            .bounceClick(scaleDown = 0.985f, onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(Radius.sm))
                .background(colors.surfaceRaised.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                when {
                    item.isDir -> Icons.Rounded.Folder
                    isImage(item.file) -> Icons.Rounded.Image
                    else -> Icons.Rounded.Description
                },
                contentDescription = null,
                tint = colors.brandDim,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.file.name,
                color = colors.textPrimary, fontSize = LiyanType.label.fontSize,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                buildString {
                    append(item.rel)
                    if (!item.isDir) append(" · ").append(Workspace.humanSize(item.size))
                },
                color = colors.textTertiary, fontSize = LiyanType.caption.fontSize,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (!item.isDir) {
            Box(
                Modifier.size(30.dp).bounceClick(scaleDown = 0.86f, onClick = onShare),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.common_share),
                    tint = colors.textTertiary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyBox(title: String, note: String, action: (@Composable () -> Unit)? = null) {
    val colors = LocalLiyanColors.current
    Box(Modifier.fillMaxSize().padding(horizontal = 30.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize)
            Spacer(Modifier.height(8.dp))
            Text(note, color = colors.textTertiary, fontSize = LiyanType.label.fontSize, lineHeight = 19.sp)
            if (action != null) {
                Spacer(Modifier.height(18.dp))
                action()
            }
        }
    }
}

@Composable
private fun PreviewDialog(file: File, onDismiss: () -> Unit, onShare: () -> Unit) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val text by produceState<String?>(null, file) {
        value = withContext(Dispatchers.IO) {
            when {
                isImage(file) -> null
                file.length() > 512 * 1024 -> "（文件 ${Workspace.humanSize(file.length())}，太大不在这里预览）"
                else -> runCatching { file.readText() }.getOrElse { "（读不出来：${it.javaClass.simpleName}）" }
                    .let { if (it.length > 6000) it.take(6000) + "\n…（已截断）" else it }
            }
        }
    }
    val bitmap by produceState<Bitmap?>(null, file) {
        value = if (isImage(file)) withContext(Dispatchers.IO) { decodeScaled(file) } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(file.name, fontSize = LiyanType.bodyLarge.fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = file.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm))
                    )
                } else {
                    Text(
                        text ?: "…",
                        color = colors.textSecondary,
                        fontSize = LiyanType.caption.fontSize,
                        lineHeight = 17.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onShare) { Text(stringResource(R.string.common_share), color = colors.brand) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close), color = colors.textTertiary) }
        }
    )
}

/* ---------------------------------- 文件工具 ---------------------------------- */

private fun isImage(file: File): Boolean {
    val n = file.name.lowercase()
    return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg") ||
        n.endsWith(".webp") || n.endsWith(".gif") || n.endsWith(".bmp")
}

private fun decodeScaled(file: File): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / sample > 1400 || bounds.outHeight / sample > 1400) sample *= 2
    BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

/** 分享出去：走 FileProvider，别用 file:// （Android 7 起直接抛 FileUriExposed） */
private fun share(context: Context, file: File) {
    if (!file.isFile) return
    runCatching {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
        val mime = when {
            isImage(file) -> "image/*"
            file.name.endsWith(".md") || file.name.endsWith(".txt") -> "text/plain"
            file.name.endsWith(".json") -> "application/json"
            file.name.endsWith(".zip") -> "application/zip"
            else -> "*/*"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享 ${file.name}"))
    }
}
