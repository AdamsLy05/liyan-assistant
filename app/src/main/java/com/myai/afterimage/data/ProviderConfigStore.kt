/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import android.content.Context
import com.myai.afterimage.data.db.ProviderConfigEntity
import com.myai.afterimage.data.db.ProviderDao
import com.myai.afterimage.provider.Presets
import com.myai.afterimage.provider.ProviderDetector
import com.myai.afterimage.provider.ProviderPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** 一条可直接使用的配置（含明文 key，只在内存里出现） */
data class ActiveProvider(
    val config: ProviderConfigEntity,
    val apiKey: String,
    val preset: ProviderPreset
)

enum class ProviderReadiness {
    NOT_CONFIGURED,
    DISABLED,
    INCOMPLETE,
    KEY_MISSING,
    READY
}

/**
 * 首页、聊天顶栏和设置页共用的模型状态。
 *
 * 不能再用 `model.isBlank()` 代替“是否可用”：有模型名但没 Key、地址为空、
 * 当前配置被禁用都是不同状态，UI 必须说清是哪一种。
 */
data class ProviderStatus(
    val readiness: ProviderReadiness,
    val configId: String = "",
    val label: String = "",
    val model: String = "",
    val baseUrl: String = ""
) {
    val canSend: Boolean get() = readiness == ProviderReadiness.READY
    val displayModel: String get() = model.ifBlank { label }
}

/**
 * 厂商配置仓库。
 *
 * 拆成两处存是刻意的：
 *  - 普通字段（地址/模型/预设）进 Room，能列表、能排序、能导出排查；
 *  - API Key 进 Keystore 加密的 SP，数据库文件被人拷走也拿不到 key。
 *
 * `activeId` 放 SP：它只有一个值，没必要为它建表。
 */
class ProviderConfigStore(
    context: Context,
    private val dao: ProviderDao,
    private val keyStore: SecureKeyStore
) {
    private val prefs = context.applicationContext
        .getSharedPreferences("liyan_provider", Context.MODE_PRIVATE)

    private val _revision = MutableStateFlow(0L)

    /** 配置、Key 或当前选择变化的统一信号；任何页面都不再各自猜何时刷新。 */
    val revision: StateFlow<Long> = _revision.asStateFlow()

    fun observeAll(): Flow<List<ProviderConfigEntity>> = dao.observeAll()

    suspend fun all(): List<ProviderConfigEntity> = dao.all()

    suspend fun byId(id: String): ProviderConfigEntity? = dao.byId(id)

    /** 当前生效的 providerId；没设过则取第一条启用中的配置 */
    suspend fun activeId(): String? {
        prefs.getString(KEY_ACTIVE, null)?.let { id ->
            if (dao.byId(id) != null) return id
        }
        return dao.all().firstOrNull { it.enabled }?.id
    }

    fun setActive(id: String) {
        val changed = prefs.getString(KEY_ACTIVE, null) != id
        prefs.edit().putString(KEY_ACTIVE, id).apply()
        if (changed) _revision.value++
    }

    suspend fun active(): ActiveProvider? {
        val id = activeId() ?: return null
        val cfg = dao.byId(id) ?: return null
        val key = keyStore.get(cfg.id) ?: return null
        return ActiveProvider(cfg, key, ProviderDetector.resolve(cfg.preset, cfg.baseUrl))
    }

    suspend fun keyOf(id: String): String? = keyStore.get(id)

    suspend fun status(): ProviderStatus {
        val id = activeId()
            ?: return ProviderStatus(ProviderReadiness.NOT_CONFIGURED)
        val cfg = dao.byId(id)
            ?: return ProviderStatus(ProviderReadiness.NOT_CONFIGURED)
        return assess(cfg, keyStore.get(id))
    }

    /**
     * 新增或更新一条配置。
     *
     * `apiKey` 传 null 表示"不改动已存的 key"（编辑页留空时的语义），
     * 传空串表示"清除"。
     *
     * 返回 true = 存好了；false = key 没写进系统密钥库（加密/写入失败）。
     * 失败时**不落库这条配置**：否则会留下"有配置、没 key"的空壳 ——
     * 界面上看着配好了，实际每次请求都落到"还没配置 API Key"。
     * 所以 key 先写、库后写，顺序不能反。
     */
    suspend fun save(
        id: String?,
        presetId: String,
        label: String,
        baseUrl: String,
        model: String,
        apiKey: String?,
        enabled: Boolean = true
    ): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        // Key 写入用 commit()（真实落盘）与 Room 写库都不能呆在主线程（06 §10.2）
        val preset = ProviderDetector.resolve(presetId, baseUrl)
        val realId = id ?: ("cfg_" + UUID.randomUUID().toString().take(8))
        val existing = dao.byId(realId)

        val keyReady = when {
            apiKey == null -> true                        // 保留旧 key
            apiKey.isBlank() -> {                         // 显式清除
                keyStore.remove(realId)
                true
            }
            else -> keyStore.put(realId, apiKey.trim())
        }
        if (!keyReady) return@withContext false

        val entity = ProviderConfigEntity(
            id = realId,
            preset = preset.id,
            label = label.ifBlank { preset.label },
            baseUrl = baseUrl.ifBlank { preset.defaultBaseUrl },
            model = model.ifBlank { preset.defaultModel },
            keyRef = realId,
            enabled = enabled,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        dao.insert(entity)

        if (prefs.getString(KEY_ACTIVE, null) == null) setActive(realId)
        _revision.value++
        true
    }

    suspend fun delete(id: String) {
        dao.delete(id)
        keyStore.remove(id)
        if (prefs.getString(KEY_ACTIVE, null) == id) prefs.edit().remove(KEY_ACTIVE).apply()
        _revision.value++
    }

    companion object {
        const val KEY_ACTIVE = "active_provider_id"

        internal fun assess(cfg: ProviderConfigEntity?, key: String?): ProviderStatus {
            if (cfg == null) return ProviderStatus(ProviderReadiness.NOT_CONFIGURED)
            if (!cfg.enabled) {
                return ProviderStatus(
                    readiness = ProviderReadiness.DISABLED,
                    configId = cfg.id,
                    label = cfg.label,
                    model = cfg.model,
                    baseUrl = cfg.baseUrl
                )
            }
            if (cfg.baseUrl.isBlank() || cfg.model.isBlank()) {
                return ProviderStatus(
                    readiness = ProviderReadiness.INCOMPLETE,
                    configId = cfg.id,
                    label = cfg.label,
                    model = cfg.model,
                    baseUrl = cfg.baseUrl
                )
            }
            if (key.isNullOrBlank()) {
                return ProviderStatus(
                    readiness = ProviderReadiness.KEY_MISSING,
                    configId = cfg.id,
                    label = cfg.label,
                    model = cfg.model,
                    baseUrl = cfg.baseUrl
                )
            }
            return ProviderStatus(
                readiness = ProviderReadiness.READY,
                configId = cfg.id,
                label = cfg.label,
                model = cfg.model,
                baseUrl = cfg.baseUrl
            )
        }
    }
}
