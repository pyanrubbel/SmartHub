package com.pyanrubbel.smarthub

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class OsmTftNavigationTest {
    @Test
    fun keepsRouteWhenPoiServiceFailsAndReportsMissingPois() {
        val route = OsmRouteSummary(
            distanceMeters = 1_000.0,
            durationSeconds = 120.0,
            firstInstruction = "Continue",
            firstStreet = "",
            firstManeuverDistanceMeters = 100.0,
            encodedPolyline = EncodedPolyline.encode(
                listOf(PolylinePoint(0, 0), PolylinePoint(0, 1_000))
            ),
            pois = emptyList()
        )
        val result = addOsmRoutePois(route) { throw IOException("offline") }

        assertEquals(OsmPoiStatus.UNAVAILABLE, result.poiStatus)
        assertEquals(route.encodedPolyline, result.encodedPolyline)
        assertTrue(result.pois.isEmpty())
        assertNotNull(buildOsmNavigationPayload(result))
    }

    @Test
    fun keepsLongRouteWithoutQueryingPoiService() {
        val route = OsmRouteSummary(
            distanceMeters = 50_001.0,
            durationSeconds = 3_600.0,
            firstInstruction = "Continue",
            firstStreet = "",
            firstManeuverDistanceMeters = 100.0,
            encodedPolyline = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
            pois = emptyList()
        )
        val result = addOsmRoutePois(route) { error("POI service must not be queried") }

        assertEquals(OsmPoiStatus.SKIPPED_ROUTE_TOO_LONG, result.poiStatus)
        assertEquals(route.encodedPolyline, result.encodedPolyline)
        assertTrue(result.pois.isEmpty())
        assertNotNull(buildOsmNavigationPayload(result))
    }

    @Test
    fun poiLimitIncludesExactlyFiftyKilometers() {
        val route = OsmRouteSummary(
            distanceMeters = 50_000.0,
            durationSeconds = 3_600.0,
            firstInstruction = "Continue",
            firstStreet = "",
            firstManeuverDistanceMeters = 100.0,
            encodedPolyline = EncodedPolyline.encode(
                listOf(PolylinePoint(0, 0), PolylinePoint(0, 1_000))
            ),
            pois = emptyList()
        )
        var called = false
        val result = addOsmRoutePois(route) {
            called = true
            emptyList()
        }

        assertTrue(called)
        assertEquals(OsmPoiStatus.AVAILABLE, result.poiStatus)
    }

    @Test
    fun skipsPoiSearchWhenGeometryExceedsTheCorridorLimit() {
        val route = OsmRouteSummary(
            distanceMeters = 49_999.0,
            durationSeconds = 3_600.0,
            firstInstruction = "Continue",
            firstStreet = "",
            firstManeuverDistanceMeters = 100.0,
            encodedPolyline = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
            pois = emptyList()
        )
        val result = addOsmRoutePois(route) { error("POI service must not be queried") }

        assertEquals(OsmPoiStatus.SKIPPED_ROUTE_TOO_LONG, result.poiStatus)
        assertNotNull(buildOsmNavigationPayload(result))
    }

    @Test
    fun parsesOsrmRouteAndNextManeuver() {
        val route = parseOsrmRoute(
            JSONObject(
                """
                {
                  "code": "Ok",
                  "routes": [{
                    "distance": 4350,
                    "duration": 725,
                    "geometry": "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
                    "legs": [{
                      "steps": [
                        {
                          "distance": 240,
                          "name": "Jalan awal",
                          "maneuver": {"type": "depart", "modifier": "straight"}
                        },
                        {
                          "distance": 98,
                          "name": "Jalan tujuan",
                          "maneuver": {"type": "turn", "modifier": "left"}
                        },
                        {
                          "distance": 0,
                          "name": "",
                          "maneuver": {"type": "arrive"}
                        }
                      ]
                    }]
                  }]
                }
                """.trimIndent()
            )
        )

        assertEquals(4350.0, route.distanceMeters, 0.0)
        assertEquals(725.0, route.durationSeconds, 0.0)
        assertEquals("Turn left", route.firstInstruction)
        assertEquals("Jalan tujuan", route.firstStreet)
        assertEquals(240.0, route.firstManeuverDistanceMeters, 0.0)
        assertTrue(route.pois.isEmpty())
    }

    @Test
    fun rejectsInvalidOsrmPolyline() {
        val response = JSONObject(
            """
            {
              "code": "Ok",
              "routes": [{
                "distance": 10,
                "duration": 1,
                "geometry": "invalid",
                "legs": [{
                  "steps": [{
                    "distance": 10,
                    "maneuver": {"type": "arrive"}
                  }]
                }]
              }]
            }
            """.trimIndent()
        )

        assertThrows(JSONException::class.java) {
            parseOsrmRoute(response)
        }
    }

    @Test
    fun parsesNodeAndWayPoiCoordinatesAndDeduplicatesElements() {
        val pois = parseOverpassPois(
            JSONObject(
                """
                {
                  "elements": [
                    {
                      "type": "node",
                      "id": 1,
                      "lat": 0.001,
                      "lon": 0.002,
                      "tags": {"amenity": "fuel"}
                    },
                    {
                      "type": "way",
                      "id": 2,
                      "center": {"lat": 0.003, "lon": 0.004},
                      "tags": {"shop": "convenience"}
                    },
                    {
                      "type": "node",
                      "id": 1,
                      "lat": 0.001,
                      "lon": 0.002,
                      "tags": {"amenity": "fuel"}
                    }
                  ]
                }
                """.trimIndent()
            )
        )

        assertEquals(2, pois.size)
        assertEquals(OsmPoiCategory.FUEL, pois[0].category)
        assertEquals(0.003, pois[1].latitude, 0.0)
        assertEquals(OsmPoiCategory.CONVENIENCE, pois[1].category)
    }

    @Test
    fun selectsOnlyTwoNearestPoisPerCategory() {
        val route = listOf(
            PolylinePoint(latitudeE5 = 0, longitudeE5 = 0),
            PolylinePoint(latitudeE5 = 0, longitudeE5 = 10_000)
        )
        val candidates = listOf(
            OsmRoutePoi(OsmPoiCategory.FUEL, 0.0005, 0.005),
            OsmRoutePoi(OsmPoiCategory.FUEL, 0.0001, 0.005),
            OsmRoutePoi(OsmPoiCategory.FUEL, 0.0002, 0.005),
            OsmRoutePoi(OsmPoiCategory.FUEL, 0.0015, 0.005),
            OsmRoutePoi(OsmPoiCategory.CONVENIENCE, 0.0003, 0.005)
        )

        val selected = selectNearestPois(route, candidates)

        assertEquals(3, selected.size)
        assertEquals(0.0001, selected[0].latitude, 0.0)
        assertEquals(0.0002, selected[1].latitude, 0.0)
        assertEquals(OsmPoiCategory.CONVENIENCE, selected[2].category)
    }

    @Test
    fun buildsOverpassQueryForOneHundredMeterCorridor() {
        val query = buildOverpassRouteQuery(
            listOf(
                PolylinePoint(latitudeE5 = -620_000, longitudeE5 = 10_680_000),
                PolylinePoint(latitudeE5 = -620_100, longitudeE5 = 10_680_100)
            )
        )

        assertTrue(query.contains("around:112"))
        assertTrue(query.contains("""["amenity"="fuel"]"""))
        assertTrue(query.contains("""["shop"="convenience"]"""))
        assertTrue(query.contains("-6.20000,106.80000"))
    }

    @Test
    fun encodesOsmPoisInBlePayloadAndRejectsMoreThanFour() {
        val fourPois = listOf(
            OsmRoutePoi(OsmPoiCategory.FUEL, -6.2, 106.8),
            OsmRoutePoi(OsmPoiCategory.FUEL, -6.201, 106.801),
            OsmRoutePoi(OsmPoiCategory.CONVENIENCE, -6.202, 106.802),
            OsmRoutePoi(OsmPoiCategory.CONVENIENCE, -6.203, 106.803)
        )
        val route = OsmRouteSummary(
            distanceMeters = 1_000.0,
            durationSeconds = 120.0,
            firstInstruction = "Belok kiri",
            firstStreet = "Jalan",
            firstManeuverDistanceMeters = 100.0,
            encodedPolyline = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
            pois = fourPois
        )

        val payload = buildOsmNavigationPayload(route)
        val json = JSONObject(String(requireNotNull(payload), Charsets.UTF_8))

        assertEquals("OpenStreetMap/OSRM", json.getString("source"))
        assertEquals(4, json.getJSONArray("pois").length())
        assertEquals("fuel", json.getJSONArray("pois").getJSONObject(0).getString("category"))
        assertTrue(
            buildOsmNavigationPayload(route.copy(pois = fourPois + fourPois.first())) == null
        )
        assertTrue(
            buildOsmNavigationPayload(
                route.copy(pois = fourPois.take(3) + fourPois.first())
            ) == null
        )
    }

    @Test
    fun navigationPayloadMatchesFirmwareTextAndNumberLimits() {
        val route = OsmRouteSummary(
            distanceMeters = 1_000.0,
            durationSeconds = 120.0,
            firstInstruction = "Belok kiri",
            firstStreet = "Jalan",
            firstManeuverDistanceMeters = 100.0,
            encodedPolyline = "_p~iF~ps|U_ulLnnqC_mqNvxq`@",
            pois = emptyList()
        )

        assertNotNull(buildOsmNavigationPayload(route.copy(firstStreet = "S".repeat(63))))
        assertNull(buildOsmNavigationPayload(route.copy(firstStreet = "S".repeat(64))))
        assertNull(
            buildOsmNavigationPayload(
                route.copy(distanceMeters = Int.MAX_VALUE.toDouble() + 1.0)
            )
        )
        assertNull(buildOsmNavigationPayload(route.copy(encodedPolyline = "invalid")))
    }
}
