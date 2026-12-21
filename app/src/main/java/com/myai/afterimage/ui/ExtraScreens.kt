/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
@file:Suppress("ProduceStateDoesNotAssignValue") // 赋值写在 if 分支里，检测器只认无条件赋值；运行时一定赋值
package com.myai.afterimage.ui

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.data.db.CountdownEntity
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.AppTextButton
import com.myai.afterimage.ui.components.AppToast
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing
import com.myai.afterimage.ui.theme.columnsFor
import com.myai.afterimage.ui.theme.rememberWindowClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

/* ---------------------------------- 倒数日 ---------------------------------- */

@Composable
fun CountdownScreen(onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val repo = AppGraph.countdowns
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<CountdownEntity>>(emptyList()) }
    var adding by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CountdownEntity?>(null) }

    LaunchedEffect(Unit) { list = repo.all() }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            ScreenHeader(stringResource(R.string.countdown_title), onBack) {
                Text(
                    stringResource(R.string.countdown_add), color = colors.brand, fontSize = LiyanType.label.fontSize,
                    modifier = Modifier.clip(CircleShape).clickable { adding = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.countdown_empty), color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.countdown_empty_hint), color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
                    }
                }
            } else {
                LazyColumn(
                    // 大屏列表限宽 720dp 并居中（07 §6.1）；手机（<600dp）布局与改动前一致
                    Modifier.fillMaxSize().contentMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(list, key = { it.id }) { c ->
                        val view = repo.resolve(c)
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.md))
                                .background(colors.surface)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(c.title, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "${view.target}" + (if (c.yearly == 1) " · " + stringResource(R.string.countdown_yearly_suffix) else ""),
                                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                                )
                            }
                            Text(
                                when {
                                    view.daysLeft == 0L -> stringResource(R.string.countdown_today)
                                    view.daysLeft > 0 -> stringResource(R.string.countdown_days_left, view.daysLeft)
                                    else -> stringResource(R.string.countdown_days_past, -view.daysLeft)
                                },
                                color = if (view.daysLeft >= 0) colors.brandDim else colors.textTertiary,
                                fontSize = LiyanType.body.fontSize
                            )
                            Spacer(Modifier.width(6.dp))
                            // 原来是 30dp 的裸可点 Box（审计 H3：触控目标不足、也没有按钮语义）。
                            // 换 AppIconButton：视觉仍是 30dp，触控撑到 48dp，并带上"删除"名称与 Role.Button；
                            // 二次确认逻辑一字未动（这里仍然只是置 pendingDelete）
                            AppIconButton(
                                contentDescription = stringResource(R.string.countdown_delete),
                                onClick = { pendingDelete = c },
                                visualSize = 30.dp,
                                tint = colors.textTertiary
                            ) {
                                Icon(
                                    Icons.Rounded.Delete, contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        AddCountdownDialog(
            onDismiss = { adding = false },
            onSave = { title, date, yearly ->
                scope.launch {
                    repo.add(title, date, yearly, null)
                    list = repo.all()
                    adding = false
                }
            }
        )
    }

    pendingDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.countdown_delete_title), fontSize = LiyanType.bodyLarge.fontSize) },
            text = { Text(stringResource(R.string.countdown_delete_message, c.title), fontSize = LiyanType.label.fontSize) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repo.delete(c.id); list = repo.all(); pendingDelete = null }
                }) { Text(stringResource(R.string.countdown_delete), color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.countdown_keep), color = colors.textTertiary) }
            }
        )
    }
}

@Composable
private fun AddCountdownDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Boolean) -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().plusDays(30).toString()) }
    var yearly by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.textPrimary,
        title = { Text(stringResource(R.string.countdown_add_title), fontSize = LiyanType.bodyLarge.fontSize) },
        text = {
            Column {
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text(stringResource(R.string.countdown_name), fontSize = LiyanType.caption.fontSize) }, singleLine = true,
                    colors = darkField(), modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = date, onValueChange = { date = it },
                    label = { Text(stringResource(R.string.countdown_date_hint), fontSize = LiyanType.caption.fontSize) }, singleLine = true,
                    colors = darkField(), modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                // 原来是"点一下开关两个字就切"：无角色、无开关状态、可点区只有一行小字。
                // 这一行自带动画框里的标题布局，保留原视觉，只补 toggleable 语义与 48dp 行高
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = Sizes.touchTarget)
                        .toggleable(value = yearly, role = Role.Switch, onValueChange = { yearly = it })
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.countdown_yearly), color = colors.textPrimary, fontSize = LiyanType.body.fontSize, modifier = Modifier.weight(1f))
                    Text(
                        if (yearly) stringResource(R.string.countdown_on_short) else stringResource(R.string.countdown_off_short),
                        color = if (yearly) colors.success else colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && runCatching { LocalDate.parse(date) }.isSuccess,
                onClick = { onSave(title, date, yearly) }
            ) { Text(stringResource(R.string.countdown_save), color = colors.brand) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.countdown_cancel), color = colors.textTertiary) } }
    )
}

