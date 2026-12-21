/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.data.experience

enum class ExperiencePreset(val label: String) {
    RESTRAINED("克制"),
    BALANCED("标准"),
    IMMERSIVE("沉浸")
}

enum class VisualMaterial(
    val id: String,
    val label: String,
    val asset: String
) {
    AUTO("auto", "跟随主题", ""),
    PAPER_LIGHT("paper_light", "浮光纸", "experience/textures/paper_light.webp"),
    DUSK_GLASS("dusk_glass", "暮色玻璃", "experience/textures/dusk_glass.webp"),
    INK_DEPTH("ink_depth", "砚海深空", "experience/textures/ink_depth.webp"),
    CRYSTAL_CYAN("crystal_cyan", "折光晶蓝", "experience/textures/crystal_cyan.webp"),
    AURORA_VEIL("aurora_veil", "极光薄纱", "experience/textures/aurora_veil.webp"),
    EMBER_SIGNAL("ember_signal", "余烬信号", "experience/textures/ember_signal.webp"),
    JADE_MIST("jade_mist", "青玉雾", "experience/textures/jade_mist.webp"),
    SILVER_TIDE("silver_tide", "银潮", "experience/textures/silver_tide.webp"),
    ROSE_QUARTZ("rose_quartz", "玫瑰石英", "experience/textures/rose_quartz.webp"),
    SOLAR_BRASS("solar_brass", "日轮黄铜", "experience/textures/solar_brass.webp");

    companion object {
        fun fromId(id: String): VisualMaterial =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

/**
 * One persisted experience profile consumed by every page, transition, surface,
 * haptic and sound event.
 */
data class ExperienceProfile(
    val preset: ExperiencePreset = ExperiencePreset.BALANCED,
    val visualsEnabled: Boolean = true,
    val material: VisualMaterial = VisualMaterial.AUTO,
    val visualIntensity: Float = 0.72f,
    val materialStrength: Float = 0.68f,
    val spatialDepth: Float = 0.60f,
    val motionEnabled: Boolean = true,
    val motionScale: Float = 0.92f,
    val motionSpeed: Float = 1f,
    val pageMotion: Float = 0.82f,
    val cardMotion: Float = 0.72f,
    val hapticsEnabled: Boolean = true,
    val hapticIntensity: Float = 0.58f,
    val hapticNavigation: Boolean = true,
    val hapticSelection: Boolean = true,
    val hapticOutcome: Boolean = true,
    val soundsEnabled: Boolean = false,
    val soundIntensity: Float = 0.38f,
    val soundNavigation: Boolean = false,
    val soundSelection: Boolean = false,
    val soundOutcome: Boolean = false,
    val soundMessages: Boolean = false
) {
    fun normalized(): ExperienceProfile = copy(
        visualIntensity = visualIntensity.coerceIn(0f, 1f),
        materialStrength = materialStrength.coerceIn(0f, 1f),
        spatialDepth = spatialDepth.coerceIn(0f, 1f),
        motionScale = motionScale.coerceIn(0.35f, 1.35f),
        motionSpeed = motionSpeed.coerceIn(0.65f, 1.45f),
        pageMotion = pageMotion.coerceIn(0f, 1f),
        cardMotion = cardMotion.coerceIn(0f, 1f),
        hapticIntensity = hapticIntensity.coerceIn(0f, 1f),
        soundIntensity = soundIntensity.coerceIn(0f, 1f)
    )

    fun withPreset(preset: ExperiencePreset): ExperienceProfile = when (preset) {
        ExperiencePreset.RESTRAINED -> copy(
            preset = preset,
            visualsEnabled = true,
            visualIntensity = 0.34f,
            materialStrength = 0.30f,
            spatialDepth = 0.25f,
            motionEnabled = true,
            motionScale = 0.68f,
            motionSpeed = 1.10f,
            pageMotion = 0.52f,
            cardMotion = 0.55f,
            hapticIntensity = 0.34f,
            soundIntensity = 0.25f
        )

        ExperiencePreset.BALANCED -> copy(
            preset = preset,
            visualsEnabled = true,
            visualIntensity = 0.72f,
            materialStrength = 0.68f,
            spatialDepth = 0.60f,
            motionEnabled = true,
            motionScale = 0.92f,
            motionSpeed = 1f,
            pageMotion = 0.82f,
            cardMotion = 0.72f,
            hapticIntensity = 0.58f,
            soundIntensity = 0.38f
        )

        ExperiencePreset.IMMERSIVE -> copy(
            preset = preset,
            visualsEnabled = true,
            visualIntensity = 1f,
            materialStrength = 0.94f,
            spatialDepth = 0.92f,
            motionEnabled = true,
            motionScale = 1.18f,
            motionSpeed = 0.91f,
            pageMotion = 1f,
            cardMotion = 1f,
            hapticIntensity = 0.84f,
            soundIntensity = 0.64f
        )
    }
}

val DefaultExperience = ExperienceProfile()
