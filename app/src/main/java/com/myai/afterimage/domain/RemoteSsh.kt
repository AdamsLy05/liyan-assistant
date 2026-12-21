/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.domain

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.transport.verification.HostKeyVerifier
import java.io.InputStream
import java.security.MessageDigest
import java.security.PublicKey
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class RemoteTarget(
    val host: String,
    val port: Int,
    val user: String,
    val password: String
)

/**
 * 可保存的主机资料。刻意不包含密码：密码只在当前连接的内存里。
 */
data class RemoteHostProfile(
    val id: String,
    val label: String,
    val host: String,
    val port: Int,
    val user: String,
    val lastUsedAt: Long = 0
) {
    val targetKey: String get() = "$host:$port"
}

data class RemoteCommandResult(
    val exitStatus: Int?,
    val output: String,
    val error: String
)

/**
 * 用户主动连接自己电脑的轻量 SSH 命令通道。
 *
 * 安全边界：
 *  - 不经过任何中转服务，直接连接用户填写的 host；
 *  - 首次连接采用 TOFU，只持久化主机公钥 SHA-256 指纹；
 *  - 后续指纹变化直接拒绝，避免静默接受中间人；
 *  - 密码只存在内存，不写 SharedPreferences、日志或数据库；
 *  - 一次命令最多保留 512KB 输出，超时 45 秒。
 */
class RemoteSshSession(
    private val fingerprintFor: (String) -> String?,
    private val rememberFingerprint: (String, String) -> Unit
) {
    private var client: SSHClient? = null
    private var target: RemoteTarget? = null

    val connected: Boolean get() = client?.isAuthenticated == true

    suspend fun connect(target: RemoteTarget): String = withContext(Dispatchers.IO) {
        close()
        require(target.host.isNotBlank()) { "主机不能为空" }
        require(target.user.isNotBlank()) { "用户名不能为空" }
        require(target.port in 1..65535) { "端口必须在 1–65535" }
        require(target.password.isNotEmpty()) { "密码不能为空" }

        var acceptedFingerprint: String? = null
        val hostKey = "${target.host}:${target.port}"
        val known = fingerprintFor(hostKey)
        val verifier = object : HostKeyVerifier {
            override fun verify(hostname: String?, port: Int, key: PublicKey): Boolean {
                val actual = fingerprint(key)
                acceptedFingerprint = actual
                return known == null || MessageDigest.isEqual(
                    known.toByteArray(Charsets.UTF_8),
                    actual.toByteArray(Charsets.UTF_8)
                )
            }

            override fun findExistingAlgorithms(hostname: String?, port: Int): List<String> = emptyList()
        }

        val ssh = SSHClient()
        ssh.connectTimeout = 12_000
        ssh.timeout = 45_000
        ssh.addHostKeyVerifier(verifier)
        try {
            ssh.connect(target.host, target.port)
            ssh.authPassword(target.user, target.password)
            if (known == null) {
                acceptedFingerprint?.let { rememberFingerprint(hostKey, it) }
            }
            client = ssh
            this@RemoteSshSession.target = target
            acceptedFingerprint.orEmpty()
        } catch (e: Throwable) {
            runCatching { ssh.close() }
            throw e
        }
    }

    suspend fun execute(command: String): RemoteCommandResult = withContext(Dispatchers.IO) {
        val ssh = client ?: error("还没有连接远程电脑")
        if (!ssh.isAuthenticated) error("SSH 会话已断开")
        if (command.isBlank()) error("命令不能为空")

        val session = ssh.startSession()
        try {
            val cmd = session.exec(command)
            val pool = Executors.newFixedThreadPool(2)
            try {
                val stdout = pool.submit<String> { readLimited(cmd.inputStream) }
                val stderr = pool.submit<String> { readLimited(cmd.errorStream) }
                val output = try {
                    stdout.get(45, TimeUnit.SECONDS)
                } catch (_: java.util.concurrent.TimeoutException) {
                    runCatching { cmd.close() }
                    error("命令超过 45 秒，已中止")
                }
                val errorOutput = stderr.get(3, TimeUnit.SECONDS)
                cmd.join()
                RemoteCommandResult(
                    exitStatus = cmd.exitStatus,
                    output = output,
                    error = errorOutput
                )
            } finally {
                pool.shutdownNow()
            }
        } finally {
            runCatching { session.close() }
        }
    }

    fun close() {
        runCatching { client?.close() }
        client = null
        target = null
    }

    private fun fingerprint(key: PublicKey): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.encoded)
        return "SHA256:" + Base64.getEncoder().withoutPadding().encodeToString(digest)
    }

    private fun readLimited(input: InputStream): String {
        val limit = 512 * 1024
        val buffer = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        input.use { stream ->
            while (out.size() < limit) {
                val read = stream.read(buffer, 0, minOf(buffer.size, limit - out.size()))
                if (read < 0) break
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray().toString(Charsets.UTF_8) +
            if (out.size() >= limit) "\n…（输出已截断）" else ""
    }
}
