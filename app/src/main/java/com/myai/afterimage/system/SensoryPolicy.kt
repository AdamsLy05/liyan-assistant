/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.system

import com.myai.afterimage.data.experience.ExperienceProfile

internal enum class SensoryCategory {
    NAVIGATION,
    SELECTION,
    MESSAGE,
    OUTCOME
}

internal fun SensoryEvent.category(): SensoryCategory = when (this) {
    SensoryEvent.NAVIGATE -> SensoryCategory.NAVIGATION
    SensoryEvent.TAP,
    SensoryEvent.TOGGLE,
    SensoryEvent.SELECTION,
    SensoryEvent.CONFIRM,
    SensoryEvent.DISMISS,
    SensoryEvent.SNAP,
    SensoryEvent.REVEAL -> SensoryCategory.SELECTION
    SensoryEvent.MESSAGE_SENT,
    SensoryEvent.MESSAGE_COMPLETE,
    SensoryEvent.TASK_STARTED -> SensoryCategory.MESSAGE
    SensoryEvent.TASK_COMPLETED,
    SensoryEvent.ERROR -> SensoryCategory.OUTCOME
}

internal object SensoryPolicy {
    fun allowsHaptic(profile: ExperienceProfile, event: SensoryEvent): Boolean {
        if (!profile.hapticsEnabled || profile.hapticIntensity <= 0.01f) return false
        // A generic tap is too frequent to be meaningful feedback. Navigation,
        // switches, confirms and outcomes retain their semantic haptics.
        if (event == SensoryEvent.TAP) return false
        return when (event.category()) {
            SensoryCategory.NAVIGATION -> profile.hapticNavigation
            SensoryCategory.SELECTION -> profile.hapticSelection
            SensoryCategory.MESSAGE -> profile.hapticOutcome
            SensoryCategory.OUTCOME -> profile.hapticOutcome
        }
    }

    fun allowsSound(profile: ExperienceProfile, event: SensoryEvent): Boolean {
        if (!profile.soundsEnabled || profile.soundIntensity <= 0.01f) return false
        return when (event) {
            SensoryEvent.MESSAGE_COMPLETE -> profile.soundMessages
            SensoryEvent.TASK_COMPLETED,
            SensoryEvent.ERROR -> profile.soundOutcome
            else -> false
        }
    }
}

internal class SensoryCooldown {
    private val lastAt = mutableMapOf<SensoryEvent, Long>()

    fun allows(event: SensoryEvent, now: Long): Boolean = synchronized(lastAt) {
        val previous = lastAt[event]
        if (previous != null && now - previous < cooldownMillis(event)) return false
        lastAt[event] = now
        true
    }

    private fun cooldownMillis(event: SensoryEvent): Long = when (event) {
        SensoryEvent.MESSAGE_COMPLETE -> 700L
        SensoryEvent.TASK_COMPLETED,
        SensoryEvent.ERROR -> 450L
        else -> 180L
    }
}
