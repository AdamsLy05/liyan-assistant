/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data.experience

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The single source of truth for the global experience console.
 *
 * SharedPreferences stores flat primitives while StateFlow makes changes visible
 * immediately to the theme, navigation, surfaces, chat and sensory services.
 */
class ExperienceStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _profile = MutableStateFlow(read())
    val profile: StateFlow<ExperienceProfile> = _profile.asStateFlow()

    fun update(transform: (ExperienceProfile) -> ExperienceProfile): ExperienceProfile {
        val next = transform(_profile.value).normalized()
        persist(next)
        _profile.value = next
        return next
    }

    fun hasSavedProfile(): Boolean = prefs.contains(KEY_PRESET)

    fun setPreset(preset: ExperiencePreset) = update { it.withPreset(preset) }
    fun setVisualsEnabled(enabled: Boolean) = update { it.copy(visualsEnabled = enabled) }
    fun setMaterial(material: VisualMaterial) = update { it.copy(material = material) }
    fun setVisualIntensity(value: Float) = update { it.copy(visualIntensity = value) }
    fun setMaterialStrength(value: Float) = update { it.copy(materialStrength = value) }
    fun setSpatialDepth(value: Float) = update { it.copy(spatialDepth = value) }
    fun setMotionEnabled(enabled: Boolean) = update { it.copy(motionEnabled = enabled) }
    fun setMotionScale(value: Float) = update { it.copy(motionScale = value) }
    fun setMotionSpeed(value: Float) = update { it.copy(motionSpeed = value) }
    fun setPageMotion(value: Float) = update { it.copy(pageMotion = value) }
    fun setCardMotion(value: Float) = update { it.copy(cardMotion = value) }
    fun setHapticsEnabled(enabled: Boolean) = update { it.copy(hapticsEnabled = enabled) }
    fun setHapticIntensity(value: Float) = update { it.copy(hapticIntensity = value) }
    fun setHapticNavigation(enabled: Boolean) = update { it.copy(hapticNavigation = enabled) }
    fun setHapticSelection(enabled: Boolean) = update { it.copy(hapticSelection = enabled) }
    fun setHapticOutcome(enabled: Boolean) = update { it.copy(hapticOutcome = enabled) }
    fun setSoundsEnabled(enabled: Boolean) = update { it.copy(soundsEnabled = enabled) }
    fun setSoundIntensity(value: Float) = update { it.copy(soundIntensity = value) }
    fun setSoundNavigation(enabled: Boolean) = update { it.copy(soundNavigation = enabled) }
    fun setSoundSelection(enabled: Boolean) = update { it.copy(soundSelection = enabled) }
    fun setSoundOutcome(enabled: Boolean) = update { it.copy(soundOutcome = enabled) }
    fun setSoundMessages(enabled: Boolean) = update { it.copy(soundMessages = enabled) }

    private fun read(): ExperienceProfile {
        val preset = enumValue(prefs.getString(KEY_PRESET, null), ExperiencePreset.BALANCED)
        return ExperienceProfile(
            preset = preset,
            visualsEnabled = prefs.getBoolean(KEY_VISUALS, true),
            material = VisualMaterial.fromId(prefs.getString(KEY_MATERIAL, VisualMaterial.AUTO.id).orEmpty()),
            visualIntensity = prefs.getFloat(KEY_VISUAL_INTENSITY, 0.72f),
            materialStrength = prefs.getFloat(KEY_MATERIAL_STRENGTH, 0.68f),
            spatialDepth = prefs.getFloat(KEY_SPATIAL_DEPTH, 0.60f),
            motionEnabled = prefs.getBoolean(KEY_MOTION, true),
            motionScale = prefs.getFloat(KEY_MOTION_SCALE, 0.92f),
            motionSpeed = prefs.getFloat(KEY_MOTION_SPEED, 1f),
            pageMotion = prefs.getFloat(KEY_PAGE_MOTION, 0.82f),
            cardMotion = prefs.getFloat(KEY_CARD_MOTION, 0.72f),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            hapticIntensity = prefs.getFloat(KEY_HAPTIC_INTENSITY, 0.58f),
            hapticNavigation = prefs.getBoolean(KEY_HAPTIC_NAV, true),
            hapticSelection = prefs.getBoolean(KEY_HAPTIC_SELECTION, true),
            hapticOutcome = prefs.getBoolean(KEY_HAPTIC_OUTCOME, true),
            soundsEnabled = prefs.getBoolean(KEY_SOUNDS, false),
            soundIntensity = prefs.getFloat(KEY_SOUND_INTENSITY, 0.38f),
            soundNavigation = prefs.getBoolean(KEY_SOUND_NAV, false),
            soundSelection = prefs.getBoolean(KEY_SOUND_SELECTION, false),
            soundOutcome = prefs.getBoolean(KEY_SOUND_OUTCOME, false),
            soundMessages = prefs.getBoolean(KEY_SOUND_MESSAGES, false)
        ).normalized()
    }

    private fun persist(p: ExperienceProfile) {
        prefs.edit()
            .putString(KEY_PRESET, p.preset.name)
            .putBoolean(KEY_VISUALS, p.visualsEnabled)
            .putString(KEY_MATERIAL, p.material.id)
            .putFloat(KEY_VISUAL_INTENSITY, p.visualIntensity)
            .putFloat(KEY_MATERIAL_STRENGTH, p.materialStrength)
            .putFloat(KEY_SPATIAL_DEPTH, p.spatialDepth)
            .putBoolean(KEY_MOTION, p.motionEnabled)
            .putFloat(KEY_MOTION_SCALE, p.motionScale)
            .putFloat(KEY_MOTION_SPEED, p.motionSpeed)
            .putFloat(KEY_PAGE_MOTION, p.pageMotion)
            .putFloat(KEY_CARD_MOTION, p.cardMotion)
            .putBoolean(KEY_HAPTICS, p.hapticsEnabled)
            .putFloat(KEY_HAPTIC_INTENSITY, p.hapticIntensity)
            .putBoolean(KEY_HAPTIC_NAV, p.hapticNavigation)
            .putBoolean(KEY_HAPTIC_SELECTION, p.hapticSelection)
            .putBoolean(KEY_HAPTIC_OUTCOME, p.hapticOutcome)
            .putBoolean(KEY_SOUNDS, p.soundsEnabled)
            .putFloat(KEY_SOUND_INTENSITY, p.soundIntensity)
            .putBoolean(KEY_SOUND_NAV, p.soundNavigation)
            .putBoolean(KEY_SOUND_SELECTION, p.soundSelection)
            .putBoolean(KEY_SOUND_OUTCOME, p.soundOutcome)
            .putBoolean(KEY_SOUND_MESSAGES, p.soundMessages)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enumValue(raw: String?, fallback: T): T =
        runCatching { enumValueOf<T>(raw.orEmpty()) }.getOrDefault(fallback)

    private companion object {
        const val PREFS = "liyan_experience"
        const val KEY_PRESET = "preset"
        const val KEY_VISUALS = "visuals_enabled"
        const val KEY_MATERIAL = "material"
        const val KEY_VISUAL_INTENSITY = "visual_intensity"
        const val KEY_MATERIAL_STRENGTH = "material_strength"
        const val KEY_SPATIAL_DEPTH = "spatial_depth"
        const val KEY_MOTION = "motion_enabled"
        const val KEY_MOTION_SCALE = "motion_scale"
        const val KEY_MOTION_SPEED = "motion_speed"
        const val KEY_PAGE_MOTION = "page_motion"
        const val KEY_CARD_MOTION = "card_motion"
        const val KEY_HAPTICS = "haptics_enabled"
        const val KEY_HAPTIC_INTENSITY = "haptic_intensity"
        const val KEY_HAPTIC_NAV = "haptic_navigation"
        const val KEY_HAPTIC_SELECTION = "haptic_selection"
        const val KEY_HAPTIC_OUTCOME = "haptic_outcome"
        const val KEY_SOUNDS = "sounds_enabled"
        const val KEY_SOUND_INTENSITY = "sound_intensity"
        const val KEY_SOUND_NAV = "sound_navigation"
        const val KEY_SOUND_SELECTION = "sound_selection"
        const val KEY_SOUND_OUTCOME = "sound_outcome"
        const val KEY_SOUND_MESSAGES = "sound_messages"
    }
}
