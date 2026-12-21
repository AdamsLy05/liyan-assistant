/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LocalProfile(
    val nickname: String,
    val accountId: String,
    val avatarUri: String?,
    val completed: Boolean
) {
    val initial: String
        get() = nickname.trim().firstOrNull()?.toString()?.uppercase() ?: "理"
}

/**
 * The single in-memory source for local profile presentation.
 *
 * SharedPreferences remains the durable store, but every UI reads this StateFlow
 * so avatar/nickname edits are reflected immediately across all workspaces.
 */
class ProfileRepository(private val prefs: PrefsStore) {
    private val _profile = MutableStateFlow(read())
    val profile: StateFlow<LocalProfile> = _profile.asStateFlow()

    fun save(nickname: String, accountId: String, avatarUri: String?, completed: Boolean): LocalProfile {
        prefs.saveProfile(nickname, accountId, avatarUri, completed)
        val next = read()
        _profile.value = next
        return next
    }

    fun refresh() {
        _profile.value = read()
    }

    private fun read() = LocalProfile(
        nickname = prefs.profileNickname(),
        accountId = prefs.profileAccountId(),
        avatarUri = prefs.profileAvatarUri(),
        completed = prefs.profileCompleted()
    )
}
