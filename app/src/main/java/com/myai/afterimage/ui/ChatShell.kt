/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.myai.afterimage.ui.theme.Radius
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.data.db.MessageEntity
import com.myai.afterimage.ui.components.AuroraBackground
import com.myai.afterimage.ui.components.DateRule
import com.myai.afterimage.ui.components.Hairline
import com.myai.afterimage.ui.components.StaggeredAppear
import com.myai.afterimage.ui.components.TaskCard
import com.myai.afterimage.provider.ChatAttachment
import com.myai.afterimage.ui.components.MessageIntent
import com.myai.afterimage.ui.components.MessageSticker
import com.myai.afterimage.ui.components.PendingAttachmentCard
import com.myai.afterimage.ui.components.SentAttachmentGrid
import com.myai.afterimage.ui.components.ThinkingDots
import com.myai.afterimage.ui.components.TypingCursor
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.AppGraph
import com.myai.afterimage.R
import com.myai.afterimage.ui.components.a11yTarget
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.BottomSheetPanel
import com.myai.afterimage.ui.components.Reveal
import com.myai.afterimage.ui.components.RevealNature
import com.myai.afterimage.ui.theme.LiyanColors
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.viewmodel.ChatViewModel
import com.myai.afterimage.domain.ConfirmDecision
import com.myai.afterimage.system.SensoryEvent
import com.myai.afterimage.system.SensoryOrchestrator

private data class QueuedChatDraft(
    val text: String,
    val attachments: List<ChatAttachment>
)

