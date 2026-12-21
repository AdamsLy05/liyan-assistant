/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.linux

import android.content.Context
import com.myai.afterimage.system.ChatTaskService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class EngineInstallRecord(
    val id: String,
    val version: String,
    val packages: List<String>,
    val pipPackages: List<String>,
    val sizeBytes: Long,
    val source: String,
    val sha256: String,
    val installedAt: Long
)

sealed interface EngineOperation {
    data object Idle : EngineOperation
    data class Running(
        val ids: Set<String>,
        val label: String,
        val output: String = ""
    ) : EngineOperation
    data class Completed(val message: String) : EngineOperation
    data class Failed(val message: String) : EngineOperation
}

/**
 * Linux 按需组件管理。
 *
 * APT 自身用仓库签名与索引哈希校验下载内容；本类再对下载的 .deb 生成 SHA-256 清单，
 * 并把组件、版本、体积、来源、哈希和时间写入应用私有 manifest。
 * 安装前先记录 dpkg 状态，失败时清除本次新增包，避免把“半安装”记录成成功。
 */
class EnginePackageManager(
    private val context: Context,
    private val linux: LinuxRuntime
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val manifestFile = File(context.filesDir, "engine/components.json")

    private val _records = MutableStateFlow<Map<String, EngineInstallRecord>>(emptyMap())
    val records: StateFlow<Map<String, EngineInstallRecord>> = _records.asStateFlow()

    private val _operation = MutableStateFlow<EngineOperation>(EngineOperation.Idle)
    val operation: StateFlow<EngineOperation> = _operation.asStateFlow()

    private var job: Job? = null
    private var baseEnsureStarted = false

    init {
        reload()
    }

    fun reload() {
        _records.value = runCatching { readManifest() }.getOrDefault(emptyMap())
    }

    fun install(ids: Set<String>) {
        if (job?.isActive == true) return
        val selected = EngineCatalog.resolveSelection(ids)
        if (selected.isEmpty()) return
        job = scope.launch {
            mutate(selected, install = true)
        }
    }

    fun ensureBase() {
        if (baseEnsureStarted || _records.value.containsKey(EngineCatalog.base.id)) return
        baseEnsureStarted = true
        install(setOf(EngineCatalog.base.id))
    }

    fun uninstall(id: String) {
        if (job?.isActive == true) return
        val component = EngineCatalog.byId[id] ?: return
        job = scope.launch {
            mutate(listOf(component), install = false)
        }
    }

    fun update(id: String) = install(setOf(id))

    fun clearResult() {
        if (_operation.value !is EngineOperation.Running) _operation.value = EngineOperation.Idle
    }

    fun clearAllRecords() {
        baseEnsureStarted = false
        _records.value = emptyMap()
        runCatching { manifestFile.delete() }
    }

    fun cancel() {
        job?.cancel()
        linux.cancel()
    }

    private suspend fun mutate(selected: List<EngineComponent>, install: Boolean) {
        val labels = selected.joinToString("、") { it.title }
        _operation.value = EngineOperation.Running(selected.map { it.id }.toSet(), labels)
        runCatching { ChatTaskService.start(context) }
        if (!linux.installed()) {
            _operation.value = EngineOperation.Failed("请先安装 Linux 基础运行环境")
            return
        }
        val command = if (install) installScript(selected) else uninstallScript(selected)
        val result = try {
            linux.run(command, timeoutMs = if (install) 30 * 60_000L else 10 * 60_000L) { line ->
                val current = _operation.value
                if (current is EngineOperation.Running) {
                    _operation.value = current.copy(output = (current.output + line + "\n").takeLast(12_000))
                }
            }
        } catch (e: CancellationException) {
            _operation.value = EngineOperation.Failed("操作已取消")
            throw e
        }
        if (!result.ok) {
            _operation.value = EngineOperation.Failed(
                if (result.timedOut) "安装或卸载超时" else result.output.takeLast(500).ifBlank { "退出码 ${result.exit}" }
            )
            return
        }

        val current = _records.value.toMutableMap()
        if (install) {
            val hashes = parseManifestHashes(result.output)
            val versions = parseManifestVersions(result.output)
            val now = System.currentTimeMillis()
            selected.forEach { component ->
                current[component.id] = EngineInstallRecord(
                    id = component.id,
                    version = versionFor(component, versions),
                    packages = component.aptPackages,
                    pipPackages = component.pipPackages,
                    sizeBytes = installedSize(component),
                    source = "Ubuntu APT / PyPI",
                    sha256 = hashFor(component, hashes),
                    installedAt = now
                )
            }
        } else {
            selected.forEach { current.remove(it.id) }
        }
        writeManifest(current)
        _records.value = current
        _operation.value = EngineOperation.Completed(
            if (install) "已安装 $labels" else "已卸载 $labels"
        )
    }

    private fun installScript(components: List<EngineComponent>): String {
        val apt = components.flatMap { it.aptPackages }.distinct()
        val pip = components.flatMap { it.pipPackages }.distinct()
        val aptLine = apt.joinToString(" ")
        val pipLine = pip.joinToString(" ") { shellQuote(it) }
        val pipPrepare = if (pip.isEmpty()) ":" else """
            rm -rf /tmp/liyan-pip && mkdir -p /tmp/liyan-pip
            python3 -m pip download --disable-pip-version-check --dest /tmp/liyan-pip $pipLine
        """.trimIndent()
        val pipInstall = if (pip.isEmpty()) ":" else
            "python3 -m pip install --disable-pip-version-check --no-index --find-links /tmp/liyan-pip $pipLine"
        return """
            set -euo pipefail
            export DEBIAN_FRONTEND=noninteractive
            BEFORE=/tmp/liyan-engine-before
            AFTER=/tmp/liyan-engine-after
            DPKG_LOG=/var/lib/liyan-engine/packages.tsv
            HASH_LOG=/var/lib/liyan-engine/packages.sha256
            mkdir -p /var/lib/liyan-engine
            rm -f /var/cache/apt/archives/*.deb 2>/dev/null || true
            dpkg-query -W -f='${'$'}{Package}\n' | sort -u > ${'$'}BEFORE
            rollback() {
              code=${'$'}?
              if [ ${'$'}code -ne 0 ]; then
                dpkg-query -W -f='${'$'}{Package}\n' | sort -u > ${'$'}AFTER
                comm -13 ${'$'}BEFORE ${'$'}AFTER > /tmp/liyan-engine-new
                xargs -r apt-get purge -y < /tmp/liyan-engine-new >/dev/null 2>&1 || true
                ${pip.joinToString("\n") { "python3 -m pip uninstall -y ${shellQuote(it)} >/dev/null 2>&1 || true" }}
              fi
              exit ${'$'}code
            }
            trap rollback EXIT
            apt-get update -y
            ${if (apt.isEmpty()) ":" else "apt-get -y --download-only --no-install-recommends install $aptLine"}
            $pipPrepare
            ${if (apt.isEmpty()) ":" else "apt-get -y --no-install-recommends --no-download install $aptLine"}
            $pipInstall
            ${if (apt.isEmpty()) ":" else "dpkg-query -W -f='${'$'}{Package}\t${'$'}{Version}\t${'$'}{Installed-Size}\n' $aptLine | sort > ${'$'}DPKG_LOG"}
            : > ${'$'}HASH_LOG
            ${if (apt.isEmpty()) ":" else "find /var/cache/apt/archives -maxdepth 1 -type f -name '*.deb' -print0 | sort -z | xargs -0 sha256sum >> ${'$'}HASH_LOG"}
            ${if (pip.isEmpty()) ":" else "find /tmp/liyan-pip -maxdepth 1 -type f -print0 | sort -z | xargs -0 sha256sum >> ${'$'}HASH_LOG"}
            echo "__LIYAN_HASHES__"
            cat ${'$'}HASH_LOG
            echo "__LIYAN_VERSIONS__"
            cat ${'$'}DPKG_LOG 2>/dev/null || true
        """.trimIndent()
    }

    private fun uninstallScript(components: List<EngineComponent>): String {
        val apt = components.flatMap { it.aptPackages }.distinct().joinToString(" ")
        val pip = components.flatMap { it.pipPackages }.distinct()
        return """
            set -u
            export DEBIAN_FRONTEND=noninteractive
            ${if (apt.isBlank()) ":" else "apt-get purge -y --autoremove $apt"}
            ${pip.joinToString("\n") { "python3 -m pip uninstall -y ${shellQuote(it)} || true" }}
        """.trimIndent()
    }

    private suspend fun installedSize(component: EngineComponent): Long {
        val packages = component.aptPackages.joinToString(" ")
        if (packages.isBlank()) return component.estimatedBytes
        val result = linux.run(
            "dpkg-query -W -f='\${Installed-Size}\\n' $packages 2>/dev/null | awk '{s+=\$1} END {print s+0}'",
            timeoutMs = 20_000
        )
        val kb = result.output.lineSequence().lastOrNull()?.trim()?.toLongOrNull() ?: 0L
        return (kb * 1024).coerceAtLeast(component.estimatedBytes / 4)
    }

    private fun parseManifestHashes(output: String): Map<String, String> {
        val after = output.substringAfter("__LIYAN_HASHES__", "").substringBefore("__LIYAN_VERSIONS__")
        return after.lineSequence().mapNotNull { line ->
            val parts = line.trim().split(Regex("\\s+"), limit = 2)
            if (parts.size == 2) parts[1].substringAfterLast('/') to parts[0] else null
        }.toMap()
    }

    private fun parseManifestVersions(output: String): Map<String, String> {
        val after = output.substringAfter("__LIYAN_VERSIONS__", "")
        return after.lineSequence().mapNotNull { line ->
            val parts = line.trim().split('\t')
            if (parts.size >= 2 && parts[0].isNotBlank()) parts[0] to parts[1] else null
        }.toMap()
    }

    private fun versionFor(component: EngineComponent, versions: Map<String, String>): String {
        val aptVersions = component.aptPackages.mapNotNull { versions[it] }.distinct()
        return when {
            aptVersions.isNotEmpty() -> aptVersions.joinToString(", ")
            component.pipPackages.isNotEmpty() -> "PyPI latest"
            else -> "built-in"
        }
    }

    private fun hashFor(component: EngineComponent, hashes: Map<String, String>): String {
        val text = hashes.entries.sortedBy { it.key }.joinToString("|") { "${it.key}:${it.value}" }
        if (text.isBlank()) return ""
        return MessageDigest.getInstance("SHA-256")
            .digest((component.id + "|" + text).toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"

    private fun readManifest(): Map<String, EngineInstallRecord> {
        if (!manifestFile.isFile) return emptyMap()
        val root = JSONObject(manifestFile.readText())
        val array = root.optJSONArray("components") ?: JSONArray()
        return buildMap {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val id = o.optString("id")
                if (id.isBlank()) continue
                put(
                    id,
                    EngineInstallRecord(
                        id = id,
                        version = o.optString("version", "unknown"),
                        packages = o.optJSONArray("packages").stringList(),
                        pipPackages = o.optJSONArray("pipPackages").stringList(),
                        sizeBytes = o.optLong("sizeBytes"),
                        source = o.optString("source"),
                        sha256 = o.optString("sha256"),
                        installedAt = o.optLong("installedAt")
                    )
                )
            }
        }
    }

    private fun writeManifest(records: Map<String, EngineInstallRecord>) {
        manifestFile.parentFile?.mkdirs()
        val array = JSONArray()
        records.values.sortedBy { it.id }.forEach { r ->
            array.put(
                JSONObject()
                    .put("id", r.id)
                    .put("version", r.version)
                    .put("packages", JSONArray(r.packages))
                    .put("pipPackages", JSONArray(r.pipPackages))
                    .put("sizeBytes", r.sizeBytes)
                    .put("source", r.source)
                    .put("sha256", r.sha256)
                    .put("installedAt", r.installedAt)
            )
        }
        manifestFile.writeText(JSONObject().put("version", 1).put("components", array).toString(2))
    }

    private fun JSONArray?.stringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) add(optString(i))
        }.filter { it.isNotBlank() }
    }
}

