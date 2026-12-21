/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myai.afterimage.BuildConfig
import com.myai.afterimage.R
import com.myai.afterimage.ui.components.AppTopBarSolid
import com.myai.afterimage.ui.components.AppGroupRow
import com.myai.afterimage.ui.components.AppGroupSurface
import com.myai.afterimage.ui.components.contentMaxWidth
import com.myai.afterimage.ui.theme.ContentWidth
import com.myai.afterimage.ui.theme.LiyanType
import com.myai.afterimage.ui.theme.Radius

/**
 * 关于页。
 *
 * 更新日志分成两段，是用户明确要求的：
 *  - 上半：新软件从 1.0.0 起的日志；
 *  - 下半：旧版「理砚」v1.6–v2.4.7 的完整存档（折叠，一条不丢）。
 *
 * 两段之间不做合并排序 —— 新软件是另起的版本号，混在一起排会出现
 * "1.0.0 排在 2.4.7 后面"的错觉，反而像在撒谎。
 */
@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLegal: () -> Unit = {}) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    var currentArchiveOpen by rememberSaveable { mutableStateOf(false) }
    var oldArchiveOpen by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().liyanThemeBackground(colors)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            AppTopBarSolid(title = "关于理砚", onBack = onBack)

            LazyColumn(
                Modifier.fillMaxSize().contentMaxWidth(ContentWidth.reading),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 18.dp, end = 18.dp, bottom = 40.dp
                )
            ) {
                item {
                Text(stringResource(R.string.app_name), color = colors.textPrimary, fontSize = LiyanType.display.fontSize, letterSpacing = 4.sp)
                Text("AFTERIMAGE", color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, letterSpacing = 4.sp)
                Spacer(Modifier.height(14.dp))
                Text(
                    "把每天记下来，慢慢看懂自己。",
                    color = colors.textSecondary, fontSize = LiyanType.body.fontSize
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "当前版本 v${BuildConfig.VERSION_NAME}（${BuildConfig.VERSION_CODE}）",
                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                )
                Text(
                    "纯本地 · 记录只存在这台手机；模型请求由你配置的厂商处理。",
                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, lineHeight = 18.sp
                )
                Text(
                    "作者：李炎（AdamsLy） · 原创作品，保留署名权",
                    color = colors.textTertiary, fontSize = LiyanType.caption.fontSize
                )
                Spacer(Modifier.height(22.dp))
                }

                item {
                    AppGroupSurface {
                        AppGroupRow(
                            title = "法律与声明",
                            subtitle = "隐私政策、使用条款、开源许可证与版权",
                            icon = Icons.Rounded.Gavel,
                            onClick = onOpenLegal
                        )
                    }
                }
                item {
                    CurrentReleaseCard(
                        version = AboutLog.newLog.first().first,
                        body = AboutLog.newLog.first().second
                    )
                }
                item {
                    ArchiveDrawer(
                        title = stringResource(R.string.about_current_archive),
                        count = AboutLog.newLog.size,
                        expanded = currentArchiveOpen,
                        onToggle = { currentArchiveOpen = !currentArchiveOpen }
                    ) {
                        Column {
                            AboutLog.newLog.forEach { (version, title) -> LogRow(version, title) }
                        }
                    }
                }
                item {
                    ArchiveDrawer(
                        title = stringResource(R.string.about_old_archive),
                        count = AboutLog.oldLog.size,
                        expanded = oldArchiveOpen,
                        onToggle = { oldArchiveOpen = !oldArchiveOpen }
                    ) {
                        Column {
                            Text(
                                stringResource(R.string.about_old_archive_hint),
                                color = colors.textTertiary,
                                fontSize = LiyanType.caption.fontSize,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            AboutLog.oldLog.forEach { (version, title) -> LogRow(version, title, dim = true) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveDrawer(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.surface)
            .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(Radius.card))
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(15.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = colors.textPrimary, fontSize = LiyanType.subtitle.fontSize)
                Text(
                    stringResource(R.string.about_versions_count, count),
                    color = colors.textTertiary,
                    fontSize = LiyanType.caption.fontSize
                )
            }
            Text(if (expanded) "−" else "+", color = colors.brand, fontSize = LiyanType.title.fontSize)
        }
        if (expanded) {
            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { content() }
        }
    }
}

@Composable
private fun ReleaseFilter(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Box(
        Modifier
            .clip(RoundedCornerShape(Radius.chip))
            .background(if (selected) colors.brand else colors.surface)
            .border(
                0.8.dp,
                if (selected) colors.brand else colors.outlineSubtle,
                RoundedCornerShape(Radius.chip)
            )
            .clickable(role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .semantics { this.selected = selected }
    ) {
        Text(text, color = if (selected) colors.bg else colors.textSecondary, fontSize = LiyanType.label.fontSize)
    }
}

@Composable
private fun CurrentReleaseCard(version: String, body: String) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .border(0.8.dp, colors.brand.copy(alpha = 0.30f), RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(version, color = colors.brand, fontSize = LiyanType.headline.fontSize)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.clip(RoundedCornerShape(Radius.chip)).background(colors.brand.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(stringResource(R.string.about_current_release), color = colors.brand, fontSize = LiyanType.caption.fontSize)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(body, color = colors.textSecondary, fontSize = LiyanType.body.fontSize, lineHeight = LiyanType.body.lineHeight)
    }
}

@Composable
private fun SectionTitle(text: String) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    Text(
        text, color = colors.textTertiary, fontSize = LiyanType.caption.fontSize, letterSpacing = 1.sp,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun LogRow(version: String, title: String, dim: Boolean = false) {
    val colors = com.myai.afterimage.ui.theme.LocalLiyanColors.current
    var open by rememberSaveable(version) { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(Radius.lg))
            .background(colors.surface.copy(alpha = if (dim) 0.66f else 0.9f))
            .border(0.8.dp, colors.outlineSubtle, RoundedCornerShape(Radius.lg))
            .clickable { open = !open }
            .animateContentSize()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                version,
                color = if (dim) colors.textTertiary else colors.brand,
                fontSize = LiyanType.label.fontSize,
                modifier = Modifier.widthIn(min = 64.dp)
            )
            Text(
                if (open) title.substringBefore('。').take(36) else stringResource(R.string.about_version_collapsed),
                color = if (dim) colors.textTertiary else colors.textSecondary,
                fontSize = LiyanType.caption.fontSize,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
        AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
            Text(
                title,
                color = if (dim) colors.textTertiary else colors.textSecondary,
                fontSize = LiyanType.caption.fontSize,
                lineHeight = LiyanType.body.lineHeight,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

/**
 * 日志数据：新软件从 1.0.0 起算；旧版原样存档。
 *
 * 【v5.0.0 起重写成发布说明】（04 §0.1、提案 §7.1）每条只说"用户能感觉到什么"，
 * 分「功能 / 体验 / 性能 / 修复」四档，没内容就不写那一档；
 * **不写**类名、接口名、表名、版本迁移号，也不写内部代称。
 */
object AboutLog {

    val newLog: List<Pair<String, String>> = listOf(
        "v2.2.0" to "Linux 引擎与后台任务版。新增文件删除、移动和回收恢复工具，删除与覆盖默认先备份到理砚回收目录，移动、删除和覆盖会显示完整路径与影响条目并按一次、本轮或本对话授权。聊天页全屏背景现在会消费空白点击，避免事件穿透到下层会话列表。引擎安装页新增基础包、按需组件和可取消子项的完善引擎：支持数据计算、办公、PDF、图片、音视频、OCR、开发、网络与 Excel 公式组件，安装前显示预估大小，APT/PyPI 下载自动校验并记录 SHA-256，失败会回滚本次新增包。模型与工具长任务迁移到应用级运行时，使用前台服务和通知停止按钮，切页、退到后台或界面重建不会取消任务；步骤与输出保存到本机快照，进程被系统终止后重新打开会显示可重试状态。",
        "v2.1.1" to "正常发布线版本。重新整理设置目录与分类页面，设置首页不再常驻页面说明和逐项功能清单，首页、发现、我的、助手、扩展与折光实验室移除重复解释文字，普通入口优先只保留标题、状态和操作。音效改为默认关闭，普通点击、导航、开关与选择不发声；仅保留用户主动开启的 AI 完成、重要成功和错误三类柔和提示，并对快速连续完成事件做冷却。触觉保留统一语义反馈，移除普通图标的重复点按震动。十套环境材质由 PNG 转为高质量 WebP，单 APK 体积显著下降；版本号进入 2.1.x 正式发布线，数据库、备份格式、包名、签名与 targetSdk 28 保持不变。",
        "v2.1.0-beyond" to "BEYOND 体验体系纠偏版。折光实验室从演示页升级为全局体验控制台：视觉材质、空间深度、动效强度与速度、页面和卡片动效、触觉强度及分类、音效强度及分类都由同一份持久化配置驱动，并在首页、发现、我的、设置、对话与所有二级页即时生效。新增十套原创高分辨率环境材质和七个原创交互音效，实际用于全局背景与交互反馈。对话重新设计用户气泡和 AI 阅读层，Markdown 标题、列表、引用、代码复制与表格获得完整呈现；附件在发送前显示图片缩略图和文件卡片，发送后保留在历史消息中。法律中心补充真实依赖许可证、生成资源来源、章节目录和长文阅读排版。触觉升级为系统 Haptics 语义原语并在旧设备降级，音效统一由 SoundPool、音频焦点和系统静音状态管理。",
        "v2.0.1-beyond3" to "BEYOND³ 多感官交互实验版。对话升级为社交式气泡并加入真实附件链路：系统多选文件、文本解析、图片与 Gemini 多模态内联数据、消息持久化和历史重放均已接通。用户消息根据附件 MIME 与任务意图生成可展开的语义贴纸。折光实验室重做为可操作 Playground：材质参数实时改变渲染，Shader Lab 在 Android 13+ 使用 RuntimeShader/AGSL 并保留 Canvas 降级，Motion、粒子场、3D 透视与五感反馈均可直接操作。新增统一触觉/短音效编排、首次启动感官偏好、法律与声明中心。数据库升级到 v10 以保存附件快照，原有记录和功能保留。",
        "v2.0.1-beyond" to "折光实验室入口修复版。2.0.0 中实验室入口只放在默认隐藏的工作室卡片里，导致默认首页找不到；现在助手首页“工具箱”和发现页“工作与连接”都提供固定可见入口。功能、数据和主题保持不变。",
        "v2.0.0-beyond" to "BEYOND UI 实验版。视觉骨架重构为折光星图：深空蓝黑、珍珠白、折光青、信号金与珊瑚色共同工作，白昼、黄昏、夜幕分别重新设计。首页新增会随时间缓慢漂移的光场和可点击、可触觉反馈的折光核心；分组表面升级为带边缘折射、顶部高光和局部光斑的 LiquidGlassSurface。Dock 改用渐变玻璃、选中光晕、弹簧缩放与流动指示线；顶层切换加入轻微空间缩放和方向位移。新增折光实验室，集中展示材质光谱、运动语法和交互核心。动效继续统一经过 LocalMotion，系统减少动态效果时全部即时落位。实验版不改数据库、备份格式、权限或业务协议。",
        "v1.1.0" to "一次以留白、秩序和细节为核心的全局界面改造。助手、发现、我的、设置与对话大厅从卡片目录改为分组清单，减少重复边框和装饰；Dock 改为清晰的选中线与图标状态过渡；页面切换加入方向一致的轻位移；对话、记录、工具与设置的所有原有入口继续保留。白昼、黄昏、夜幕的背景与层级进一步收敛，正文、按钮、弹层和空状态统一使用现有设计令牌。",
        "v1.0.1" to "专项体验纠偏。本机头像、昵称与 ID 改为全局共享状态，修改后助手、对话、我的和资料页立即同步并持久化。对话改为独立的会话大厅：搜索历史、新建会话、切换模型和进入会话都在一级页完成；具体会话使用清晰返回路径并隐藏 Dock。聊天页移除旧综合抽屉。助手首页新增宣纸光晕、暮色晚霞、远山云雾与砚墨月影背景，黄昏主题改为独立暮色色板。修复头像回退、资料页布局和主题背景一致性。",
        "v1.0.0" to "理砚工作台正式进入 1.x 发布线。助手与对话分工重做：助手页负责能力、助手模板和常用入口，对话页负责模型、附件、任务步骤与结果。设置改为分类 Hub，新增独立引擎页、黄昏主题和本机资料。新增手记时间线，可保存文字与多类型附件；插件、Skills 与连接器统一进入扩展中心。清理题库、系统使用时长自动采集与通知条数采集，保留用户手动填写的历史数据。数据库升级到 v9，备份升级为 v3，继续排除所有凭证。",
        "v9.0.0" to "LY Studio 基础层。新：统一收件箱可以先收文字与链接，支持从系统分享直接收进来；全局搜索会跨对话、消息、记录、收件箱、倒数日和扩展查找。插件中心与连接器中心采用受控的声明式清单，不加载外部代码；自定义 HTTPS JSON 能力会逐次确认，Token 只进 Android Keystore。体验：首页卡片可以显隐和排序，新增收件箱与搜索模块；发现页和抽屉增加 Studio 工作区入口；活动日志把收件箱、扩展和连接器动作汇总成一条可清理的时间线。基础：数据库升级到 v8，新增数据全部本地保存并保持旧数据迁移兼容。",
        "v8.0.0" to "这一版把日常高频界面重新打磨了一遍。新：首次启动先询问文件、使用时长和通知统计权限，每一项都能单独开启，也可以整体跳过；设置新增“个性化”模块，可调整主题、八套强调色、背景氛围，以及底部导航的样式、项目、顺序和文字标签。体验：全局字号下调一档，页面能容纳更多信息；设置改为模块化卡片；“我的”页重新拉开层级并放大常用入口；历史更新日志改为逐版本收起，需要时再展开。修复：聊天输入区为悬浮导航栏预留了正确高度，输入框、发送按钮和回到底部入口不再与 Dock 重叠；旧版存档日志补齐了更具体的功能、体验与修复说明。",
        "v7.0.0" to "新：顶部改为“助手 / 对话 / 发现 / 我的”四个工作区，首页用主任务卡、双列能力卡、当前任务和最近动态重新组织信息；模型状态现在会区分未配置、缺少密钥、配置不完整、已停用和可用，设置完成返回后立即同步。体验：命令授权支持仅本次、本次任务和当前对话三种范围，任务结束或停止后临时授权自动失效，高风险命令始终逐次确认，并可在“我的”页随时撤销记住的授权。远程电脑重做为完整工作台：未连接时管理常用主机，连接后进入终端，支持状态、耗时、退出码、复制输出、命令历史和一键停止。视觉：全新深色与浅色卡片层次、背景氛围、底部导航、弹性按压和内容切换动效，继续尊重系统减动效设置。",
        "v6.2.0" to "一次把日常使用里最硌手的地方收圆。新：设置页在平板和折叠屏上会自然分成两列，主题改为看得见三个选项的选择面板，不再靠反复点按猜顺序；记录编辑时右侧会实时出现纸面预览；远程电脑现在可以直接连接你自己的 SSH 主机并执行命令，密码只留在内存。体验：相册的收藏动作可以用读屏的“操作”菜单完成，不再只藏在长按里；“我的”页不再摆一个假登录按钮，改成真正可用的工作区、发布说明和本地隐私说明入口；记录编辑的未提交内容在系统回收页面后也能恢复。性能：备份导出改为边写边保存，大数据量不再先把整份压缩包塞进内存。修复：中英文资源键与占位符完全对齐，新增界面文字全部走系统语言资源，中文截图也使用中文环境生成。",
        "v6.1.0" to "纸面版式。新：聊天页去掉气泡与头像框，助手的话按阅读行宽排版、长回答更好读；用户的话靠右、以一条竖线起头，像写在页边的批注；跨天时用一条日期线分区；顶栏不再套胶囊，会话名与当前模型分行显示。体验：设置、统计、记录、趋势、关于、相册在平板与折叠屏上不再「只被拉宽」—— 内容有行宽上限并居中，指标与图表按窗口宽度分列；大字模式下版本号不再被挤断。动效：换主题从整屏洗色改为 220ms 的交叉淡；页面转场改为「新页落墨、旧页让位」，方向只由新页表达；错误提示与可撤销提示不再和工具输出共用一套软展开；抽屉在系统关闭动画后真的不动了。修复：抽屉宽度封顶，不再在大屏上几乎占满；抽屉顶部按状态栏安全区对齐，挖孔屏不再错位；统计页的近 14 天心情柱能被读屏读出起伏。",
        "v6.0.0" to "统一与收口。体验：二级页顶栏统一成一套几何（返回按钮、标题基线、行内边距），页面之间不再有 1–3dp 的抖动；内容列加上行宽上限，页面在大屏上不再一路拉满。",
        "v5.0.9" to "功能：界面支持中英双语（中英各 457 条文案，跟随系统语言）；「选一张照片看」改用系统照片选择器，不用再给相册权限；背景音乐改真后台播放，退到桌面、锁屏都还在放，通知里能暂停 / 继续 / 停止。体验：系统里没有照片选择器时，自动退回原来的相册网格。",
        "v5.0.8" to "功能：消息点一下或长按都能打开「消息操作」（复制、引用后提问、编辑并重发、重新生成、删除这一条），面板标题和读屏念出的名字都是「消息操作」。修复：长按不再是一个说不出名字的手势。",
        "v5.0.7" to "体验：系统里关掉动画之后，转圈的思考提示、展开的工具卡、浮现的错误条都立刻到位（原来写死的时长不认这个设置），关掉就是真的不动。修复：存模型配置时若密钥没写进系统密钥库，这条配置不再入库 —— 否则会留下「界面看着配好了、每次请求都说没配 Key」的空壳。",
        "v5.0.6" to "功能：抽屉「更多」里多了「远程电脑」，这一版只把入口和说明做出来 —— 没有联网、没有凭据输入框、没有新增权限，页面上写清了以后要用它做什么。修复：保存模型配置或密钥失败时明说「没存进系统密钥库，请重试」，不再默默丢掉。",
        "v5.0.5" to "修复一批「不声不响」：改背景、记歌单、存自定义页面、导出备份、写技能样板这些写不进去的地方，现在会说清卡在哪一步，而不是一句「已保存」；换背景或选歌拿不到长期权限时也会提前告知，重启后可能要重选。体验：错误按「连不上 / 等太久 / 服务器拒绝 / 返回看不懂 / 没配 Key」分开说，不用再猜；时光回忆的「移出收藏集」补了确认与说明 —— 照片本身不动，只从这个集里出去。",
        "v5.0.4" to "体验：账单导入补齐了每一种失败 —— 文件里没有可导入的记录、上一次导入还没结束、某一天写入失败，都会指出是哪一步、哪一天。性能：统计页与趋势页的数字改为先算好再交给界面（原来是边画边算）。",
        "v5.0.3" to "功能：工具审计终于能清理 —— 只保留最近 N 天或一次清空，清理前会说明「清掉不可恢复」，并提示更早的记录里可能还留着没脱敏的正文。体验：技能库从手机公共目录搬进 App 自己的私有目录（首次启动自动复制过去，同名不覆盖），工作区里注明这些文件可能被别的应用改过、只能当参考。性能：备份导出改成边生成边写文件，不再先把整份压缩包攒在内存里。",
        "v5.0.2" to "修复：Android 8/9 上打开通知统计或翻相册缩略图会崩溃；文件能力改为只访问工作区、文档、下载、图片、相机、影片和音乐，越界路径一律拒绝，覆盖已有文件必须明确确认。",
        "v5.0.1" to "修复：5.0.0 装上一打开就闪退 —— 动效层里一个时长函数调用了它自己，首帧就递归到栈溢出。这版只改这一处，并加了一条自动检查锁住它，避免再犯。",
        "v5.0.0" to "按规范重打地基。功能：暗色与亮色两套配色分别设计（正文对比度按可读标准校过），换主题不再只是换个底色；返回收成一条路 —— 先关覆盖层与抽屉，再一层层退页面，到聊天页再按一次才退出；从抽屉进的页面，返回后回到抽屉。修复：记录合并在「手写」与「让助手记」之间用同一份规则，保存失败不再提示成功。隐私：「执行命令」这类危险动作每次都要确认，云备份关闭，文件能力收窄。",
        "v4.4.0" to "重大修复：AI 以前其实一次都没成功过 —— 每次请求都在界面线程上发出，系统直接拦掉。这一版真的能收到回复了。",
        "v4.3.1" to "错误信息不再一律说“网络连不上”：域名解析、加密连接、服务器拒绝等失败会分别说明；设置里新增“测试连接”，可以直接看到服务返回的原因。",
        "v4.3.0" to "抽屉顶部加设置齿轮（分组后设置躲在「更多」最底下，得滚到底才看得见）；抽屉右侧加一条细分隔线，和底下的聊天页不再糊成一片",
        "v4.2.0" to "动画节奏统一：图标切换、按钮反馈和面板展开使用同一套速度与缓动，界面不再一处快、一处慢。",
        "v4.1.1" to "修：进程被杀留下空回复时只显示一个空气泡——现在会把那条标成「被打断了，没有内容」；界面上空回复也有兜底文案",
        "v4.1.0" to "空态加入“先配一个模型”引导；未配置时不再展示一按就报错的快捷入口。",
        "v4.0.0" to "抽出一套统一的底部弹层（遮罩+滑入+抓手条），模型切换与消息菜单共用；消息菜单改为底部弹层并带一行原文预览",
        "v3.9.0" to "模型切换改底部弹层（从下滑入、带抓手条、点遮罩关闭），单手够得着，也不再压住空态标题",
        "v3.8.0" to "点顶栏胶囊就地切换模型（列出全部配置，打勾的是当前用的），不用再跳设置页；另留「管理配置」入口",
        "v3.7.0" to "消息菜单加「编辑并重发」（改提问后从这条重来，会清掉它之后的往来，输入框上方有明确提示）；记录页「更多」也换成统一展开动效",
        "v3.6.0" to "展开与收起换了一套时序：展开时先让出高度、内容再淡入；收起时内容先淡出、高度再收回。错误条、撤销提示、思考全文、工具输出都用同一套。",
        "v3.5.0" to "消息可以先引用再提问（输入框上方出现引用条，发送时连同原文一起发出去）；输入框能随内容长到 6 行。",
        "v3.4.0" to "工具执行改成分步显示：一步一行（动作 · 参数 · 耗时 · 成败），只有正在跑的那步自动展开，点任意一步在下方展开输出。",
        "v3.3.0" to "上翻看历史时不再被新内容拽回底部；新增「回到最新」；设置页只留常用项，其余收进「显示全部设置」。",
        "v3.2.0" to "回复按到达速率平滑显示，不再一团一团跳；思考过程收成一个可展开的胶囊，列表不再被顶得上下跳。",
        "v3.1.0" to "修：改模型配置时偶发崩溃；思考过程可展开回看；长回答不再卡顿；抽屉分组可收起；去掉开屏引言。",
        "v3.0.1" to "修：新建对话后上一轮的任务卡残留；聊天列表上下渐隐像蒙了黑边；流式输出与工具输出更稳；账单预览里的字面星号；相册大图偶尔打不开。",
        "v3.0.0" to "补上背景音乐：从手机里挑歌，不占安装包体积；能播放、暂停、换歌。",
        "v2.9.0" to "开屏加一句引言（12 句，按日期固定挑一句）。",
        "v2.8.0" to "记录页按月分组、可搜索、点某天直接改；支持导入支付宝/微信账单 —— 自动认表头，只统计支出，先预览再入库。",
        "v2.7.0" to "聊天背景可以换成自己的照片，遮罩可调，保证文字读得清；也能一键回纯色。",
        "v2.6.0" to "应用锁（用系统锁屏验证，不保存任何密码）；成就徽章墙。",
        "v2.5.0" to "时光回忆收藏集：新建、改名、长按照片收进集、看大图、移出。",
        "v2.4.0" to "趋势页：支出柱状与睡眠心情折线，点某天看详情；自动记下使用时长与通知条数（只记数量，不读内容）。",
        "v2.3.0" to "记录表补齐睡眠、精力、天气、步数、手机时长、拖延、饮食、运动、复盘等字段；统计页加洞察卡；年轮加「那年今日」。",
        "v2.2.0" to "暖色系重做：纯色底、卡片式首页、强调色四选一；输入框带“提示词优化”；每条回答显示用量与花费；从抽屉进入页面后，返回仍回到抽屉；内置开发环境改为首次启动自动下载。",
        "v2.1.0" to "体验返工：返回键逐级返回、抽屉整页滚动、确认可「本次对话都允许」、消息可选中复制并常驻粘贴、账号页空壳、聊天底色改纯色",
        "v2.0.3" to "稳定性修复：单个工具出错不再拖垮整个应用，工作区列表更流畅，长回复滚动不再抖动，超长压缩包条目也不会破坏布局。",
        "v2.0.2" to "修：切主题的洗色遮罩被打断时不回收，导致整屏只剩底色（真机上表现为「打不开」）；启动不再洗色，开屏与入场动效都加了兜底",
        "v2.0.1" to "所有输入框都能一键粘贴，密钥可以直接覆盖，聊天空态也能粘贴长文；开发环境容量统计不再重复计算。",
        "v2.0.0" to "会干活了：内置 Linux 环境可执行命令，支持联网抓取与搜索、工作区与技能包、任务卡实时输出，并能连续完成更多步骤。",
        "v1.6.0" to "界面重做：渐变底色与漂移月晕、气泡非对称圆角、输入舱随行数生长、发送钮两态缩放切换、切页与切主题的过渡动画",
        "v1.5.0" to "倒数日、题库、相册、每日提醒上线；生成中可以插话排队",
        "v1.4.0" to "自定义页面、模块开关、主题切换、消息操作、搜索、撤销，动效补齐",
        "v1.3.0" to "补上关于页（含旧版日志）、统计页、年轮页、导出，以及全盘文件能力",
        "v1.2.1" to "图标按原图缩小，字不再被裁；界面沿用你确认过的样子",
        "v1.2.0" to "会记东西了：查统计、列记录、记一笔，写入前先问你；能导入旧备份",
        "v1.1.0" to "接上真实模型：多家厂商、流式回复、可停止、会话落库",
        "v1.0.0" to "新起点：进 App 就是对话，功能收进左上角抽屉"
    )

    val oldLog: List<Pair<String, String>> = listOf(
        "v2.4.7" to "2026-11-28。" +
            "时光回忆更名为“时光馆”，加入收藏集：一张照片可以归入一个或多个盒子，并能在看图页直接新建或加入收藏集。" +
            "记录时间改为底部双列滚轮，松手自动对齐；折叠区域改为露出半截内容并渐隐，题库、工具和徽章墙更容易发现。" +
            "徽章墙改为可横向浏览，关于页功能介绍收成手风琴。",
        "v2.4.6" to "2026-11-28。" +
            "补齐表单、图表、关于页、弹窗和空状态的英文文案；记录分组、占位提示、统计结论和示例数据都随系统语言切换。" +
            "语言可在简体中文、English 和跟随系统之间选择，并修复系统语言残留导致的显示异常。",
        "v2.4.5" to "2026-11-28。" +
            "安装包进一步压缩，界面和功能未删减；自动备份默认开启，每天最多一份并保留最近七份。" +
            "设置新增独立语言入口，切换后立即生效，不再需要离开应用修改系统语言。",
        "v2.4.4" to "2026-10-21。" +
            "二十首内置音乐重新编码，保持听感的同时显著缩小包体；通知、提示、表单和英文界面文案开始系统化外置。" +
            "这一版为后续完整双语支持打下基础。",
        "v2.4.3" to "2026-10-21。" +
            "新增靛蓝、松绿、琥珀、玫红四套强调色，按钮、光晕和反馈一起换色；开屏加入按日期轮换的双语短句。" +
            "换页改为更连贯的落位转场；智询空态改为两列建议卡；工具页和我的页支持折叠，减少首屏拥挤。",
        "v2.4.2" to "2026-10-20。" +
            "相册正式改名“时光回忆”，照片扫描支持断点续扫，中途退出不会丢掉已完成部分。" +
            "照片按日期重新组织，可在今天遇见往年同一天；部分授权时明确显示“部分照片”，不把权限不足伪装成相册为空。",
        "v2.4.0" to "2026-10-18。" +
            "建立时光回忆的媒体地基：照片和视频按时间线浏览，缩略图有独立缓存，翻页更快且控制内存。" +
            "照片和视频继续交给系统播放器打开，不复制原文件。",
        "v2.3.0" to "2026-10-16。" +
            "奶蛙角色动作全面重做：点头、惊讶、挥手按触摸位置触发，动作有起手、过冲和回弹，结束后自然回到待机。" +
            "键盘弹出时角色稳定露出上半身，回答完成才点头，不再用静止贴纸伪装互动。",
        "v2.2.0" to "2026-10-15。" +
            "把配色、壁纸、模块显隐和图标顺序统一收进个性化；更新日志改为独立窗口；新增示例数据、数据须知与清空入口。" +
            "首页问候、主按钮和速记卡的间距重新定稿，设置页开始只承担真正的设置。",
        "v2.1.3" to "2026-10-15。" +
            "底部新增“我的”，账号、徽章和设置集中进入；连续记录变成火种到年轮六级徽章。" +
            "首次启动加入七步新手引导并可在设置重看；修复长昵称把账号按钮挤成竖条的问题。",
        "v2.1.1" to "2026-10-15。" +
            "年轮页改为整页滚动，那年今日和倒数日不再被挡在屏幕外；工具页加入更明显的设置入口。" +
            "清理仍写着“题库”的过期设置文案。",
        "v2.1.0" to "2026-10-15。" +
            "重新划分信息架构：那年今日和倒数日进入年轮，账单导入、备份、题库入口进入工具页。" +
            "主页按时间段变化，增加当天填写进度；音乐控件从触发位置展开，并修复换主题后误跳工具页。",
        "v2.0.1" to "2026-10-15。" +
            "根据第一轮使用反馈调整首页密度，移除多余齿轮入口；年轮标题栏固定，倒数日改用弹窗创建。" +
            "返回路径和空状态文案同步修正。",
        "v2.0.0" to "2026-10-15。" +
            "结构大改版：建立主页、年轮、智询、工具、我的五个主要入口，并把历史与图表合并为年轮。" +
            "记录页改为沉浸式整页，顶栏与底部导航主动让出阅读空间。",
        "v1.13.0" to "2026-10-15。" +
            "新增极简速记：只填心情和一句话也能完成当天记录，热力图用空心格区分速记日。" +
            "同步升级本地数据结构，旧记录继续保留，并修复空表单也能保存的问题。",
        "v1.12.0" to "2026-10-14。" +
            "品牌正式定名“理砚”，导出目录改为 Documents/理砚；包名与签名保持不变，保证覆盖安装不丢数据。" +
            "旧目录里已经导出的文件继续保留。",
        "v1.11.0" to "2026-10-14。" +
            "音乐播放器加入上一首和暂停控制，来电打断后可在通话结束自动续播；图表元素可点开查看当天详情。",
        "v1.10.8" to "2026-10-14。" +
            "加入壁纸、元素显隐和底部入口排序；账号页提供头像、昵称与使用概况。" +
            "个性化从零散设置集中为清晰入口。",
        "v1.10.2" to "2026-10-13。" +
            "统计页加入热力图、精力和天气相关性分析，结论改为用户能直接读懂的一句话，不再只堆叠数字。",
        "v1.10.0" to "2026-10-13。" +
            "开始自动读取手机使用时长、账单和天气；新增标签、删除撤销、应用锁与周期自动备份。" +
            "能够自动获取的数据不再要求手动抄写。",
        "v1.9.9" to "2026-10-13。" +
            "备份升级为带图片的 zip，可一键恢复并选择合并或覆盖；这是项目第一次建立单元测试体系。",
        "v1.9" to "2026-10-13。" +
            "加入背景音乐、覆盖全部文本字段的全文搜索、那年今日和心情词云。" +
            "回顾开始从单日记录扩展到跨时间浏览。",
        "v1.8" to "2026-10-13。" +
            "建立白天与夜晚两套主题；清除全部数据增加二次确认；修复 Markdown 回答在部分配色下看不清的问题。",
        "v1.7" to "2026-10-13。" +
            "做减法的一版：移除语音转文字，收敛使用频率低的入口，并修复十余处间距、返回和空状态细节。",
        "v1.6" to "2026-10-12。" +
            "第一版可启动版本：问卷、历史、图表和题库初具雏形，定位并修复启动闪退。" +
            "产品从记录工具开始建立雏形。"
    )
}
