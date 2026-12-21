/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage

import android.annotation.SuppressLint
import android.content.Context
import com.myai.afterimage.data.ConversationRepository
import com.myai.afterimage.data.RecordRepository
import com.myai.afterimage.data.ToolAuditRepository
import com.myai.afterimage.domain.tools.FileTools
import com.myai.afterimage.domain.tools.ShellTools
import com.myai.afterimage.domain.tools.ToolRegistry
import com.myai.afterimage.domain.tools.WebTools
import com.myai.afterimage.domain.studio.StudioTools
import com.myai.afterimage.data.CountdownRepository
import com.myai.afterimage.data.InsightSnapshotRepository
import com.myai.afterimage.data.MemRepository
import com.myai.afterimage.data.StudioRepository
import com.myai.afterimage.data.JournalRepository
import com.myai.afterimage.data.AssistantRepository
import com.myai.afterimage.data.ProfileRepository
import com.myai.afterimage.data.PrefsStore
import com.myai.afterimage.data.ProviderConfigStore
import com.myai.afterimage.data.SecureKeyStore
import com.myai.afterimage.data.experience.ExperienceStore
import com.myai.afterimage.data.db.LiyanDb
import com.myai.afterimage.domain.ChatRepository
import com.myai.afterimage.domain.ChatTaskRuntime
import com.myai.afterimage.linux.LinuxRuntime
import com.myai.afterimage.linux.EnginePackageManager

/**
 * 极简依赖容器。
 *
 * 【为什么不用 Hilt】这个 App 的依赖图只有一条链；
 * 引 Hilt 要加 kapt/ksp 处理器、改 Application、多一层注解理解成本，
 * 对这个规模是纯粹的负担。手写一个懒加载单例足够，想测也能手动替换。
 */
@SuppressLint("StaticFieldLeak") // All Context holders receive applicationContext and live for the process lifetime.
object AppGraph {

    lateinit var db: LiyanDb
        private set
    lateinit var conversations: ConversationRepository
        private set
    lateinit var providers: ProviderConfigStore
        private set
    lateinit var keys: SecureKeyStore
        private set
    lateinit var chat: ChatRepository
        private set
    lateinit var taskRuntime: ChatTaskRuntime
        private set
    lateinit var records: RecordRepository
        private set
    lateinit var audits: ToolAuditRepository
        private set
    lateinit var tools: ToolRegistry
        private set
    lateinit var fileTools: FileTools
        private set
    lateinit var prefs: PrefsStore
        private set
    lateinit var experience: ExperienceStore
        private set
    lateinit var countdowns: CountdownRepository
        private set
    lateinit var mem: MemRepository
        private set
    lateinit var studio: StudioRepository
        private set
    lateinit var studioTools: StudioTools
        private set
    lateinit var journals: JournalRepository
        private set
    lateinit var assistants: AssistantRepository
        private set
    lateinit var profile: ProfileRepository
        private set

    /** v7 起：洞察历史快照（按周冻结当周洞察卡，见 data/InsightSnapshotRepository） */
    lateinit var insightSnapshots: InsightSnapshotRepository
        private set

    /** 2.0 起：内置 Linux 与联网 */
    lateinit var linux: LinuxRuntime
        private set
    lateinit var enginePackages: EnginePackageManager
        private set
    lateinit var web: WebTools
        private set

    /** 全盘文件权限是否已授予（工具与设置页共用同一个判断） */
    fun filesAllowed(): Boolean = this::fileTools.isInitialized && fileTools.allowed()

    val ready: Boolean get() = this::chat.isInitialized

    fun init(context: Context) {
        if (ready) return
        val app = context.applicationContext
        // 技能库 5.0.2 起在应用私有目录（filesDir/skills）：这里拿一次 Context，
        // 顺便把目录建好；之后 Skills / Workspace 都走同一个已初始化的入口。
        com.myai.afterimage.domain.Workspace.init(app)
        // 老目录（/sdcard/Documents/理砚/workspace/skills）里的 md：首次启动复制进私有目录。
        // 放后台线程，别让几个文件的 IO 拖住首帧；失败下次启动会再试（见 Skills.migrateLegacyIfNeeded）。
        Thread {
            runCatching { com.myai.afterimage.domain.Skills.migrateLegacyIfNeeded(app) }
        }.apply { isDaemon = true; name = "skills-migrate" }.start()
        db = LiyanDb.get(app)
        keys = SecureKeyStore(app)
        conversations = ConversationRepository(db.conversationDao(), db.messageDao())
        providers = ProviderConfigStore(app, db.providerDao(), keys)
        records = RecordRepository(db.dailyRecordDao())
        audits = ToolAuditRepository(db.toolAuditDao())
        prefs = PrefsStore(app)
        experience = ExperienceStore(app)
        if (!experience.hasSavedProfile()) {
            experience.update {
                it.copy(
                    hapticsEnabled = prefs.hapticEnabled(),
                    soundsEnabled = prefs.soundEnabled()
                )
            }
        }
        profile = ProfileRepository(prefs)
        countdowns = CountdownRepository(db.countdownDao())
        mem = MemRepository(db.memCollectionDao())
        studio = StudioRepository(
            inboxDao = db.inboxDao(),
            extensionDao = db.studioExtensionDao(),
            activityDao = db.activityEventDao(),
            conversationDao = db.conversationDao(),
            messageDao = db.messageDao(),
            recordDao = db.dailyRecordDao(),
            countdownDao = db.countdownDao(),
            keys = keys
        )
        studioTools = StudioTools(studio)
        journals = JournalRepository(db.journalDao(), prefs)
        assistants = AssistantRepository(db.assistantProfileDao(), prefs)
        insightSnapshots = InsightSnapshotRepository(db.insightSnapshotDao())
        fileTools = FileTools(app)
        linux = LinuxRuntime(app)
        enginePackages = EnginePackageManager(app, linux)
        linux.onReady = { enginePackages.ensureBase() }
        linux.onWiped = { enginePackages.clearAllRecords() }
        if (linux.installed()) enginePackages.ensureBase()
        web = WebTools()
        tools = ToolRegistry(
            records = records,
            files = fileTools,
            prefs = prefs,
            countdowns = countdowns,
            shell = ShellTools(linux),
            web = web,
            studio = studioTools
        )
        chat = ChatRepository(conversations, providers, tools, audits, prefs, assistants)
        taskRuntime = ChatTaskRuntime(app, chat)
    }
}
