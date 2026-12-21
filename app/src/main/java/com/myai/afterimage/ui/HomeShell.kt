/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.R
import com.myai.afterimage.AppGraph
import com.myai.afterimage.data.ProviderReadiness
import com.myai.afterimage.data.ProviderStatus
import com.myai.afterimage.data.LocalProfile
import com.myai.afterimage.data.db.ConversationEntity
import com.myai.afterimage.domain.AuthorizationGrant
import com.myai.afterimage.ui.components.AppIconButton
import com.myai.afterimage.ui.components.ProfileAvatar
import com.myai.afterimage.ui.components.AppGroupDivider
import com.myai.afterimage.ui.components.AppGroupRow
import com.myai.afterimage.ui.components.AppGroupSurface
import com.myai.afterimage.ui.components.AppSectionTitle
import com.myai.afterimage.ui.components.BeyondAmbientLayer
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.components.LiquidGlassSurface
import com.myai.afterimage.ui.components.paperGrain
import com.myai.afterimage.ui.components.RefractiveFocusCore
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.LocalLiyanColors
import com.myai.afterimage.ui.theme.LocalExperience
import com.myai.afterimage.ui.theme.LocalMotion
import com.myai.afterimage.ui.theme.Radius
import com.myai.afterimage.ui.theme.Sizes
import com.myai.afterimage.ui.theme.Spacing
import com.myai.afterimage.viewmodel.ChatViewModel
import com.myai.afterimage.viewmodel.ToolStep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HomeTab { HOME, CHAT, DISCOVER, PROFILE }
enum class DockStyle { FLOATING, GLASS, COMPACT }
enum class HomeBackgroundStyle { PAPER, CLEAN, GRADIENT }

private fun dockTabOf(id: String): HomeTab? = when (id) {
    "home" -> HomeTab.HOME
    "chat" -> HomeTab.CHAT
    "discover" -> HomeTab.DISCOVER
    "profile" -> HomeTab.PROFILE
    else -> null
}

/**
 * 新顶层壳：首页、对话、发现、我的。
 *
 * 首页不是聊天的空态复制品。它负责回答三个问题：模型现在可不可以用、今天能做什么、
 * 当前有没有正在运行的任务。真正读长文和连续对话仍进入独立聊天工作区。
 */