/**
 * 首屏 = 聊天页。
 *
 * 这一版的重点不是功能（功能上一版已通），而是"看着顺"：
 *  - 底色不再是纯色块，而是纵向渐变 + 三团缓慢漂移的月晕（AuroraBackground）；
 *  - 列表上下边缘渐隐，滚动时不会有硬切口；
 *  - 气泡改非对称圆角 + 极淡渐变，助手一侧有月点头像；
 *  - 输入舱随行数长高（旧版固定 52dp，多行会被切），聚焦时描边渐亮；
 *  - 发送钮在"发送/停止"之间做缩放淡入切换，忙碌时外圈呼吸。
 * 空态与建议卡收进同一个滚动区域，避免旧版"建议列表把输入栏顶上顶下"的跳动。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatShell(
    vm: ChatViewModel,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit = {},
    wallpaperUri: String? = null,
    wallpaperDim: Float = 0.55f,
    hiddenModules: Set<String> = emptySet(),
    customPages: List<org.json.JSONObject> = emptyList(),
    onOpenCustomPage: (org.json.JSONObject) -> Unit = {},
    bottomBarInset: Dp = 0.dp
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val motion = com.myai.afterimage.ui.theme.LocalMotion.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val appContext = androidx.compose.ui.platform.LocalContext.current

    /** 收键盘：抽屉/二级页盖上来时，键盘还支着最难看 */
    fun hideIme() {
        runCatching { keyboard?.hide() }
        focusManager.clearFocus()
    }

    /**
     * 返回键不再在这里处理。
     *
     * 03 §9.3：避免多个 BackHandler 抢同一事件。以前这里挂"抽屉优先 + 再按一次退出"，
     * MainActivity 又挂"路由退栈"，两者互相抢占 —— 结果是抽屉开着时按返回可能直接退出，
     * 或一次返回连关两层。现在统一由 `ui/nav/LiyanBackHandler` 按
     * 覆盖层 → 抽屉 → 路由栈 → 根页面 的顺序决策。
     */
    val messages by vm.messages.collectAsStateWithLifecycle()
    val streaming by vm.streaming.collectAsStateWithLifecycle()
    val reasoning by vm.reasoning.collectAsStateWithLifecycle()
    val editingId by vm.editingId.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val conversations by vm.conversationList.collectAsStateWithLifecycle()
    val conversationId by vm.conversationId.collectAsStateWithLifecycle()
    val pendingConfirm by vm.pendingConfirm.collectAsStateWithLifecycle()
    val authorizations by vm.authorizations.collectAsStateWithLifecycle()
    val toolLog by vm.toolLog.collectAsStateWithLifecycle()
    val toolSteps by vm.toolSteps.collectAsStateWithLifecycle()
    val lastWrite by vm.lastWrite.collectAsStateWithLifecycle()
    val optimizing by vm.optimizing.collectAsStateWithLifecycle()
    val activeModel by vm.activeModel.collectAsStateWithLifecycle()
    val providerStatus by vm.providerStatus.collectAsStateWithLifecycle()
    val taskNotice by vm.taskNotice.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var hadBusy by remember { mutableStateOf(false) }
    LaunchedEffect(busy) {
        if (!hadBusy && busy) SensoryOrchestrator.emit(context, SensoryEvent.TASK_STARTED)
        if (hadBusy && !busy) SensoryOrchestrator.emit(context, SensoryEvent.MESSAGE_COMPLETE)
        hadBusy = busy
    }
    var lastError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(error) {
        if (error != null && error != lastError) SensoryOrchestrator.emit(context, SensoryEvent.ERROR)
        lastError = error
    }

    var input by remember { mutableStateOf("") }
    val queuedDrafts = remember { mutableStateListOf<QueuedChatDraft>() }
    val pendingAttachments = remember { mutableStateListOf<ChatAttachment>() }
    var attachmentLoading by remember { mutableStateOf(false) }
    var attachmentError by remember { mutableStateOf<String?>(null) }
    var actionTarget by remember { mutableStateOf<MessageEntity?>(null) }
    /** 菜单的可见性单独一份：关闭时先播滑出动画，content 才被清空 */
    var actionVisible by remember { mutableStateOf(false) }
    // 滑出要 220ms，这段时间里数据不能没了（否则滑出去的是一个空面板）
    LaunchedEffect(actionVisible) {
        if (!actionVisible) {
            kotlinx.coroutines.delay(260)
            actionTarget = null
        }
    }
    /** 正在引用的消息：发送时会作为 `> 引用` 拼进 prompt（dsh-Go 的 quote） */
    var quoted by remember { mutableStateOf<MessageEntity?>(null) }
    /** 模型切换弹层（dsh-Go 把它放在顶栏胶囊里，而不是让人去设置页翻） */
    var modelSheet by remember { mutableStateOf(false) }
    var modelQuery by remember { mutableStateOf("") }
    var providerList by remember {
        mutableStateOf<List<com.myai.afterimage.data.db.ProviderConfigEntity>>(emptyList())
    }
    var activeProviderId by remember { mutableStateOf("") }
    LaunchedEffect(modelSheet) {
        if (modelSheet) {
            providerList = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { AppGraph.providers.all() }.getOrDefault(emptyList())
            }
            activeProviderId = AppGraph.providers.activeId().orEmpty()
        }
    }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val attachmentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        attachmentLoading = true
        attachmentError = null
        scope.launch {
            val loaded = uris.take(8).mapNotNull { uri ->
                loadChatAttachment(context, uri).getOrElse { error ->
                    attachmentError = error.message ?: "附件读取失败"
                    null
                }
            }
            pendingAttachments.removeAll { old ->
                loaded.any { it.name == old.name && it.sizeBytes == old.sizeBytes }
            }
            pendingAttachments.addAll(loaded)
            attachmentLoading = false
            if (loaded.isNotEmpty()) SensoryOrchestrator.emit(context, SensoryEvent.CONFIRM)
        }
    }

    val activeTitle = conversations.firstOrNull { it.id == conversationId }?.title ?: stringResource(R.string.new_chat)

    // 空闲且队列非空 → 发下一条（一次只发一条，避免并发把上下文搞乱）
    LaunchedEffect(busy, queuedDrafts.size) {
        if (!busy && queuedDrafts.isNotEmpty()) {
            val next = queuedDrafts.removeAt(0)
            vm.send(next.text, next.attachments)
        }
    }

    // 贴底跟随：**只在用户本来就贴着底部时**才跟着新内容走。
    // 之前是无条件 scrollToItem，用户上翻看历史会被每 12 个字拽回底部一次。
    var followTail by remember { mutableStateOf(true) }
    var showJump by remember { mutableStateOf(false) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) {
                // 滚动结束再判定：还在底部就继续跟随，滚上去了就不打扰
                followTail = !listState.canScrollForward
                showJump = !followTail
            }
        }
    }

    // 新消息：贴底时用动画滑下去；不贴底就只亮起"回到底部"，不抢视线
    LaunchedEffect(messages.size) {
        if (followTail) {
            val items = messages.size + if (streaming.isNotEmpty()) 1 else 0
            if (items > 0) runCatching { listState.animateScrollToItem(items - 1) }
        } else if (messages.isNotEmpty()) {
            showJump = true
        }
    }
    LaunchedEffect(streaming.length / 12) {
        if (followTail && streaming.isNotEmpty()) {
            val target = messages.size
            runCatching { listState.scrollToItem(target.coerceAtLeast(0)) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        com.myai.afterimage.ui.components.ChatBackground(
            uriString = wallpaperUri,
            dim = wallpaperDim,
            modifier = Modifier
                .matchParentSize()
                // 聊天页必须有可命中的底层：空白处在这里消费点击，避免事件穿到会话列表。
                // 上层按钮、消息卡片和输入区仍在同一命中链的更上方，不受影响。
                .pointerInput(Unit) {
                    detectTapGestures(onTap = {})
                }
        )

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            TopBar(
                title = activeTitle,
                model = activeModel,
                // 设了壁纸时给顶栏一层薄底，否则文字压在照片上读不清；
                // 纯色模式下完全透明，不额外加一条"色带"
                scrim = if (wallpaperUri.isNullOrBlank()) Color.Transparent else colors.bg.copy(alpha = 0.72f),
                onBack = {
                    hideIme()
                    onBack()
                },
                onModelTap = {
                    hideIme()
                    modelSheet = true
                },
                onNewChat = {
                    hideIme()
                    vm.newChat()
                    input = ""
                },
                modelReady = providerStatus.canSend
            )

            if (authorizations.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.brand.copy(alpha = 0.07f))
                        .padding(horizontal = 20.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.brand,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        stringResource(R.string.chat_authorization_active, authorizations.size),
                        color = colors.textSecondary,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        stringResource(R.string.chat_authorization_revoke),
                        color = colors.brand,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier
                            .a11yTarget()
                            .clip(CircleShape)
                            .clickable(onClick = vm::revokeAuthorizations)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            taskNotice?.let { notice ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(colors.warning.copy(alpha = 0.08f))
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        notice,
                        color = colors.textSecondary,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        stringResource(R.string.common_close),
                        color = colors.warning,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier
                            .a11yTarget()
                            .clickable(onClick = vm::dismissTaskNotice)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (messages.isEmpty() && streaming.isEmpty()) {
                    EmptyContent(
                        modelReady = providerStatus.canSend,
                        onPick = { input = it },
                        onOpenSettings = onOpenSettings
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        // 【去掉上下渐隐】以前用 fadeEdges 把列表两端抹掉，底色一深
                        // 就成了"上下两条黑边"，看着像蒙了层灰。现在内容完整显示。
                        // 【纸面行宽】正文最大 640dp（约 34 个汉字一行）并居中：
                        // 平板/横屏下不再出现"一行 45 字"的回扫灾难（审计 C1/G3）；
                        // 手机（<600dp）走原样透传分支，布局与改动前一致。
                        modifier = Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading),
                        // 横向 20dp = Spacing.gutter（原来是 16dp）：纸面版式的页边距要比卡片版式略宽，
                        // 否则去掉卡片后会显得"贴边"。竖向节奏从 18 收到 20，靠 DateRule 建立分区。
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        itemsIndexed(messages, key = { _, m -> m.id }) { index, m ->
                            // 日期分区：跨天时先插一条日期线，之后的对话都归在这一天下面。
                            // 用"前一条消息的日期"判断，而不是记住上一次渲染到哪天 ——
                            // 列表会回收 item，任何记住状态的写法在快速滚动后都会错位。
                            val prev = messages.getOrNull(index - 1)
                            val newDay = prev == null || dayKey(prev.createdAt) != dayKey(m.createdAt)
                            Column {
                                if (newDay) {
                                    DateRule(dayLabel(m.createdAt))
                                    Spacer(Modifier.height(12.dp))
                                }
                                // History messages render in their settled state. Replaying an
                                // entrance every time the lazy list recycles an item makes old
                                // conversations feel like a demo reel.
                                MessageRow(
                                    m = m,
                                    liveStreaming = streaming,
                                    liveReasoning = reasoning,
                                    busy = busy,
                                    model = activeModel,
                                    onLongPress = { actionTarget = m; actionVisible = true }
                                )
                            }
                        }
                        // 兜底气泡只用于"DB 还没落第一条增量"的那一小段；
                        // 加上 busy 条件，回答结束时不会先冒出来再消失（那一下就是闪）
                        if (busy && streaming.isNotEmpty() && messages.lastOrNull()?.status != "streaming") {
                            // 兜底：DB 还没落第一条增量时，用内存里的流式文本先渲染。
                            // 必须包在 item{} 里 —— LazyColumn 的 scope 不是 @Composable。
                            item(key = "live-streaming") {
                                AssistantBubble(streaming, showCursor = busy)
                            }
                        }
                    }
                }
            }

            Reveal(
                open = toolSteps.isNotEmpty() || (busy && toolLog.isNotEmpty()),
                expandFrom = Alignment.Bottom
            ) {
                TaskCard(steps = toolSteps, running = busy)
            }

            Reveal(open = lastWrite != null, expandFrom = Alignment.Bottom, nature = RevealNature.Attention) {
                UndoRow(summary = lastWrite ?: "", onUndo = { vm.undoLastWrite() })
            }

            Reveal(open = error != null, expandFrom = Alignment.Bottom, nature = RevealNature.Attention) {
                ErrorBar(
                    message = error ?: "",
                    onRetry = { vm.retry() },
                    onDismiss = { vm.dismissError() }
                )
            }

            // 输入栏同样：壁纸模式下垫一层薄底，纯色模式下透明
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        if (wallpaperUri.isNullOrBlank()) Color.Transparent
                        else colors.bg.copy(alpha = 0.82f)
                    )
            ) {
              Column {
                // 编辑态：说清楚"发送会做什么"，不要让用户以为只是补一句话
                editingId?.let {
                    EditChip(onCancel = { vm.cancelEdit(); input = "" })
                }
                // 引用条：挂在输入框上方，发送时拼成 `> 原文` 一起发出去
                quoted?.let { q ->
                    QuoteChip(q) { quoted = null }
                }
                InputBar(
                    value = input,
                    busy = busy,
                    queued = queuedDrafts.size,
                    optimizing = optimizing,
                    attachments = pendingAttachments,
                    attachmentLoading = attachmentLoading,
                    attachmentError = attachmentError,
                    onValueChange = { input = it },
                    onPickAttachment = {
                        hideIme()
                        attachmentLauncher.launch(arrayOf("*/*"))
                    },
                    onRemoveAttachment = { pendingAttachments.remove(it) },
                    onSend = {
                        val t = input.trim()
                        if (t.isNotEmpty() || pendingAttachments.isNotEmpty()) {
                            // 带上引用：拼成 `> 原文` 的 Markdown 引用块再发
                            val payload = quoted?.takeIf { t.isNotEmpty() }?.let { q ->
                                val body = q.content.trim().take(400).replace("\n", "\n> ")
                                "> $body\n\n$t"
                            } ?: t
                            val draft = QueuedChatDraft(payload, pendingAttachments.toList())
                            if (busy) {
                                // 生成中插话：真排队。这一轮结束后按顺序自动发出（dsh-Go 的做法）
                                queuedDrafts.add(draft)
                            } else {
                                vm.send(draft.text, draft.attachments)
                                SensoryOrchestrator.emit(context, SensoryEvent.MESSAGE_SENT)
                            }
                            input = ""
                            pendingAttachments.clear()
                            attachmentError = null
                            quoted = null
                            // 自己发言，一定要看到回复：无条件回到跟随状态
                            followTail = true
                            showJump = false
                        }
                    },
                    onStop = {
                        vm.stop()
                        SensoryOrchestrator.emit(context, SensoryEvent.DISMISS)
                    },
                    onOptimize = {
                        // 没打字的按钮是暗的，这里再挡一次
                        if (input.isNotBlank()) vm.optimizePrompt(input) { better -> input = better }
                    }
                )
              }
            }

            Spacer(Modifier.navigationBarsPadding().height(8.dp + bottomBarInset))
        }

        /* ---------------------------- 回到底部 ---------------------------- */
        // 只有"用户自己上翻过"才出现；贴底时不占地方（dsh-Go 的 chat_list 同款规则）
        AnimatedVisibility(
            visible = showJump,
            enter = fadeIn(motion.tween(motion.feedback)) + scaleIn(motion.tween(motion.feedback), initialScale = 0.8f),
            exit = fadeOut(motion.tween(motion.feedback)) + scaleOut(motion.tween(motion.feedback), targetScale = 0.8f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 54.dp + bottomBarInset)
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(0.7.dp, colors.outlineSubtle, CircleShape)
                    .bounceClick(scaleDown = 0.9f) {
                        followTail = true
                        showJump = false
                        val last = messages.size + if (streaming.isNotEmpty()) 1 else 0
                        scope.launch {
                            runCatching { listState.animateScrollToItem(last.coerceAtLeast(0)) }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.chat_back_to_latest),
                    tint = colors.brand,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        /* ---------------------------- 模型弹层 ---------------------------- */
        // 和消息菜单共用同一个底部弹层组件：同一类交互只有一种出场方式。
        // 标题交给面板自己渲染（07 §5.4：读屏进入面板先报"这是什么"）。
        // 原来正文首行还有一句同字的 Text("切换模型")，会和面板标题重复同一个词，这里删掉，
        // 只保留原来那 10dp 的间距（尺寸没动）。
        BottomSheetPanel(
            visible = modelSheet,
            onDismiss = { modelSheet = false },
            title = stringResource(R.string.chat_switch_model)
        ) {
                Spacer(Modifier.height(10.dp))

                BasicTextField(
                    value = modelQuery,
                    onValueChange = { modelQuery = it },
                    singleLine = true,
                    textStyle = LiyanType.body.copy(color = colors.textPrimary),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md))
                                .background(colors.surfaceRaised.copy(alpha = 0.55f))
                                .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(Radius.md))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (modelQuery.isBlank()) {
                                Text(
                                    stringResource(R.string.chat_search_models),
                                    color = colors.textTertiary,
                                    fontSize = LiyanType.body.fontSize
                                )
                            }
                            inner()
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))

                if (providerList.isEmpty()) {
                    Text(
                        stringResource(R.string.chat_no_model_hint),
                        color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(10.dp))
                }

                val visibleProviders = providerList.filter {
                    modelQuery.isBlank() ||
                        it.label.contains(modelQuery, true) ||
                        it.model.contains(modelQuery, true) ||
                        it.preset.contains(modelQuery, true)
                }
                visibleProviders.forEach { cfg ->
                    val active = cfg.id == activeProviderId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .clip(RoundedCornerShape(Radius.md))
                            .background(
                                if (active) colors.brand.copy(alpha = 0.10f) else Color.Transparent
                            )
                            .border(
                                0.6.dp,
                                if (active) colors.brandDim.copy(alpha = 0.45f) else colors.outlineSubtle.copy(alpha = 0.6f),
                                RoundedCornerShape(Radius.md)
                            )
                            .clickable {
                                AppGraph.providers.setActive(cfg.id)
                                vm.refreshActiveModel()
                                modelSheet = false
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(cfg.label, color = colors.textPrimary, fontSize = LiyanType.body.fontSize)
                            Text(
                                cfg.model.ifBlank { stringResource(R.string.chat_model_name_empty) },
                                color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (active) {
                            Icon(
                                Icons.Rounded.Check, contentDescription = stringResource(R.string.chat_current_in_use),
                                tint = colors.brand, modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        stringResource(R.string.chat_manage_configs),
                        color = colors.brand,
                        fontSize = LiyanType.label.fontSize,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable {
                                modelSheet = false
                                onOpenSettings()
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
        }

        // 消息菜单：和模型切换同一个底部弹层（同一类交互只该有一种出场方式）
        // 面板标题给读屏（07 §5.4）；正文首行仍是"这条消息 / 这条回复"，说的是对象，不重复标题
        BottomSheetPanel(
            visible = actionVisible,
            onDismiss = { actionVisible = false },
            title = stringResource(R.string.chat_message_actions)
        ) {
            actionTarget?.let { target ->
                val isUser = target.role == "user"
                Text(
                    if (isUser) stringResource(R.string.chat_this_message) else stringResource(R.string.chat_this_reply),
                    color = colors.textPrimary, fontSize = LiyanType.bodyLarge.fontSize
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    target.content.replace("\n", " ").trim().take(60),
                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(12.dp))
                ActionRow(stringResource(R.string.chat_action_copy)) {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(target.content))
                    actionVisible = false
                }
                ActionRow(stringResource(R.string.chat_action_quote)) {
                    quoted = target
                    actionVisible = false
                }
                if (isUser) {
                    ActionRow(stringResource(R.string.chat_action_edit_resend)) {
                        // 把原文放回输入框，发送时先清掉这条及其之后的往来
                        input = target.content
                        vm.startEdit(target.id)
                        actionVisible = false
                    }
                }
                if (!isUser) {
                    ActionRow(stringResource(R.string.chat_action_regenerate)) { actionVisible = false; vm.retry() }
                }
                ActionRow(stringResource(R.string.chat_action_delete), danger = true) {
                    vm.deleteMessage(target.id); actionVisible = false
                }
            }
        }

        pendingConfirm?.let { pending ->
            val accent = if (pending.danger) colors.danger else colors.brand
            var scope by remember(pending.proposalId) { mutableStateOf(ConfirmDecision.ONCE) }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { vm.answerConfirm(false) },
                containerColor = colors.surface,
                titleContentColor = colors.textPrimary,
                textContentColor = colors.textSecondary,
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (pending.danger) {
                            Box(
                                Modifier.size(8.dp).clip(CircleShape).background(colors.danger)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(pending.title, fontSize = LiyanType.bodyLarge.fontSize)
                    }
                },
                text = {
                    Column {
                        Text(
                            when {
                                pending.toolName == "shell_exec" -> stringResource(R.string.chat_confirm_run_command)
                                pending.danger -> stringResource(R.string.chat_confirm_high_risk_note)
                                else -> stringResource(R.string.chat_confirm_model_request)
                            },
                            color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(Radius.sm))
                                .background(colors.bg.copy(alpha = 0.6f))
                                .padding(10.dp)
                        ) {
                            Text(
                                pending.detail, color = colors.textSecondary, fontSize = LiyanType.caption.fontSize,
                                lineHeight = 17.sp,
                                fontFamily = if (pending.danger) androidx.compose.ui.text.font.FontFamily.Monospace else null
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (pending.danger) stringResource(R.string.chat_confirm_danger_note)
                            else stringResource(R.string.chat_confirm_normal_note),
                            color = if (pending.danger) colors.danger.copy(alpha = 0.85f) else colors.textTertiary,
                            fontSize = LiyanType.caption.fontSize, lineHeight = 16.sp
                        )

                        Spacer(Modifier.height(12.dp))
                        Text(
                            stringResource(R.string.chat_confirm_scope_title),
                            color = colors.textTertiary,
                            fontSize = LiyanType.caption.fontSize
                        )
                        Spacer(Modifier.height(6.dp))
                        AuthorizationScopeRow(
                            selected = scope == ConfirmDecision.ONCE,
                            title = stringResource(R.string.chat_scope_once),
                            subtitle = stringResource(R.string.chat_scope_once_hint),
                            accent = accent
                        ) { scope = ConfirmDecision.ONCE }
                        if (pending.allowTaskScope) {
                            AuthorizationScopeRow(
                                selected = scope == ConfirmDecision.TASK,
                                title = stringResource(R.string.chat_scope_task),
                                subtitle = stringResource(R.string.chat_scope_task_hint),
                                accent = accent
                            ) { scope = ConfirmDecision.TASK }
                        }
                        if (pending.allowSessionScope) {
                            AuthorizationScopeRow(
                                selected = scope == ConfirmDecision.SESSION,
                                title = stringResource(R.string.chat_scope_session),
                                subtitle = stringResource(R.string.chat_scope_session_hint, pending.riskLabel),
                                accent = accent
                            ) { scope = ConfirmDecision.SESSION }
                        }
                        if (!pending.allowTaskScope && !pending.allowSessionScope) {
                            Text(
                                stringResource(R.string.chat_scope_high_risk_hint),
                                color = colors.danger,
                                fontSize = LiyanType.caption.fontSize,
                                lineHeight = 17.sp
                            )
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { vm.answerConfirm(scope) }) {
                        Text(if (pending.danger) stringResource(R.string.chat_confirm_run) else stringResource(R.string.chat_confirm_execute), color = accent)
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { vm.answerConfirm(false) }) {
                        Text(stringResource(R.string.chat_confirm_cancel), color = colors.textTertiary)
                    }
                }
            )
        }

    }
}

/* ---------------------------------- 顶部 ---------------------------------- */

@Composable
internal fun TopBar(
    title: String,
    model: String,
    scrim: Color,
    onBack: () -> Unit,
    onNewChat: () -> Unit,
    onModelTap: () -> Unit,
    modelReady: Boolean = true
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    // 【纸面顶栏】这里原来是"中间一整个胶囊"：横向渐变底 + 渐变描边 + 10sp 模型名。
    // 审计 C3 指出层级倒置 ——"跟哪个模型说话"是核心信息，却排得比 caption 还小；
    // 而胶囊本身是卡片语法的残余（B1）。现在改成：
    //   会话名（标题族 18sp）+ 模型名（caption 12sp，前面一个 4dp 印记点）；
    //   整块文字可点，读屏念"切换模型"；下面压一条 0.8dp 分区线，与内容分开。
    Column(Modifier.fillMaxWidth().background(scrim)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundButton(
                Icons.AutoMirrored.Rounded.ArrowBack,
                stringResource(R.string.common_back),
                onBack
            )
            Spacer(Modifier.width(6.dp))

            Column(
                Modifier
                    .weight(1f)
                    // 圆角只用于"按下时的高亮底"，不再是视觉上的容器：
                    // 没有底色、没有描边，点下去的反馈由 bounceClick 的缩放给出。
                    .clip(RoundedCornerShape(Radius.sm))
                    .bounceClick(
                        scaleDown = 0.995f,
                        onClickLabel = stringResource(R.string.chat_switch_model),
                        onClick = onModelTap
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    title,
                    color = colors.textPrimary,
                    fontSize = LiyanType.title.fontSize,
                    fontWeight = LiyanType.title.fontWeight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 印记点：只在"模型可用"时是强调色；没配模型时变危险色，
                    // 与右侧提示文案一起表达同一个状态（07 §2.2 不只靠颜色）。
                    Box(
                        Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (!modelReady) colors.danger else colors.brandDim)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        model.ifBlank { stringResource(R.string.chat_model_unset) },
                        color = if (!modelReady) colors.danger.copy(alpha = 0.9f)
                        else colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "⌄",
                        color = colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize
                    )
                }
            }

            Spacer(Modifier.width(6.dp))
            RoundButton(Icons.Rounded.Add, stringResource(R.string.new_chat), onNewChat)
        }
        Hairline()
    }
}

