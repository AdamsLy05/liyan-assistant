package com.myai.afterimage.data.experience

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ExperienceStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun reset() {
        context.getSharedPreferences("liyan_experience", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `immersive preset changes every experience axis`() {
        val profile = ExperienceProfile().withPreset(ExperiencePreset.IMMERSIVE)
        assertEquals(ExperiencePreset.IMMERSIVE, profile.preset)
        assertTrue(profile.visualIntensity > 0.9f)
        assertTrue(profile.spatialDepth > 0.8f)
        assertTrue(profile.motionScale > 1f)
        assertTrue(profile.hapticIntensity > 0.7f)
    }

    @Test
    fun `settings persist across store instances`() {
        val first = ExperienceStore(context)
        first.setPreset(ExperiencePreset.IMMERSIVE)
        first.setMaterial(VisualMaterial.AURORA_VEIL)
        first.setSpatialDepth(0.83f)
        first.setSoundsEnabled(true)
        first.setSoundIntensity(0.74f)
        first.setSoundMessages(true)

        val second = ExperienceStore(context)
        val restored = second.profile.value
        assertEquals(ExperiencePreset.IMMERSIVE, restored.preset)
        assertEquals(VisualMaterial.AURORA_VEIL, restored.material)
        assertEquals(0.83f, restored.spatialDepth, 0.0001f)
        assertTrue(restored.soundsEnabled)
        assertTrue(restored.soundMessages)
        assertEquals(0.74f, restored.soundIntensity, 0.0001f)
    }

    @Test
    fun `values are clamped to safe ranges`() {
        val store = ExperienceStore(context)
        val profile = store.update {
            it.copy(
                visualIntensity = 9f,
                motionScale = -3f,
                hapticIntensity = 5f,
                soundIntensity = -1f
            )
        }
        assertEquals(1f, profile.visualIntensity, 0.0001f)
        assertEquals(0.35f, profile.motionScale, 0.0001f)
        assertEquals(1f, profile.hapticIntensity, 0.0001f)
        assertEquals(0f, profile.soundIntensity, 0.0001f)
    }

    @Test
    fun `motion disabled folds into reduce motion`() {
        val profile = ExperienceProfile(motionEnabled = false)
        assertFalse(profile.motionEnabled)
    }

    @Test
    fun `sounds default to muted including ordinary navigation and selection`() {
        val profile = ExperienceProfile()
        assertFalse(profile.soundsEnabled)
        assertFalse(profile.soundMessages)
        assertFalse(profile.soundOutcome)
        assertFalse(profile.soundNavigation)
        assertFalse(profile.soundSelection)
    }
}
