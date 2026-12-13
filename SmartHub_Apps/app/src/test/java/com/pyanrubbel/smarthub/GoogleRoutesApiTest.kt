package com.pyanrubbel.smarthub

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class GoogleRoutesApiTest {
    @Test
    fun parsesRouteSummaryAndFirstManeuver() {
        val route = parseGoogleRouteResponse(
            JSONObject(
                """
                {
                  "routes": [{
                    "distanceMeters": 4350,
                    "duration": "725s",
                    "polyline": {"encodedPolyline": "_p~iF~ps|U_ulLnnqC_mqNvxq`@"},
                    "legs": [{
                      "steps": [
                        {
                          "distanceMeters": 240,
                          "navigationInstruction": {
                            "maneuver": "DEPART",
                            "instructions": "Mulai perjalanan"
                          }
                        },
                        {
                          "distanceMeters": 98,
                          "navigationInstruction": {
                            "maneuver": "TURN_LEFT",
                            "instructions": "Belok kiri"
                          }
                        },
                        {
                          "distanceMeters": 0,
                          "navigationInstruction": {
                            "maneuver": "ARRIVE",
                            "instructions": "Tiba di tujuan"
                          }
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
        assertEquals("Belok kiri", route.firstInstruction)
        assertEquals(240.0, route.firstManeuverDistanceMeters, 0.0)
        assertEquals("_p~iF~ps|U_ulLnnqC_mqNvxq`@", route.encodedPolyline)
        val payload = JSONObject(String(requireNotNull(buildGoogleNavigationPayload(route))))
        assertEquals("Google Maps", payload.getString("source"))
        assertEquals(0, payload.getJSONArray("pois").length())
        assertNotNull(payload.getString("polyline"))
    }

    @Test
    fun rejectsGoogleRouteThatExceedsFirmwareInstructionBuffer() {
        val route = GoogleRouteSummary(100.0, 10.0, "x".repeat(64), "", 10.0,
            "_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertNull(buildGoogleNavigationPayload(route))
    }

    @Test
    fun parsesGooglePlacePredictionsWithoutInventingCoordinates() {
        val results = parseGooglePlaceSuggestions(JSONObject(
            """{"suggestions":[{"placePrediction":{"placeId":"place-1","text":{"text":"Example"}}},{"placePrediction":{"placeId":"","text":{"text":"Invalid"}}}]}"""
        ))
        assertEquals(listOf(GooglePlaceSuggestion("place-1", "Example")), results)
        assertEquals(emptyList<GooglePlaceSuggestion>(), parseGooglePlaceSuggestions(JSONObject("{}")))
        assertThrows(JSONException::class.java) {
            parseGooglePlaceSuggestions(JSONObject("""{"suggestions":"invalid"}"""))
        }
    }

    @Test
    fun biasesSearchWithOnlyRecentRoundedPhoneLocation() {
        val now = 1_800_000_000_000L
        val fix = PhoneLocationFix(-6.23456, 106.87654, 25f, now, "gps")
        val body = googlePlacesRequestBody("example", fix, now)
        val circle = body.getJSONObject("locationBias").getJSONObject("circle")
        val center = circle.getJSONObject("center")
        assertEquals(-6.23, center.getDouble("latitude"), 0.000001)
        assertEquals(106.88, center.getDouble("longitude"), 0.000001)
        assertEquals(30_000.0, circle.getDouble("radius"), 0.0)
        assertEquals(false, googlePlacesRequestBody(
            "example", fix.copy(timestampMillis = now - PHONE_LOCATION_FRESHNESS_MS - 1), now
        ).has("locationBias"))
        assertEquals(false, googlePlacesRequestBody(
            "example", fix.copy(timestampMillis = now + 1), now
        ).has("locationBias"))
        assertEquals(false, googlePlacesRequestBody("example", null, now).has("locationBias"))
    }

    @Test
    fun reportsWhenGoogleFindsNoRoute() {
        assertThrows(IOException::class.java) {
            parseGoogleRouteResponse(JSONObject("""{"routes":[]}"""))
        }
    }

    @Test
    fun rejectsRouteWithoutPolyline() {
        val response = JSONObject(
            """
            {
              "routes": [{
                "distanceMeters": 100,
                "duration": "20s",
                "legs": [{
                  "steps": [{
                    "distanceMeters": 100,
                    "navigationInstruction": {
                      "maneuver": "ARRIVE",
                      "instructions": "Tiba"
                    }
                  }]
                }]
              }]
            }
            """.trimIndent()
        )

        assertThrows(JSONException::class.java) {
            parseGoogleRouteResponse(response)
        }
    }
}
