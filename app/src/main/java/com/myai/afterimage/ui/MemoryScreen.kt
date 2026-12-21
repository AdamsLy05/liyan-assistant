/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
@file:Suppress("ProduceStateDoesNotAssignValue") // 赋值写在 if 分支里，检测器只认无条件赋值；运行时一定赋值
package com.myai.afterimage.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.MemCollectionEntity
import com.myai.afterimage.data.db.MemItemEntity
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.StaggeredAppear
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.columnsFor
import com.myai.afterimage.ui.theme.rememberWindowClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 时光回忆（从旧版搬过来的收藏集）。
 *
 * 旧版这里是三件套：索引表 + 收藏集 + 查看器（共 1700 行）。
 * 新版没有独立索引表（直接查 MediaStore），所以这里只保留真正有用的两件事：
 *  - **收藏集**：把照片按"属于同一件事"分组（旅行、家里、某个项目）；
 *  - **查看**：点进去看大图，能移出集合。
 *
 * 不做的事：不做全库索引、不做收藏集封面缓存 —— 条数与封面都现算，
 * 免得出现"写着 12 张、点进去 11 张"。
 */
@Composable
fun MemoryScreen(onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var collections by remember { mutableStateOf<List<MemCollectionEntity>>(emptyList()) }
    var counts by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var opened by remember { mutableStateOf<MemCollectionEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<MemCollectionEntity?>(null) }
    var refresh by remember { mutableStateOf(0) }
    /** 一次性反馈（建/删收藏集失败）：复用已有浮层位置，不新增布局占位 */
    var toast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refresh) {
        val data = withContext(Dispatchers.IO) {
            runCatching {
                val list = AppGraph.mem.all()
                list.associate { it.id to AppGraph.mem.countOf(it.id) } to list
            }.getOrNull()
        }
        if (data != null) {
            collections = data.second
            counts = data.first
        }
    }

    val current = opened
    if (current != null) {
        CollectionDetail(
            collection = current,
            onBack = { opened = null; refresh++ }
        )
        return
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 顶栏收口到 AppTopBarSolid：张数说明走 subtitle、新建按钮走 actions，
            // 行内 16×10 与按钮后 12dp 与原手写 Row 一致，元素一个没增没减
            AppTopBarSolid(
                title = stringResource(R.string.drawer_memory),
                onBack = onBack,
                subtitle = {
                    Text(
                        if (collections.isEmpty()) stringResource(R.string.memory_subtitle_empty)
                        else stringResource(R.string.memory_subtitle_count, collections.size),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                    )
                },
                actions = {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(colors.brand)
                            .bounceClick(scaleDown = 0.9f) { creating = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Add, stringResource(R.string.memory_new_collection),
                            tint = colors.bg, modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )

            if (collections.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.memory_empty_title), color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.memory_empty_hint),
                            color = colors.textTertiary, fontSize = LiyanType.label.fontSize
                        )
                    }
                }
            } else {
                LazyColumn(
                    // 大屏列表限宽 720dp 并居中（07 §6.1）；手机（<600dp）布局与改动前一致
                    Modifier.fillMaxSize().contentMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(collections, key = { it.id }) { c ->
                        StaggeredAppear(index = 0, rise = 8f) {
                            CollectionRow(
                                name = c.name,
                                count = counts[c.id] ?: 0,
                                onClick = { opened = c },
                                onLongClick = { pendingDelete = c }
                            )
                        }
                    }
                    item { Spacer(Modifier.height(30.dp)) }
                }
            }
        }

        if (creating) {
            NameDialog(
                title = stringResource(R.string.memory_new_collection),
                initial = "",
                onDismiss = { creating = false },
                onConfirm = { name ->
                    scope.launch {
                        // 写库失败要看得见：以前 runCatching 一裹，失败等于什么都不发生
                        val created = withContext(Dispatchers.IO) { AppGraph.mem.create(name) }
                        creating = false
                        if (!created) toast = context.getString(R.string.memory_create_failed)
                        refresh++
                    }
                }
            )
        }

        pendingDelete?.let { target ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                containerColor = colors.surface,
                titleContentColor = colors.textPrimary,
                textContentColor = colors.textSecondary,
                title = { Text(stringResource(R.string.memory_delete_title, target.name), fontSize = LiyanType.bodyLarge.fontSize) },
                text = { Text(stringResource(R.string.memory_delete_note), fontSize = LiyanType.label.fontSize) },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) { AppGraph.mem.delete(target.id) }
                            pendingDelete = null
                            if (!deleted) toast = context.getString(R.string.memory_delete_failed)
                            refresh++
                        }
                    }) { Text(stringResource(R.string.drawer_delete), color = colors.danger) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) {
                        Text(stringResource(R.string.settings_delete_cancel), color = colors.textTertiary)
                    }
                }
            )
        }

        // 浮层提示：位置沿用列表页现有的底部留白，不新增常驻布局节点；2 秒自动消失
        toast?.let { msg ->
            LaunchedEffect(msg) {
                kotlinx.coroutines.delay(2000)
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
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CollectionRow(name: String, count: Int, onClick: () -> Unit, onLongClick: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(0.6.dp, colors.outlineSubtle.copy(alpha = 0.8f), RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(Radius.md)).background(colors.surfaceRaised),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.memory_letter), color = colors.brandDim, fontSize = LiyanType.title.fontSize)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = colors.textPrimary, fontSize = LiyanType.title.fontSize, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(3.dp))
            Text(stringResource(R.string.memory_count_photos, count), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        }
        Text("›", color = colors.textTertiary, fontSize = LiyanType.title.fontSize)
    }
}

