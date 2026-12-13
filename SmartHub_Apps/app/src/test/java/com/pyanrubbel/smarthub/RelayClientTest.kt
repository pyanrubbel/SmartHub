package com.pyanrubbel.smarthub

import org.junit.Assert.*
import org.junit.Test

class RelayClientTest {
    private val token = "a".repeat(32)

    @Test
    fun requiresHttpsOriginAndUrlSafeToken() {
        assertTrue(validRelayCredentials(RelayCredentials("https://example.workers.dev", token)))
        assertFalse(validRelayCredentials(RelayCredentials("http://example.workers.dev", token)))
        assertFalse(validRelayCredentials(RelayCredentials("https://example.workers.dev/v1/app", token)))
        assertFalse(validRelayCredentials(RelayCredentials("https://user@example.workers.dev", token)))
        assertFalse(validRelayCredentials(RelayCredentials("https://example.workers.dev", "short")))
        assertFalse(validRelayCredentials(RelayCredentials("https://example.workers.dev", "a".repeat(31) + "\n")))
    }

    @Test
    fun distinguishesStoredPhoneLocationFromDevicePresence() {
        val hello = """{"type":"hello","deviceOnline":false,"state":{
            "receivedAt":1700000000000,"phoneLocation":{
            "latitude":-6.2,"longitude":106.8,"accuracy_m":12,
            "time_ms":1699999999000,"source":"gps"}}}"""
        val state = parseRelayMessage(hello, RelayState(connected = true))
        assertFalse(state.deviceOnline)
        assertEquals(-6.2, state.lastPhoneLocation!!.latitude, 0.0001)
        assertEquals(1699999999000L, state.lastPhoneLocation!!.timestampMillis)
        assertEquals(1700000000000L, state.receivedAt)
        assertTrue(parseRelayMessage("""{"type":"presence","deviceOnline":true}""", state).deviceOnline)
        assertNull(parseRelayMessage("""{"type":"hello","deviceOnline":false,"state":null}""", state).lastPhoneLocation)
        assertNull(parseRelayMessage("""{"type":"telemetry","phoneLocation":{"latitude":999}}""", state).lastPhoneLocation)
    }
}
