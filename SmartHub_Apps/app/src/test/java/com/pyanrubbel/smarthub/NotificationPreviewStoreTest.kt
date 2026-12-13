package com.pyanrubbel.smarthub

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationPreviewStoreTest {
    @After
    fun clearStore() {
        NotificationPreviewStore.clear()
    }

    @Test
    fun removingOldNotificationDoesNotClearNewerPreview() {
        val old = NotificationPreview("Spotify", "Lagu", "", notificationKey = "old")
        val latest = NotificationPreview("WhatsApp", "Pesan", "", notificationKey = "new")
        NotificationPreviewStore.publish(old)
        NotificationPreviewStore.publish(latest)

        NotificationPreviewStore.remove("old")

        assertEquals(latest, NotificationPreviewStore.latest.value)
        assertNull(NotificationPreviewStore.latestSpotify.value)
    }

    @Test
    fun removingCurrentSpotifyClearsBothPreviews() {
        val spotify = NotificationPreview("Spotify", "Lagu", "", notificationKey = "spotify")
        NotificationPreviewStore.publish(spotify)

        NotificationPreviewStore.remove("spotify")

        assertNull(NotificationPreviewStore.latest.value)
        assertNull(NotificationPreviewStore.latestSpotify.value)
    }

    @Test
    fun clearingListenerStateRemovesAllPreviews() {
        NotificationPreviewStore.publish(
            NotificationPreview("Spotify", "Lagu", "", notificationKey = "spotify")
        )
        NotificationPreviewStore.publish(
            NotificationPreview("WhatsApp", "Pesan", "", notificationKey = "message")
        )

        NotificationPreviewStore.clear()

        assertNull(NotificationPreviewStore.latest.value)
        assertNull(NotificationPreviewStore.latestSpotify.value)
    }
}
