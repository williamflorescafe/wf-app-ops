package com.example.wfappops.notifications

import android.app.NotificationManager
import android.media.AudioManager
import android.os.Bundle
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import com.example.wfappops.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test

class ReadyProductSoundTest {
    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun playsThroughMediaAndRestoresOriginalVolume() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val audio = checkNotNull(context.getSystemService(AudioManager::class.java))
        val notifications = checkNotNull(context.getSystemService(NotificationManager::class.java))
        val dnd = notifications.currentInterruptionFilter
        assumeTrue(dnd == NotificationManager.INTERRUPTION_FILTER_ALL ||
            dnd == NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
        val ringer = audio.ringerMode
        val originalVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val testVolume = (audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 3).coerceAtLeast(1)
        instrumentation.uiAutomation.adoptShellPermissionIdentity(android.Manifest.permission.MODIFY_AUDIO_SETTINGS)
        try {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, testVolume, 0)
            assertNull(ReadyProductSound.play(context))
            SystemClock.sleep(1_000)
            assertEquals(ringer, audio.ringerMode)
            assertEquals(dnd, notifications.currentInterruptionFilter)
            instrumentation.sendStatus(0, Bundle().apply {
                putString("stream", "Audio OPS iniciado: ringer=$ringer, multimedia=$testVolume\n")
            })
        } finally {
            try {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, originalVolume, 0)
            } finally {
                instrumentation.uiAutomation.dropShellPermissionIdentity()
            }
        }
        assertEquals(originalVolume, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun playsOrExplainsAudioRestrictionWithoutChangingPhoneSettings() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val audio = checkNotNull(context.getSystemService(AudioManager::class.java))
        val notifications = checkNotNull(context.getSystemService(NotificationManager::class.java))
        val ringer = audio.ringerMode
        val volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        val dnd = notifications.currentInterruptionFilter
        val expected = when {
            dnd !in listOf(NotificationManager.INTERRUPTION_FILTER_ALL,
                NotificationManager.INTERRUPTION_FILTER_UNKNOWN) -> R.string.notification_require_dnd
            volume == 0 -> R.string.notification_require_media_volume
            else -> null
        }
        val result = ReadyProductSound.play(context)
        instrumentation.sendStatus(0, Bundle().apply {
            putString("stream", "Audio OPS: ringer=$ringer, multimedia=$volume, dnd=$dnd, result=$result\n")
        })
        try {
            assertEquals(expected, result)
            assertEquals(ringer, audio.ringerMode)
            assertEquals(volume, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
            assertEquals(dnd, notifications.currentInterruptionFilter)
        } finally {
            SystemClock.sleep(1_000)
        }
    }
}
