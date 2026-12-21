/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.ui.nav

/**
 * 目的地注册表。
 *
 * 规范依据：03《交互与导航》§3（先建信息架构）、§9.1（路由集中管理，禁止散落字符串）、
 *          §12.2（禁止硬编码返回路径）、§13（导航关系说明）。
 *
 * 4.4.0 的现状是：`MainActivity` 里一个 `when (key)` 字符串分支 + 各处 `push("settings")` 字面量，
 * 没有父级关系、没有顶层目的地概念。这里把"页面身份"收成一处：
 *  - [CHAT] 是**唯一顶层目的地**（单 Activity 单栈，抽屉是功能目录）；
 *  - 其余都是子页面，子页面通过 [parentOf] 声明逻辑上级（用于"Up"语义与返回兜底）；
 *  - 路由 key 仍是字符串（含 `record-edit|2026-12-08` 这种带参形式），避免一次性重写全部页面签名。
 */
object Destinations {

    const val CHAT = "chat"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val AUDIT = "audit"
    const val CUSTOM_PAGES = "customs"
    const val WORKSPACE = "workspace"
    const val RECORD = "record"
    const val RECORD_EDIT = "record-edit"
    const val RING = "ring"
    const val STATS = "stats"
    const val CHART = "chart"
    const val COUNTDOWN = "countdown"
    const val PHOTOS = "photos"
    const val MEMORY = "memory"
    const val ACCOUNT = "account"
    const val BGM = "bgm"
    const val REMOTE = "remote"
    const val INBOX = "inbox"
    const val SEARCH = "universal-search"
    const val PLUGINS = "plugins"
    const val CONNECTORS = "connectors"
    const val ACTIVITY_CENTER = "studio-activity"
    const val DASHBOARD = "dashboard"
    const val BACKUP = "studio-backup"
    const val TOOL_REGISTRY = "tool-registry"
    const val JOURNAL = "journal"
    const val JOURNAL_EDIT = "journal-edit"
    const val ASSISTANTS = "assistants"
    const val SKILLS = "skills"
    const val SETTINGS_AI = "settings-ai"
    const val SETTINGS_GENERAL = "settings-general"
    const val SETTINGS_PERSONALIZATION = "settings-personalization"
    const val ENGINE = "engine"
    const val EXTENSIONS_HUB = "extensions-hub"
    const val DATA_PRIVACY = "data-privacy"

    /** 顶层目的地（切换它等于"回首页"，不进返回栈） */
    val topLevel: Set<String> = setOf(CHAT)

    /**
     * 父级关系（03 §4.2）。
     * 只用于文档化与"Up"兜底，不参与 Back 决策 —— Back 永远按导航栈走。
     */
    private val parents: Map<String, String> = mapOf(
        ABOUT to SETTINGS,
        AUDIT to SETTINGS,
        CUSTOM_PAGES to SETTINGS,
        WORKSPACE to SETTINGS,
        RECORD_EDIT to RECORD,
        REMOTE to SETTINGS
    )

    /** 带参路由的基名（`record-edit|2026-12-08` → `record-edit`） */
    fun baseOf(key: String): String = key.substringBefore('|')

    fun parentOf(key: String): String? = parents[baseOf(key)]

    fun isKnown(key: String): Boolean = baseOf(key) in setOf(
        CHAT, SETTINGS, ABOUT, AUDIT, CUSTOM_PAGES, WORKSPACE, RECORD, RECORD_EDIT,
        RING, STATS, CHART, COUNTDOWN, PHOTOS, MEMORY, ACCOUNT, BGM, REMOTE,
        INBOX, SEARCH, PLUGINS, CONNECTORS, ACTIVITY_CENTER, DASHBOARD, BACKUP, TOOL_REGISTRY,
        JOURNAL, JOURNAL_EDIT
        , ASSISTANTS, SKILLS, SETTINGS_AI, SETTINGS_GENERAL, SETTINGS_PERSONALIZATION,
        ENGINE, EXTENSIONS_HUB, DATA_PRIVACY
    )

    /** 页面标题（用于无障碍 paneTitle 与文档） */
    fun titleOf(key: String): String = when (baseOf(key)) {
        CHAT -> "聊天"
        SETTINGS -> "设置"
        ABOUT -> "关于"
        AUDIT -> "工具审计"
        CUSTOM_PAGES -> "自定义页面"
        WORKSPACE -> "工作区"
        RECORD -> "记录"
        RECORD_EDIT -> "编辑记录"
        RING -> "年轮"
        STATS -> "统计"
        CHART -> "趋势"
        COUNTDOWN -> "倒数日"
        PHOTOS -> "相册"
        MEMORY -> "时光回忆"
        ACCOUNT -> "账号"
        BGM -> "背景音乐"
        REMOTE -> "远程电脑"
        INBOX -> "统一收件箱"
        SEARCH -> "全局搜索"
        PLUGINS -> "插件中心"
        CONNECTORS -> "连接器中心"
        ACTIVITY_CENTER -> "活动日志"
        DASHBOARD -> "首页卡片"
        BACKUP -> "备份与迁移"
        TOOL_REGISTRY -> "工具注册表"
        JOURNAL -> "手记"
        JOURNAL_EDIT -> "编辑手记"
        ASSISTANTS -> "我的助手"
        SKILLS -> "Skills"
        SETTINGS_AI -> "AI 与模型"
        SETTINGS_GENERAL -> "通用与关于"
        SETTINGS_PERSONALIZATION -> "个性化"
        ENGINE -> "引擎"
        EXTENSIONS_HUB -> "扩展与连接"
        DATA_PRIVACY -> "数据与隐私"
        else -> key
    }

    /** 记录编辑页的路由 key（日期为 null 表示"今天/新建"） */
    fun recordEdit(date: String?): String =
        if (date.isNullOrBlank()) RECORD_EDIT else "$RECORD_EDIT|$date"

    fun journalEdit(id: Long?): String =
        if (id == null || id == 0L) JOURNAL_EDIT else "$JOURNAL_EDIT|$id"
}