/**
 * 顶栏图标按钮。
 *
 * 【为什么不再有自己的底】原来是 40dp 圆 + 纵向渐变 + 0.7dp 描边，和输入区的三个圆圈
 * 一起构成"四个圈"（审计 B4：主次不分）。顶栏是用来看内容的地方，不是装饰层：
 * 去掉底与描边，只留 48dp 触控区 + 图标本身，视觉重量让给标题。
 */
@Composable
private fun RoundButton(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Box(
        Modifier
            .size(44.dp)
            .a11yTarget()
            .clip(CircleShape)
            .bounceClick(scaleDown = 0.88f, onClickLabel = desc, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = colors.textPrimary, modifier = Modifier.size(21.dp))
    }
}

/* ---------------------------------- 空态 ---------------------------------- */

@Composable
private fun EmptyContent(
    modelReady: Boolean,
    onPick: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            // 空态同样受行宽约束：大屏上"一句话建议"不应该横跨 800dp
            .contentMaxWidth(ContentWidth.reading)
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredAppear(index = 0, rise = 16f) {
            // 标题族（衬线）+ 30sp：一屏只有一个这样大的字，落在纸面正中
            Text(
                text = greeting(),
                color = colors.textPrimary,
                fontSize = LiyanType.display.fontSize,
                fontWeight = LiyanType.display.fontWeight,
                letterSpacing = LiyanType.display.letterSpacing
            )
        }
        Spacer(Modifier.height(10.dp))
        StaggeredAppear(index = 1, rise = 12f) {
            Text(
                stringResource(R.string.chat_empty_subtitle),
                color = colors.textTertiary,
                fontSize = LiyanType.title.fontSize,
                lineHeight = LiyanType.title.lineHeight
            )
        }
        Spacer(Modifier.height(28.dp))
        // 【没配模型时先给一条出路】dsh-Go 的空态规则：Primary 最多一个，
        // 只在"这个屏幕自己还有下一步"的时候出现。
        // 之前没配模型时三张卡照样能点，点了必然报错 —— 界面等于在骗人。
        if (!modelReady) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(colors.ink)
                    .bounceClick(scaleDown = 0.97f, onClickLabel = null) { onOpenSettings() }
                    .padding(horizontal = 18.dp, vertical = 11.dp)
            ) {
                Text(
                    stringResource(R.string.chat_empty_setup_model),
                    // 墨底上用底色字：ink 与 bg 的对比度是全站最高的一对
                    color = colors.bg,
                    fontSize = LiyanType.body.fontSize,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(Modifier.height(16.dp))
        }
        SuggestionCards(onPick)
    }
}

