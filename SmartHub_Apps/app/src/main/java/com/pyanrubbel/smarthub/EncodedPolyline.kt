package com.pyanrubbel.smarthub

internal data class PolylinePoint(
    val latitudeE5: Int,
    val longitudeE5: Int
)

internal object EncodedPolyline {
    fun limitPoints(encoded: String, maxPoints: Int): String {
        require(maxPoints >= 2) { "At least two route points are required" }
        val points = decode(encoded)
        if (points.size <= maxPoints) return encoded

        val sampledPoints = (0 until maxPoints).map { index ->
            val sourceIndex = (
                index.toLong() * (points.size - 1) / (maxPoints - 1)
                ).toInt()
            points[sourceIndex]
        }
        return encode(sampledPoints)
    }

    internal fun decode(encoded: String): List<PolylinePoint> {
        require(encoded.isNotEmpty()) { "Route geometry is empty" }
        val points = ArrayList<PolylinePoint>()
        var index = 0
        var latitude = 0L
        var longitude = 0L
        while (index < encoded.length) {
            val latitudeDelta = decodeValue(encoded, index)
            index = latitudeDelta.nextIndex
            val longitudeDelta = decodeValue(encoded, index)
            index = longitudeDelta.nextIndex

            latitude += latitudeDelta.value
            longitude += longitudeDelta.value
            require(latitude in -9_000_000L..9_000_000L) { "Invalid route latitude" }
            require(longitude in -18_000_000L..18_000_000L) { "Invalid route longitude" }
            points += PolylinePoint(latitude.toInt(), longitude.toInt())
        }
        require(points.size >= 2) { "At least two route points are required" }
        return points
    }

    internal fun encode(points: List<PolylinePoint>): String = buildString {
        var previousLatitude = 0
        var previousLongitude = 0
        points.forEach { point ->
            append(encodeValue(point.latitudeE5 - previousLatitude))
            append(encodeValue(point.longitudeE5 - previousLongitude))
            previousLatitude = point.latitudeE5
            previousLongitude = point.longitudeE5
        }
    }

    private fun decodeValue(encoded: String, startIndex: Int): DecodedValue {
        var index = startIndex
        var value = 0L
        var shift = 0
        while (index < encoded.length) {
            val character = encoded[index++].code
            require(character in 63..126) { "Invalid route geometry character" }
            require(shift <= 30) { "Route geometry value is too large" }
            val chunk = character - 63
            value = value or ((chunk and 0x1F).toLong() shl shift)
            if ((chunk and 0x20) == 0) {
                require(value <= 0xFFFF_FFFFL) { "Route geometry value is too large" }
                val magnitude = value shr 1
                val decoded = if ((value and 1L) == 0L) magnitude else magnitude.inv()
                require(decoded in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
                    "Route geometry delta is out of range"
                }
                return DecodedValue(decoded.toInt(), index)
            }
            shift += 5
        }
        throw IllegalArgumentException("Incomplete route geometry value")
    }

    private fun encodeValue(delta: Int): String {
        var value = if (delta < 0) {
            (-delta.toLong() * 2L) - 1L
        } else {
            delta.toLong() * 2L
        }
        return buildString {
            while (value >= 0x20L) {
                append(((0x20L or (value and 0x1FL)) + 63L).toInt().toChar())
                value = value shr 5
            }
            append((value + 63L).toInt().toChar())
        }
    }

    private data class DecodedValue(val value: Int, val nextIndex: Int)
}
