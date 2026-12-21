/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.system

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import com.myai.afterimage.AppGraph
import com.myai.afterimage.data.experience.ExperienceProfile

enum class SensoryEvent {
    TAP,
    TOGGLE,
    NAVIGATE,
    SELECTION,
    CONFIRM,
    DISMISS,
    SNAP,
    REVEAL,
    MESSAGE_SENT,
    MESSAGE_COMPLETE,
    TASK_STARTED,
    TASK_COMPLETED,
    ERROR
}

/**
 * Global semantic feedback service. Pages describe intent; this object applies
 * the user's global intensity, category toggles, system mute state and device
 * capabilities. No page directly talks to Vibrator or SoundPool.
 */
object SensoryOrchestrator {
    private const val MAX_STREAMS = 4
    private val main = Handler(Looper.getMainLooper())
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    @Volatile private var soundPool: SoundPool? = null
    @Volatile private var focusRequest: AudioFocusRequest? = null
    private val soundIds = mutableMapOf<SensoryEvent, Int>()

    fun preload(context: Context) {
        ensureAudio(context.applicationContext)
    }

    fun emit(context: Context, event: SensoryEvent) {
        val profile = runCatching { AppGraph.experience.profile.value }.getOrNull() ?: return
        if (SensoryPolicy.allowsHaptic(profile, event)) haptic(context.applicationContext, event, profile)
        if (SensoryPolicy.allowsSound(profile, event)) audio(context.applicationContext, event, profile)
    }

    @Suppress("DEPRECATION")
    private fun haptic(context: Context, event: SensoryEvent, profile: ExperienceProfile) {
        val systemTouchFeedback = runCatching {
            Settings.System.getInt(
                context.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            )
        }.getOrDefault(1)
        if (systemTouchFeedback == 0) return
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        runCatching { vibrator.vibrate(buildEffect(event, profile.hapticIntensity)) }
    }

    private fun buildEffect(event: SensoryEvent, intensity: Float): VibrationEffect {
        val scale = intensity.coerceIn(0.12f, 1f)
        if (Build.VERSION.SDK_INT >= 31) {
            val composition = VibrationEffect.startComposition()
            when (event) {
                SensoryEvent.TAP ->
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale * 0.64f, 0)
                SensoryEvent.TOGGLE ->
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale * 0.72f, 0)
                SensoryEvent.NAVIGATE -> {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale * 0.52f, 0)
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale * 0.40f, 42)
                }
                SensoryEvent.SELECTION ->
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale * 0.58f, 0)
                SensoryEvent.CONFIRM ->
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale * 0.82f, 0)
                SensoryEvent.DISMISS ->
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale * 0.48f, 0)
                SensoryEvent.SNAP -> {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale * 0.62f, 0)
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale * 0.45f, 36)
                }
                SensoryEvent.REVEAL ->
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scale * 0.42f, 0)
                SensoryEvent.MESSAGE_SENT ->
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale * 0.72f, 0)
                SensoryEvent.MESSAGE_COMPLETE, SensoryEvent.TASK_COMPLETED -> {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scale * 0.78f, 0)
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, scale * 0.56f, 58)
                }
                SensoryEvent.TASK_STARTED ->
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scale * 0.62f, 0)
                SensoryEvent.ERROR -> {
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, scale * 0.92f, 0)
                    composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, scale * 0.72f, 72)
                }
            }
            return composition.compose()
        }
        val amplitude = (32 + intensity * 190).toInt().coerceIn(20, 255)
        return when (event) {
            SensoryEvent.NAVIGATE -> VibrationEffect.createWaveform(
                longArrayOf(0, 10, 35, 12),
                intArrayOf(0, amplitude / 2, 0, amplitude / 3),
                -1
            )
            SensoryEvent.MESSAGE_COMPLETE, SensoryEvent.TASK_COMPLETED ->
                VibrationEffect.createWaveform(
                    longArrayOf(0, 16, 34, 22),
                    intArrayOf(0, amplitude, 0, (amplitude * 0.72f).toInt()),
                    -1
                )
            SensoryEvent.ERROR -> VibrationEffect.createWaveform(
                longArrayOf(0, 36, 30, 48),
                intArrayOf(0, amplitude, 0, amplitude),
                -1
            )
            else -> VibrationEffect.createOneShot(12L + (intensity * 18).toLong(), amplitude)
        }
    }

    private fun audio(context: Context, event: SensoryEvent, profile: ExperienceProfile) {
        val manager = context.getSystemService(AudioManager::class.java) ?: return
        if (manager.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val pool = ensureAudio(context) ?: return
        val soundId = synchronized(soundIds) { soundIds[event] } ?: return
        if (!soundCooldownAllows(event)) return
        val requestedFocus = requestFocus(manager)
        val volume = (profile.soundIntensity * 0.72f).coerceIn(0.04f, 0.72f)
        runCatching { pool.play(soundId, volume, volume, 1, 0, 1f) }
        if (requestedFocus) main.postDelayed({ abandonFocus(manager) }, 420)
    }

    private fun ensureAudio(context: Context): SoundPool? {
        soundPool?.let { return it }
        synchronized(this) {
            soundPool?.let { return it }
            val pool = SoundPool.Builder()
                .setMaxStreams(MAX_STREAMS)
                .setAudioAttributes(attrs)
                .build()
            val assets = mapOf(
                SensoryEvent.MESSAGE_COMPLETE to "experience/audio/ai_complete.wav",
                SensoryEvent.TASK_COMPLETED to "experience/audio/success.wav",
                SensoryEvent.ERROR to "experience/audio/error.wav"
            )
            synchronized(soundIds) {
                assets.forEach { (event, path) ->
                    runCatching {
                        context.assets.openFd(path).use { pool.load(it, 1) }
                    }.getOrNull()?.let { soundIds[event] = it }
                }
            }
            soundPool = pool
            return pool
        }
    }

    private fun requestFocus(manager: AudioManager): Boolean = runCatching {
        val request = focusRequest ?: AudioFocusRequest.Builder(
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        )
            .setAudioAttributes(attrs)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener { }
            .build().also { focusRequest = it }
        manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }.getOrDefault(false)

    private fun abandonFocus(manager: AudioManager) {
        runCatching {
            focusRequest?.let(manager::abandonAudioFocusRequest)
        }
    }

    private val soundCooldown = SensoryCooldown()

    private fun soundCooldownAllows(event: SensoryEvent): Boolean {
        return soundCooldown.allows(event, SystemClock.elapsedRealtime())
    }
}