/**
 * 空态的三条建议。
 *
 * 【为什么从"三张卡"改成"三条目录"】
 * 它们本来就只是"点一下填一句话"，给每一条都套圆角卡片 + 描边 + 42dp 图标块，
 * 是审计 B1 里最典型的"所有内容都做成卡片"。纸面版式把它们排成三条**目录**：
 * 左边一个极淡的图标、中间标题 + 一句说明、右边一个箭头；条目之间用 0.8dp 横线分隔。
 * 信息一条没少（标题、说明、可点），扫读反而更快 —— 因为没有三个框在抢注意力。
 */
@Composable
private fun SuggestionCards(onPick: (String) -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val items = listOf(
        TaskCardItem(Icons.Rounded.EditNote, stringResource(R.string.chat_suggest_today_title), stringResource(R.string.chat_suggest_today_note), "帮我记一下今天的记录"),
        TaskCardItem(Icons.Rounded.Insights, stringResource(R.string.chat_suggest_week_title), stringResource(R.string.chat_suggest_week_note), "这周我过得怎么样"),
        TaskCardItem(Icons.Rounded.Terminal, stringResource(R.string.chat_suggest_task_title), stringResource(R.string.chat_suggest_task_note), "把 /sdcard/Download 里的截图按日期整理到工作区")
    )
    Column {
        items.forEachIndexed { i, item ->
            StaggeredAppear(index = 2 + i, rise = 10f) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .bounceClick(scaleDown = 0.99f, onClickLabel = item.title) { onPick(item.payload) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        item.icon,
                        contentDescription = null,
                        tint = colors.brandDim,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title,
                            color = colors.textPrimary,
                            fontSize = LiyanType.title.fontSize,
                            lineHeight = LiyanType.title.lineHeight
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(item.note, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                    }
                    Text("›", color = colors.textTertiary, fontSize = LiyanType.title.fontSize)
                }
                if (i != items.lastIndex) Hairline()
            }
        }
    }
}