@Composable
fun HomeShell(
    vm: ChatViewModel,
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    showBottomBar: Boolean,
    onNavigate: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit,
    profile: LocalProfile,
    chatDetailVisible: Boolean,
    onOpenConversation: (Long) -> Unit,
    onNewConversation: () -> Unit,
    onExitChatDetail: () -> Unit,
    wallpaperUri: String?,
    wallpaperDim: Float,
    hiddenModules: Set<String>,
    customPages: List<org.json.JSONObject>,
    onOpenCustomPage: (org.json.JSONObject) -> Unit,
    personalizationVersion: Int = 0
) {
    val colors = LocalLiyanColors.current
    val experience = LocalExperience.current
    val motion = LocalMotion.current
    val provider by vm.providerStatus.collectAsStateWithLifecycle()
    val conversations by vm.conversationList.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val steps by vm.toolSteps.collectAsStateWithLifecycle()
    val authorizations by vm.authorizations.collectAsStateWithLifecycle()
    val dockStyle = remember(personalizationVersion) {
        runCatching { DockStyle.valueOf(AppGraph.prefs.dockStyle().uppercase()) }
            .getOrDefault(DockStyle.FLOATING)
    }
    val dockTabs = remember(personalizationVersion) {
        AppGraph.prefs.dockTabs().mapNotNull(::dockTabOf).ifEmpty { HomeTab.entries }
    }
    val dockLabels = remember(personalizationVersion) { AppGraph.prefs.dockShowLabels() }
    val backgroundStyle = remember(personalizationVersion) {
        runCatching { HomeBackgroundStyle.valueOf(AppGraph.prefs.backgroundStyle().uppercase()) }
            .getOrDefault(HomeBackgroundStyle.PAPER)
    }
    val dashboardCards = remember(personalizationVersion) { AppGraph.prefs.dashboardCards() }
    val tabStateHolder = rememberSaveableStateHolder()
    val grain = if (backgroundStyle == HomeBackgroundStyle.PAPER) Modifier.paperGrain() else Modifier
    Box(Modifier.fillMaxSize()) {
        BeyondAmbientLayer(
            modifier = Modifier.fillMaxSize(),
            intensity = if (backgroundStyle == HomeBackgroundStyle.CLEAN) 0.32f else if (backgroundStyle == HomeBackgroundStyle.GRADIENT) 1f else 0.62f
        )
        if (backgroundStyle == HomeBackgroundStyle.PAPER) {
            Box(Modifier.fillMaxSize().then(grain))
        }
        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                val enter = slideInHorizontally(motion.tween(motion.standard)) { width ->
                    ((if (forward) width / 10 else -width / 10) * experience.pageMotion).toInt()
                } + fadeIn(motion.tween(motion.standard)) + scaleIn(
                    initialScale = 1f - 0.015f * experience.spatialDepth,
                    animationSpec = motion.tween(motion.standard)
                )
                val exit = slideOutHorizontally(motion.tween(motion.feedback)) { width ->
                    ((if (forward) -width / 16 else width / 16) * experience.pageMotion).toInt()
                } + fadeOut(motion.tween(motion.feedback)) + scaleOut(
                    targetScale = 1f - 0.008f * experience.spatialDepth,
                    animationSpec = motion.tween(motion.feedback)
                )
                enter togetherWith exit
            },
            label = "homeTab"
        ) { tab ->
            tabStateHolder.SaveableStateProvider(tab.name) {
            when (tab) {
                HomeTab.CHAT -> Box(Modifier.fillMaxSize()) {
                    val overviewModifier = Modifier.fillMaxSize()
                        .then(
                            if (chatDetailVisible) {
                                Modifier
                                    .clearAndSetSemantics { }
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitPointerEvent().changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                            } else {
                                Modifier
                            }
                        )
                    Box(overviewModifier) {
                        ChatOverviewScreen(
                            profile = profile,
                            conversations = conversations,
                            provider = provider,
                            onModelChanged = vm::refreshActiveModel,
                            onOpenSettings = onOpenSettings,
                            onOpenAccount = onOpenAccount,
                            onOpenConversation = onOpenConversation,
                            onNewConversation = onNewConversation
                        )
                    }
                    AnimatedVisibility(
                        visible = chatDetailVisible,
                        enter = slideInHorizontally(motion.tween(motion.spatial)) { it / 7 } +
                            fadeIn(motion.tween(motion.standard)),
                        exit = slideOutHorizontally(motion.tween(motion.standard)) { it / 9 } +
                            fadeOut(motion.tween(motion.feedback))
                    ) {
                        ChatShell(
                            vm = vm,
                            onBack = onExitChatDetail,
                            onNavigate = onNavigate,
                            onOpenSettings = onOpenSettings,
                            onOpenAccount = onOpenAccount,
                            wallpaperUri = wallpaperUri,
                            wallpaperDim = wallpaperDim,
                            hiddenModules = hiddenModules,
                            customPages = customPages,
                            onOpenCustomPage = onOpenCustomPage,
                            bottomBarInset = if (showBottomBar) 118.dp else 0.dp
                        )
                    }
                }
                HomeTab.HOME -> AssistantHome(
                    provider = provider,
                    profile = profile,
                    busy = busy,
                    steps = steps,
                    conversations = conversations,
                    onOpenChat = { onSelectTab(HomeTab.CHAT) },
                    onOpenDiscover = { onSelectTab(HomeTab.DISCOVER) },
                    onOpenSettings = onOpenSettings,
                    onOpenAccount = onOpenAccount,
                    onNavigate = onNavigate,
                    showAtmosphere = backgroundStyle != HomeBackgroundStyle.CLEAN,
                    dashboardCards = dashboardCards
                )
                HomeTab.DISCOVER -> DiscoverHome(
                    hiddenModules = hiddenModules,
                    onNavigate = onNavigate
                )
                HomeTab.PROFILE -> ProfileHome(
                    provider = provider,
                    profile = profile,
                    authorizations = authorizations,
                    onOpenSettings = onOpenSettings,
                    onOpenAccount = onOpenAccount,
                    onNavigate = onNavigate,
                    onRevokeAuthorization = vm::revokeAuthorizations
                )
            }
        }
        }

        AnimatedVisibility(
            visible = showBottomBar,
            enter = fadeIn(motion.tween(motion.feedback)),
            exit = fadeOut(motion.tween(motion.feedback)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            BottomNavigationBar(
                selected = selectedTab,
                onSelect = onSelectTab,
                tabs = dockTabs,
                style = dockStyle,
                showLabels = dockLabels,
                profile = profile
            )
        }
    }
}

