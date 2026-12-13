package com.pyanrubbel.smarthub

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WeatherParsingTest {
    private fun response(probabilities: String, times: String = """["2026-12-07T10:00","2026-12-07T11:00"]"""): JSONObject =
        JSONObject(
            """{"current":{"time":"2026-12-07T10:45","weather_code":1,"temperature_2m":29.5},"hourly":{"time":$times,"precipitation_probability":$probabilities}}"""
        )

    @Test
    fun usesProbabilityNearestCurrentWeatherTime() {
        val weather = parseWeather(response("[10,75]"))
        assertEquals(75, weather.rainProbabilityPercent)
        assertEquals(29.5, weather.temperatureCelsius, 0.001)
    }

    @Test
    fun rejectsMissingNullOrOutOfRangeProbability() {
        listOf("[10]", "[10,null]", "[10,101]", "[10,12.5]").forEach { values ->
            assertThrows(JSONException::class.java) {
                parseWeather(response(values))
            }
        }
    }

    @Test
    fun rejectsInvalidForecastTime() {
        assertThrows(JSONException::class.java) {
            parseWeather(response("[10,75]", """["2026-12-07T10:00","invalid"]"""))
        }
    }
}