private data class TaskCardItem(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val note: String,
    val payload: String
)

@Composable
private fun greeting(): String {
    val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        h < 5 -> stringResource(R.string.chat_greeting_late_night)
        h < 11 -> stringResource(R.string.chat_greeting_morning)
        h < 14 -> stringResource(R.string.chat_greeting_noon)
        h < 18 -> stringResource(R.string.chat_greeting_afternoon)
        h < 23 -> stringResource(R.string.chat_greeting_evening)
        else -> stringResource(R.string.chat_greeting_midnight)
    }
}

/* ---------------------------------- 输入 ---------------------------------- */

@Composable
internal fun InputBar(
    value: String,
    busy: Boolean,
    queued: Int,
    optimizing: Boolean,
    attachments: List<ChatAttachment> = emptyList(),
    attachmentLoading: Boolean = false,
    attachmentError: String? = null,
    onValueChange: (String) -> Unit,
    onPickAttachment: () -> Unit = {},
    onRemoveAttachment: (ChatAttachment) -> Unit = {},
    onSend: () -> Unit,
    onStop: () -> Unit,
    onOptimize: () -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val motion = com.myai.afterimage.ui.theme.LocalMotion.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    val stroke by androidx.compose.animation.animateColorAsState(
        targetValue = if (focused) colors.brand.copy(alpha = 0.70f) else colors.hairline,
        animationSpec = motion.tween(motion.standard),
        label = "inputStroke"
    )
    // 【输入舱收敛】原来是 26dp 全圆胶囊（三件套里最大的一圈）。纸面版式把它压成
    // 18dp 圆角的"稿纸框"：底色只有 60% 不透明度、描边 0.8dp、聚焦时才亮成强调色。
    // 这样输入区不再是"第三个圆圈"，主操作（发送）才是唯一有实底的东西。
    val shape = RoundedCornerShape(Radius.lg)

    Column(
        Modifier
            .fillMaxWidth()
            .contentMaxWidth(ContentWidth.reading)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (attachmentError != null) {
            Text(
                attachmentError,
                color = colors.danger,
                fontSize = LiyanType.caption.fontSize,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        if (attachments.isNotEmpty() || attachmentLoading) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                attachments.forEach { attachment ->
                    PendingAttachmentCard(attachment, onRemove = { onRemoveAttachment(attachment) })
                }
                if (attachmentLoading) {
                    Row(
                        Modifier.clip(CircleShape)
                            .background(colors.surfaceRaised.copy(alpha = 0.7f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ThinkingDots()
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.chat_preparing_attachment),
                            color = colors.textTertiary,
                            fontSize = LiyanType.caption.fontSize
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .clip(shape)
                .background(colors.surface.copy(alpha = 0.60f))
                .border(0.8.dp, stroke, shape)
                .padding(horizontal = 16.dp, vertical = 13.dp)
        ) {
            if (value.isEmpty()) {
                Text(
                    if (queued > 0) stringResource(R.string.chat_input_queued, queued) else stringResource(R.string.input_hint),
                    color = colors.textTertiary,
                    fontSize = LiyanType.bodyLarge.fontSize
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                interactionSource = interaction,
                textStyle = TextStyle(
                    color = colors.textPrimary,
                    fontSize = LiyanType.bodyLarge.fontSize,
                    lineHeight = LiyanType.bodyLarge.lineHeight,
                    textAlign = TextAlign.Start
                ),
                cursorBrush = SolidColor(colors.brand),
                singleLine = false,
                // 1–6 行自动增高（dsh-Go 的 composer 是同一个量级）：
                // 写长 prompt 时不用眯着眼在一条缝里看
                maxLines = 6,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.width(6.dp))

        Box(
            Modifier
                .size(44.dp)
                .a11yTarget()
                .clip(CircleShape)
                .bounceClick(
                    enabled = !attachmentLoading,
                    onClickLabel = stringResource(R.string.chat_add_attachment)
                ) { onPickAttachment() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.AttachFile,
                contentDescription = stringResource(R.string.chat_add_attachment),
                tint = if (attachments.isEmpty()) colors.textTertiary else colors.brand,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(Modifier.width(2.dp))

        // 提示词优化：放在输入框**外面**，不再压住正在输入的文字。
        // 【去掉圆圈】原来它自己也是一个 46dp 圆 + 底 + 描边；现在只剩图标本身（44dp 触控），
        // 未输入时压到 40% 不透明度，让"发送"成为唯一的实心按钮（审计 B4）。
        Box(
            Modifier
                .size(44.dp)
                .a11yTarget()
                .clip(CircleShape)
                .bounceClick(
                    enabled = !optimizing,
                    onClickLabel = stringResource(R.string.chat_optimize_prompt)
                ) { onOptimize() },
            contentAlignment = Alignment.Center
        ) {
            if (optimizing) {
                ThinkingDots()
            } else {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(R.string.chat_optimize_prompt),
                    tint = if (value.isBlank()) colors.textTertiary.copy(alpha = 0.40f) else colors.brandDim,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.width(4.dp))
        SendButton(
            busy = busy,
            enabled = value.isNotBlank() || attachments.isNotEmpty() || busy,
            onSend = onSend,
            onStop = onStop
        )
        }
    }
}

/**
 * 发送 / 停止。
 *
 * 两态用 AnimatedContent 做缩放淡入切换（不是瞬间换图标）；
 * 忙碌时外圈有一道 1.4s 一次向外扩散的呼吸环，提示"它还在跑"。
 *
 * 【两处 6.0 修正】
 * 1. **空闲时不再创建无限动画**：原来 `rememberInfiniteTransition` 无条件创建，
 *    不忙碌时每帧仍在算一个永远不被画出来的 halo（审计 E6 的"浪费"那一半）。
 *    现在只有 `busy` 为真才建；
 * 2. **主操作改用墨色实底**：原来自己也是"渐变 + 描边"的一个圈，和输入框、优化键
 *    长得像三兄弟。现在只有它一个填实色，且是 `ink`（与底色对比度最高的一对），
 *    一眼就能看出"这里是把话说出去的地方"。
 */
@Composable
private fun SendButton(busy: Boolean, enabled: Boolean, onSend: () -> Unit, onStop: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val motion = com.myai.afterimage.ui.theme.LocalMotion.current
    val halo = if (busy) {
        val t = rememberInfiniteTransition(label = "sendHalo")
        val v by t.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(1400, easing = LinearEasing)),
            label = "halo"
        )
        v
    } else {
        0f
    }
    val active = busy || enabled

    Box(
        Modifier
            .size(52.dp)
            .bounceClick(scaleDown = 0.9f) { if (busy) onStop() else onSend() },
        contentAlignment = Alignment.Center
    ) {
        if (busy) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    color = colors.brand.copy(alpha = 0.22f * (1f - halo)),
                    radius = size.minDimension * (0.40f + 0.28f * halo),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }
        Box(
            Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    when {
                        busy -> colors.surfaceRaised
                        active -> colors.ink
                        else -> colors.surfaceRaised.copy(alpha = 0.55f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = busy,
                transitionSpec = {
                    (fadeIn(motion.tween(motion.feedback)) + scaleIn(motion.tween(motion.feedback), initialScale = 0.6f)) togetherWith
                        (fadeOut(motion.tween(motion.feedback)) + scaleOut(motion.tween(motion.feedback), targetScale = 0.6f))
                },
                label = "sendIcon"
            ) { isBusy ->
                Icon(
                    imageVector = if (isBusy) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                    contentDescription = if (isBusy) stringResource(R.string.chat_stop) else stringResource(R.string.chat_send),
                    tint = when {
                        isBusy -> colors.textPrimary
                        active -> colors.bg
                        else -> colors.textTertiary
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/* ---------------------------------- 消息 ---------------------------------- */

/**
 * 编辑条：提示"发送会先清掉这条之后的往来"。
 *
 * 这句话必须写出来 —— 用户以为的"改一下措辞"和实际发生的"删掉后面 N 条"，
 * 差别太大，不能靠猜。
 */
@Composable
private fun EditChip(onCancel: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(Radius.sm))
            .background(colors.brand.copy(alpha = 0.10f))
            .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.EditNote,
            contentDescription = null,
            tint = colors.brandDim,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            stringResource(R.string.chat_edit_chip),
            color = colors.brandDim,
            fontSize = LiyanType.caption.fontSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            Modifier.size(26.dp).a11yTarget().bounceClick(scaleDown = 0.88f, onClick = onCancel),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = stringResource(R.string.chat_cancel_edit),
                tint = colors.textTertiary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

/**
 * 引用条：挂在输入框上方，提示"你正在就这条消息追问"。
 *
 * 只显示一行摘要 —— 引用是为了给上下文，不是为了把原文再读一遍。
 */
@Composable
private fun QuoteChip(m: MessageEntity, onClear: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(Radius.sm))
            .background(colors.surfaceRaised.copy(alpha = 0.65f))
            .padding(start = 9.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .width(2.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(colors.brandDim.copy(alpha = 0.7f))
        )
        Spacer(Modifier.width(8.dp))
        Text(
            (if (m.role == "user") stringResource(R.string.chat_quote_you) else stringResource(R.string.chat_quote_assistant)) + m.content.replace("\n", " ").trim(),
            color = colors.textTertiary,
            fontSize = LiyanType.caption.fontSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            Modifier.size(26.dp).a11yTarget().bounceClick(scaleDown = 0.88f, onClick = onClear),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = stringResource(R.string.chat_cancel_quote),
                tint = colors.textTertiary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
internal fun MessageRow(
    m: MessageEntity,
    liveStreaming: String,
    liveReasoning: String,
    busy: Boolean,
    model: String,
    onLongPress: () -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val attachments = ChatAttachment.parseList(m.attachmentsJson)
    when (m.role) {
        "user" -> {
            val sticker = MessageIntent.classify(m.content, attachments)
            Column(horizontalAlignment = Alignment.End) {
                sticker?.let {
                    MessageSticker(it)
                    Spacer(Modifier.height(5.dp))
                }
                UserBubble(m.content, attachments, onLongPress)
            }
        }
        else -> {
            val isStreaming = m.status == "streaming"
            val text = if (isStreaming && liveStreaming.isNotEmpty()) liveStreaming else m.content
            // 流式中用内存里的思考文本，结束后用落库的那份（可以回看）
            val reasoning = if (isStreaming) liveReasoning else (m.reasoning ?: "")
            Column {
                AssistantBubble(
                    text = text,
                    reasoning = reasoning,
                    showCursor = isStreaming && busy,
                    onLongPress = onLongPress
                )
                // 每次回答的用量与花费：token 是事实，钱是按价格表估的
                if (!isStreaming && (m.promptTokens > 0 || m.completionTokens > 0)) {
                    val cost = com.myai.afterimage.domain.Pricing.cost(
                        model, m.promptTokens, m.completionTokens
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 5.dp)
                    ) {
                        Text(
                            buildString {
                                if (m.promptTokens > 0) {
                                    append(com.myai.afterimage.domain.Pricing.tokens(m.promptTokens)).append(" ↑")
                                }
                                if (m.completionTokens > 0) {
                                    if (isNotEmpty()) append("  ")
                                    append(com.myai.afterimage.domain.Pricing.tokens(m.completionTokens)).append(" ↓")
                                }
                                cost?.let { append("   ").append(it) }
                            },
                            color = colors.textTertiary.copy(alpha = 0.75f),
                            fontSize = LiyanType.caption.fontSize
                        )
                    }
                }
            }
        }
    }
}

/**
 * 用户消息 · 纸面版式（不再有气泡）。
 *
 * 【为什么去掉气泡】P1 的核心是"一页纸"，气泡是"两个人在发消息"的语法：
 * 它会强迫每句话都住进一个圆角矩形，还要配渐变底与描边（审计 B1 的来源之一）。
 * 纸面上的"我说的话"用**页边批注**表达：整段右对齐、左侧压一条 2dp 的强调色书脊、
 * 行宽不超过 320dp。它仍然一眼可辨"这是我说的"，但不再是另一个框。
 *
 * 【为什么保留 clickable 两入口】与改版前逐字一致：文字层套着 SelectionContainer，
 * 长按会被选择手势先接走，所以"点一下"也必须是打开菜单的入口。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun UserBubble(
    text: String,
    attachments: List<ChatAttachment> = emptyList(),
    onLongPress: () -> Unit = {}
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Column(
            Modifier
                .widthIn(max = 344.dp)
                .combinedClickable(
                    onClickLabel = stringResource(R.string.chat_open_message_actions),
                    onLongClickLabel = stringResource(R.string.chat_open_message_actions),
                    onLongClick = onLongPress,
                    onClick = onLongPress
                )
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 7.dp, bottomEnd = 20.dp, bottomStart = 20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.brandContainer.copy(alpha = 0.78f),
                            colors.surfaceRaised.copy(alpha = 0.92f)
                        )
                    )
                )
                .border(
                    0.8.dp,
                    colors.brand.copy(alpha = 0.30f),
                    RoundedCornerShape(topStart = 20.dp, topEnd = 7.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
                )
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            if (attachments.isNotEmpty()) {
                SentAttachmentGrid(attachments, Modifier.padding(bottom = 8.dp))
            }
            if (text.isNotBlank()) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(
                        text,
                        color = colors.textPrimary,
                        fontSize = LiyanType.bodyLarge.fontSize,
                        lineHeight = LiyanType.bodyLarge.lineHeight
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AssistantBubble(
    text: String,
    reasoning: String = "",
    showCursor: Boolean,
    onLongPress: () -> Unit = {}
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    // 【去头像】原来左侧有一个 22dp 的"月点"头像 + 11dp 间距，把正文挤到 346dp 宽
    //（审计 C1：一行只有 22–24 字）。纸面版式里助手的话就是"正文本身"：
    // 去掉头像后正文吃满行宽，且与用户批注形成"通栏 vs 右缩进"的对比，谁在说话反而更清楚。
    Column(
        // 点一下 / 长按都能打开消息操作（03 §7.2）。onClick 保留同 UserBubble：
        // 正文（非流式时）也套着 SelectionContainer，长按会被选择手势先接走，
        // 只留"长按留白"这一条入口的话，菜单发现成本太高（07 禁止核心功能只靠复杂手势）。
        Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier
                .combinedClickable(
                    onClickLabel = stringResource(R.string.chat_open_message_actions),
                    onLongClickLabel = stringResource(R.string.chat_open_message_actions),
                    onLongClick = onLongPress,
                    onClick = onLongPress
                )
                .padding(bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(18.dp).clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(colors.brand, colors.info, colors.creative.copy(alpha = 0.45f))
                        )
                    )
            )
            Spacer(Modifier.width(7.dp))
            Text(stringResource(R.string.chat_assistant_author), style = LiyanType.label, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(
                if (showCursor) stringResource(R.string.chat_generating) else stringResource(R.string.chat_ai_reply),
                style = LiyanType.caption,
                color = if (showCursor) colors.brand else colors.textTertiary
            )
        }
        com.myai.afterimage.ui.components.LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(0.97f),
            cornerRadius = Radius.lg,
            contentPadding = 0.dp
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClickLabel = stringResource(R.string.chat_open_message_actions),
                        onLongClickLabel = stringResource(R.string.chat_open_message_actions),
                        onLongClick = onLongPress,
                        onClick = onLongPress
                    )
                    .padding(horizontal = 15.dp, vertical = 12.dp)
            ) {
        // 思考过程：DeepSeek-R1 这类模型会先想再答，旧版直接把它丢了
        if (reasoning.isNotBlank()) {
            ReasoningBlock(reasoning, streaming = showCursor)
        }
        if (text.isEmpty() && showCursor) {
            ThinkingDots(Modifier.padding(vertical = 6.dp))
        } else if (text.isBlank() && !showCursor) {
            // 兜底：历史上（或异常路径）留下的空回复，不要给一个空气泡
            Text(
                stringResource(R.string.chat_empty_reply),
                color = colors.textTertiary.copy(alpha = 0.7f),
                fontSize = LiyanType.caption.fontSize
            )
        } else if (text.isNotEmpty()) {
            if (showCursor) {
                // 【流式中不解析 Markdown】每 60ms 就把整段长文本重解析一遍 + 重新排版，
                // 是长回答掉帧的主因。流式期间先用纯文本，结束那一帧再上格式。
                Text(
                    text,
                    color = colors.textPrimary,
                    fontSize = LiyanType.bodyLarge.fontSize,
                    lineHeight = LiyanType.bodyLarge.lineHeight
                )
                Spacer(Modifier.height(5.dp))
                TypingCursor()
            } else {
                // 助手的正文用"阅读字号 + 衬线"（bodyLarge）：长回答像纸上的字。
                // 助手的长回复经常要摘一段出来 —— 必须能选中复制。
                androidx.compose.foundation.text.selection.SelectionContainer {
                    MarkdownText(
                        text = text,
                        color = colors.textPrimary,
                        fontSize = LiyanType.bodyLarge.fontSize
                    )
                }
            }
        }
            }
        }
    }
}

/**
 * 思考过程（照 dsh-Go 的 ThinkingPill 做的）。
 *
 * ```
 * ◠ 思考中                             1,204 字  ⌄   ← 轨道在转，下面是实时窗口
 * │ 正在写的一段话，自然折行，一行接一行往上走          ← 固定三行，只跟最新的字
 * ◠ 思考 · 用户想把工具调用折叠起来…        1,204 字  ⌄   ← 结束后收起：预览首行
 * ```
 *
 * 【为什么固定三行、底部对齐】思考动辄几千字，让它自己撑高会把回答一路顶到屏幕外，
 * 而且每多一行整个列表就往上跳一次。这里高度写死、内容从下面顶上来，列表纹丝不动。
 *
 * 【为什么流式时不做 Markdown】思考过程是给自己看的，纯文本足够；
 * 每 60ms 解析一次几千字的 Markdown 是纯浪费。
 */
@Composable
private fun ReasoningBlock(text: String, streaming: Boolean) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val motion = com.myai.afterimage.ui.theme.LocalMotion.current
    var open by remember { mutableStateOf(false) }
    // 一轮结束：亲手展开的全文也收回去（dsh-Go 的规则）
    LaunchedEffect(streaming) { if (!streaming) open = false }

    val preview = remember(text) {
        text.trimStart().lineSequence().firstOrNull().orEmpty()
            .replace("**", "").replace("#", "").trim().take(36)
    }
    val arrow by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        animationSpec = motion.tween(motion.standard),
        label = "reasonArrow"
    )

    Column(Modifier.padding(bottom = 6.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.sm))
                .clickable { open = !open }
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (streaming) {
                ThinkingOrb()
            } else {
                Box(
                    Modifier.size(12.dp).clip(CircleShape)
                        .background(colors.brandDim.copy(alpha = 0.18f))
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                if (streaming) stringResource(R.string.chat_reasoning_streaming) else stringResource(R.string.chat_reasoning_done, preview),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.chat_reasoning_chars, text.length),
                color = colors.textTertiary.copy(alpha = 0.6f), fontSize = LiyanType.caption.fontSize
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = if (open) stringResource(R.string.chat_collapse) else stringResource(R.string.chat_expand),
                tint = colors.brandDim.copy(alpha = 0.7f),
                modifier = Modifier.size(11.dp).rotate(arrow + 180f)
            )
        }

        if (streaming) {
            // 实时窗口：三行、底部对齐。
            // 【5.0.0 修复】以前是 height(56.dp) + clipToBounds：字体放大到 1.5x 以上时
            // 第三行会被硬切掉（07 §3.2 禁止裁切放大后的文字）。现在只给下限，高度随字号长。
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(start = 20.dp, top = 4.dp)
            ) {
                Text(
                    text.takeLast(240).trimStart(),
                    color = colors.textTertiary.copy(alpha = 0.85f),
                    fontSize = LiyanType.caption.fontSize,
                    lineHeight = 17.sp,
                    maxLines = 3,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart)
                )
            }
        }

        Reveal(open = open) {
            Text(
                text.takeLast(4000),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 20.dp, top = 6.dp)
            )
        }
    }
}

/**
 * 思考中的小轨道：一段淡弧 + 一段亮弧在转。
 *
 * 比三个跳动的点更像"在转脑子"，也不占宽度 —— 它的尺寸和静止时的圆点一样。
 *
 * 【5.0.7 · 减动效】（02 §4.4）持续旋转属于"最该被关掉"的那类动画：
 * `LocalMotion.current.reduceMotion` 为真时**不创建** `rememberInfiniteTransition`，
 * 直接按固定角度（0°，也就是正常模式的首帧）静态画一帧；正常模式行为完全不变。
 */
@Composable
private fun ThinkingOrb(size: Dp = 12.dp) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val motion = com.myai.afterimage.ui.theme.LocalMotion.current
    // 减动效：连 transition 都不建（不是建了再调到 0），只有静态一帧
    val angle: Float = if (motion.reduceMotion) 0f else rememberOrbAngle()
    Canvas(Modifier.size(size)) {
        val stroke = 1.3.dp.toPx()
        drawArc(
            color = colors.brandDim.copy(alpha = 0.25f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = Stroke(width = stroke)
        )
        rotate(angle) {
            drawArc(
                color = colors.brand.copy(alpha = 0.9f),
                startAngle = 0f,
                sweepAngle = 100f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * 思考轨道的旋转角度（0→360，1 秒一圈）。
 *
 * 单独抽出来是因为**它只能在正常动效下被调用**：[ThinkingOrb] 在减动效时不进这个函数，
 * `rememberInfiniteTransition` 也就不会被创建（02 §4.4 要求可停/可静态）。
 */
@Composable
private fun rememberOrbAngle(): Float {
    val transition = rememberInfiniteTransition(label = "thinkingOrb")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbAngle"
    )
    return angle
}

/* ---------------------------------- 错误 / 留痕 / 撤销 ---------------------------------- */

@Composable
private fun ErrorBar(message: String, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(Radius.md))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        colors.danger.copy(alpha = 0.10f),
                        colors.surface.copy(alpha = 0.92f)
                    )
                )
            )
            .border(0.7.dp, colors.danger.copy(alpha = 0.35f), RoundedCornerShape(Radius.md))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            message,
            color = colors.danger,
            fontSize = LiyanType.caption.fontSize,
            lineHeight = 17.sp,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .size(30.dp)
                .a11yTarget()
                .clip(CircleShape)
                .bounceClick(scaleDown = 0.86f, onClick = onRetry),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.chat_retry), tint = colors.brand, modifier = Modifier.size(17.dp))
        }
        Box(
            Modifier
                .size(30.dp)
                .a11yTarget()
                .clip(CircleShape)
                .bounceClick(scaleDown = 0.86f, onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.chat_close), tint = colors.textTertiary, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun UndoRow(summary: String, onUndo: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surface.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(summary, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            Modifier
                .a11yTarget()
                .clip(CircleShape)
                .border(0.6.dp, colors.brandDim.copy(alpha = 0.45f), CircleShape)
                .bounceClick(scaleDown = 0.9f, onClick = onUndo)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(stringResource(R.string.chat_undo), color = colors.brandDim, fontSize = LiyanType.caption.fontSize)
        }
    }
}

/** 发送钮底色：三态分别是"停""可发""不可发" */
private fun bgBrush(busy: Boolean, active: Boolean, colors: LiyanColors): Brush = when {
    busy -> SolidColor(colors.surfaceRaised)
    active -> Brush.verticalGradient(listOf(colors.brand, colors.brandDim))
    else -> SolidColor(colors.surface.copy(alpha = 0.7f))
}

/** 弹窗里的一行动作 */
@Composable
private fun AuthorizationScopeRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(Radius.sm))
            .background(if (selected) accent.copy(alpha = 0.10f) else Color.Transparent)
            .border(
                0.8.dp,
                if (selected) accent.copy(alpha = 0.65f) else colors.outlineSubtle.copy(alpha = 0.55f),
                RoundedCornerShape(Radius.sm)
            )
            .clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (selected) accent else Color.Transparent)
                .border(1.dp, if (selected) accent else colors.outlineSubtle, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(colors.bg))
            }
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, fontSize = LiyanType.caption.fontSize)
            Text(subtitle, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
        }
    }
}