@Composable
internal fun AssistantHome(
    provider: ProviderStatus,
    profile: LocalProfile = LocalProfile("理砚用户", "liyan_preview", null, false),
    busy: Boolean,
    steps: List<ToolStep>,
    conversations: List<ConversationEntity>,
    onOpenChat: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit = {},
    onNavigate: (String) -> Unit,
    showAtmosphere: Boolean = true,
    dashboardCards: List<String> = listOf("hero", "prompt", "quick", "current", "recent")
) {
    val colors = LocalLiyanColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().contentMaxWidth(ContentWidth.standard),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            HomeTopBar(
                profile = profile,
                provider = provider,
                onOpenSettings = onOpenSettings,
                onOpenAccount = onOpenAccount
            )
        }
        items(dashboardCards, key = { it }) { card ->
            when (card) {
                "hero" -> HeroHeader(
                    provider = provider,
                    profile = profile,
                    onOpenSettings = onOpenSettings,
                    showAtmosphere = showAtmosphere
                )
                "prompt" -> PrimaryPromptCard(onClick = onOpenChat)
                "quick" -> Column {
                    AppSectionTitle(title = stringResource(R.string.home_tile_tools))
                    AppGroupSurface {
                        AppGroupRow(
                            title = stringResource(R.string.home_tile_record),
                            icon = Icons.Rounded.EditNote,
                            iconTint = colors.brand,
                            onClick = { onNavigate("record-edit") }
                        )
                        AppGroupDivider()
                        AppGroupRow(
                            title = stringResource(R.string.journal_title),
                            icon = Icons.Rounded.Book,
                            iconTint = colors.warning,
                            onClick = { onNavigate("journal") }
                        )
                        AppGroupDivider()
                        AppGroupRow(
                            title = stringResource(R.string.home_tile_remote),
                            icon = Icons.Rounded.Computer,
                            iconTint = colors.success,
                            onClick = { onNavigate("remote") }
                        )
                        AppGroupDivider()
                        AppGroupRow(
                            title = stringResource(R.string.home_tile_workspace),
                            icon = Icons.Rounded.Folder,
                            iconTint = colors.brandDim,
                            onClick = { onNavigate("workspace") }
                        )
                        AppGroupDivider()
                        AppGroupRow(
                            title = stringResource(R.string.home_all_capabilities),
                            icon = Icons.Rounded.Widgets,
                            iconTint = colors.creative,
                            onClick = onOpenDiscover
                        )
                        AppGroupDivider()
                        AppGroupRow(
                            title = stringResource(R.string.beyond_home_title),
                            icon = Icons.Rounded.AutoAwesome,
                            iconTint = colors.info,
                            onClick = { onNavigate("beyond-lab") }
                        )
                    }
                }
                "current" -> if (busy || steps.isNotEmpty()) {
                    CurrentTaskCard(busy = busy, steps = steps, onOpenChat = onOpenChat)
                }
                "recent" -> Column {
                    SectionHeading(
                        title = stringResource(R.string.home_recent_title),
                        action = stringResource(R.string.home_recent_all),
                        onAction = onOpenChat
                    )
                    if (conversations.isEmpty()) {
                        EmptyActivityCard(onOpenChat)
                    } else {
                        AppGroupSurface {
                            conversations.take(3).forEachIndexed { index, conversation ->
                                RecentConversationRow(conversation, onOpenChat)
                                if (index < minOf(conversations.size, 3) - 1) AppGroupDivider()
                            }
                        }
                    }
                }
                "studio" -> AppGroupSurface {
                    AppGroupRow(
                        title = stringResource(R.string.studio_inbox_title),
                        icon = Icons.Rounded.Inbox,
                        iconTint = colors.info,
                        onClick = { onNavigate("inbox") }
                    )
                    AppGroupDivider()
                    AppGroupRow(
                        title = stringResource(R.string.assistant_center_title),
                        icon = Icons.Rounded.AutoAwesome,
                        iconTint = colors.brand,
                        onClick = { onNavigate("assistants") }
                    )
                    AppGroupDivider()
                    AppGroupRow(
                        title = stringResource(R.string.beyond_home_title),
                        icon = Icons.Rounded.AutoAwesome,
                        iconTint = colors.creative,
                        onClick = { onNavigate("beyond-lab") }
                    )
                }
            }
            }
        }
    }

