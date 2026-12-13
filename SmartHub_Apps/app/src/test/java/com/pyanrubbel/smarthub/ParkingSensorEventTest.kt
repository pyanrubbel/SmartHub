package com.pyanrubbel.smarthub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class ParkingSensorEventTest {
    @Test
    fun decodesReadOnlyRfidAndVibrationEventsWithoutTagUid() {
        val rfid = decode(
            """{"schema":1,"sequence":7,"uptime_ms":1200,"event":"rfid_tag_seen"}"""
        )
        val vibration = decode(
            """{"schema":1,"sequence":8,"uptime_ms":1600,"event":"vibration_suspected"}"""
        )

        assertEquals(ParkingSensorEvent.RfidTagSeen(7, 1200), rfid)
        assertEquals(ParkingSensorEvent.VibrationSuspected(8, 1600), vibration)
    }

    @Test
    fun decodesVehicleGnssFixWithExplicitFixTimeAndAccuracy() {
        val event = decode(
            """{"schema":1,"sequence":9,"uptime_ms":2000,"event":"vehicle_gnss_fix","latitude":-6.2,"longitude":106.8,"accuracy_m":3.5,"fix_time_ms":1765600000000}"""
        )

        assertEquals(
            ParkingSensorEvent.VehicleGnssFix(
                sequence = 9,
                uptimeMillis = 2000,
                latitude = -6.2,
                longitude = 106.8,
                accuracyMeters = 3.5,
                fixTimeMillis = 1765600000000
            ),
            event
        )
    }

    @Test
    fun rejectsInvalidCoordinatesAndUnknownSchema() {
        assertNull(
            decode(
                """{"schema":1,"sequence":1,"uptime_ms":1,"event":"vehicle_gnss_fix","latitude":91,"longitude":0,"accuracy_m":1,"fix_time_ms":1765600000000}"""
            )
        )
        assertNull(
            decode(
                """{"schema":2,"sequence":1,"uptime_ms":1,"event":"rfid_tag_seen"}"""
            )
        )
    }

    @Test
    fun rejectsRawUidAndUnexpectedFields() {
        assertNull(
            decode(
                """{"schema":1,"sequence":1,"uptime_ms":1,"event":"rfid_tag_seen","uid":"04A1B2C3"}"""
            )
        )
    }

    @Test
    fun rejectsInvalidSequenceAndMalformedJson() {
        assertNull(
            decode(
                """{"schema":1,"sequence":4294967296,"uptime_ms":1,"event":"vibration_suspected"}"""
            )
        )
        assertNull(decode("{"))
    }

    @Test
    fun disconnectClearsTheLatestSensorObservation() {
        val observation = ParkingSensorObservation(
            event = ParkingSensorEvent.VibrationSuspected(sequence = 4, uptimeMillis = 500),
            receivedAtMillis = 1_000
        )

        val disconnected = BleClientState(
            isConnected = true,
            latestParkingSensorObservation = observation
        ).afterBleDisconnect("Disconnected", hasWifiSession = false)

        assertNull(disconnected.latestParkingSensorObservation)
    }

    @Test
    fun presentationDistinguishesDisconnectedAndNoEventStates() {
        assertEquals(
            ParkingSensorPresentation(
                "ESP32 disconnected",
                "Reconnect to receive parking sensor events."
            ),
            parkingSensorPresentation(
                bleConnected = false,
                observation = null,
                nowMillis = 10_000
            )
        )
        assertEquals(
            "No sensor event received",
            parkingSensorPresentation(
                bleConnected = true,
                observation = null,
                nowMillis = 10_000
            ).title
        )
    }

    @Test
    fun presentationLabelsPossibleMovementAndDoesNotClaimTheft() {
        val presentation = parkingSensorPresentation(
            bleConnected = true,
            observation = ParkingSensorObservation(
                ParkingSensorEvent.VibrationSuspected(sequence = 4, uptimeMillis = 500),
                receivedAtMillis = 10_000
            ),
            nowMillis = 70_000
        )

        assertEquals("Possible movement detected", presentation.title)
        assertEquals(
            "Vibration signal only, not theft confirmation · Received 1 min ago",
            presentation.detail
        )
    }

    @Test
    fun presentationDoesNotExposeRfidUidOrVehicleCoordinates() {
        val rfid = parkingSensorPresentation(
            bleConnected = true,
            observation = ParkingSensorObservation(
                ParkingSensorEvent.RfidTagSeen(sequence = 1, uptimeMillis = 10),
                receivedAtMillis = 1_000
            ),
            nowMillis = 1_000
        )
        val gps = parkingSensorPresentation(
            bleConnected = true,
            observation = ParkingSensorObservation(
                ParkingSensorEvent.VehicleGnssFix(
                    sequence = 2,
                    uptimeMillis = 20,
                    latitude = -6.2,
                    longitude = 106.8,
                    accuracyMeters = 3.5,
                    fixTimeMillis = 1_700_000_000_000
                ),
                receivedAtMillis = 1_000
            ),
            nowMillis = 1_000
        )

        assertTrue(rfid.detail.contains("UID is not retained"))
        assertFalse(gps.detail.contains("-6.2"))
        assertFalse(gps.detail.contains("106.8"))
    }

    private fun decode(json: String): ParkingSensorEvent? =
        decodeParkingSensorEvent(json.toByteArray(StandardCharsets.UTF_8))
}
