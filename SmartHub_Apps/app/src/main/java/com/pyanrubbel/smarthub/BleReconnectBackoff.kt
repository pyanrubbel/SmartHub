package com.pyanrubbel.smarthub

internal class BleReconnectBackoff {
    private var nextIndex = 0

    fun nextDelayMillis(): Long {
        val delay = DELAYS_MILLIS[nextIndex]
        if (nextIndex < DELAYS_MILLIS.lastIndex) nextIndex++
        return delay
    }

    fun reset() {
        nextIndex = 0
    }

    private companion object {
        val DELAYS_MILLIS = longArrayOf(2_000, 4_000, 8_000, 16_000, 30_000)
    }
}