@Composable
private fun HomeTopBar(
    profile: LocalProfile,
    provider: ProviderStatus,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit
) {
    val colors = LocalLiyanColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceRaised)
                .border(0.8.dp, colors.brand.copy(alpha = 0.36f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = colors.brand,
                modifier = Modifier.size(23.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.app_name),
            color = colors.textPrimary,
            fontSize = LiyanType.headline.fontSize,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.width(10.dp))
        Text(
            provider.displayModel.ifBlank { modelStatusText(provider) },
            color = colors.textTertiary,
            fontSize = LiyanType.caption.fontSize,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.surface.copy(alpha = 0.72f))
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 9.dp, vertical = 5.dp)
        )
        Spacer(Modifier.weight(1f))
        Box(
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenAccount),
            contentAlignment = Alignment.Center
        ) {
            ProfileAvatar(profile = profile, size = 38.dp)
        }
        Spacer(Modifier.width(8.dp))
        AppIconButton(
            contentDescription = stringResource(R.string.home_settings),
            onClick = onOpenSettings,
            visualSize = 42.dp,
            background = colors.surface.copy(alpha = 0.76f),
            borderColor = colors.outlineSubtle
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = null, tint = colors.textPrimary)
        }
    }
}

@Composable
private fun HeroHeader(
    provider: ProviderStatus,
    profile: LocalProfile,
    onOpenSettings: () -> Unit,
    showAtmosphere: Boolean
) {
    val colors = LocalLiyanColors.current
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth().height(196.dp),
        cornerRadius = Radius.xl,
        contentPadding = 0.dp
    ) {
        Box(Modifier.fillMaxSize()) {
            if (showAtmosphere) HeroAtmosphere()
            Column(Modifier.fillMaxSize().padding(horizontal = Spacing.xl, vertical = Spacing.lg)) {
                Text(
                    stringResource(R.string.home_greeting_personal, profile.nickname),
                    color = colors.textSecondary,
                    fontSize = LiyanType.subtitle.fontSize
                )
                Text(
                    stringResource(R.string.home_greeting_question),
                    color = colors.textPrimary,
                    fontSize = LiyanType.display.fontSize,
                    lineHeight = LiyanType.display.lineHeight,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = Sizes.touchTarget * 1.6f)
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .height(34.dp)
                            .clip(CircleShape)
                            .background(colors.bg.copy(alpha = 0.48f))
                            .border(0.8.dp, statusColor(provider).copy(alpha = 0.52f), CircleShape)
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = Spacing.md),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor(provider)))
                            Spacer(Modifier.width(7.dp))
                            Text(
                                modelStatusText(provider),
                                color = colors.textPrimary,
                                fontSize = LiyanType.caption.fontSize
                            )
                        }
                    }
                }
            }
            RefractiveFocusCore(
                active = provider.readiness == ProviderReadiness.READY,
                contentDescription = modelStatusText(provider),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = Spacing.sm, end = Spacing.xs)
            )
        }
    }
}

@Composable
private fun HeroAtmosphere() {
    val colors = LocalLiyanColors.current
    Canvas(Modifier.fillMaxSize()) {
        val lens = Offset(size.width * 0.83f, size.height * 0.23f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    colors.brand.copy(alpha = 0.32f),
                    colors.info.copy(alpha = 0.12f),
                    colors.info.copy(alpha = 0.001f)
                ),
                center = lens,
                radius = size.minDimension * 0.58f
            ),
            radius = size.minDimension * 0.58f,
            center = lens
        )
        repeat(3) { index ->
            drawCircle(
                colors.brand.copy(alpha = 0.12f - index * 0.02f),
                radius = size.minDimension * (0.13f + index * 0.055f),
                center = lens,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f)
            )
        }
        drawHill(colors.brand.copy(alpha = 0.055f), size.height * 0.62f)
        drawHill(colors.info.copy(alpha = 0.05f), size.height * 0.76f)
        drawHill(colors.surfaceSunken.copy(alpha = 0.40f), size.height * 0.90f)
    }
}

private fun DrawScope.drawHill(color: Color, baseline: Float) {
    val path = androidx.compose.ui.graphics.Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, baseline)
        cubicTo(
            size.width * 0.22f, baseline - size.height * 0.16f,
            size.width * 0.42f, baseline + size.height * 0.03f,
            size.width * 0.62f, baseline - size.height * 0.08f
        )
        cubicTo(
            size.width * 0.80f, baseline - size.height * 0.17f,
            size.width * 0.90f, baseline + size.height * 0.02f,
            size.width, baseline - size.height * 0.04f
        )
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

