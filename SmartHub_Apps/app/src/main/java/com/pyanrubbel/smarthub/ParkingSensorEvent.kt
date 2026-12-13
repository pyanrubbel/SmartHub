package com.pyanrubbel.smarthub

import org.json.JSONException
import org.json.JSONObject
import java.nio.charset.StandardCharsets

internal sealed interface ParkingSensorEvent {
    val sequence: Long
    val uptimeMillis: Long

    data class RfidTagSeen(
        override val sequence: Long,
        override val uptimeMillis: Long
    ) : ParkingSensorEvent

    data class VibrationSuspected(
        override val sequence: Long,
        override val uptimeMillis: Long
    ) : ParkingSensorEvent

    data class VehicleGnssFix(
        override val sequence: Long,
        override val uptimeMillis: Long,
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Double,
        val fixTimeMillis: Long
    ) : ParkingSensorEvent
}

internal data class ParkingSensorObservation(
    val event: ParkingSensorEvent,
    val receivedAtMillis: Long
)

internal data class ParkingSensorPresentation(
    val title: String,
    val detail: String
)

internal fun parkingSensorPresentation(
    bleConnected: Boolean,
    observation: ParkingSensorObservation?,
    nowMillis: Long
): ParkingSensorPresentation {
    if (!bleConnected) {
        return ParkingSensorPresentation(
            title = "ESP32 disconnected",
            detail = "Reconnect to receive parking sensor events."
        )
    }
    if (observation == null) {
        return ParkingSensorPresentation(
            title = "No sensor event received",
            detail = "No RFID, vibration, or vehicle GPS event in this BLE session."
        )
    }

    val age = formatSensorEventAge(observation.receivedAtMillis, nowMillis)
    return when (observation.event) {
        is ParkingSensorEvent.RfidTagSeen -> ParkingSensorPresentation(
            title = "RFID tag detected",
            detail = "Tag UID is not retained · Received $age"
        )
        is ParkingSensorEvent.VibrationSuspected -> ParkingSensorPresentation(
            title = "Possible movement detected",
            detail = "Vibration signal only, not theft confirmation · Received $age"
        )
        is ParkingSensorEvent.VehicleGnssFix -> ParkingSensorPresentation(
            title = "Vehicle GPS fix received",
            detail = "Most recent fix · Received $age"
        )
    }
}

private fun formatSensorEventAge(receivedAtMillis: Long, nowMillis: Long): String {
    if (receivedAtMillis <= 0L || nowMillis < receivedAtMillis) return "time unavailable"
    val ageMillis = nowMillis - receivedAtMillis
    return when {
        ageMillis < 60_000L -> "just now"
        ageMillis < 60 * 60 * 1_000L -> "${ageMillis / 60_000L} min ago"
        ageMillis < 24 * 60 * 60 * 1_000L -> "${ageMillis / (60 * 60 * 1_000L)} hr ago"
        else -> {
            val days = ageMillis / (24 * 60 * 60 * 1_000L)
            "$days ${if (days == 1L) "day" else "days"} ago"
        }
    }
}

internal fun parkingSensorEventDiagnostic(event: ParkingSensorEvent): String =
    when (event) {
        is ParkingSensorEvent.RfidTagSeen -> "RFID tag observed; UID omitted"
        is ParkingSensorEvent.VibrationSuspected -> "Possible movement event received"
        is ParkingSensorEvent.VehicleGnssFix -> "Vehicle GNSS fix received"
    }

private const val PARKING_SENSOR_EVENT_SCHEMA = 1L
private const val UINT32_MAX = 0xFFFF_FFFFL
private val BASE_EVENT_KEYS = setOf("schema", "sequence", "uptime_ms", "event")
private val GNSS_EVENT_KEYS =
    BASE_EVENT_KEYS + setOf("latitude", "longitude", "accuracy_m", "fix_time_ms")

internal fun decodeParkingSensorEvent(payload: ByteArray): ParkingSensorEvent? {
    val json = try {
        JSONObject(String(payload, StandardCharsets.UTF_8))
    } catch (_: JSONException) {
        return null
    }

    if (json.longValue("schema") != PARKING_SENSOR_EVENT_SCHEMA) return null
    val sequence = json.longValue("sequence")?.takeIf { it in 0..UINT32_MAX } ?: return null
    val uptimeMillis = json.longValue("uptime_ms")?.takeIf { it in 0..UINT32_MAX } ?: return null

    return when (json.optString("event")) {
        "rfid_tag_seen" -> {
            if (!json.hasOnlyKeys(BASE_EVENT_KEYS)) return null
            ParkingSensorEvent.RfidTagSeen(sequence, uptimeMillis)
        }

        "vibration_suspected" -> {
            if (!json.hasOnlyKeys(BASE_EVENT_KEYS)) return null
            ParkingSensorEvent.VibrationSuspected(sequence, uptimeMillis)
        }

        "vehicle_gnss_fix" -> {
            if (!json.hasOnlyKeys(GNSS_EVENT_KEYS)) return null
            val latitude = json.doubleValue("latitude")?.takeIf { it in -90.0..90.0 }
                ?: return null
            val longitude = json.doubleValue("longitude")?.takeIf { it in -180.0..180.0 }
                ?: return null
            val accuracyMeters = json.doubleValue("accuracy_m")?.takeIf { it >= 0.0 }
                ?: return null
            val fixTimeMillis = json.longValue("fix_time_ms")?.takeIf { it > 0L }
                ?: return null
            ParkingSensorEvent.VehicleGnssFix(
                sequence,
                uptimeMillis,
                latitude,
                longitude,
                accuracyMeters,
                fixTimeMillis
            )
        }

        else -> null
    }
}

private fun JSONObject.longValue(key: String): Long? {
    val number = opt(key) as? Number ?: return null
    val value = number.toDouble()
    if (!value.isFinite() || value < Long.MIN_VALUE.toDouble() ||
        value > Long.MAX_VALUE.toDouble() || value % 1.0 != 0.0
    ) {
        return null
    }
    return number.toLong()
}

private fun JSONObject.doubleValue(key: String): Double? {
    val number = opt(key) as? Number ?: return null
    return number.toDouble().takeIf { it.isFinite() }
}

private fun JSONObject.hasOnlyKeys(expected: Set<String>): Boolean =
    keys().asSequence().toSet() == expected