/* ---------------------------------- 相册 ---------------------------------- */

private data class PhotoItem(val uri: Uri, val name: String, val takenAt: Long)

private val photoTimeFmt = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA)

/**
 * 缩略图的可访问名称。
 *
 * 原来只报文件名（`IMG_20261206_143012.jpg`）：靠读屏的人既分不清哪张是哪张，
 * 也不知道它是照片还是别的什么。用日期 + "的照片"作名称（07 §5.3）。
 */
private fun photoDescription(context: android.content.Context, item: PhotoItem): String {
    val whenText = if (item.takenAt > 0L) photoTimeFmt.format(Date(item.takenAt)) else item.name
    return if (whenText.isBlank()) context.getString(R.string.photo_description)
    else context.getString(R.string.photo_description_at, whenText)
}

/** 点缩略图看大图：交给系统看图器，不在这里另造一套预览（07 §7：操作要有真实结果） */
private fun openPhoto(context: android.content.Context, uri: Uri): Boolean = runCatching {
    context.startActivity(
        android.content.Intent(android.content.Intent.ACTION_VIEW)
            .setDataAndType(uri, "image/*")
            .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    )
}.isSuccess

/**
 * 相册（只读）。
 *
 * 只读缩略图，不写、不改、不删 —— 和旧版的态度一致（旧版也刻意不申请写权限）。
 * 没做"扫描索引 + 收藏集"那套（那是旧版时光馆的地基，工程量另算），
 * 这里先给一个"能看见手机里的照片"的最小可信入口。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PhotosScreen(onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(hasPhotoPermission(context)) }
    var photos by remember { mutableStateOf<List<PhotoItem>>(emptyList()) }
    // 长按收藏：选中照片 + 现有收藏集
    var picked by remember { mutableStateOf<PhotoItem?>(null) }
    var collections by remember { mutableStateOf<List<com.myai.afterimage.data.db.MemCollectionEntity>>(emptyList()) }
    var notice by remember { mutableStateOf<String?>(null) }

    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
    }

    /*
     * 系统照片选择器（09 §3.2：优先系统 Photo Picker，别为了看一张照片去要广泛媒体权限）。
     *
     * 只在"还没授权"那一屏当第二条路出现：给了权限就走原来的网格，两者并存、互不替代。
     * picker 不可用时（API < 33 且没有 Google 的回退实现）hasSystemPhotoPicker 返回 false，
     * 这个按钮干脆不画，页面行为与改动前完全一样。
     */
    val pickerReady = remember { hasSystemPhotoPicker(context) }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        // 用户取消（uri == null）什么都不做；选到了就交给系统看图器，和点网格缩略图同一条路
        if (uri != null && !openPhoto(context, uri)) {
            notice = context.getString(R.string.photo_open_failed)
        }
    }

    LaunchedEffect(granted) {
        if (granted) photos = loadPhotos(context)
    }

    LaunchedEffect(picked) {
        if (picked != null) {
            collections = withContext(Dispatchers.IO) {
                runCatching { AppGraph.mem.all() }.getOrDefault(emptyList())
            }
        }
    }

    LaunchedEffect(notice) {
        if (notice != null) {
            kotlinx.coroutines.delay(1600)
            notice = null
        }
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            ScreenHeader(stringResource(R.string.photo_title), onBack) {
                val tip = notice
                if (tip != null) {
                    // 收藏结果原来是会自己消失的一行灰字：换成带 liveRegion 的轻提示，读屏会播报（07 §5.2 / §7）
                    AppToast(text = tip)
                } else {
                    Text(
                        stringResource(R.string.photo_count_hint, photos.size),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                    )
                }
            }

            // 相册网格列数：手机 = 原来的写死值 3，中屏 6、大屏 8（07 §6.1）
            val photoColumns = columnsFor(rememberWindowClass(), compact = 3, medium = 6, expanded = 8)
            when {
                !granted -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.photo_need_permission), color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                        Spacer(Modifier.height(6.dp))
                        Text(stringResource(R.string.photo_permission_note), color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            stringResource(R.string.photo_authorize), color = colors.bg, fontSize = LiyanType.label.fontSize,
                            modifier = Modifier.clip(CircleShape).background(colors.brand)
                                .clickable {
                                    ask.launch(photoPermission(context))
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        )
                        // 第二入口：不授权也能看一张。用现成的 AppTextButton（48dp 触控 + Role.Button），
                        // 只在系统确实有 Photo Picker 时出现，免得点了拿到的是文件选择器
                        if (pickerReady) {
                            Spacer(Modifier.height(Spacing.sm))
                            AppTextButton(
                                text = stringResource(R.string.photo_pick_one),
                                contentDescription = stringResource(R.string.photo_pick_one_desc),
                                onClick = {
                                    pickOne.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            )
                        }
                    }
                }

                photos.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.photo_empty), color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
                }

                else -> LazyVerticalGrid(
                    // 列数按窗口档位取（07 §6.1）：手机保留原来的 3 列（原写死值），中屏 6 列、大屏 8 列。
                    // rememberWindowClass() 读在本层，窗口宽度一变就触发重组、列数跟着换
                    columns = GridCells.Fixed(photoColumns),
                    // 大屏网格限宽 720dp 并居中；手机（<600dp）完全不变
                    modifier = Modifier.fillMaxSize().contentMaxWidth(),
                    contentPadding = PaddingValues(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(photos, key = { it.uri.toString() }) { item ->
                        val addToCollectionLabel = stringResource(R.string.photo_add_collection)
                        val bmp by produceState<Bitmap?>(null, item.uri) {
                            value = withContext(Dispatchers.IO) { thumbnail(context, item.uri) }
                        }
                        Box(
                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(Radius.xs))
                                .background(colors.surfaceRaised)
                                // 原来 onClick 是空的：缩略图看着可点，点了什么都不发生（03 §7.3）
                                .combinedClickable(
                                    onClickLabel = stringResource(R.string.photo_view_large),
                                    onLongClickLabel = addToCollectionLabel,
                                    onLongClick = { picked = item },
                                    onClick = {
                                        // 起不来就说一句：原来是 runCatching 静默吞掉，表现成"点了没反应"
                                        if (!openPhoto(context, item.uri)) {
                                            notice = context.getString(R.string.photo_open_failed)
                                        }
                                    }
                                )
                                .semantics {
                                    customActions = listOf(
                                        CustomAccessibilityAction(addToCollectionLabel) {
                                            picked = item
                                            true
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            bmp?.let {
                                Image(
                                    bitmap = it.asImageBitmap(),
                                    contentDescription = photoDescription(context, item),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }

        // 长按照片 → 收进收藏集（旧版「时光回忆」的核心动作）
        picked?.let { item ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { picked = null },
                containerColor = colors.surface,
                titleContentColor = colors.textPrimary,
                title = { Text(stringResource(R.string.photo_choose_collection), fontSize = LiyanType.bodyLarge.fontSize) },
                text = {
                    Column {
                        if (collections.isEmpty()) {
                            Text(stringResource(R.string.photo_no_collections_hint), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                        } else {
                            collections.forEach { c ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clip(RoundedCornerShape(Radius.sm))
                                        .clickable {
                                            scope.launch {
                                                // 写库失败不能报"已收进"：mem.add 抛异常 = 真失败，
                                                // 返回 false = 这张本来就在集里。原来两种都只说成功。
                                                val saved = withContext(Dispatchers.IO) {
                                                    runCatching {
                                                        AppGraph.mem.add(c.id, item.uri.toString(), item.name)
                                                    }
                                                }
                                                picked = null
                                                notice = saved.fold(
                                                    onSuccess = { added ->
                                                        if (added) "已收进「${c.name}」"
                                                        else "这张早就在「${c.name}」里了"
                                                    },
                                                    onFailure = { e ->
                                                        "没收进去：写入失败（${e.javaClass.simpleName}）"
                                                    }
                                                )
                                            }
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                ) {
                                    Text(c.name, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { picked = null }) { Text(stringResource(R.string.common_close), color = colors.brand) }
                }
            )
        }
    }
}

/**
 * 该要哪个相册权限。
 *
 * 只有在「系统和 targetSdk 都 ≥ 33」时才有 READ_MEDIA_IMAGES 这套细分权限；
 * targetSdk 28 的包在 Android 16 上仍然是旧的 READ_EXTERNAL_STORAGE ——
 * 之前只看系统版本，切到 28 之后会去要一个根本不存在的权限，然后永远"没授权"。
 */
private fun photoPermission(context: android.content.Context): String =
    if (Build.VERSION.SDK_INT >= 33 && context.applicationInfo.targetSdkVersion >= 33)
        Manifest.permission.READ_MEDIA_IMAGES
    else Manifest.permission.READ_EXTERNAL_STORAGE

private fun hasPhotoPermission(context: android.content.Context): Boolean {
    return context.checkSelfPermission(photoPermission(context)) == PackageManager.PERMISSION_GRANTED
}

/**
 * 系统照片选择器到底能不能用（09 §3.2）。
 *
 * 为什么不直接调 `ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(...)`：
 * 这个方法在 activity 1.8 → 1.9 之间改过签名（无参 → 要 Context），当前依赖 1.9.3，
 * 写死任一版本的静态调用都会在下一次升级时编译不过。这里只按系统语义自检两条：
 *  1. API 33+ 的 `android.provider.action.PICK_IMAGES` 有 Activity 接；
 *  2. 低版本上 Google 的照片选择器回退实现（`com.google.android.gms.provider.action.PICK_IMAGES`）在。
 * 两条都不成立就返回 false —— 调用点据此不画入口，继续走老路（权限 + MediaStore 网格）。
 *
 * 注意：`ActivityResultContracts.PickVisualMedia` 本身在都不成立时会退化成 `ACTION_OPEN_DOCUMENT`
 * （完整文件选择器）。那不是"照片选择器"，不该冒充，所以这里自己判一次。
 */
private fun hasSystemPhotoPicker(context: android.content.Context): Boolean {
    val pm = context.packageManager
    if (Build.VERSION.SDK_INT >= 33) {
        if (pm.resolveActivity(android.content.Intent("android.provider.action.PICK_IMAGES").setType("image/*"), 0) != null) {
            return true
        }
    }
    val fallback = android.content.Intent("com.google.android.gms.provider.action.PICK_IMAGES")
        .setPackage("com.google.android.gms")
        .setType("image/*")
    return pm.resolveActivity(fallback, 0) != null
}

private fun loadPhotos(context: android.content.Context): List<PhotoItem> {
    val out = ArrayList<PhotoItem>()
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.DATE_TAKEN
    )
    runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection, null, null,
            "${MediaStore.Images.Media.DATE_TAKEN} DESC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            while (c.moveToNext() && out.size < 300) {
                val id = c.getLong(idCol)
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                out += PhotoItem(uri, c.getString(nameCol) ?: "", c.getLong(dateCol))
            }
        }
    }
    return out
}

private fun thumbnail(context: android.content.Context, uri: Uri): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 29) {
        context.contentResolver.loadThumbnail(uri, android.util.Size(240, 240), null)
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Thumbnails.getThumbnail(
            context.contentResolver, ContentUris.parseId(uri),
            MediaStore.Images.Thumbnails.MINI_KIND, null
        )
    }
}.getOrNull()

/* ---------------------------------- 通用 ---------------------------------- */

@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    // 顶栏统一到 AppTopBarSolid（B 族：42dp 实心圆返回 + 16dp×10dp 内边距 + 12dp + 17sp Medium）。
    // 只替换本函数的实现：签名一字未动，倒数日 / 题库 / 相册三处调用点不需要改；
    // 原来手写的 AppIconButton(42dp) + 12dp + Text(17sp Medium) + 权重占位 + trailing，
    // 与组件内部的节点顺序、间距、字号字重逐项相同（trailing 走 actions 插槽，仍然贴行尾）。
    AppTopBarSolid(title = title, onBack = onBack, actions = { trailing() })
}

@Composable
private fun darkField(): androidx.compose.material3.TextFieldColors {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedBorderColor = colors.brandDim,
        unfocusedBorderColor = colors.outlineSubtle,
        focusedLabelColor = colors.brandDim,
        unfocusedLabelColor = colors.textTertiary,
        cursorColor = colors.brand
    )
}
