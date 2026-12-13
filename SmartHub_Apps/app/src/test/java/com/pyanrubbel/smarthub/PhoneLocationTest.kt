package com.pyanrubbel.smarthub

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLocationTest {
    @Test
    fun rejectsOldMissingAndFutureLocationTimes() {
        val now = 5_000_000L
        assertTrue(isFreshPhoneLocation(now, now))
        assertTrue(isFreshPhoneLocation(now - PHONE_LOCATION_FRESHNESS_MS, now))
        assertFalse(isFreshPhoneLocation(now - PHONE_LOCATION_FRESHNESS_MS - 1, now))
        assertFalse(isFreshPhoneLocation(now + 1, now))
        assertFalse(isFreshPhoneLocation(0, now))
        val weatherAge = 60 * 60_000L
        assertTrue(isFreshPhoneLocation(now - weatherAge, now, weatherAge))
        assertFalse(isFreshPhoneLocation(now - weatherAge - 1, now, weatherAge))
        assertFalse(isFreshPhoneLocation(now + 1, now, weatherAge))
    }

    @Test
    fun encodesValidPhoneLocationForTheBleAndLanProtocol() {
        val fix = PhoneLocationFix(
            latitude = -6.2,
            longitude = 106.8,
            accuracyMeters = 12.5f,
            timestampMillis = 1_800_000_000_000,
            source = "gps"
        )

        val payload = requireNotNull(buildPhoneLocationPayload(fix))
        val json = JSONObject(String(payload, Charsets.UTF_8))

        assertEquals(-6.2, json.getDouble("lat"), 0.00001)
        assertEquals(106.8, json.getDouble("lon"), 0.00001)
        assertEquals(12.5, json.getDouble("accuracy_m"), 0.01)
        assertEquals(fix.timestampMillis, json.getLong("time_ms"))
        assertEquals("gps", json.getString("source"))
    }

    @Test
    fun rejectsOutOfRangeCoordinatesAndUnsupportedLocationSources() {
        val valid = PhoneLocationFix(0.0, 0.0, 1f, 1, "gps")

        assertNull(buildPhoneLocationPayload(valid.copy(latitude = 91.0)))
        assertNull(buildPhoneLocationPayload(valid.copy(longitude = 181.0)))
        assertNull(buildPhoneLocationPayload(valid.copy(source = "vehicle-gps")))
    }

    @Test
    fun locationHistoryDropsEntriesOlderThanThirtyDays() {
        val now = 1_800_000_000_000L
        val expired = PhoneLocationFix(
            latitude = -6.2,
            longitude = 106.8,
            accuracyMeters = 10f,
            timestampMillis = now - 31L * 24 * 60 * 60 * 1000,
            source = "network"
        )
        val current = expired.copy(timestampMillis = now)

        val updated = appendPhoneLocationFix(listOf(expired), current, now)
        val roundTrip = decodePhoneLocationHistory(encodePhoneLocationHistory(updated), now)

        assertEquals(listOf(current), roundTrip)
        assertTrue(roundTrip.all { now - it.timestampMillis <= 30L * 24 * 60 * 60 * 1000 })
    }

    @Test
    fun formatsRelativeLocationUpdateTime() {
        val now = 1_800_000_000_000L

        assertEquals("Just now", formatRelativeLocationAge(now - 30_000L, now))
        assertEquals("11 min ago", formatRelativeLocationAge(now - 11 * 60_000L, now))
        assertEquals("2 hr ago", formatRelativeLocationAge(now - 2 * 60 * 60_000L, now))
        assertEquals("1 day ago", formatRelativeLocationAge(now - 24 * 60 * 60_000L, now))
        assertEquals("Not updated", formatRelativeLocationAge(0L, now))
        assertEquals("Invalid location time", formatRelativeLocationAge(now + 1, now))
    }
}
