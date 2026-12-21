package com.myai.afterimage.system

import com.myai.afterimage.data.experience.ExperienceProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensoryPolicyTest {
    private val enabled = ExperienceProfile(
        soundsEnabled = true,
        soundMessages = true,
        soundOutcome = true,
        soundNavigation = true,
        soundSelection = true,
        soundIntensity = 0.5f
    )

    @Test
    fun `ordinary interactions never enter sound playback`() {
        listOf(
            SensoryEvent.TAP,
            SensoryEvent.TOGGLE,
            SensoryEvent.NAVIGATE,
            SensoryEvent.SELECTION,
            SensoryEvent.CONFIRM,
            SensoryEvent.DISMISS,
            SensoryEvent.SNAP,
            SensoryEvent.REVEAL,
            SensoryEvent.MESSAGE_SENT,
            SensoryEvent.TASK_STARTED
        ).forEach { event ->
            assertFalse("$event must stay silent", SensoryPolicy.allowsSound(enabled, event))
        }
    }

    @Test
    fun `message and outcome sounds respect independent switches`() {
        assertTrue(SensoryPolicy.allowsSound(enabled, SensoryEvent.MESSAGE_COMPLETE))
        assertTrue(SensoryPolicy.allowsSound(enabled, SensoryEvent.TASK_COMPLETED))
        assertTrue(SensoryPolicy.allowsSound(enabled, SensoryEvent.ERROR))

        val messagesOff = enabled.copy(soundMessages = false)
        val outcomeOff = enabled.copy(soundOutcome = false)
        assertFalse(SensoryPolicy.allowsSound(messagesOff, SensoryEvent.MESSAGE_COMPLETE))
        assertFalse(SensoryPolicy.allowsSound(outcomeOff, SensoryEvent.TASK_COMPLETED))
    }

    @Test
    fun `master switch and zero intensity silence every event`() {
        val masterOff = enabled.copy(soundsEnabled = false)
        val zero = enabled.copy(soundIntensity = 0f)
        listOf(SensoryEvent.MESSAGE_COMPLETE, SensoryEvent.TASK_COMPLETED, SensoryEvent.ERROR).forEach {
            assertFalse(SensoryPolicy.allowsSound(masterOff, it))
            assertFalse(SensoryPolicy.allowsSound(zero, it))
        }
    }

    @Test
    fun `rapid completion events are cooled down without suppressing outcomes`() {
        val cooldown = SensoryCooldown()
        assertTrue(cooldown.allows(SensoryEvent.MESSAGE_COMPLETE, 1_000L))
        assertFalse(cooldown.allows(SensoryEvent.MESSAGE_COMPLETE, 1_699L))
        assertTrue(cooldown.allows(SensoryEvent.MESSAGE_COMPLETE, 1_700L))
        assertTrue(cooldown.allows(SensoryEvent.TASK_COMPLETED, 1_700L))
        assertFalse(cooldown.allows(SensoryEvent.TASK_COMPLETED, 2_149L))
        assertTrue(cooldown.allows(SensoryEvent.TASK_COMPLETED, 2_150L))
    }

    @Test
    fun `generic taps stay silent while semantic haptics remain available`() {
        assertFalse(SensoryPolicy.allowsHaptic(enabled, SensoryEvent.TAP))
        assertTrue(SensoryPolicy.allowsHaptic(enabled, SensoryEvent.NAVIGATE))
        assertTrue(SensoryPolicy.allowsHaptic(enabled, SensoryEvent.MESSAGE_COMPLETE))
    }
}
