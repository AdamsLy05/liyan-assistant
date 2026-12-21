/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.linux

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream
import java.io.IOException

/** Linux 环境的生命周期状态（界面只认这几个） */
sealed interface LinuxState {
    data object Uninstalled : LinuxState
    data object Preparing : LinuxState
    data class Downloading(val read: Long, val total: Long) : LinuxState {
        val percent: Int get() = if (total > 0) (read * 100 / total).toInt() else 0
    }
    data class Unpacking(val done: Int) : LinuxState
    data object Ready : LinuxState
    data class Failed(val message: String) : LinuxState
}

/** 一次命令执行的结果 */
data class ExecResult(
    val exit: Int,
    val output: String,
    val elapsedMs: Long,
    val timedOut: Boolean,
    val truncated: Boolean
) {
    val ok: Boolean get() = exit == 0
}

/**
 * 内置 Linux（PRoot）。
 *
 * 结构（全部在 App 私有目录，不需要任何外部存储权限就能跑）：
 * ```
 * filesDir/linux/
 *   ├─ bin/        proot + loader + libtalloc.so.2 + libandroid-shmem.so（随 APK 打包）
 *   ├─ rootfs/     Ubuntu base，首次安装时下载并自解包（约 105 MB）
 *   └─ tmp/        PROOT_TMP_DIR
 * ```
 *
 * 三个环境变量少一个都起不来（真机踩过）：
 *  - `PROOT_LOADER`：不给就 `execve(...): No such file or directory`，看起来像 rootfs 缺文件；
 *  - `PROOT_TMP_DIR`：默认指向 Termux 私有路径，别的 App 里必须显式指定；
 *  - `LD_LIBRARY_PATH`：proot 不是静态二进制，缺了就是 `CANNOT LINK EXECUTABLE`。
 *
 * 【执行前提】targetSdk ≤ 28。Android 16 在 targetSdk 35 下禁止 App 从可写目录 exec
 * 自己带的 ELF（`error=13`），所以这个类只在 targetSdk 28 的构建里才是真的能跑；
 * 见 build.gradle.kts 与 AndroidManifest 里的说明。
 *
 * 串行：一个进程内只允许一条 shell，避免两个命令同时写 rootfs 把它写坏。
 */
class LinuxRuntime(private val context: Context) {
    @Volatile
    var onReady: (() -> Unit)? = null
    @Volatile
    var onWiped: (() -> Unit)? = null

    private val app = context.applicationContext

    private val base: File get() = File(app.filesDir, "linux")
    val binDir: File get() = File(base, "bin")
    val rootfs: File get() = File(base, "rootfs")
    private val tmpDir: File get() = File(base, "tmp")
    private val tarball: File get() = File(base, "rootfs.tar.gz")

    private val _state = MutableStateFlow<LinuxState>(LinuxState.Uninstalled)
    val state: StateFlow<LinuxState> = _state.asStateFlow()

    private val mutex = Mutex()
    private val running = AtomicReference<Process?>(null)
    private val downloadCall = AtomicReference<okhttp3.Call?>(null)

