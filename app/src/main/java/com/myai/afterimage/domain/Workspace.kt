/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import android.content.Context
import android.os.Environment
import java.io.File

/**
 * 工作区：助手交付的东西都落在这里，用户能直接看见。
 *
 * 【产物目录】`/sdcard/Documents/理砚/workspace`——与旧版的「记录」目录并列，
 * 在 rootfs 里同路径可读写（proot 绑定了 /sdcard），所以"用 shell 生成一个文件"
 * 和"在 App 里点开它"是同一份东西，不需要搬运。**这一条不变。**
 *
 * 【技能目录 5.0.2 起改到应用私有目录】`context.filesDir/skills`。
 * 原因（09 §4.1 存储选择 / §8 输入安全）：`/sdcard/…/skills` 是**其它应用也能写**的目录，
 * 而里面的 md 会被拼进系统提示 —— 等于给任何装了存储权限的应用留了一个"往提示词里塞话"的入口。
 * 私有目录只有本应用能写；旧位置保留为 [legacySkillsDir]（兼容 + 迁移源），
 * 首次启动由 [Skills.migrateLegacyIfNeeded] 把里面的 md 复制过来。
 *
 * 结构：
 * ```
 * /sdcard/Documents/理砚/workspace/      ← 产物（用户可见）
 *   ├─ README.md          说明
 *   └─ …                  脚本、报告、图片、导出……随便放
 * filesDir/skills/                       ← 技能包（应用私有，每个 md 都进系统提示）
 * ```
 */
object Workspace {

    /** 应用上下文；[init] 之前为 null（单测、@Preview 等没有 Application 的场景） */
    @Volatile
    private var appContext: Context? = null
    private var prefs: com.myai.afterimage.data.PrefsStore? = null

    /**
     * 只调一次（[com.myai.afterimage.AppGraph.init] 里）。
     *
     * 只是存上下文 + 把私有技能目录建出来；建目录失败也不抛（真正用到时还会再 mkdirs 一次，
     * 那时失败会有明确的空列表 / 写失败，而不是把启动搞挂）。
     */
    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = com.myai.afterimage.data.PrefsStore(context)
        runCatching { skillsDir().mkdirs() }
    }

    fun appPrefs(): com.myai.afterimage.data.PrefsStore? = prefs

    /** 产物目录（用户可见、rootfs 内同路径可读写） */
    fun root(): File = File(Environment.getExternalStorageDirectory(), "Documents/理砚/workspace")

    /**
     * 旧版技能目录。**不再作为生效位置**，只用于迁移与兼容判断。
     * 其它应用可写，所以不能继续把"会进系统提示的 md"放在这里。
     */
    fun legacySkillsDir(): File = File(root(), "skills")

    /**
     * 当前生效的技能目录。
     *
     * [init] 之后 = `filesDir/skills`（应用私有，其它应用写不进来）；
     * 未 init（单测 / 预览）时退回旧位置，行为与 5.0.2 之前一致，不会因为拿不到 Context 就崩。
     */
    fun skillsDir(): File = appContext?.let { File(it.filesDir, "skills") } ?: legacySkillsDir()

    /** 建目录 + 写一份说明；已有内容一律不动 */
    fun ensure(): File {
        val r = root()
        runCatching {
            if (!r.exists()) r.mkdirs()
            val skills = skillsDir()
            if (!skills.exists()) skills.mkdirs()
            val readme = File(r, "README.md")
            if (!readme.exists()) readme.writeText(README)
        }
        return r
    }

    data class Item(
        val file: File,
        val rel: String,
        val isDir: Boolean,
        val size: Long,
        val modified: Long
    )

    /**
     * 列出工作区里的东西（含子目录，最多 4 层、[limit] 项）。
     *
     * 不做全盘扫描：工作区是"这次的活"的目录，几十个文件量级；
     * 真要翻大目录，`file_list` 那个工具更合适。
     */
    fun list(limit: Int = 300): List<Item> {
        val r = root()
        if (!r.isDirectory) return emptyList()
        val out = ArrayList<Item>()
        val base = r.absolutePath.length + 1
        r.walkTopDown()
            .maxDepth(4)
            .onEnter { it == r || !it.name.startsWith(".") }
            .forEach { f ->
                if (f == r) return@forEach
                if (out.size >= limit) return@forEach
                val abs = f.absolutePath
                val rel = (if (abs.length > base) abs.substring(base) else f.name).replace('\\', '/')
                out += Item(f, rel, f.isDirectory, if (f.isFile) f.length() else 0L, f.lastModified())
            }
        // 目录在前、同类按修改时间倒序：最新的产物一眼能看见
        return out.sortedWith(compareByDescending<Item> { it.isDir }.thenByDescending { it.modified })
    }

    /** 是否技能文件：私有目录与旧目录都算（迁移期的文件可能还在老位置） */
    fun isSkillPath(file: File): Boolean = runCatching {
        val path = file.canonicalPath
        path.startsWith(skillsDir().canonicalPath + File.separator) ||
            path.startsWith(legacySkillsDir().canonicalPath + File.separator)
    }.getOrDefault(false)

    fun humanSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
    }

    private val README = """
        # 理砚工作区
        这里是理砚助手干活的地方：它用 shell / 文件工具生成的东西都落在这。

        - 技能（md）5.0.2 起放在应用私有目录里，在 App 的「工作区 → 技能」页能看、能分享；
          旧位置（本目录下的 skills/）里的 md 会在首次启动时自动复制过去，同名不覆盖。
          写清楚触发条件与步骤最有用，例如「整理账单.md」第一行写"用户让我整理账单时……"。
        - 这里的文件在手机内置 Ubuntu 里是同一条路径，`python3 脚本.py` 可以直接跑。
        - 文件工具本身没有删除与移动；但助手能执行 shell 命令，`rm` 这类命令它做得出来 ——
          执行前一定会弹确认框，看清再点。
    """.trimIndent() + "\n"
}
