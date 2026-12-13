package com.pyanrubbel.smarthub

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class LocalWifiConfigTest {
    @Test
    fun detectsWrappedPinMismatchWithoutTreatingOtherErrorsAsIdentityChanges() {
        assertTrue(isLocalWifiPinMismatch(IOException("TLS failed", LocalWifiPinMismatchException())))
        assertFalse(isLocalWifiPinMismatch(IOException("Connection timed out")))
    }

    @Test
    fun bleDisconnectKeepsSavedWifiSessionButRequiresNewLanCheck() {
        val connected = BleClientState(
            isConnected = true,
            autoReconnectSaveFailed = true,
            wifiStatus = "Connected to local Wi-Fi",
            wifiSessionReady = true,
            localWifiReachability = LocalWifiReachability.REACHABLE,
            localWifiCheckAt = 1234L,
            wifiReportAt = 1000L
        )

        val disconnected = connected.afterBleDisconnect("Disconnected", hasWifiSession = true)

        assertFalse(disconnected.isConnected)
        assertFalse(disconnected.autoReconnectSaveFailed)
        assertTrue(disconnected.wifiSessionReady)
        assertEquals(LocalWifiReachability.UNVERIFIED, disconnected.localWifiReachability)
        assertNull(disconnected.localWifiCheckAt)
        assertNull(disconnected.wifiReportAt)
        assertFalse(disconnected.wifiStatus.startsWith("Connected"))
    }

    @Test
    fun wifiObservationsExpireAndRejectMissingOrFutureTimes() {
        assertFalse(isFreshLocalWifiObservation(null, 60_000))
        assertFalse(isFreshLocalWifiObservation(60_001, 60_000))
        assertTrue(isFreshLocalWifiObservation(1_000, 60_999))
        assertFalse(isFreshLocalWifiObservation(1_000, 61_000))
    }

    @Test
    fun wifiSummaryDistinguishesRecentAndStaleChecksAndBleReports() {
        val checked = BleClientState(
            wifiSessionReady = true,
            localWifiReachability = LocalWifiReachability.REACHABLE,
            localWifiCheckAt = 1_000
        )
        assertEquals(
            LocalWifiSummary(true, "LAN check passed · 59s ago"),
            checked.localWifiSummary(60_999, hasSavedWifiName = false)
        )
        assertEquals(
            LocalWifiSummary(false, "LAN check passed · 1m ago"),
            checked.localWifiSummary(61_000, hasSavedWifiName = false)
        )
        val reported = BleClientState(
            isConnected = true,
            wifiStatus = "Connected to local Wi-Fi",
            wifiReportAt = 1_000
        )
        assertEquals(
            LocalWifiSummary(true, "ESP32 reported Wi-Fi · 0s ago"),
            reported.localWifiSummary(1_000, hasSavedWifiName = false)
        )
        assertEquals(
            LocalWifiSummary(false, "ESP32 reported Wi-Fi · 1m ago"),
            reported.localWifiSummary(61_000, hasSavedWifiName = false)
        )
        assertEquals(
            LocalWifiSummary(false, "Session saved · not verified"),
            BleClientState(wifiSessionReady = true).localWifiSummary(1_000, false)
        )
        assertEquals(
            LocalWifiSummary(false, "LAN check failed · 0s ago"),
            checked.copy(localWifiReachability = LocalWifiReachability.UNREACHABLE)
                .localWifiSummary(1_000, false)
        )
    }

    @Test
    fun bleDisconnectDoesNotInventWifiSession() {
        val disconnected = BleClientState(isConnected = true).afterBleDisconnect(
            "Disconnected",
            hasWifiSession = false
        )

        assertFalse(disconnected.wifiSessionReady)
        assertEquals(LocalWifiReachability.UNVERIFIED, disconnected.localWifiReachability)
    }

    @Test
    fun localNetworkPermissionIsRequiredOnlyOnAndroid17ForTarget37() {
        assertFalse(requiresLocalNetworkPermission(35, 37))
        assertFalse(requiresLocalNetworkPermission(36, 37))
        assertFalse(requiresLocalNetworkPermission(37, 36))
        assertTrue(requiresLocalNetworkPermission(37, 37))
        assertTrue(requiresLocalNetworkPermission(38, 37))
    }

    @Test
    fun buildsPayloadForValidCredentialsWithoutTrimmingValues() {
        val payload = requireNotNull(buildLocalWifiConfigPayload("Home WiFi", "password123"))
        val json = JSONObject(String(payload, Charsets.UTF_8))

        assertEquals("Home WiFi", json.getString("ssid"))
        assertEquals("password123", json.getString("password"))
    }

    @Test
    fun validatesCredentialLengthsAsUtf8Bytes() {
        assertTrue(buildLocalWifiConfigPayload("é".repeat(16), "p".repeat(8)) != null)
        assertNull(buildLocalWifiConfigPayload("é".repeat(17), "p".repeat(8)))
        assertNull(buildLocalWifiConfigPayload("ssid", "p".repeat(7)))
        assertNull(buildLocalWifiConfigPayload("ssid", "p".repeat(64)))
    }

    @Test
    fun rejectsControlCharactersInCredentials() {
        assertNull(buildLocalWifiConfigPayload("home\nwifi", "password123"))
        assertNull(buildLocalWifiConfigPayload("homewifi", "pass\nword123"))
    }

    @Test
    fun displaysKnownWifiStatesAndRejectsMalformedStatus() {
        assertEquals(
            "Connecting to local network...",
            localWifiStatusText("""{"w":1}""".toByteArray())
        )
        assertEquals(
            "Connected to local Wi-Fi",
            localWifiStatusText("""{"w":2}""".toByteArray())
        )
        assertEquals(
            "Invalid Wi-Fi status",
            localWifiStatusText("""{"w":9}""".toByteArray())
        )
        assertEquals(
            "Invalid Wi-Fi status",
            localWifiStatusText("invalid".toByteArray())
        )
        assertEquals(
            "ESP32 firmware does not support local Wi-Fi",
            localWifiStatusText("""{"v":1}""".toByteArray())
        )
    }

    @Test
    fun acceptsOnlyPrivateAddressAndCompletePinnedSession() {
        val session = parseLocalWifiSession(
            """{"w":2,"ip":"192.168.1.20","fp":"${"ab".repeat(32)}","token":"${"cd".repeat(16)}"}"""
                .toByteArray()
        )
        requireNotNull(session)
        assertEquals("192.168.1.20", session.address)
        assertEquals(32, session.certificateFingerprint.size)
        assertEquals(16, session.bearerToken.size)
        session.clear()

        assertNull(
            parseLocalWifiSession(
                """{"w":2,"ip":"8.8.8.8","fp":"${"ab".repeat(32)}","token":"${"cd".repeat(16)}"}"""
                    .toByteArray()
            )
        )
        assertNull(
            parseLocalWifiSession(
                """{"w":2,"ip":"192.168.1.20","fp":"short","token":"${"cd".repeat(16)}"}"""
                    .toByteArray()
            )
        )
    }

    @Test
    fun parsesOnlyExpectedReadOnlyApiResponse() {
        assertEquals(
            "Secure LAN status · RSSI -61 dBm · uptime 42s",
            parseLocalWifiApiStatus(
                """{"v":1,"wifi":"connected","rssi_dbm":-61,"uptime_s":42}"""
                    .toByteArray()
            )
        )
        assertThrows(IOException::class.java) {
            parseLocalWifiApiStatus(
                """{"v":1,"wifi":"connected","rssi_dbm":12,"uptime_s":42}"""
                    .toByteArray()
            )
        }
    }
}
