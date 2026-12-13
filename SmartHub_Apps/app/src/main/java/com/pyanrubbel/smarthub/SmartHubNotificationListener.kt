package com.pyanrubbel.smarthub

import android.app.Notification
import android.app.PendingIntent
import android.graphics.Bitmap
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class NotificationPreview(
    val source: String,
    val title: String,
    val body: String,
    val mediaActions: List<SpotifyMediaAction> = emptyList(),
    val notificationKey: String,
    val albumArt: Bitmap? = null
)

internal data class SpotifyMediaAction(
    val label: String,
    val pendingIntent: PendingIntent
)

internal object NotificationPreviewStore {
    private val _latest = MutableStateFlow<NotificationPreview?>(null)
    val latest = _latest.asStateFlow()
    private val _latestSpotify = MutableStateFlow<NotificationPreview?>(null)
    val latestSpotify = _latestSpotify.asStateFlow()

    fun publish(preview: NotificationPreview) {
        _latest.value = preview
        if (preview.source == "Spotify") _latestSpotify.value = preview
    }

    fun remove(notificationKey: String) {
        if (_latest.value?.notificationKey == notificationKey) _latest.value = null
        if (_latestSpotify.value?.notificationKey == notificationKey) {
            _latestSpotify.value = null
        }
    }

    fun clear() {
        _latest.value = null
        _latestSpotify.value = null
    }
}

class SmartHubNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        activeNotifications?.forEach(::onNotificationPosted)
    }

    override fun onListenerDisconnected() {
        NotificationPreviewStore.clear()
        super.onListenerDisconnected()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        NotificationPreviewStore.remove(sbn.key)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val isWhatsApp = sbn.packageName == "com.whatsapp" ||
            sbn.packageName == "com.whatsapp.w4b"
        val isCall = sbn.notification.category == Notification.CATEGORY_CALL
        val source = when {
            isCall && isWhatsApp -> "Panggilan WhatsApp"
            isCall -> "Panggilan telepon"
            isWhatsApp -> "WhatsApp"
            sbn.packageName == "com.spotify.music" -> "Spotify"
            else -> return
        }

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()
            ?.trim()
            .orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: ""
        val mediaActions = if (source == "Spotify") {
            sbn.notification.actions.orEmpty().mapNotNull { action ->
                val label = action.title?.toString()?.trim().orEmpty()
                if (isPlaybackAction(label) && action.actionIntent != null) {
                    SpotifyMediaAction(label, action.actionIntent)
                } else {
                    null
                }
            }
        } else {
            emptyList()
        }

        if (title.isBlank() && body.isBlank() && mediaActions.isEmpty()) return
        NotificationPreviewStore.publish(
            NotificationPreview(
                source = source,
                title = title.ifBlank { source },
                body = body.trim(),
                mediaActions = mediaActions,
                notificationKey = sbn.key,
                albumArt = if (source == "Spotify") spotifyArtwork(sbn.notification) else null
            )
        )
    }

    private fun spotifyArtwork(notification: Notification): Bitmap? {
        val extras = notification.extras
        val largeIcon = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_LARGE_ICON, Bitmap::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable(Notification.EXTRA_LARGE_ICON) as? Bitmap
        }
        if (largeIcon != null) return largeIcon
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            extras.getParcelable(Notification.EXTRA_PICTURE, Bitmap::class.java)
        } else {
            @Suppress("DEPRECATION")
            extras.getParcelable(Notification.EXTRA_PICTURE) as? Bitmap
        }
    }

    private fun isPlaybackAction(label: String): Boolean {
        val normalized = label.lowercase()
        return listOf(
            "play", "pause", "resume", "next", "skip", "previous", "prev",
            "putar", "jeda", "berikut", "selanjutnya", "sebelumnya"
        ).any(normalized::contains)
    }
}
