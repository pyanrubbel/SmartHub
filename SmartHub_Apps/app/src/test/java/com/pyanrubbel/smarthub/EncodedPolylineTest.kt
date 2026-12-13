package com.pyanrubbel.smarthub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EncodedPolylineTest {
    @Test
    fun decodesAndEncodesStandardPolylineCoordinates() {
        val encoded = "_p~iF~ps|U_ulLnnqC_mqNvxq`@"
        val points = listOf(
            PolylinePoint(3_850_000, -12_020_000),
            PolylinePoint(4_070_000, -12_095_000),
            PolylinePoint(4_325_200, -12_645_300)
        )

        assertEquals(points, EncodedPolyline.decode(encoded))
        assertEquals(encoded, EncodedPolyline.encode(points))
    }

    @Test
    fun limitsLargeRouteToSixtyFourPointsAndPreservesEndpoints() {
        val originalPoints = (0 until 5_000).map { index ->
            PolylinePoint(
                latitudeE5 = if (index % 2 == 0) -8_000_000 else 8_000_000,
                longitudeE5 = index * 100
            )
        }
        val encoded = EncodedPolyline.encode(originalPoints)
        val limited = EncodedPolyline.limitPoints(
            encoded,
            SmartHubBleProtocol.MAX_ROUTE_POINTS
        )
        val limitedPoints = EncodedPolyline.decode(limited)

        assertEquals(SmartHubBleProtocol.MAX_ROUTE_POINTS, limitedPoints.size)
        assertEquals(originalPoints.first(), limitedPoints.first())
        assertEquals(originalPoints.last(), limitedPoints.last())
        assertTrue(limited.toByteArray(Charsets.UTF_8).size < SmartHubBleProtocol.MAX_MESSAGE_BYTES)
        assertNotEquals(encoded, limited)
    }

    @Test
    fun leavesShortRoutesUnchanged() {
        val points = listOf(
            PolylinePoint(1_234_567, -7_654_321),
            PolylinePoint(1_234_890, -7_654_012)
        )
        val encoded = EncodedPolyline.encode(points)

        val limited = EncodedPolyline.limitPoints(encoded, SmartHubBleProtocol.MAX_ROUTE_POINTS)

        assertEquals(encoded, limited)
        assertEquals(points, EncodedPolyline.decode(limited))
    }
}
