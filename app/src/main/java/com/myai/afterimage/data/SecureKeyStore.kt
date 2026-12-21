/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * API Key 的加密仓库。
 *
 * 【为什么不引 androidx.security 的 EncryptedSharedPreferences】
 * 那个 API 已被官方标记弃用，且它内部同样走 AndroidKeyStore —— 既然底层是同一套，
 * 不如自己写 60 行：可控、无额外依赖、出问题能看懂。
 *
 * 存储形状：`prefs: "key_<configId>" -> Base64(IV ‖ 密文)`。
 * 明文 Key 不落盘、不进日志、不进崩溃上报。
 *
 * 【失败语义】解密失败一律返回 null，由上层提示"需要重新填写"。
 * 换机、清数据、Keystore 被系统重置都会走到这里 —— 这不是异常，是预期内的降级。
 *
 * 写入失败**不再是静默的**：以前 `put()` 加密失败直接 return，调用方照样提示"已保存"，
 * 用户以为配好了，之后每次请求都落到"还没配置 API Key"。现在 `put()` 返回 Boolean，
 * 由 [ProviderConfigStore.save] 一路交到设置页的提示里（06 §12.1：错误在合适层级处理）。
 */
class SecureKeyStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("liyan_secure_keys", Context.MODE_PRIVATE)

    /**
     * 写入（或清除）一条 key。
     *
     * 返回 true = 落盘成功；false = 没写进去（加密失败：Keystore 被系统重置、算法不可用…）。
     * **false 必须被上层接住并告诉用户**，否则就会出现"提示已保存、实际没存"。
     *
     * 清除（`apiKey` 为空）沿用原来的 apply 语义：它不经过加密，没有可失败的加密步骤，
     * 也就不会误报成"Key 没存进密钥库"。
     */
    fun put(configId: String, apiKey: String): Boolean {
        if (apiKey.isBlank()) {
            prefs.edit().remove(name(configId)).apply()
            return true
        }
        val encrypted = runCatching { encrypt(apiKey) }.getOrNull() ?: return false
        // 用 commit 拿真实结果：apply 是异步落盘，写失败上层永远看不到
        // （这里只有保存设置时的一次小体量写入，不存在频繁调用的开销问题）
        return runCatching { prefs.edit().putString(name(configId), encrypted).commit() }
            .getOrDefault(false)
    }

    fun get(configId: String): String? {
        val stored = prefs.getString(name(configId), null) ?: return null
        return runCatching { decrypt(stored) }.getOrNull()
    }

    fun remove(configId: String) {
        prefs.edit().remove(name(configId)).apply()
    }

    fun has(configId: String): Boolean = prefs.contains(name(configId))

    /**
     * 给界面显示的掩码：只留后四位。
     * 短于一屏能看出的长度时整串打星，避免"掩码本身就泄露了长度和内容"。
     */
    fun mask(apiKey: String?): String {
        if (apiKey.isNullOrBlank()) return "未填写"
        return if (apiKey.length <= 8) "••••••••" else "••••••••" + apiKey.takeLast(4)
    }

    // ---------------------------------------------------------------- 加解密

    private fun name(configId: String) = "key_$configId"

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                // 不要求生物识别：Key 是"自用便利"级别的秘密，不该每次读都要指纹
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val packed = ByteArray(iv.size + body.size)
        iv.copyInto(packed, 0)
        body.copyInto(packed, iv.size)
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val packed = Base64.decode(stored, Base64.NO_WRAP)
        require(packed.size > IV_LEN) { "cipher too short" }
        val iv = packed.copyOfRange(0, IV_LEN)
        val body = packed.copyOfRange(IV_LEN, packed.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "liyan_api_key_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LEN = 12
    }
}
