package com.pyanrubbel.smarthub

import org.junit.Assert.assertEquals
import org.junit.Test

class BleReconnectBackoffTest {
    @Test
    fun repeatedFailuresBackOffAndSuccessfulConnectionResetsDelay() {
        val backoff = BleReconnectBackoff()

        assertEquals(listOf(2_000L, 4_000L, 8_000L, 16_000L, 30_000L, 30_000L),
            List(6) { backoff.nextDelayMillis() })
        backoff.reset()
        assertEquals(2_000L, backoff.nextDelayMillis())
    }
}