@Composable
private fun PrimaryPromptCard(onClick: () -> Unit) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(colors.surface.copy(alpha = 0.72f))
            .bounceClick(scaleDown = 0.985f, onClickLabel = stringResource(R.string.home_start), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = colors.brand, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.home_start), color = colors.textPrimary, fontSize = LiyanType.title.fontSize)
        }
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = stringResource(R.string.home_open_chat),
            tint = colors.brand,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun CurrentTaskCard(
    busy: Boolean,
    steps: List<ToolStep>,
    onOpenChat: () -> Unit
) {
    val colors = LocalLiyanColors.current
    val motion = LocalMotion.current
    val progress = if (steps.isEmpty()) 0f else steps.count { !it.running && it.ok }.toFloat() / steps.size
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), motion.tween(motion.expand), label = "taskProgress")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.brandContainer.copy(alpha = 0.5f))
            .clickable(onClick = onOpenChat)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Insights, contentDescription = null, tint = colors.warning, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (busy || steps.isNotEmpty()) stringResource(R.string.home_task_running)
                else stringResource(R.string.home_task_idle),
                color = colors.textPrimary,
                fontSize = LiyanType.subtitle.fontSize,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (steps.isEmpty()) stringResource(R.string.home_task_open)
                else stringResource(R.string.home_task_steps, steps.size),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize
            )
        }
        Spacer(Modifier.height(12.dp))
        if (steps.isEmpty()) {
            Text(
                stringResource(R.string.home_task_empty_hint),
                color = colors.textSecondary,
                fontSize = LiyanType.body.fontSize
            )
        } else {
            steps.takeLast(3).forEach { step ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (step.running) Icons.Rounded.SpaceDashboard else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (step.running) colors.brand else if (step.ok) colors.success else colors.danger,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        step.label,
                        color = colors.textSecondary,
                        fontSize = LiyanType.caption.fontSize,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (step.running) stringResource(R.string.task_running)
                        else stringResource(R.string.home_task_done),
                        color = colors.textTertiary,
                        fontSize = LiyanType.caption.fontSize
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(colors.surfaceRaised)) {
                Box(
                    Modifier.fillMaxWidth(animated.coerceAtLeast(0.04f)).height(5.dp)
                        .clip(CircleShape).background(colors.brand)
                )
            }
        }
    }
}

@Composable
private fun RecentConversationRow(conversation: ConversationEntity, onClick: () -> Unit) {
    val colors = LocalLiyanColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .bounceClick(scaleDown = 0.99f, onClickLabel = conversation.title, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(colors.brand.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = colors.brand, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                conversation.title,
                color = colors.textPrimary,
                fontSize = LiyanType.subtitle.fontSize,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                relativeTime(conversation.updatedAt),
                color = colors.textTertiary,
                fontSize = LiyanType.caption.fontSize
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun EmptyActivityCard(onOpenChat: () -> Unit) {
    val colors = LocalLiyanColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .background(colors.surface.copy(alpha = 0.62f))
            .clickable(onClick = onOpenChat)
            .padding(16.dp)
    ) {
        Text(stringResource(R.string.home_recent_empty), color = colors.textSecondary, fontSize = LiyanType.body.fontSize)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.home_recent_empty_hint), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
    }
}

@Composable
private fun SectionHeading(title: String, action: String, onAction: () -> Unit) {
    val colors = LocalLiyanColors.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = colors.textPrimary, fontSize = LiyanType.title.fontSize, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text(
            action,
            color = colors.textTertiary,
            fontSize = LiyanType.caption.fontSize,
            modifier = Modifier.clickable(onClick = onAction).padding(6.dp)
        )
    }
}

