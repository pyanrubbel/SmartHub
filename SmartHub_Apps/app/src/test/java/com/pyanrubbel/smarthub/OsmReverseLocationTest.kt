package com.pyanrubbel.smarthub

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OsmReverseLocationTest {
    @Test
    fun prefersDistrictAndCityForLocationSummary() {
        val response = JSONObject(
            """
            {
              "features": [{
                "properties": {
                  "name": "Taman Kota",
                  "district": "Kebayoran Baru",
                  "city": "Jakarta Selatan"
                }
              }]
            }
            """.trimIndent()
        )

        assertEquals("Kebayoran Baru, Jakarta Selatan", parseOsmLocationName(response))
    }

    @Test
    fun returnsNullWhenReverseLookupHasNoNamedPlace() {
        assertNull(parseOsmLocationName(JSONObject("""{"features": []}""")))
    }

    @Test
    fun usesTownAndNeighbourhoodWhenCityAndDistrictAreMissing() {
        val response = JSONObject(
            """
            {
              "features": [{
                "properties": {
                  "name": "",
                  "neighbourhood": "Central",
                  "town": "Sampletown"
                }
              }]
            }
            """.trimIndent()
        )

        assertEquals("Central, Sampletown", parseOsmLocationName(response))
    }
}
