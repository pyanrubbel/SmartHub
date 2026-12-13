package com.pyanrubbel.smarthub

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.round

internal data class GooglePlaceSuggestion(val placeId: String, val description: String)

internal suspend fun searchGooglePlaces(
    query: String,
    location: PhoneLocationFix?
): List<GooglePlaceSuggestion> =
    withContext(Dispatchers.IO) {
        val input = query.trim()
        require(input.length >= 3) { "Enter at least three characters" }
        val key = BuildConfig.MAPS_DEMO_KEY.trim()
        if (key.isEmpty()) throw IOException("Maps Demo Key is not configured")

        val connection = (URL(GOOGLE_PLACES_AUTOCOMPLETE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            requestMethod = "POST"
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("X-Goog-Api-Key", key)
            setRequestProperty(
                "X-Goog-FieldMask",
                "suggestions.placePrediction.placeId,suggestions.placePrediction.text.text"
            )
        }
        try {
            val body = googlePlacesRequestBody(input, location, System.currentTimeMillis())
            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
            if (connection.responseCode !in 200..299) {
                throw IOException("Google Places returned HTTP ${connection.responseCode}")
            }
            val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(4096)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    if (result.length + count > MAX_GOOGLE_PLACES_RESPONSE_CHARS) {
                        throw IOException("Google Places response is too large")
                    }
                    result.append(buffer, 0, count)
                }
                result.toString()
            }
            parseGooglePlaceSuggestions(JSONObject(response))
        } finally {
            connection.disconnect()
        }
    }

internal fun googlePlacesRequestBody(
    input: String,
    location: PhoneLocationFix?,
    nowMillis: Long
): JSONObject {
    val body = JSONObject().put("input", input).put("languageCode", "id")
    if (location != null &&
        isFreshPhoneLocation(location.timestampMillis, nowMillis) &&
        location.latitude.isFinite() && location.latitude in -90.0..90.0 &&
        location.longitude.isFinite() && location.longitude in -180.0..180.0
    ) {
        val center = JSONObject()
            .put("latitude", round(location.latitude * 100.0) / 100.0)
            .put("longitude", round(location.longitude * 100.0) / 100.0)
        body.put(
            "locationBias",
            JSONObject().put("circle", JSONObject().put("center", center).put("radius", 30_000.0))
        )
    }
    return body
}

internal fun parseGooglePlaceSuggestions(response: JSONObject): List<GooglePlaceSuggestion> {
    if (!response.has("suggestions")) return emptyList()
    val suggestions = response.optJSONArray("suggestions")
        ?: throw JSONException("Google Places suggestions are invalid")
    return (0 until suggestions.length()).mapNotNull { index ->
        val prediction = suggestions.optJSONObject(index)?.optJSONObject("placePrediction")
            ?: return@mapNotNull null
        val id = prediction.optString("placeId")
        val description = prediction.optJSONObject("text")?.optString("text").orEmpty()
        if (id.isBlank() || description.isBlank()) null else GooglePlaceSuggestion(id, description)
    }
}

private const val GOOGLE_PLACES_AUTOCOMPLETE_URL =
    "https://places.googleapis.com/v1/places:autocomplete"
private const val MAX_GOOGLE_PLACES_RESPONSE_CHARS = 48_000