@Composable
internal fun DiscoverHome(hiddenModules: Set<String>, onNavigate: (String) -> Unit) {
    val colors = LocalLiyanColors.current
    val tools = buildList {
        add(DiscoverTool(Icons.Rounded.EditNote, R.string.home_tile_record, null, colors.brand, "record"))
        add(DiscoverTool(Icons.Rounded.Insights, R.string.discover_stats, R.string.discover_stats_sub, colors.success, "stats"))
        add(DiscoverTool(Icons.AutoMirrored.Rounded.ShowChart, R.string.discover_chart, R.string.discover_chart_sub, colors.info, "chart"))
        add(DiscoverTool(Icons.Rounded.PhotoLibrary, R.string.discover_photos, null, colors.creative, "photos"))
        add(DiscoverTool(Icons.Rounded.Collections, R.string.discover_memory, null, colors.brandDim, "memory"))
        add(DiscoverTool(Icons.Rounded.HourglassEmpty, R.string.discover_countdown, null, colors.warning, "countdown"))
        add(DiscoverTool(Icons.Rounded.Folder, R.string.home_tile_workspace, null, colors.brand, "workspace"))
        add(DiscoverTool(Icons.Rounded.MusicNote, R.string.discover_music, null, colors.creative, "bgm"))
        add(DiscoverTool(Icons.Rounded.Computer, R.string.home_tile_remote, null, colors.info, "remote"))
        add(DiscoverTool(Icons.Rounded.Inbox, R.string.studio_inbox_title, null, colors.info, "inbox"))
        add(DiscoverTool(Icons.Rounded.Search, R.string.studio_search_title, null, colors.creative, "universal-search"))
        add(DiscoverTool(Icons.Rounded.Extension, R.string.studio_plugins_title, null, colors.brand, "plugins"))
        add(DiscoverTool(Icons.Rounded.Extension, R.string.studio_connectors_title, null, colors.success, "connectors"))
        add(DiscoverTool(Icons.Rounded.History, R.string.studio_activity_title, null, colors.warning, "studio-activity"))
        add(DiscoverTool(Icons.Rounded.SpaceDashboard, R.string.studio_dashboard_title, null, colors.brandDim, "dashboard"))
        add(DiscoverTool(Icons.Rounded.CloudUpload, R.string.studio_backup_title, null, colors.success, "studio-backup"))
        add(DiscoverTool(Icons.Rounded.Widgets, R.string.studio_tool_registry_title, R.string.studio_tool_registry_subtitle, colors.brand, "tool-registry"))
        add(DiscoverTool(Icons.Rounded.Book, R.string.journal_title, null, colors.warning, "journal"))
        add(DiscoverTool(Icons.Rounded.AutoAwesome, R.string.assistant_center_title, null, colors.brand, "assistants"))
        add(DiscoverTool(Icons.Rounded.AutoAwesome, R.string.beyond_home_title, null, colors.info, "beyond-lab"))
    }.filterNot { it.route in hiddenModules }
    val byRoute = tools.associateBy { it.route }
    val sections = listOf(
        R.string.discover_section_content to listOf("record", "journal", "countdown", "photos", "memory"),
        R.string.discover_section_review to listOf("stats", "chart"),
        R.string.discover_section_work to listOf("workspace", "remote", "inbox", "universal-search", "assistants", "beyond-lab"),
        R.string.discover_section_system to
            listOf("plugins", "connectors", "tool-registry", "studio-activity", "dashboard", "studio-backup", "bgm")
    )

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().contentMaxWidth(ContentWidth.standard),
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 118.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Text(stringResource(R.string.discover_title), color = colors.textPrimary, fontSize = LiyanType.display.fontSize)
        }
        sections.forEach { (titleRes, routes) ->
            val rows = routes.mapNotNull(byRoute::get)
            if (rows.isNotEmpty()) {
                item(key = "discover-$titleRes") {
                    Column {
                        AppSectionTitle(title = stringResource(titleRes))
                        AppGroupSurface {
                            rows.forEachIndexed { index, tool ->
                                AppGroupRow(
                                    title = stringResource(tool.title),
                                    subtitle = tool.subtitle?.let { stringResource(it) },
                                    icon = tool.icon,
                                    iconTint = tool.tint,
                                    onClick = { onNavigate(tool.route) }
                                )
                                if (index < rows.lastIndex) AppGroupDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class DiscoverTool(
    val icon: ImageVector,
    val title: Int,
    val subtitle: Int?,
    val tint: Color,
    val route: String
)

@Composable
internal fun ProfileHome(
    provider: ProviderStatus,
    profile: LocalProfile = LocalProfile("理砚用户", "liyan_preview", null, false),
    authorizations: List<AuthorizationGrant>,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit,
    onNavigate: (String) -> Unit,
    onRevokeAuthorization: () -> Unit
) {
    val colors = LocalLiyanColors.current
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().contentMaxWidth(ContentWidth.standard),
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 118.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item {
            Text(stringResource(R.string.profile_title), color = colors.textPrimary, fontSize = LiyanType.display.fontSize)
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.xl)).background(colors.surface.copy(alpha = 0.78f))
                    .clickable(onClick = onOpenAccount).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProfileAvatar(profile = profile, size = 64.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(profile.nickname, color = colors.textPrimary, fontSize = LiyanType.title.fontSize)
                    Text(profile.accountId, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                    Text(modelStatusText(provider), color = statusColor(provider), fontSize = LiyanType.caption.fontSize)
                }
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.success, modifier = Modifier.size(22.dp))
            }
        }
        item {
            Column {
                AppSectionTitle(title = stringResource(R.string.profile_section_shortcuts))
                AppGroupSurface {
                    AppGroupRow(
                        title = stringResource(R.string.profile_settings),
                        icon = Icons.Rounded.Settings,
                        iconTint = colors.brand,
                        onClick = onOpenSettings
                    )
                    AppGroupDivider()
                    AppGroupRow(
                        title = stringResource(R.string.profile_local),
                        icon = Icons.Rounded.Person,
                        iconTint = colors.info,
                        onClick = onOpenAccount
                    )
                    AppGroupDivider()
                    AppGroupRow(
                        title = stringResource(R.string.profile_workspace),
                        icon = Icons.Rounded.Folder,
                        iconTint = colors.warning,
                        onClick = { onNavigate("workspace") }
                    )
                    AppGroupDivider()
                    AppGroupRow(
                        title = stringResource(R.string.profile_about),
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        iconTint = colors.creative,
                        onClick = { onNavigate("about") }
                    )
                }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.lg)).background(colors.surface.copy(alpha = 0.78f))
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.profile_authorizations), color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                    Spacer(Modifier.weight(1f))
                    if (authorizations.isNotEmpty()) {
                        Text(
                            stringResource(R.string.profile_revoke_all),
                            color = colors.danger,
                            fontSize = LiyanType.caption.fontSize,
                            modifier = Modifier.clickable(onClick = onRevokeAuthorization).padding(6.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (authorizations.isEmpty()) {
                    Text(stringResource(R.string.profile_no_authorizations), color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                } else {
                    authorizations.forEach { grant ->
                        Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(colors.brand))
                            Spacer(Modifier.width(8.dp))
                            Text(grant.label, color = colors.textSecondary, fontSize = LiyanType.caption.fontSize, modifier = Modifier.weight(1f))
                            Text(grant.riskClass.label, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BottomNavigationBar(
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    tabs: List<HomeTab> = HomeTab.entries,
    style: DockStyle = DockStyle.FLOATING,
    showLabels: Boolean = true,
    profile: LocalProfile? = null
) {
    val colors = LocalLiyanColors.current
    val container = when (style) {
        DockStyle.FLOATING -> Brush.linearGradient(
            listOf(colors.surfaceRaised.copy(alpha = 0.94f), colors.surface.copy(alpha = 0.88f), colors.brand.copy(alpha = 0.06f))
        )
        DockStyle.GLASS -> Brush.linearGradient(
            listOf(colors.surfaceRaised.copy(alpha = 0.82f), colors.brand.copy(alpha = 0.10f), colors.info.copy(alpha = 0.055f))
        )
        DockStyle.COMPACT -> Brush.verticalGradient(
            listOf(colors.surfaceSunken.copy(alpha = 0.98f), colors.surface.copy(alpha = 0.94f))
        )
    }
    val dockShape = when (style) {
        DockStyle.FLOATING -> RoundedCornerShape(Radius.lg)
        DockStyle.GLASS -> RoundedCornerShape(Radius.xl)
        DockStyle.COMPACT -> RoundedCornerShape(Radius.md)
    }
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(dockShape)
            .background(container)
            .border(0.8.dp, colors.brand.copy(alpha = 0.28f), dockShape)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        tabs.take(4).forEach { tab ->
            BottomItem(tab, selected, onSelect, style, showLabels, profile, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BottomItem(
    tab: HomeTab,
    selected: HomeTab,
    onSelect: (HomeTab) -> Unit,
    style: DockStyle,
    showLabels: Boolean,
    profile: LocalProfile?,
    modifier: Modifier
) {
    val colors = LocalLiyanColors.current
    val context = LocalContext.current
    val labelRes = when (tab) {
        HomeTab.HOME -> R.string.nav_home
        HomeTab.CHAT -> R.string.nav_chat
        HomeTab.DISCOVER -> R.string.nav_discover
        HomeTab.PROFILE -> R.string.nav_profile
    }
    val icon = when (tab) {
        HomeTab.HOME -> Icons.Rounded.SpaceDashboard
        HomeTab.CHAT -> Icons.AutoMirrored.Rounded.Chat
        HomeTab.DISCOVER -> Icons.Rounded.Explore
        HomeTab.PROFILE -> Icons.Rounded.Person
    }
    val description = stringResource(labelRes)
    val active = selected == tab
    val itemShape = RoundedCornerShape(Radius.sm)
    val activeColor by animateColorAsState(
        targetValue = if (active) colors.brand else colors.textTertiary,
        animationSpec = LocalMotion.current.tween(LocalMotion.current.standard),
        label = "dockItemColor"
    )
    val indicatorScale by animateFloatAsState(
        targetValue = if (active) 1f else 0.3f,
        animationSpec = LocalMotion.current.tween(LocalMotion.current.feedback),
        label = "dockIndicator"
    )
    val itemScale by animateFloatAsState(
        targetValue = if (active) 1.025f else 1f,
        animationSpec = LocalMotion.current.spring(),
        label = "dockItemScale"
    )
    Column(
        modifier
            .clip(itemShape)
            .then(
                if (active) {
                    Modifier.background(
                        Brush.radialGradient(
                            listOf(colors.brand.copy(alpha = 0.16f), colors.brand.copy(alpha = 0.045f), Color.Transparent)
                        )
                    )
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                scaleX = itemScale
                scaleY = itemScale
            }
            .clickable(
                role = Role.Tab,
                onClickLabel = stringResource(labelRes),
                onClick = {
                    com.myai.afterimage.system.SensoryOrchestrator.emit(
                        context,
                        com.myai.afterimage.system.SensoryEvent.NAVIGATE
                    )
                    onSelect(tab)
                }
            )
            .semantics {
                this.selected = active
                contentDescription = description
                role = Role.Tab
            }
            .padding(vertical = if (style == DockStyle.COMPACT) 6.dp else 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .width(20.dp)
                .height(2.dp)
                .graphicsLayer { scaleX = indicatorScale; alpha = if (active) 1f else 0.3f }
                .clip(CircleShape)
                .background(
                    brush = if (active) {
                        Brush.horizontalGradient(listOf(colors.brand, colors.info, colors.brand))
                    } else {
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    }
                )
        )
        Spacer(Modifier.height(5.dp))
        if (tab == HomeTab.PROFILE && profile != null) {
            Box(
                Modifier.size(21.dp),
                contentAlignment = Alignment.Center
            ) {
                ProfileAvatar(profile = profile, size = 21.dp, contentDescription = null)
            }
        } else {
            Icon(icon, contentDescription = null, tint = activeColor, modifier = Modifier.size(21.dp))
        }
        if (showLabels && style != DockStyle.COMPACT) {
            Spacer(Modifier.height(2.dp))
            Text(stringResource(labelRes), color = activeColor, fontSize = LiyanType.caption.fontSize)
        }
    }
}

@Composable
internal fun modelStatusText(status: ProviderStatus): String {
    val display = status.displayModel.ifBlank { stringResource(R.string.model_unknown) }
    return when (status.readiness) {
        ProviderReadiness.READY -> stringResource(R.string.model_status_ready, display)
        ProviderReadiness.DISABLED -> stringResource(R.string.model_status_disabled)
        ProviderReadiness.KEY_MISSING -> stringResource(R.string.model_status_key_missing)
        ProviderReadiness.INCOMPLETE -> stringResource(R.string.model_status_incomplete)
        ProviderReadiness.NOT_CONFIGURED -> stringResource(R.string.model_status_not_configured)
    }
}

@Composable
internal fun statusColor(status: ProviderStatus): Color {
    val colors = LocalLiyanColors.current
    return when (status.readiness) {
        ProviderReadiness.READY -> colors.success
        ProviderReadiness.DISABLED -> colors.textTertiary
        ProviderReadiness.KEY_MISSING -> colors.warning
        ProviderReadiness.INCOMPLETE -> colors.danger
        ProviderReadiness.NOT_CONFIGURED -> colors.textTertiary
    }
}

@Composable
internal fun relativeTime(ms: Long): String {
    val diff = System.currentTimeMillis() - ms
    return when {
        diff < 60_000 -> stringResource(R.string.home_time_just_now)
        diff < 3_600_000 -> stringResource(R.string.home_time_minutes, diff / 60_000)
        diff < 86_400_000 -> stringResource(R.string.home_time_hours, diff / 3_600_000)
        else -> SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    }
}

@Preview(name = "理砚首页 · 暗色", showBackground = true, widthDp = 411, heightDp = 891)
@Preview(
    name = "理砚首页 · 亮色",
    showBackground = true,
    widthDp = 411,
    heightDp = 891,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO
)
@Composable
private fun HomePreview() {
    com.myai.afterimage.ui.theme.AfterImageTheme(reduceMotionOverride = true) {
        val colors = LocalLiyanColors.current
        Box(Modifier.fillMaxSize().background(colors.bg)) {
            AssistantHome(
                provider = ProviderStatus(
                    readiness = ProviderReadiness.READY,
                    configId = "preview",
                    label = "DeepSeek",
                    model = "deepseek-chat",
                    baseUrl = "https://api.deepseek.com"
                ),
                busy = false,
                steps = emptyList(),
                conversations = listOf(
                    ConversationEntity(
                        id = 1,
                        title = stringResource(R.string.home_recent_empty),
                        providerId = "preview",
                        model = "deepseek-chat",
                        createdAt = 0,
                        updatedAt = System.currentTimeMillis()
                    )
                ),
                onOpenChat = {},
                onOpenDiscover = {},
                onOpenSettings = {},
                onNavigate = {}
            )
            Box(Modifier.align(Alignment.BottomCenter)) {
                BottomNavigationBar(HomeTab.HOME, {})
            }
        }
    }
}
