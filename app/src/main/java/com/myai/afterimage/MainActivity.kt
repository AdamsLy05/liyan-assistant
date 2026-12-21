/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myai.afterimage.ui.AboutScreen
import com.myai.afterimage.ui.AccountScreen
import com.myai.afterimage.ui.AuditScreen
import com.myai.afterimage.ui.BgmScreen
import com.myai.afterimage.ui.BeyondLabScreen
import com.myai.afterimage.ui.ChartScreen
import com.myai.afterimage.ui.CountdownScreen
import com.myai.afterimage.ui.CustomPageView
import com.myai.afterimage.ui.CustomPagesScreen
import com.myai.afterimage.ui.ActivityCenterScreen
import com.myai.afterimage.ui.DashboardSettingsScreen
import com.myai.afterimage.ui.ExtensionCenterScreen
import com.myai.afterimage.ui.GlobalSearchScreen
import com.myai.afterimage.ui.HomeShell
import com.myai.afterimage.ui.HomeTab
import com.myai.afterimage.ui.InboxScreen
import com.myai.afterimage.ui.JournalEditScreen
import com.myai.afterimage.ui.JournalScreen
import com.myai.afterimage.ui.LegalCenterScreen
import com.myai.afterimage.ui.AssistantCenterScreen
import com.myai.afterimage.ui.SkillsCenterScreen
import com.myai.afterimage.ui.SettingsHubScreen
import com.myai.afterimage.ui.PersonalizationSettingsScreen
import com.myai.afterimage.ui.EngineScreen
import com.myai.afterimage.ui.ExtensionsHubScreen
import com.myai.afterimage.ui.DataPrivacySettingsScreen
import com.myai.afterimage.ui.LocalProfileScreen
import com.myai.afterimage.ui.MemoryScreen
import com.myai.afterimage.ui.PhotosScreen
import com.myai.afterimage.ui.PermissionOnboardingScreen
import com.myai.afterimage.ui.RecordEditScreen
import com.myai.afterimage.ui.RecordScreen
import com.myai.afterimage.ui.RingScreen
import com.myai.afterimage.ui.SettingsScreen
import com.myai.afterimage.ui.SplashScreen
import com.myai.afterimage.ui.StatsScreen
import com.myai.afterimage.ui.StudioBackupScreen
import com.myai.afterimage.ui.ToolRegistryScreen
import com.myai.afterimage.ui.AuthorizationCenterScreen
import com.myai.afterimage.ui.WorkspaceScreen
import com.myai.afterimage.domain.studio.ExtensionKind
import com.myai.afterimage.ui.components.bounceClick
import com.myai.afterimage.ui.theme.AfterImageTheme
import com.myai.afterimage.ui.theme.Easings
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Palette
import com.myai.afterimage.viewmodel.ChatViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/**
 * 单 Activity。
 *
 * 三层叠加，谁都不重建谁：
 *  1. 聊天页常驻最底层（ViewModel、抽屉状态都在它里面，不能被路由切断）；
 *  2. 二级页用 AnimatedContent 横向滑入 + 底层淡出，返回时反向；
 *  3. 开屏与主题切换是纯覆盖层，不进返回栈。
 *
 * 主题切换那一层值得单说：改 Pallete 是瞬间生效的，如果直接切，屏幕会"啪"一下变白/变黑。
 * 这里抓一张旧底色，做一圈从中心向外扩散的"洗色"（旧色整片覆盖 → 中心开出新色的洞），
 * 560ms 收干净，观感像墨在纸上被水冲开。
 */
class MainActivity : ComponentActivity() {

    private data class SharedCapturePayload(
        val title: String,
        val content: String,
        val kind: String
    )

    private val sharedCapture = MutableStateFlow<SharedCapturePayload?>(null)

