package com.example.mydesktop

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import java.util.concurrent.CopyOnWriteArrayList

/** Следит за активным плеером. Для этого нужен доступ к уведомлениям. */
class MediaMonitor(private val ctx: Context) {
    val listeners = CopyOnWriteArrayList<() -> Unit>()
    var controller: MediaController? = null
        private set

    private val msm = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val comp = ComponentName(ctx, NotifService::class.java)
    private var started = false

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        pick(list)
    }

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = fire()
        override fun onMetadataChanged(metadata: MediaMetadata?) = fire()
        override fun onSessionDestroyed() {
            pick(null)
        }
    }

    private fun fire() {
        for (l in listeners) l()
    }

    fun start() {
        if (started) return
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, comp)
            started = true
            pick(msm.getActiveSessions(comp))
        } catch (e: SecurityException) {
            controller = null
        } catch (e: Exception) {
            controller = null
        }
    }

    fun stop() {
        if (!started) return
        started = false
        try { msm.removeOnActiveSessionsChangedListener(sessionsListener) } catch (e: Exception) { }
        try { controller?.unregisterCallback(callback) } catch (e: Exception) { }
        controller = null
    }

    private fun pick(list: List<MediaController>?) {
        try { controller?.unregisterCallback(callback) } catch (e: Exception) { }
        val best = list?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list?.firstOrNull()
        controller = best
        try { best?.registerCallback(callback) } catch (e: Exception) { }
        fire()
    }

    // Удобные геттеры
    val title: String
        get() = controller?.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
    val artist: String
        get() = controller?.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
    val playing: Boolean
        get() = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
    val art: android.graphics.Bitmap?
        get() {
            val m = controller?.metadata ?: return null
            return m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: m.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        }
}