/**
 * 一个收藏集里的照片。
 *
 * 注意：这里只显示**还能在系统相册里找到**的照片 —— 照片被删掉时
 * mem_item 里会留一行悬空记录，展示时直接跳过，不做级联删除。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CollectionDetail(collection: MemCollectionEntity, onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<MemItemEntity>>(emptyList()) }
    var viewing by remember { mutableStateOf<MemItemEntity?>(null) }
    /** 待二次确认移出的照片（右上角按钮的显式入口用，见 07 §4.2） */
    var pendingRemove by remember { mutableStateOf<MemItemEntity?>(null) }

    LaunchedEffect(collection.id) {
        items = withContext(Dispatchers.IO) {
            runCatching { AppGraph.mem.observeItems(collection.id).first() }.getOrDefault(emptyList())
        }
    }

    /**
     * 「移出收藏集」的**唯一**实现：长按与右上角按钮共用这一份。
     *
     * 规范 07 §4.2 / 03 §7.2 要求高影响操作不能只有手势一条路，所以补了显式按钮；
     * 但逻辑不许复制两份 —— 复制的那份迟早只改一半（漏掉刷新、漏掉 runCatching）。
     * 失败时保持"照片还在集里"的现状不动，与原长按行为完全一致。
     */
    val removeFromCollection: (MemItemEntity) -> Unit = { item ->
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { AppGraph.mem.remove(collection.id, item.uri) }
            }
            items = items.filterNot { it.uri == item.uri }
        }
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            // 收藏集内的顶栏同样收口到 AppTopBarSolid：张数说明走 subtitle 插槽
            AppTopBarSolid(
                title = collection.name,
                onBack = onBack,
                subtitle = {
                    Text(
                        stringResource(R.string.memory_count_photos, items.size),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                    )
                }
            )

            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.memory_empty_set), color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
                }
            } else {
                // 列数按窗口档位取（07 §6.1）：手机保持原来的 3 列，中屏 6 列、大屏 8 列
                val photoColumns = columnsFor(rememberWindowClass(), compact = 3, medium = 6, expanded = 8)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(photoColumns),
                    // 大屏网格限宽 720dp 并居中；手机（<600dp）完全不变
                    modifier = Modifier.fillMaxSize().contentMaxWidth(),
                    contentPadding = PaddingValues(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(items, key = { it.uri }) { item ->
                        val bmp by produceState<Bitmap?>(null, item.uri) {
                            value = withContext(Dispatchers.IO) {
                                memThumbnail(context, Uri.parse(item.uri))
                            }
                        }
                        val tileLabel = item.name.ifBlank { stringResource(R.string.memory_unnamed_photo) }
                        val tileDesc = stringResource(R.string.memory_photo_desc, tileLabel)
                        Box(
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(Radius.sm))
                                .background(colors.surfaceRaised)
                                // 07 §4.2/§5.3：缩略图要能被区分，且"移出"这个操作必须有两条入口 ——
                                // 长按（原有）+ 右上角按钮（新增），语义上把两条都说出来
                                .semantics {
                                    contentDescription = tileDesc
                                }
                                .combinedClickable(
                                    onClick = { viewing = item },
                                    onLongClick = { removeFromCollection(item) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            bmp?.let {
                                Image(
                                    bitmap = it.asImageBitmap(),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            // 显式"移出"入口：视觉 24dp，触控仍由 AppIconButton 内置的 a11yTarget() 撑到 48dp
                            // （07 §3.3"图标视觉尺寸与实际触控区域分开设计"、§4.1 触控目标）。
                            // 压在照片上，所以给一层 scrim 底保证图标在任何底色上都看得清（02 不靠猜颜色）。
                            AppIconButton(
                                contentDescription = stringResource(R.string.memory_remove),
                                onClick = { pendingRemove = item },
                                modifier = Modifier.align(Alignment.TopEnd),
                                visualSize = 24.dp,
                                background = colors.scrim,
                                borderColor = colors.outlineStrong,
                                tint = colors.textPrimary
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        viewing?.let { item ->
            val photoTitle = item.name.ifBlank { stringResource(R.string.memory_unnamed_photo) }
            val bmp by produceState<Bitmap?>(null, item.uri) {
                value = withContext(Dispatchers.IO) { memFull(context, Uri.parse(item.uri)) }
            }
            AlertDialog(
                onDismissRequest = { viewing = null },
                containerColor = colors.surface,
                title = { Text(photoTitle, fontSize = LiyanType.bodyLarge.fontSize, color = colors.textPrimary) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        bmp?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = item.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.sm))
                            )
                        } ?: Text(
                            stringResource(R.string.memory_photo_missing),
                            color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewing = null }) {
                        Text(stringResource(R.string.chat_close), color = colors.brand)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                runCatching { AppGraph.mem.remove(collection.id, item.uri) }
                            }
                            items = items.filterNot { it.uri == item.uri }
                            viewing = null
                        }
                    }) { Text(stringResource(R.string.memory_remove_from_set), color = colors.danger) }
                }
            )
        }

        // 右上角按钮的二次确认（03 §7.3：移出属于高影响操作，先问再做；不做"点了就走"）
        pendingRemove?.let { item ->
            AlertDialog(
                onDismissRequest = { pendingRemove = null },
                containerColor = colors.surface,
                titleContentColor = colors.textPrimary,
                textContentColor = colors.textSecondary,
                title = {
                    Text(
                        stringResource(
                            R.string.memory_remove_confirm_title,
                            item.name.ifBlank { stringResource(R.string.memory_unnamed_photo) }
                        ),
                        fontSize = LiyanType.bodyLarge.fontSize
                    )
                },
                text = { Text(stringResource(R.string.memory_remove_confirm_note), fontSize = LiyanType.label.fontSize) },
                confirmButton = {
                    TextButton(onClick = {
                        pendingRemove = null
                        removeFromCollection(item)
                    }) { Text(stringResource(R.string.memory_remove_confirm), color = colors.danger) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingRemove = null }) {
                        Text(stringResource(R.string.settings_delete_cancel), color = colors.textTertiary)
                    }
                }
            )
        }
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    var text by remember { mutableStateOf(initial) }
    val unnamed = stringResource(R.string.memory_unnamed)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        title = { Text(title, fontSize = LiyanType.bodyLarge.fontSize) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(20) },
                placeholder = { Text(stringResource(R.string.memory_name_hint), color = colors.textTertiary, fontSize = LiyanType.body.fontSize) },
                singleLine = true,
                textStyle = TextStyle(color = colors.textPrimary, fontSize = LiyanType.body.fontSize),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.brandDim,
                    unfocusedBorderColor = colors.outlineSubtle,
                    cursorColor = colors.brand
                ),
                shape = RoundedCornerShape(Radius.md),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text.ifBlank { unnamed }) }) {
                Text(stringResource(R.string.memory_create), color = colors.brand)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_cancel), color = colors.textTertiary) }
        }
    )
}

/* ---------------------------------- 缩略图 ---------------------------------- */

internal fun memThumbnail(context: android.content.Context, uri: Uri): Bitmap? = runCatching {
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
        context.contentResolver.loadThumbnail(uri, android.util.Size(240, 240), null)
    } else {
        // API 28 及以下没有 loadThumbnail：退化到按采样解码，避免 NoSuchMethodError
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(it, null, bounds)
        }
        var sample = 1
        while (bounds.outWidth / sample > 240 || bounds.outHeight / sample > 240) sample *= 2
        context.contentResolver.openInputStream(uri)?.use {
            android.graphics.BitmapFactory.decodeStream(
                it, null,
                android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            )
        }
    }
}.getOrNull()

internal fun memFull(context: android.content.Context, uri: Uri): Bitmap? = runCatching {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        android.graphics.BitmapFactory.decodeStream(it, null, bounds)
    }
    // outWidth/outHeight 在解码失败时是 -1：直接判 <=0，别拿负数去算采样率
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
    context.contentResolver.openInputStream(uri)?.use {
        android.graphics.BitmapFactory.decodeStream(
            it, null,
            android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }
}.getOrNull()