    /** 系统是否深色（组合之外的版本，供启动前定色板用） */
    private fun systemDarkNow(): Boolean =
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleSharedIntent(intent)
        enableEdgeToEdge()
        /**
         * 【启动前先把色板定死】
         * Palette 的初始值是写死的夜晚色，而用户的主题可能是白天/跟随。
         * 以前靠组合里的 LaunchedEffect 再 apply 一次 —— 于是每次冷启动 Bg 都会"变一次"，
         * 触发一次全屏洗色：轻则启动黑一下，重则洗色动画被打断、遮罩收不回去、整个 App 一片死色。
         * 洗色只该用于"用户在设置里主动切主题"，不该用于启动。
         */
        Palette.apply(
            AppGraph.prefs.themeMode(),
            systemDarkNow(),
            com.myai.afterimage.ui.theme.Accent.of(AppGraph.prefs.accentId())
        )

        setContent {
            AfterImageTheme {
                val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
                val motion = com.myai.afterimage.ui.theme.LocalMotion.current
                val experience = com.myai.afterimage.ui.theme.LocalExperience.current
                var splashDone by remember { mutableStateOf(false) }
                /**
                 * 【路由改成栈，不再是一个 String?】
                 * 以前 route 只有一层：设置 → 关于，返回直接跳回聊天主页，
                 * 用户还得再点一次设置。现在压栈，返回就是"上一级"。
                 */
                val nav = com.myai.afterimage.ui.nav.rememberLiyanNavState()
                val saveableStates = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                val route = nav.current
                var selectedTab by rememberSaveable { mutableStateOf(HomeTab.HOME) }
                var chatDetailVisible by rememberSaveable { mutableStateOf(false) }
                var onboardingDone by remember { mutableStateOf(AppGraph.prefs.onboardingCompleted()) }
                var profileStep by remember { mutableStateOf(false) }
                var customPage by remember { mutableStateOf<org.json.JSONObject?>(null) }
                val prefs = AppGraph.prefs
                val sharedText by sharedCapture.collectAsState()
                val localProfile by AppGraph.profile.profile.collectAsStateWithLifecycle()
                val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
                val focus = androidx.compose.ui.platform.LocalFocusManager.current

                // 配置版本号：从设置页返回时 +1，让抽屉重新读模块开关与自定义页面
                var cfgTick by remember { mutableStateOf(0) }
                /** 这一跳是"返回"还是"前进"：决定二级页横滑的方向（由 NavState 统一记录） */
                val backNav = nav.backNavigating
                val hidden = remember(cfgTick) { prefs.hiddenModules() }
                val pages = remember(cfgTick) { prefs.customPages() }
                // 壁纸：改完在设置页 onThemeChanged → cfgTick++ 就会重读
                val wallpaperUri = remember(cfgTick) { prefs.wallpaperUri() }
                val wallpaperDim = remember(cfgTick) { prefs.wallpaperDim() }

                /** 任何"离开当前可输入界面"的动作都先收键盘 —— 抽屉盖上来时键盘还支着最难看 */
                fun hideIme() {
                    runCatching { keyboard?.hide() }
                    focus.clearFocus()
                }

                fun push(key: String) {
                    hideIme()
                    nav.push(key)
                }

                LaunchedEffect(sharedText) {
                    val payload = sharedText ?: return@LaunchedEffect
                    runCatching {
                        withContext(kotlinx.coroutines.Dispatchers.IO) {
                            AppGraph.studio.addInbox(
                                title = payload.title,
                                content = payload.content,
                                kind = payload.kind,
                                source = "share"
                            )
                        }
                    }
                    sharedCapture.value = null
                    nav.push("inbox")
                }

                fun pop() {
                    cfgTick++
                    nav.pop()
                }

                /**
                 * 根页面的退出策略：2 秒内连按两次才退出（03 §5.1 第 5 条：
                 * 只有在没有更合理的内部返回目标时，才考虑退出应用）。
                 * 用 Toast 而不是自绘提示，是为了即使界面在重组中也能给出反馈。
                 */
                var lastBackAt by remember { mutableStateOf(0L) }
                fun requestExit() {
                    val now = System.currentTimeMillis()
                    if (now - lastBackAt < 2000) {
                        finish()
                    } else {
                        lastBackAt = now
                        android.widget.Toast
                            .makeText(this@MainActivity, getString(R.string.app_exit_hint), android.widget.Toast.LENGTH_SHORT)
                            .show()
                    }
                }

                val vm: ChatViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            ChatViewModel(
                                AppGraph.chat,
                                AppGraph.conversations,
                                AppGraph.providers,
                                AppGraph.taskRuntime
                            ) { id, args ->
                                getString(id, *args.toTypedArray())
                            }
                        }
                    }
                )
                /* ---------------- 应用锁 ---------------- */
                var locked by remember { mutableStateOf(prefs.appLock()) }
                val lockLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
                ) { result ->
                    if (result.resultCode == android.app.Activity.RESULT_OK) locked = false
                }

                /** 拉起系统锁屏验证（图案/密码/指纹）。没设锁屏就直接放行，并把开关关掉。 */
                fun requestUnlock() {
                    val km = getSystemService(android.app.KeyguardManager::class.java)
                    if (km == null || km.isDeviceSecure != true) {
                        prefs.setAppLock(false)
                        locked = false
                        android.widget.Toast
                            .makeText(this@MainActivity, getString(R.string.lock_device_need_password), android.widget.Toast.LENGTH_LONG)
                            .show()
                        return
                    }
                    val intent = km.createConfirmDeviceCredentialIntent(
                        getString(R.string.lock_confirm_title),
                        getString(R.string.lock_confirm_hint)
                    )
                    if (intent == null) {
                        locked = false
                    } else {
                        runCatching { lockLauncher.launch(intent) }
                            .onFailure { locked = false }
                    }
                }

                LaunchedEffect(locked) { if (locked) requestUnlock() }

                // ---------------- 主题：应用 + 交叉淡 ----------------
                val sweep = remember { Animatable(0f) }
                var sweepColor by remember { mutableStateOf<Color?>(null) }
                var lastBg by remember { mutableStateOf(colors.bg) }

                /**
                 * 主题交叉淡。
                 *
                 * 【从"洗色"改成"交叉淡"的理由】
                 * 旧实现是一层**全屏不透明**的旧底色，从中心挖一个越来越大的洞（560ms），
                 * 另配 1s 安全阀兜底 —— 代码注释自己记着"最坏情况会把整个 App 盖成一片死色"。
                 * 那是用动画掩盖不稳定（02 §1.2/§1.3：动画不得阻塞与喧宾夺主）。
                 * 现在只做一件事：把**旧底色**当作一层 220ms 的纯色，从 100% 淡到 0。
                 *  - 它永远是"正在退场的那个底色"，不是一个不透明的第三者 → 不存在死色；
                 *  - 没有洞、没有描边圆、没有 1s 阀：最坏情况是"慢了一帧"，不是"黑屏"；
                 *  - 减动效时 themeFadeMs = 0，颜色立刻切换（不播放）。
                 */
                LaunchedEffect(colors.bg) {
                    val now = colors.bg
                    val previous = lastBg
                    if (now == previous) return@LaunchedEffect
                    lastBg = now
                    val fadeMs = com.myai.afterimage.ui.nav.RouteTransition.themeFadeMs(motion)
                    if (fadeMs <= 0) return@LaunchedEffect
                    sweepColor = previous
                    try {
                        sweep.snapTo(1f)
                        sweep.animateTo(0f, motion.tween(fadeMs, Easings.standard))
                    } finally {
                        withContext(NonCancellable) {
                            runCatching { sweep.snapTo(0f) }
                        }
                        sweepColor = null
                    }
                }

                /**
                 * 安全阀（保留）：任何路径让遮罩停在半路，1 秒后强制清掉。
                 * 交叉淡本身不会盖住界面，所以这里只是"清掉一个可能残留的半透明层"，不再是防黑屏。
                 */
                LaunchedEffect(sweepColor) {
                    if (sweepColor != null) {
                        delay(1000)
                        withContext(NonCancellable) { runCatching { sweep.snapTo(0f) } }
                        sweepColor = null
                    }
                }

                // 开屏兜底：动画链任何一环卡住都不能让用户停在开屏上
                LaunchedEffect(Unit) {
                    delay(3000)
                    splashDone = true
                }

                Box(Modifier.fillMaxSize().background(colors.bg)) {
                    HomeShell(
                        vm = vm,
                        selectedTab = selectedTab,
                        onSelectTab = {
                            hideIme()
                            selectedTab = it
                            if (it == HomeTab.CHAT) chatDetailVisible = false
                        },
                        showBottomBar = route == null && customPage == null &&
                            !(selectedTab == HomeTab.CHAT && chatDetailVisible),
                        onNavigate = { key -> push(key) },
                        onOpenSettings = { push("settings") },
                        onOpenAccount = { push("account") },
                        profile = localProfile,
                        chatDetailVisible = chatDetailVisible,
                        onOpenConversation = { id ->
                            vm.open(id)
                            chatDetailVisible = true
                        },
                        onNewConversation = {
                            vm.newChat()
                            chatDetailVisible = true
                        },
                        onExitChatDetail = { chatDetailVisible = false },
                        wallpaperUri = wallpaperUri,
                        wallpaperDim = wallpaperDim,
                        hiddenModules = hidden,
                        customPages = pages,
                        onOpenCustomPage = { page ->
                            hideIme()
                            customPage = page
                        },
                        personalizationVersion = cfgTick
                    )

                    // 二级页转场：**新页落墨、旧页让位**（参数见 ui/nav/RouteTransition.kt）。
                    // null 分支是透明占位，让聊天页露出来。
                    AnimatedContent(
                        targetState = route,
                        transitionSpec = {
                            // 位移只有 1/12 屏：够建立"从哪边来"，不足以打断阅读（02 §3.3）。
                            // 用 lambda 拿到的**真实可用宽度**（px）算，而不是窗口 dp —— 分屏/抽屉里也成立。
                            val enterMs = com.myai.afterimage.ui.nav.RouteTransition.enterMs(motion)
                            // 位移用 Int 规格、缩放用 Float 规格：`tween` 是泛型工厂，
                            // 不显式给类型参数的话推断不出 T（slideIn 要 IntOffset，scaleIn 要 Float）。
                            val slideSpec = motion.tween<androidx.compose.ui.unit.IntOffset>(enterMs, Easings.enter)
                            val scaleSpec = motion.tween<Float>(enterMs, Easings.enter)
                            val enter = slideInHorizontally(animationSpec = slideSpec) { full ->
                                com.myai.afterimage.ui.nav.RouteTransition.offsetPx(
                                    motion,
                                    full,
                                    experience.pageMotion
                                )
                            } +
                                fadeIn(motion.tween(motion.emphasized)) +
                                scaleIn(
                                    animationSpec = scaleSpec,
                                    initialScale = com.myai.afterimage.ui.nav.RouteTransition.enterScale(
                                        motion,
                                        experience.spatialDepth
                                    )
                                )

                            // 旧页原地淡出，不位移：方向只由新页表达，两页不再"一起糊过去"
                            val exit = fadeOut(
                                motion.tween(com.myai.afterimage.ui.nav.RouteTransition.exitMs(motion), Easings.exit)
                            )

                            if (targetState == null) {
                                fadeIn(tween(1)) togetherWith exit
                            } else if (backNav) {
                                // 返回：方向反过来（从左侧 1/12 屏落下），当前页原地淡出
                                val backIn = slideInHorizontally(animationSpec = slideSpec) { full ->
                                    -com.myai.afterimage.ui.nav.RouteTransition.offsetPx(
                                        motion,
                                        full,
                                        experience.pageMotion
                                    )
                                } +
                                    fadeIn(motion.tween(motion.emphasized)) +
                                    scaleIn(
                                        animationSpec = scaleSpec,
                                        initialScale = com.myai.afterimage.ui.nav.RouteTransition.enterScale(
                                            motion,
                                            experience.spatialDepth
                                        )
                                    )
                                backIn togetherWith exit
                            } else {
                                enter togetherWith exit
                            }
                        },
                        label = "route"
                    ) { key ->
                        if (key == null) {
                            Box(Modifier.fillMaxSize())
                        } else {
                            Box(Modifier.fillMaxSize().background(colors.bg)) {
                                /**
                                 * 每个目的地一份可恢复状态（03 §6.3）。
                                 * 以前返回列表页会回到顶部、搜索词丢失 —— 因为整个 Composable 被重建；
                                 * 现在由 SaveableStateHolder 按路由 key 保存（含 `record-edit|日期` 这种带参 key）。
                                 */
                                saveableStates.SaveableStateProvider(key) {
                                    RouteHost(
                                        key = key,
                                        onBack = { pop() },
                                        onRoute = { next -> if (next != null) push(next) },
                                        onThemeChanged = { cfgTick++ },
                                        onOpenChat = {
                                            hideIme()
                                            selectedTab = HomeTab.CHAT
                                            chatDetailVisible = false
                                            while (nav.current != null) nav.pop()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = customPage != null,
                        enter = slideInHorizontally(motion.tween(motion.spatial, Easings.enter)) { it / 5 } + fadeIn(motion.tween(motion.standard)),
                        exit = slideOutHorizontally(motion.tween(motion.standard, Easings.exit)) { it / 5 } + fadeOut(motion.tween(motion.feedback))
                    ) {
                        customPage?.let { page ->
                            CustomPageView(page = page, onBack = { customPage = null })
                        }
                    }

                    AnimatedVisibility(
                        visible = !splashDone,
                        enter = fadeIn(tween(1)),
                        exit = fadeOut(tween(360))
                    ) {
                        SplashScreen(onFinish = { splashDone = true })
                    }

                    AnimatedVisibility(
                        visible = splashDone && !onboardingDone && !profileStep,
                        enter = fadeIn(motion.tween(motion.standard)),
                        exit = fadeOut(motion.tween(motion.standard))
                    ) {
                        PermissionOnboardingScreen(
                            onDone = { profileStep = true }
                        )
                    }

                    AnimatedVisibility(
                        visible = splashDone && !onboardingDone && profileStep,
                        enter = fadeIn(motion.tween(motion.standard)),
                        exit = fadeOut(motion.tween(motion.standard))
                    ) {
                            LocalProfileScreen(
                            reopen = false,
                            onDone = {
                                AppGraph.prefs.setOnboardingCompleted(true)
                                profileStep = false
                                onboardingDone = true
                            }
                        )
                    }

                    /**
                     * 返回事件唯一的处理器（03 §5.1 / §9.3）。
                     * 优先级：覆盖层（自定义页）→ 抽屉 → 路由栈 → 根页面（再按一次退出）。
                     * 以前 ChatShell 里还挂着一个"再按一次退出"的 BackHandler，两个处理器抢事件，
                     * 会出现"抽屉开着却直接退出"或"返回一次关两层"；现在只在这里决策。
                     */
                    com.myai.afterimage.ui.nav.LiyanBackHandler(
                        nav = nav,
                        overlayVisible = customPage != null || !onboardingDone,
                        onCloseOverlay = {
                            if (customPage != null) customPage = null
                            else {
                                AppGraph.prefs.setOnboardingCompleted(true)
                                profileStep = false
                                onboardingDone = true
                            }
                        },
                        onRootBack = {
                            if (selectedTab == HomeTab.CHAT && chatDetailVisible) {
                                chatDetailVisible = false
                                true
                            } else if (selectedTab != HomeTab.HOME) {
                                selectedTab = HomeTab.HOME
                                true
                            } else false
                        },
                        onExitRequested = { requestExit() }
                    )

                    // 应用锁遮罩：拦在最上层，未解锁时下面的内容一概不可见、不可点
                    if (locked) {
                        Box(
                            Modifier.fillMaxSize().background(colors.bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(R.string.lock_title), color = colors.textPrimary, fontSize = LiyanType.display.fontSize, letterSpacing = 4.sp)
                                Spacer(Modifier.height(10.dp))
                                Text(stringResource(R.string.lock_locked), color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
                                Spacer(Modifier.height(22.dp))
                                Box(
                                    Modifier.clip(CircleShape)
                                        .background(colors.surface)
                                        .border(0.8.dp, colors.outlineSubtle, CircleShape)
                                        .bounceClick(scaleDown = 0.96f) { requestUnlock() }
                                        .padding(horizontal = 22.dp, vertical = 11.dp)
                                ) {
                                    Text(stringResource(R.string.lock_unlock), color = colors.brand, fontSize = LiyanType.subtitle.fontSize)
                                }
                            }
                        }
                    }

                    // 主题交叉淡层：只是"正在退场的旧底色"，会自己淡到 0。
                    // 与洗色层最大的区别：它是同一种颜色的一次淡出，不含任何几何形状（没有洞、没有描边），
                    // 所以不存在"盖住界面"的失败模式 —— 最坏情况只是旧色多停留一帧。
                    val sc = sweepColor
                    if (sc != null && sweep.value > 0.001f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(sc.copy(alpha = sweep.value))
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedIntent(intent)
    }

    private fun handleSharedIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (text.isNotBlank()) {
            sharedCapture.value = SharedCapturePayload("", text.take(200_000), if (text.startsWith("http")) "link" else "text")
            return
        }
        @Suppress("DEPRECATION")
        val uri = intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM) ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val mime = intent.type.orEmpty()
        val kind = if (mime.startsWith("image/")) "image" else "file"
        val title = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { null }
            ?: getString(if (kind == "image") R.string.studio_shared_image else R.string.studio_shared_file)
        sharedCapture.value = SharedCapturePayload(title, uri.toString(), kind)
    }
}

/**
 * 二级页路由表。
 *
 * 单独抽出来是因为它要接三种回调：返回、再跳（设置→关于/审计/自定义）、主题变更通知。
 * 塞在 AnimatedContent 的 lambda 里会很难读。
 */
@Composable
private fun RouteHost(
    key: String,
    onBack: () -> Unit,
    onRoute: (String?) -> Unit,
    onThemeChanged: () -> Unit,
    onOpenChat: () -> Unit
) {
    when (key) {
        "settings" -> SettingsHubScreen(
            onBack = onBack,
            onRoute = { onRoute(it) }
        )
        "settings-ai" -> SettingsScreen(
            onBack = onBack,
            startExpanded = false,
            onOpenAbout = { onRoute("about") },
            onOpenAudit = { onRoute("audit") },
            onOpenCustomPages = { onRoute("customs") },
            onOpenWorkspace = { onRoute("workspace") },
            onOpenPermissions = { onRoute("permissions") },
            onOpenBackup = { onRoute("studio-backup") },
            onThemeChanged = onThemeChanged,
            page = com.myai.afterimage.ui.SettingsPage.AI
        )
        "settings-general" -> SettingsScreen(
            onBack = onBack,
            startExpanded = false,
            onOpenAbout = { onRoute("about") },
            onOpenAudit = { onRoute("audit") },
            onOpenCustomPages = { onRoute("customs") },
            onOpenWorkspace = { onRoute("workspace") },
            onOpenPermissions = { onRoute("permissions") },
            onOpenBackup = { onRoute("studio-backup") },
            onThemeChanged = onThemeChanged,
            page = com.myai.afterimage.ui.SettingsPage.GENERAL
        )
        "settings-personalization" -> PersonalizationSettingsScreen(
            onBack = onBack,
            onThemeChanged = onThemeChanged,
            onOpenDashboard = { onRoute("dashboard") }
        )
        "engine" -> EngineScreen(onBack = onBack)
        "extensions-hub" -> ExtensionsHubScreen(onBack = onBack, onRoute = { onRoute(it) })
        "data-privacy" -> DataPrivacySettingsScreen(onBack = onBack, onRoute = { onRoute(it) })
        "permissions" -> PermissionOnboardingScreen(
            reopen = true,
            onDone = onBack,
            onBack = onBack
        )
        "profile-edit" -> LocalProfileScreen(
            reopen = true,
            onDone = onBack,
            onBack = onBack
        )
        "audit" -> AuditScreen(onBack = onBack)
        "customs" -> CustomPagesScreen(onBack = onBack)
        "about" -> AboutScreen(onBack = onBack, onOpenLegal = { onRoute("legal") })
        "legal" -> LegalCenterScreen(onBack = onBack)
        "record" -> RecordScreen(
            onBack = onBack,
            onAdd = { onRoute("record-edit") },
            onEdit = { date -> onRoute("record-edit|$date") }
        )
        "record-edit" -> RecordEditScreen(onBack = onBack)
        "ring" -> RingScreen(onBack = onBack)
        "stats" -> StatsScreen(onBack = onBack)
        "chart" -> ChartScreen(onBack = onBack)
        "countdown" -> CountdownScreen(onBack = onBack)
        "photos" -> PhotosScreen(onBack = onBack)
        "memory" -> MemoryScreen(onBack = onBack)
        "workspace" -> WorkspaceScreen(onBack = onBack)
        "account" -> AccountScreen(
            onBack = onBack,
            onOpenWorkspace = { onRoute("workspace") },
            onOpenAbout = { onRoute("about") },
            onEditProfile = { onRoute("profile-edit") }
        )
        "bgm" -> BgmScreen(onBack = onBack)
        "remote" -> com.myai.afterimage.ui.RemoteScreen(onBack = onBack)
        "inbox" -> InboxScreen(onBack = onBack)
        "universal-search" -> GlobalSearchScreen(onBack = onBack, onNavigate = { onRoute(it) })
        "plugins" -> ExtensionCenterScreen(kind = ExtensionKind.PLUGIN, onBack = onBack)
        "connectors" -> ExtensionCenterScreen(kind = ExtensionKind.CONNECTOR, onBack = onBack)
        "studio-activity" -> ActivityCenterScreen(
            onBack = onBack,
            onOpenToolAudit = { onRoute("audit") }
        )
        "dashboard" -> DashboardSettingsScreen(
            onBack = onBack,
            onChanged = onThemeChanged
        )
        "studio-backup" -> StudioBackupScreen(
            onBack = onBack,
            onChanged = onThemeChanged
        )
        "tool-registry" -> ToolRegistryScreen(onBack = onBack)
        "authorization-center" -> AuthorizationCenterScreen(onBack = onBack)
        "journal" -> JournalScreen(onBack = onBack, onEdit = { onRoute("journal-edit|$it") })
        "assistants" -> AssistantCenterScreen(
            onBack = onBack,
            onOpenChat = onOpenChat
        )
        "beyond-lab" -> BeyondLabScreen(onBack = onBack)
        "skills" -> SkillsCenterScreen(onBack = onBack)
        else -> if (key.startsWith("record-edit|")) {
            // 带日期的编辑：从历史里点某一天进来
            val date = runCatching {
                java.time.LocalDate.parse(key.substringAfter('|'))
            }.getOrNull()
            if (date == null) RecordEditScreen(onBack = onBack)
            else RecordEditScreen(onBack = onBack, initialDate = date)
        } else if (key.startsWith("journal-edit|")) {
            val id = key.substringAfter('|').toLongOrNull() ?: 0L
            JournalEditScreen(entryId = id, onBack = onBack)
        } else PlaceholderRoute(key = key, onBack = onBack)
    }
}

/**
 * 还没有真实页面的模块占位。
 *
 * 写明「第几期上」，不做看着像已完成的假页面 —— 免得以后自己或接手的人误判。
 */
@Composable
private fun PlaceholderRoute(key: String, onBack: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    val (title, note) = when (key) {
        else -> stringResource(R.string.route_unavailable_title) to
            stringResource(R.string.route_unavailable_body)
    }

    Box(Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .padding(start = 16.dp, top = 48.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .bounceClick(scaleDown = 0.9f, onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = colors.textPrimary)
            }

            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, color = colors.textPrimary, fontSize = LiyanType.display.fontSize, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Text(note, color = colors.textTertiary, fontSize = LiyanType.label.fontSize)
                    Spacer(Modifier.height(14.dp))
                    com.myai.afterimage.ui.components.AppTextButton(
                        text = stringResource(R.string.common_back),
                        onClick = onBack
                    )
                }
            }
        }
    }
}