@Composable
private fun ActionRow(label: String, danger: Boolean = false, onClick: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .bounceClick(scaleDown = 0.98f, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp)
    ) {
        Text(label, color = if (danger) colors.danger else colors.textPrimary, fontSize = LiyanType.body.fontSize)
    }
}

/* ------------------------------ 日期分区（纸面版式） ------------------------------ */

/**
 * 归并 key：同一"天"返回同一个数，跨天返回不同的数。
 *
 * 为什么不用 `createdAt / 86400000`：那是按 UTC 切天，东八区 08:00 之前的消息会被算到前一天。
 * 这里用 `Calendar` 取本地的年/月/日再拼成一个整数，任何时区都对。
 */
private fun dayKey(ts: Long): Long {
    val c = java.util.Calendar.getInstance()
    c.timeInMillis = ts
    return c.get(java.util.Calendar.YEAR) * 10000L +
        (c.get(java.util.Calendar.MONTH) + 1) * 100L +
        c.get(java.util.Calendar.DAY_OF_MONTH)
}

/**
 * 日期分区的文案：今天 / 昨天 / M 月 d 日。
 *
 * 为什么"今天/昨天"要用词而不是数字：聊天页里"今天"是用户实际在用的时间参照，
 * 写成"12 月 8 日"要多做一次心算。跨年时才带年份，避免去年的"1 月 2 日"被误读成今年。
 */
@Composable
private fun dayLabel(ts: Long): String {
    val now = System.currentTimeMillis()
    val today = dayKey(now)
    val key = dayKey(ts)
    return when {
        key == today -> stringResource(R.string.chat_today)
        key == dayKey(now - 86_400_000L) -> stringResource(R.string.chat_yesterday)
        else -> {
            val pattern = stringResource(R.string.chat_date_pattern)
            val sameYear = key / 10000L == today / 10000L
            val fmt = java.text.SimpleDateFormat(
                if (sameYear) pattern else "yyyy $pattern",
                java.util.Locale.getDefault()
            )
            fmt.format(java.util.Date(ts))
        }
    }
}
