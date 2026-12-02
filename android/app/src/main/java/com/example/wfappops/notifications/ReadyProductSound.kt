package com.example.wfappops.notifications

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.io.IOException
import com.example.wfappops.R

/** Aviso breve por multimedia; comparte el reproductor para evitar sonidos superpuestos. */
internal object ReadyProductSound {
    private var playing: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    /** Devuelve el mensaje del impedimento detectado; iniciar audio no confirma que se haya oído. */
    @Synchronized
    fun play(context: Context, useMedia: Boolean = true): Int? {
        val notifications = checkNotNull(context.getSystemService(NotificationManager::class.java))
        if (notifications.currentInterruptionFilter !in listOf(
                NotificationManager.INTERRUPTION_FILTER_ALL, NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            )) return R.string.notification_require_dnd
        val audio = checkNotNull(context.getSystemService(AudioManager::class.java))
        val stream = if (useMedia) AudioManager.STREAM_MUSIC else AudioManager.STREAM_NOTIFICATION
        if (audio.getStreamVolume(stream) == 0) return if (useMedia)
            R.string.notification_require_media_volume else R.string.notification_require_volume
        if (playing != null) return null
        val sound = ReadyProductNotifier(context).selectedSound()
            ?: return R.string.notification_sound_missing
        val player = MediaPlayer()
        playing = player
        try {
            player.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(if (useMedia) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build())
            player.setDataSource(context, sound)
            player.setOnCompletionListener { finish(it) }
            player.setOnErrorListener { failed, _, _ -> finish(failed); true }
            player.prepare()
            player.start()
        } catch (_: IOException) {
            finish(player)
            return R.string.notification_sound_failed
        } catch (_: RuntimeException) {
            finish(player)
            return R.string.notification_sound_failed
        }
        // Impide que un archivo largo o un reproductor bloqueado mantengan el aviso indefinidamente.
        handler.postDelayed({ finish(player) }, 30_000)
        return null
    }

    @Synchronized
    private fun finish(player: MediaPlayer) {
        if (playing !== player) return
        playing = null
        player.release()
    }
}