    /**
     * 安装用的进程级协程作用域。
     *
     * 【为什么不用界面自己的 scope】29MB 的下载不该被"用户返回上一页"掐断 ——
     * Compose 的 rememberCoroutineScope 会随组合销毁而取消，那样用户只要点一下返回，
     * 下载就断在半路，还得从头再来。
     */
    private val work = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.IO
    )

    /**
     * 当前这次安装/导入的协程。
     *
     * 【为什么要留一个引用】`work` 是进程级作用域，不会自己取消；没有这个句柄，
     * 用户就没法中途停掉一次 29MB 的下载（10.4：长任务应支持合理的取消）。
     */
    private var installJob: Job? = null

    fun installInBackground(): Job = work.launch { install() }

    fun installFromInBackground(uri: Uri): Job = work.launch { installFrom(uri) }

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.MILLISECONDS)   // 下载 29MB 不能用 10 分钟的总超时兜
            .followRedirects(true)
            .build()
    }

    init {
        refresh()
    }

    // ---------------------------------------------------------------- 状态

    fun refresh() {
        _state.value = when {
            installed() -> LinuxState.Ready
            else -> LinuxState.Uninstalled
        }
    }

    fun installed(): Boolean = File(rootfs, "usr/bin/bash").isFile

    /**
     * rootfs 占用。
     *
     * 【不要用 walkTopDown】它会跟着符号链接走：rootfs 里 `bin/perl` 这类链接指回
     * `/usr/bin`，同一批文件会被重复累加（设置页曾因此显示 246 MB，实际只有 96 MB）。
     * 这里自己 BFS，遇到链接直接跳过，并用 [MAX_ENTRIES] 兜底防止极端结构把界面卡住。
     */
    fun sizeMb(): Long {
        if (!rootfs.isDirectory) return 0
        var sum = 0L
        var visited = 0
        val queue = ArrayDeque<File>()
        queue.add(rootfs)
        while (queue.isNotEmpty() && visited < MAX_ENTRIES) {
            val dir = queue.removeFirst()
            val kids = dir.listFiles() ?: continue
            for (k in kids) {
                if (visited++ >= MAX_ENTRIES) break
                if (isSymlink(k)) continue
                if (k.isDirectory) queue.add(k) else sum += k.length()
            }
        }
        return sum / (1024 * 1024)
    }

    private fun isSymlink(file: File): Boolean =
        runCatching { java.nio.file.Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    fun describe(): String = when (val s = _state.value) {
        is LinuxState.Ready -> "已就绪（${sizeMb()} MB）"
        is LinuxState.Uninstalled -> "未安装"
        is LinuxState.Preparing -> "准备中…"
        is LinuxState.Downloading -> if (s.total > 0) "下载中 ${s.percent}%" else "下载中 ${s.read / 1024 / 1024} MB"
        is LinuxState.Unpacking -> "解包中（${s.done} 项）"
        is LinuxState.Failed -> "失败：${s.message}"
    }

    // ---------------------------------------------------------------- 二进制

    /**
     * 把 APK 里的四个 ELF 复制到私有目录并 chmod 755。
     *
     * 用"大小不一致就重拷"当版本标记：改这四条二进制只可能换版本，尺寸变了就重来，
     * 比存哈希便宜，也够用。
     */
    fun ensureBinaries() {
        if (!binDir.exists()) binDir.mkdirs()
        if (!tmpDir.exists()) tmpDir.mkdirs()
        ASSETS.forEach { name ->
            val out = File(binDir, name)
            val assetSize = runCatching {
                app.assets.open("linux/$name").use { it.available().toLong() }
            }.getOrDefault(-1L)
            if (assetSize <= 0) return@forEach
            if (out.isFile && out.length() == assetSize) return@forEach
            runCatching {
                app.assets.open("linux/$name").use { input ->
                    FileOutputStream(out).use { output -> input.copyTo(output, 64 * 1024) }
                }
                chmod(out, 0x1ED)   // 0755
            }
        }
    }

    // ---------------------------------------------------------------- 安装

    /**
     * 下载 Ubuntu base → 自解包 → 写 resolv.conf。
     *
     * 失败**不删**已下好的 tarball：断网重来可以直接续上次的产物（见 [unpackOnly]）。
     */
    suspend fun install(): Boolean = withContext(Dispatchers.IO) {
        // 记下这次安装的协程，供 cancelInstall() 停掉（仍在同一个 work 作用域里跑）
        installJob = coroutineContext[Job]
        mutex.withLock {
            try {
                if (installed()) {
                    markReady()
                    return@withLock true
                }
                _state.value = LinuxState.Preparing
                ensureBinaries()
                if (!tarball.isFile || tarball.length() < MIN_TARBALL) download()
                verifyTarball()
                unpack()
                true
            } catch (e: kotlinx.coroutines.CancellationException) {
                _state.value = LinuxState.Uninstalled
                throw e
            } catch (e: Exception) {
                _state.value = LinuxState.Failed(humanError(e))
                false
            }
        }
    }

    /** 本地导入（系统文件选择器给的 tar.gz）：没网也能装 */
    suspend fun installFrom(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        installJob = coroutineContext[Job]
        mutex.withLock {
            try {
                _state.value = LinuxState.Preparing
                ensureBinaries()
                base.mkdirs()
                app.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tarball).use { out -> input.copyTo(out, 256 * 1024) }
                } ?: throw IOException("打不开这个文件")
                if (tarball.length() < MIN_TARBALL) throw IOException("文件太小，不像是 rootfs 包")
                unpack()
                true
            } catch (e: kotlinx.coroutines.CancellationException) {
                _state.value = LinuxState.Uninstalled
                throw e
            } catch (e: Exception) {
                _state.value = LinuxState.Failed(humanError(e))
                false
            }
        }
    }

    /**
     * rootfs 完整性校验（09 §5.2：不得默认信任下载到的可执行环境）。
     *
     * 只对**官方镜像下载**校验 SHA-256；用户自己选的 tar.gz 属于"用户提供的输入"，
     * 校验不了官方哈希，走 [installFrom] 的显式导入路径（并在文档里标注风险）。
     *
     * 哈希来源：Ubuntu 官方 `SHA256SUMS`（cdimage.ubuntu.com，24.04.5 arm64 行）。
     * 换版本时**必须**同步更新 [EXPECTED_SHA256]，否则安装会被直接拦下 —— 这是有意的。
     */
    private fun verifyTarball() {
        val expected = EXPECTED_SHA256
        if (expected.isBlank()) return
        val actual = sha256Of(tarball)
        if (!actual.equals(expected, ignoreCase = true)) {
            // 不删文件：留着供用户核对；但绝不解包执行
            throw IOException("rootfs 校验失败（期望 ${expected.take(12)}…，实际 ${actual.take(12)}…），已停止解包")
        }
    }

    private fun sha256Of(file: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(256 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun download() {
        base.mkdirs()
        var lastError: Exception? = null
        for (url in MIRRORS) {
            // 已取消就别再从下一个镜像重下一遍：阻塞读本身拦不住取消，这里补一个检查点
            if (installJob?.isActive == false) {
                throw java.util.concurrent.CancellationException("安装已取消")
            }
            try {
                val request = Request.Builder().url(url).header("User-Agent", "Liyan/linux-installer").build()
                val call = http.newCall(request)
                downloadCall.set(call)
                call.execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
                    val total = resp.body?.contentLength() ?: -1L
                    if (total in 1 until MIN_TARBALL) throw IOException("对方返回的不是 rootfs（$total 字节）")
                    val source = resp.body?.byteStream() ?: throw IOException("响应为空")
                    FileOutputStream(tarball).use { out ->
                        val buf = ByteArray(256 * 1024)
                        var read = 0L
                        var lastEmit = 0L
                        while (true) {
                            val n = source.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            read += n
                            if (read - lastEmit > 512 * 1024) {
                                lastEmit = read
                                _state.value = LinuxState.Downloading(read, total)
                            }
                        }
                        _state.value = LinuxState.Downloading(read, if (total > 0) total else read)
                    }
                }
                downloadCall.set(null)
                if (tarball.length() < MIN_TARBALL) throw IOException("下载不完整")
                return
            } catch (e: kotlinx.coroutines.CancellationException) {
                tarball.delete()
                throw e
            } catch (e: Exception) {
                lastError = e
                tarball.delete()
            } finally {
                downloadCall.set(null)
            }
        }
        throw IOException("所有镜像都失败了（${lastError?.message ?: "未知原因"}）")
    }

    private fun unpack() {
        base.mkdirs()
        if (rootfs.exists()) rootfs.deleteRecursively()
        rootfs.mkdirs()
        _state.value = LinuxState.Unpacking(0)

        val extractor = TarGzExtractor(
            makeLink = { link, target -> createSymlink(link, target) },
            chmod = { file, mode ->
                // 只保留"可执行/不可执行"这一个区分：tar 里的 600/644/755 混在一起没意义
                chmod(file, if (mode and 0x49 != 0) 0x1ED else 0x1A4)
            },
            progress = { done, _ -> _state.value = LinuxState.Unpacking(done) }
        )

        try {
            tarball.inputStream().use { extractor.extract(it, rootfs) }
            writeResolv()
            if (!installed()) throw IOException("解包完成但没有 /usr/bin/bash，包可能不是 Ubuntu arm64 base")
            tarball.delete()
            markReady()
        } catch (e: Exception) {
            // 失败时保留 tarball，用户重试不用再下一遍 29MB
            throw e
        }
    }

    private fun writeResolv() {
        val etc = File(rootfs, "etc")
        etc.mkdirs()
        File(etc, "resolv.conf").writeText(
            "# 理砚内置 Linux\nnameserver 223.5.5.5\nnameserver 119.29.29.29\n"
        )
        // 容器里没有 hostname 文件时 bash 会报警，补一个空的
        val hostname = File(etc, "hostname")
        if (!hostname.exists()) runCatching { hostname.writeText("liyan\n") }
    }

    /**
     * 取消正在进行的安装 / 导入。
     *
     * 三件事一起做：取消协程（不再往下走）、掐掉正在跑的下载请求（挡住阻塞读）、
     * 把状态从「进行中」退回来。**不删**已下好的 tarball —— 下次重试还能接着用。
     */
    fun cancelInstall() {
        val job = installJob
        installJob = null
        job?.cancel()
        runCatching { downloadCall.get()?.cancel() }
        // 已经装好（例如"重新解包"被取消）就回 Ready，别谎报成未安装
        if (installed()) markReady() else _state.value = LinuxState.Uninstalled
    }

    fun wipe() {
        // 先停掉在跑的安装/导入，再删文件：边删边写会把 rootfs 留在半截状态
        cancelInstall()
        runCatching { rootfs.deleteRecursively() }
        runCatching { tarball.delete() }
        _state.value = LinuxState.Uninstalled
        runCatching { onWiped?.invoke() }
    }

    // ---------------------------------------------------------------- 执行

    /**
     * 在 rootfs 里跑一条命令。
     *
     * - 输出只留前 [MAX_OUTPUT] 字，多的照读不误（不读会把子进程堵死）但不再累计；
     * - 超时 `destroyForcibly`，不指望 bash 自己退干净；
     * - 只允许一条并发（[mutex]），第二条排队。
     */
    suspend fun run(
        command: String,
        timeoutMs: Long = 60_000,
        onLine: (String) -> Unit = {}
    ): ExecResult = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!installed()) {
                return@withContext ExecResult(-1, "错误：这台手机还没装 Linux 环境，先在「设置 → Linux 环境」里安装。", 0, false, false)
            }
            ensureBinaries()
            val started = SystemClock.elapsedRealtime()
            val args = mutableListOf(
                File(binDir, "proot").absolutePath,
                "-r", rootfs.absolutePath,
                "-0",
                "-w", "/root",
                "-b", "/dev",
                "-b", "/proc",
                "-b", "/sys",
                "-b", "/sdcard",
                "-b", "/storage",
                "--link2symlink",
                "--kill-on-exit",
                "/usr/bin/bash", "-lc", command
            )

            val pb = ProcessBuilder(args)
            pb.redirectErrorStream(true)
            pb.directory(base)
            pb.environment().apply {
                put("PROOT_LOADER", File(binDir, "proot-loader").absolutePath)
                put("PROOT_TMP_DIR", tmpDir.absolutePath)
                put("LD_LIBRARY_PATH", binDir.absolutePath)
                put("HOME", "/root")
                put("LANG", "C.UTF-8")
                put("TERM", "dumb")
                // 明确给 PATH：有些 rootfs 的 /etc/profile 依赖 login shell，这里走 -lc 但不读 profile
                put("PATH", "/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin")
            }

            val process = try {
                pb.start()
            } catch (e: Exception) {
                return@withContext ExecResult(-1, "启动失败：${e.message}", 0, false, false)
            }
            running.set(process)

            val sb = StringBuilder()
            var truncated = false
            val reader = Thread {
                runCatching {
                    process.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                        lines.forEach { line ->
                            if (sb.length < MAX_OUTPUT) {
                                sb.append(line).append('\n')
                            } else truncated = true
                            runCatching { onLine(line) }
                        }
                    }
                }
            }.apply { isDaemon = true; start() }

            var timedOut = false
            try {
                // 用 delay 轮询而不是 waitFor(timeout)：进程活着时协程可被取消，
                // 用户点「停止」能立刻 destroyForcibly，而不是等命令自己跑完。
                while (process.isAlive) {
                    if (SystemClock.elapsedRealtime() - started > timeoutMs) {
                        timedOut = true
                        process.destroyForcibly()
                        break
                    }
                    kotlinx.coroutines.delay(80)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                process.destroyForcibly()
                running.set(null)
                throw e
            }
            runCatching { reader.join(1500) }
            running.set(null)

            val exit = runCatching { process.exitValue() }.getOrDefault(-1)
            val elapsed = SystemClock.elapsedRealtime() - started
            val out = if (sb.isNotEmpty()) sb.toString().trimEnd() else ""
            ExecResult(
                exit = if (timedOut) -9 else exit,
                output = if (truncated) out + "\n…（输出超过 ${MAX_OUTPUT / 1024}KB，已截断）" else out,
                elapsedMs = elapsed,
                timedOut = timedOut,
                truncated = truncated
            )
        }
    }

    /** 用户点停止 / 退出：下载与进程一起掐掉 */
    fun cancel() {
        runCatching { downloadCall.get()?.cancel() }
        runCatching { running.get()?.destroyForcibly() }
    }

    private fun humanError(e: Exception): String = when {
        e is IOException -> "网络或文件出错：${e.message?.take(80)}"
        else -> e.message?.take(120) ?: e::class.java.simpleName
    }

    private fun markReady() {
        _state.value = LinuxState.Ready
        runCatching { onReady?.invoke() }
    }

    private fun createSymlink(link: File, target: String): Boolean {
        return runCatching {
            android.system.Os.symlink(target, link.absolutePath)
            true
        }.getOrElse {
            runCatching {
                java.nio.file.Files.createSymbolicLink(link.toPath(), File(target).toPath())
                true
            }.getOrDefault(false)
        }
    }

    private fun chmod(file: File, mode: Int) {
        runCatching { android.system.Os.chmod(file.absolutePath, mode) }
    }

    companion object {
        /** 四个二进制，名字与 assets/linux 下一致 */
        val ASSETS = listOf("proot", "proot-loader", "libtalloc.so.2", "libandroid-shmem.so")

        private const val MAX_OUTPUT = 8 * 1024
        private const val MIN_TARBALL = 8L * 1024 * 1024
        private const val MAX_ENTRIES = 200_000

        private const val NAME = "ubuntu-base-24.04.5-base-arm64.tar.gz"

        /** 官方 SHA256SUMS 里 24.04.5 arm64 的哈希；换版本必须同步更新 */
        private const val EXPECTED_SHA256 = "a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2"

        /** 先清华（快），再官方（稳） */
        val MIRRORS = listOf(
            "https://mirrors.tuna.tsinghua.edu.cn/ubuntu-cdimage/ubuntu-base/releases/24.04/release/$NAME",
            "https://mirror.nju.edu.cn/ubuntu-cdimage/ubuntu-base/releases/24.04/release/$NAME",
            "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/$NAME"
        )

        fun archSupported(): Boolean =
            Build.SUPPORTED_ABIS.any { it == "arm64-v8a" }
    }
}
