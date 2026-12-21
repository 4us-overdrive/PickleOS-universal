package nl.krokant.pickleos

import android.app.Notification
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Leest (met jouw toestemming) je meldingen en wat er speelt.
 * Nodig voor het meldingen-rondje en de Pickle Player.
 */
class PickleListener : NotificationListenerService() {

    private var sessions: MediaSessionManager? = null
    private var current: MediaController? = null

    private val sessionsChanged = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list) }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() {
            current = null
            pick(activeSessions())
        }
    }

    private fun component() = ComponentName(this, PickleListener::class.java)

    private fun activeSessions(): List<MediaController>? =
        try { sessions?.getActiveSessions(component()) } catch (e: SecurityException) { null }

    override fun onListenerConnected() {
        updateCount()
        sessions = getSystemService(MediaSessionManager::class.java)
        try {
            sessions?.addOnActiveSessionsChangedListener(sessionsChanged, component())
        } catch (e: SecurityException) { /* geen toegang */ }
        pick(activeSessions())
    }

    override fun onListenerDisconnected() {
        sessions?.removeOnActiveSessionsChangedListener(sessionsChanged)
        current?.unregisterCallback(callback)
        current = null
        PickleState.media.value = null
        PickleState.controller = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = updateCount()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = updateCount()

    private fun updateCount() {
        val list = try { activeNotifications } catch (e: Exception) { null } ?: return
        val real = list.filter {
            it.isClearable &&
                !it.isOngoing &&
                it.packageName != packageName &&
                (it.notification.flags and Notification.FLAG_GROUP_SUMMARY) == 0
        }
        PickleState.notificationCount.value = real.size
        // De nieuwste melding: van welke app komt hij?
        val newest = real.maxByOrNull { it.postTime }
        PickleState.lastNotificationApp.value = newest?.let { appLabel(it.packageName) } ?: ""
    }

    private fun appLabel(pkg: String): String = try {
        PicklePrefs.customLabel(this, pkg)
            ?: packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    } catch (e: Exception) { pkg }

    /** Kies de sessie die speelt, anders de eerste. */
    private fun pick(list: List<MediaController>?) {
        val next = list?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list?.firstOrNull()
        if (next?.sessionToken != current?.sessionToken) {
            current?.unregisterCallback(callback)
            current = next
            next?.registerCallback(callback)
        }
        publish()
    }

    private fun publish() {
        val c = current
        val st = c?.playbackState
        val state = st?.state
        val active = state == PlaybackState.STATE_PLAYING ||
            state == PlaybackState.STATE_PAUSED ||
            state == PlaybackState.STATE_BUFFERING
        if (c == null || st == null || !active) {
            PickleState.media.value = null
            PickleState.controller = null
            PickleState.playerDismissed.value = false // muziek gestopt: volgende keer mag de player weer
            return
        }
        val md = c.metadata
        PickleState.controller = c
        PickleState.media.value = MediaInfo(
            title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "",
            artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART),
            playing = state == PlaybackState.STATE_PLAYING,
            position = st.position,
            positionTime = st.lastPositionUpdateTime,
            speed = st.playbackSpeed,
            duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L,
            pkg = c.packageName
        )
    }
}
