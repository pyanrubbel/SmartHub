package com.pyanrubbel.smarthub

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherCardTest {
    @Test
    fun resendsWeatherOnlyWithinOneHourOfFetchingIt() {
        val now = 5_000_000L
        assertTrue(canResendWeather(now, now))
        assertTrue(canResendWeather(now - WEATHER_RESEND_MAX_AGE_MS + 1, now))
        assertFalse(canResendWeather(now - WEATHER_RESEND_MAX_AGE_MS, now))
        assertFalse(canResendWeather(now + 1, now))
        assertFalse(canResendWeather(null, now))
    }

    @Test
    fun parsesWeatherAndSelectsRainProbabilityAtNearestHour() {
        val weather = parseWeather(
            JSONObject(
                """
                {
                  "current": {
                    "time": "2026-12-10T12:20",
                    "temperature_2m": 28.5,
                    "weather_code": 61
                  },
                  "hourly": {
                    "time": [
                      "2026-12-10T12:00",
                      "2026-12-10T13:00",
                      "2026-12-10T14:00"
                    ],
                    "precipitation_probability": [30, 70, 90]
                  }
                }
                """.trimIndent()
            )
        )

        assertEquals("Rain", weather.condition)
        assertEquals(28.5, weather.temperatureCelsius, 0.0)
        assertEquals(30, weather.rainProbabilityPercent)
    }

    @Test
    fun rejectsMismatchedHourlyArrays() {
        val response = JSONObject(
            """
            {
              "current": {
                "time": "2026-12-10T12:20",
                "temperature_2m": 28.5,
                "weather_code": 0
              },
              "hourly": {
                "time": ["2026-12-10T12:00"],
                "precipitation_probability": []
              }
            }
            """.trimIndent()
        )

        assertThrows(JSONException::class.java) {
            parseWeather(response)
        }
    }

    @Test
    fun rejectsEmptyHourlyArrays() {
        val response = JSONObject(
            """
            {
              "current": {
                "time": "2026-12-10T12:20",
                "temperature_2m": 28.5,
                "weather_code": 0
              },
              "hourly": {
                "time": [],
                "precipitation_probability": []
              }
            }
            """.trimIndent()
        )

        assertThrows(JSONException::class.java) {
            parseWeather(response)
        }
    }

    @Test
    fun rejectsMissingOrNonIntegerRainProbability() {
        listOf("null", "\"35\"").forEach { probability ->
            val response = JSONObject(
                """
                {
                  "current": {
                    "time": "2026-12-10T12:20",
                    "temperature_2m": 28.5,
                    "weather_code": 0
                  },
                  "hourly": {
                    "time": ["2026-12-10T12:00"],
                    "precipitation_probability": [$probability]
                  }
                }
                """.trimIndent()
            )

            assertThrows(JSONException::class.java) {
                parseWeather(response)
            }
        }
    }

    @Test
    fun rejectsRainProbabilityOutsidePercentRange() {
        val response = JSONObject(
            """
            {
              "current": {
                "time": "2026-12-10T12:20",
                "temperature_2m": 28.5,
                "weather_code": 0
              },
              "hourly": {
                "time": ["2026-12-10T12:00"],
                "precipitation_probability": [101]
              }
            }
            """.trimIndent()
        )

        assertThrows(JSONException::class.java) {
            parseWeather(response)
        }
    }

    @Test
    fun rejectsTemperatureOutsideSupportedRange() {
        val response = JSONObject(
            """
            {
              "current": {
                "time": "2026-12-10T12:20",
                "temperature_2m": 81,
                "weather_code": 0
              },
              "hourly": {
                "time": ["2026-12-10T12:00"],
                "precipitation_probability": [30]
              }
            }
            """.trimIndent()
        )

        assertThrows(JSONException::class.java) {
            parseWeather(response)
        }
    }

    @Test
    fun rejectsInvalidCurrentTimestamp() {
        val response = JSONObject(
            """
            {
              "current": {
                "time": "not-a-time",
                "temperature_2m": 28.5,
                "weather_code": 0
              },
              "hourly": {
                "time": ["2026-12-10T12:00"],
                "precipitation_probability": [30]
              }
            }
            """.trimIndent()
        )

        assertThrows(JSONException::class.java) {
            parseWeather(response)
        }
    }

    @Test
    fun rejectsInvalidForecastTimestamp() {
        val response = JSONObject(
            """
            {
              "current": {
                "time": "2026-12-10T12:20",
                "temperature_2m": 28.5,
                "weather_code": 0
              },
              "hourly": {
                "time": ["not-a-time"],
                "precipitation_probability": [30]
              }
            }
            """.trimIndent()
        )

        assertThrows(JSONException::class.java) {
            parseWeather(response)
        }
    }
}
