/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import android.content.Context
import com.myai.afterimage.ui.theme.ThemeMode
import com.myai.afterimage.domain.RemoteHostProfile
import org.json.JSONArray
import org.json.JSONObject

/**
 * 轻量偏好：主题、模块开关、自定义页面。
 *
 * 用 SharedPreferences 而不是再开一张 Room 表：这些是"几条键值"，
 * 建表要迁移、要 DAO，收益为零。
 */
class PrefsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("liyan_prefs", Context.MODE_PRIVATE)

    // ---------------------------------------------------------------- 主题

    fun themeMode(): ThemeMode =
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.NIGHT.name) ?: ThemeMode.NIGHT.name) }
            .getOrDefault(ThemeMode.NIGHT)

    fun setThemeMode(mode: ThemeMode) = prefs.edit().putString(KEY_THEME, mode.name).apply()

    /** 强调色 id（amber / clay / olive / rose） */
    fun accentId(): String = prefs.getString(KEY_ACCENT, "teal") ?: "teal"

    fun setAccentId(id: String) = prefs.edit().putString(KEY_ACCENT, id).apply()

    fun hapticEnabled(): Boolean = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)
    fun setHapticEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_HAPTIC_ENABLED, enabled).apply()
    fun soundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, false)
    fun setSoundEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()

    /** 打开 App 时自动下载内置 Linux（用户 2026-12-06 要求默认自动） */
    fun autoInstallLinux(): Boolean = prefs.getBoolean(KEY_AUTO_LINUX, false)

    fun setAutoInstallLinux(on: Boolean) = prefs.edit().putBoolean(KEY_AUTO_LINUX, on).apply()

    /** SSH 只记住主机公钥指纹，不保存密码、私钥或命令历史。 */
    fun sshHostFingerprint(hostKey: String): String? =
        prefs.getString(KEY_SSH_FP_PREFIX + hostKey, null)

    fun setSshHostFingerprint(hostKey: String, fingerprint: String) =
        prefs.edit().putString(KEY_SSH_FP_PREFIX + hostKey, fingerprint).apply()

    fun remoteHosts(): List<RemoteHostProfile> = runCatching {
        val raw = prefs.getString(KEY_REMOTE_HOSTS, null) ?: return@runCatching emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { index ->
            val o = arr.optJSONObject(index) ?: return@mapNotNull null
            val host = o.optString("host").trim()
            if (host.isBlank()) null else RemoteHostProfile(
                id = o.optString("id").ifBlank { host },
                label = o.optString("label").ifBlank { host },
                host = host,
                port = o.optInt("port", 22).coerceIn(1, 65535),
                user = o.optString("user"),
                lastUsedAt = o.optLong("lastUsedAt", 0)
            )
        }.sortedByDescending { it.lastUsedAt }
    }.getOrDefault(emptyList())

    fun upsertRemoteHost(profile: RemoteHostProfile): Boolean {
        val current = remoteHosts()
        val next = (current.filterNot { it.id == profile.id } + profile).sortedByDescending { it.lastUsedAt }
        val json = runCatching {
            JSONArray().apply {
                next.forEach { item ->
                    put(
                        JSONObject()
                            .put("id", item.id)
                            .put("label", item.label)
                            .put("host", item.host)
                            .put("port", item.port)
                            .put("user", item.user)
                            .put("lastUsedAt", item.lastUsedAt)
                    )
                }
            }.toString()
        }.getOrNull() ?: return false
        prefs.edit().putString(KEY_REMOTE_HOSTS, json).apply()
        return true
    }

    fun deleteRemoteHost(id: String): Boolean {
        val current = remoteHosts()
        val json = runCatching {
            JSONArray().apply {
                current.filterNot { it.id == id }.forEach { item ->
                    put(
                        JSONObject()
                            .put("id", item.id)
                            .put("label", item.label)
                            .put("host", item.host)
                            .put("port", item.port)
                            .put("user", item.user)
                            .put("lastUsedAt", item.lastUsedAt)
                    )
                }
            }.toString()
        }.getOrNull() ?: return false
        prefs.edit().putString(KEY_REMOTE_HOSTS, json).apply()
        return true
    }

    fun touchRemoteHost(profile: RemoteHostProfile): Boolean =
        upsertRemoteHost(profile.copy(lastUsedAt = System.currentTimeMillis()))

    /**
     * 应用锁：开启后每次冷启动都要过一次系统锁屏验证。
     *
     * 【为什么用系统锁屏而不是自研密码】自研密码要自己存哈希、自己防暴力、
     * 自己处理忘记密码 —— 而系统那道验证（图案/密码/指纹）本来就是用户信任的东西。
     * 我们只负责"拦在门口"，不碰凭据。
     */
    fun appLock(): Boolean = prefs.getBoolean(KEY_APP_LOCK, false)

    fun setAppLock(on: Boolean) = prefs.edit().putBoolean(KEY_APP_LOCK, on).apply()

    /** 首次启动的权限与外观引导只在用户明确完成或跳过后才记为完成。 */
    fun onboardingCompleted(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

    fun setOnboardingCompleted(done: Boolean) =
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()

    // ---------------------------------------------------------------- 本机资料

    fun profileNickname(): String = prefs.getString(KEY_PROFILE_NICKNAME, "理砚用户").orEmpty()
    fun profileAccountId(): String {
        prefs.getString(KEY_PROFILE_ID, null)?.takeIf { it.isNotBlank() }?.let { return it }
        val generated = "liyan_" + java.util.UUID.randomUUID().toString().replace("-", "").take(8)
        prefs.edit().putString(KEY_PROFILE_ID, generated).apply()
        return generated
    }
    fun profileAvatarUri(): String? = prefs.getString(KEY_PROFILE_AVATAR, null)
    fun profileCompleted(): Boolean = prefs.getBoolean(KEY_PROFILE_DONE, false)

    fun saveProfile(nickname: String, accountId: String, avatarUri: String?, completed: Boolean) {
        prefs.edit()
            .putString(KEY_PROFILE_NICKNAME, nickname.trim().ifBlank { "理砚用户" })
            .putString(KEY_PROFILE_ID, accountId.trim())
            .putString(KEY_PROFILE_AVATAR, avatarUri)
            .putBoolean(KEY_PROFILE_DONE, completed)
            .apply()
    }

    fun journalExamplesSeeded(): Boolean = prefs.getBoolean(KEY_JOURNAL_EXAMPLES_SEEDED, false)
    fun setJournalExamplesSeeded(done: Boolean) =
        prefs.edit().putBoolean(KEY_JOURNAL_EXAMPLES_SEEDED, done).apply()

    fun assistantTemplatesSeeded(): Boolean = prefs.getBoolean(KEY_ASSISTANTS_SEEDED, false)
    fun setAssistantTemplatesSeeded(done: Boolean) =
        prefs.edit().putBoolean(KEY_ASSISTANTS_SEEDED, done).apply()

    fun selectedAssistantId(): String =
        prefs.getString(KEY_SELECTED_ASSISTANT, "assistant.liyan.default")
            ?: "assistant.liyan.default"

    fun setSelectedAssistantId(id: String) =
        prefs.edit().putString(KEY_SELECTED_ASSISTANT, id).apply()

    fun disabledSkills(): Set<String> = prefs.getStringSet(KEY_DISABLED_SKILLS, emptySet())?.toSet() ?: emptySet()

    fun setSkillEnabled(name: String, enabled: Boolean) {
        val next = disabledSkills().toMutableSet()
        if (enabled) next.remove(name) else next.add(name)
        prefs.edit().putStringSet(KEY_DISABLED_SKILLS, next).apply()
    }

    // ---------------------------------------------------------------- 个性化

    fun dockStyle(): String = prefs.getString(KEY_DOCK_STYLE, "floating") ?: "floating"

    fun setDockStyle(style: String) = prefs.edit().putString(KEY_DOCK_STYLE, style).apply()

    fun dockShowLabels(): Boolean = prefs.getBoolean(KEY_DOCK_LABELS, true)

    fun setDockShowLabels(show: Boolean) = prefs.edit().putBoolean(KEY_DOCK_LABELS, show).apply()

    fun dockTabs(): List<String> {
        val raw = prefs.getString(KEY_DOCK_TABS, null)
            ?: return listOf("home", "chat", "discover", "profile")
        return raw.split(',').map(String::trim).filter(String::isNotBlank).distinct()
            .ifEmpty { listOf("home", "chat", "discover", "profile") }
    }

    fun setDockTabs(tabs: List<String>) {
        val cleaned = tabs.map(String::trim).filter(String::isNotBlank).distinct()
        val safe = (if ("home" in cleaned) cleaned else listOf("home") + cleaned).take(4)
        if (safe.size < 2) return
        prefs.edit().putString(KEY_DOCK_TABS, safe.joinToString(",")).apply()
    }

    /** paper / clean / gradient */
    fun backgroundStyle(): String = prefs.getString(KEY_BACKGROUND_STYLE, "paper") ?: "paper"

    fun setBackgroundStyle(style: String) =
        prefs.edit().putString(KEY_BACKGROUND_STYLE, style).apply()

    /** 首页卡片顺序与显隐；只有已知卡片可进入，避免偏好被外部内容污染。 */
    fun dashboardCards(): List<String> {
        val fallback = DEFAULT_DASHBOARD
        val raw = prefs.getString(KEY_DASHBOARD_CARDS, null) ?: return fallback
        val cleaned = raw.split(',').map(String::trim).filter { it in DASHBOARD_IDS }.distinct()
        return cleaned.ifEmpty { fallback }
    }

    fun setDashboardCards(cards: List<String>) {
        val cleaned = cards.map(String::trim).filter { it in DASHBOARD_IDS }.distinct()
        if (cleaned.isEmpty()) return
        prefs.edit().putString(KEY_DASHBOARD_CARDS, cleaned.joinToString(",")).apply()
    }

    /**
     * 聊天背景（旧版个性化里的「壁纸」）。
     *
     * 新版不内置贴图：让用户从自己相册挑一张，存在这里的是 content uri，
     * 配合 takePersistableUriPermission 长期有效。挑不出来就用纯色，不占包体。
     */
    fun wallpaperUri(): String? = prefs.getString(KEY_WALLPAPER, null)

    fun setWallpaperUri(uri: String?) =
        prefs.edit().putString(KEY_WALLPAPER, uri).apply()

    /** 壁纸上的遮罩浓度：0 = 原图，1 = 几乎全盖住（保证文字读得清） */
    fun wallpaperDim(): Float = prefs.getFloat(KEY_WALLPAPER_DIM, 0.55f)

    fun setWallpaperDim(v: Float) =
        prefs.edit().putFloat(KEY_WALLPAPER_DIM, v.coerceIn(0f, 0.9f)).apply()

    /**
     * 背景音乐列表：`[{"uri":"content://…","title":"歌名"}]`。
     *
     * 不打包音频，只存用户自己挑的歌（SAF 长期授权）。
     * 用 JSON 串而不是新开一张表：这是"几条偏好"，不是业务数据。
     */
    fun bgmList(): List<Pair<String, String>> = bgmListOrNull() ?: emptyList()

    /**
     * 读 BGM 列表；JSON 坏了返回 null（而不是空表）。
     *
     * 与 [customPagesOrNull] 同一个理由：add / remove 都是「读出整份 → 改一行 → 整份写回」，
     * 读失败时拿空表写回，会把用户挑过的歌全清掉。
     */
    private fun bgmListOrNull(): List<Pair<String, String>>? = runCatching<List<Pair<String, String>>> {
        val raw = prefs.getString(KEY_BGM, null) ?: return@runCatching emptyList()
        val arr = org.json.JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val uri = o.optString("uri")
            if (uri.isBlank()) null else uri to o.optString("title", "未命名")
        }
    }.getOrNull()

    /** 返回 false = 没写成（读不出已有列表时宁可不动，免得把整份列表覆盖成一首） */
    fun addBgm(uri: String, title: String): Boolean {
        val cur = bgmListOrNull() ?: return false
        saveBgm(cur.filterNot { it.first == uri } + (uri to title))
        return true
    }

    /** 返回 false = 没删成（读不出已有列表） */
    fun removeBgm(uri: String): Boolean {
        val cur = bgmListOrNull() ?: return false
        saveBgm(cur.filterNot { it.first == uri })
        return true
    }

    private fun saveBgm(list: List<Pair<String, String>>) {
        // 序列化失败就不写（否则会把已有内容覆盖成空）
        val json = runCatching {
            val arr = org.json.JSONArray()
            list.forEach { (uri, title) ->
                arr.put(org.json.JSONObject().put("uri", uri).put("title", title))
            }
            arr.toString()
        }.getOrNull() ?: return
        prefs.edit().putString(KEY_BGM, json).apply()
    }

    // ---------------------------------------------------------------- 每日提醒

    fun reminderEnabled(): Boolean = prefs.getBoolean(KEY_REMIND_ON, false)
    fun setReminderEnabled(on: Boolean) = prefs.edit().putBoolean(KEY_REMIND_ON, on).apply()

    fun reminderHour(): Int = prefs.getInt(KEY_REMIND_H, 22)
    fun reminderMinute(): Int = prefs.getInt(KEY_REMIND_M, 30)

    fun setReminderTime(hour: Int, minute: Int) = prefs.edit()
        .putInt(KEY_REMIND_H, hour.coerceIn(0, 23))
        .putInt(KEY_REMIND_M, minute.coerceIn(0, 59))
        .apply()

    // ---------------------------------------------------------------- 模块开关（自定义 A）

    fun hiddenModules(): Set<String> =
        prefs.getStringSet(KEY_HIDDEN, emptySet())?.toSet() ?: emptySet()

    fun setModuleVisible(module: String, visible: Boolean) {
        val cur = hiddenModules().toMutableSet()
        if (visible) cur.remove(module) else cur.add(module)
        prefs.edit().putStringSet(KEY_HIDDEN, cur).apply()
    }

    fun isVisible(module: String): Boolean = module !in hiddenModules()

    /** 抽屉里被收起的分组（record / review / tools / system） */
    fun collapsedGroups(): Set<String> =
        prefs.getStringSet(KEY_COLLAPSED, emptySet())?.toSet() ?: emptySet()

    fun setCollapsedGroups(groups: Set<String>) =
        prefs.edit().putStringSet(KEY_COLLAPSED, groups).apply()

    // ---------------------------------------------------------------- 自定义页面（自定义 B）

    /**
     * 自定义页面存成 JSON 数组。每个元素：
     * `{"id":"...","title":"...","rows":[{"label":"...","value":"..."}]}`
     *
     * 只支持"标题 + 若干行文字"这一种结构 —— 声明式页面的价值是**能被模型安全地生成**，
     * 支持的东西越多，模型写错的概率越大、还要写校验与降级。够用即止。
     */
    fun customPages(): List<JSONObject> = customPagesOrNull() ?: emptyList()

    /**
     * 读自定义页面；**JSON 坏了返回 null**（而不是空表）。
     *
     * 【为什么要分出来】以前 upsert / delete 都是「读出空表 → 追加一条 → 整份写回」，
     * 一旦读失败（数据被改坏、JSON 非法），写回时就把用户**全部**页面覆盖成只剩这一条。
     * 现在读失败宁可不写 —— 丢一次操作，好过丢全部数据（09 §5.3）。
     */
    private fun customPagesOrNull(): List<JSONObject>? = runCatching<List<JSONObject>> {
        val raw = prefs.getString(KEY_PAGES, null) ?: return@runCatching emptyList()
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }.getOrNull()

    /**
     * 保存整份列表。
     *
     * 序列化失败就**不写**（原来会把已有内容覆盖成空）；落盘仍是 `apply()`
     * —— 它把失败留在异步线程，观测不到，但换成 `commit()` 会把磁盘 IO 拉回主线程，
     * 这一轮不做这个取舍（见交付报告的"保留未改"）。
     */
    fun saveCustomPages(pages: List<JSONObject>) {
        val json = runCatching { JSONArray(pages).toString() }
            .onFailure { /* 序列化失败：什么都不写，保留旧值 */ }
            .getOrNull() ?: return
        prefs.edit().putString(KEY_PAGES, json).apply()
    }

    /** 返回 false = 没写成（读不出已有页面，或没有可供写入的序列化结果） */
    fun upsertCustomPage(page: JSONObject): Boolean {
        val cur = customPagesOrNull() ?: return false
        val id = page.optString("id")
        saveCustomPages(cur.filterNot { it.optString("id") == id } + page)
        return true
    }

    /** 返回 false = 没删成（读不出已有页面） */
    fun deleteCustomPage(id: String): Boolean {
        val cur = customPagesOrNull() ?: return false
        saveCustomPages(cur.filterNot { it.optString("id") == id })
        return true
    }

    /** 可跨设备迁移的非敏感外观偏好；不包含壁纸 URI、SSH 主机或任何凭证。 */
    fun exportPortable(): JSONObject = JSONObject()
        .put("themeMode", themeMode().name)
        .put("accentId", accentId())
        .put("dockStyle", dockStyle())
        .put("dockShowLabels", dockShowLabels())
        .put("dockTabs", JSONArray(dockTabs()))
        .put("backgroundStyle", backgroundStyle())
        .put("dashboardCards", JSONArray(dashboardCards()))
        .put("reminderEnabled", reminderEnabled())
        .put("reminderHour", reminderHour())
        .put("reminderMinute", reminderMinute())

    fun importPortable(o: JSONObject?): Int {
        if (o == null) return 0
        var applied = 0
        runCatching { ThemeMode.valueOf(o.optString("themeMode")) }.getOrNull()?.let {
            setThemeMode(it); applied++
        }
        o.optString("accentId").takeIf { it.isNotBlank() }?.let { setAccentId(it); applied++ }
        o.optString("dockStyle").takeIf { it.isNotBlank() }?.let { setDockStyle(it); applied++ }
        if (o.has("dockShowLabels")) { setDockShowLabels(o.optBoolean("dockShowLabels", true)); applied++ }
        o.optJSONArray("dockTabs")?.let { arr ->
            setDockTabs((0 until arr.length()).map { arr.optString(it) }); applied++
        }
        o.optString("backgroundStyle").takeIf { it.isNotBlank() }?.let { setBackgroundStyle(it); applied++ }
        o.optJSONArray("dashboardCards")?.let { arr ->
            setDashboardCards((0 until arr.length()).map { arr.optString(it) }); applied++
        }
        if (o.has("reminderEnabled")) { setReminderEnabled(o.optBoolean("reminderEnabled")); applied++ }
        if (o.has("reminderHour") || o.has("reminderMinute")) {
            setReminderTime(o.optInt("reminderHour", reminderHour()), o.optInt("reminderMinute", reminderMinute()))
            applied++
        }
        return applied
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_ACCENT = "accent_id"
        const val KEY_AUTO_LINUX = "auto_install_linux"
        const val KEY_SSH_FP_PREFIX = "ssh_host_fingerprint:"
        const val KEY_REMOTE_HOSTS = "ssh_remote_hosts"
        const val KEY_APP_LOCK = "app_lock"
        const val KEY_ONBOARDING_DONE = "onboarding_done"
        const val KEY_PROFILE_NICKNAME = "profile_nickname"
        const val KEY_PROFILE_ID = "profile_account_id"
        const val KEY_PROFILE_AVATAR = "profile_avatar_uri"
        const val KEY_PROFILE_DONE = "profile_done"
        const val KEY_JOURNAL_EXAMPLES_SEEDED = "journal_examples_seeded"
        const val KEY_ASSISTANTS_SEEDED = "assistant_templates_seeded"
        const val KEY_SELECTED_ASSISTANT = "selected_assistant_id"
        const val KEY_DISABLED_SKILLS = "disabled_skills"
        const val KEY_DOCK_STYLE = "dock_style"
        const val KEY_DOCK_LABELS = "dock_show_labels"
        const val KEY_DOCK_TABS = "dock_tabs"
        const val KEY_BACKGROUND_STYLE = "background_style"
        const val KEY_DASHBOARD_CARDS = "dashboard_cards"
        const val KEY_WALLPAPER = "wallpaper_uri"
        const val KEY_WALLPAPER_DIM = "wallpaper_dim"
        const val KEY_BGM = "bgm_list"
        const val KEY_HIDDEN = "hidden_modules"
        const val KEY_COLLAPSED = "collapsed_groups"
        const val KEY_PAGES = "custom_pages"
        const val KEY_REMIND_ON = "reminder_on"
        const val KEY_REMIND_H = "reminder_hour"
        const val KEY_REMIND_M = "reminder_minute"
        const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        const val KEY_SOUND_ENABLED = "sound_enabled"

        val DEFAULT_DASHBOARD = listOf("hero", "prompt", "quick", "current", "recent")
        val DASHBOARD_IDS = setOf("hero", "prompt", "quick", "current", "recent", "studio")
    }
}
