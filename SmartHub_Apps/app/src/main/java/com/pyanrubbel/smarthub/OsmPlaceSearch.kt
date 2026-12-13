package com.pyanrubbel.smarthub

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

internal data class OsmPlaceSuggestion(
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double
)

internal suspend fun searchOsmPlaces(query: String): List<OsmPlaceSuggestion> =
    withContext(Dispatchers.IO) {
        val normalizedQuery = query.trim()
        if (normalizedQuery.length < 3) return@withContext emptyList()

        val encodedQuery = URLEncoder.encode(normalizedQuery, Charsets.UTF_8.name())
        val connection = URL(
            "https://photon.komoot.io/api/?q=$encodedQuery&limit=6&lang=en"
        ).openConnection() as HttpURLConnection
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/geo+json")
        connection.setRequestProperty("User-Agent", SMART_HUB_USER_AGENT)

        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("Place search returned HTTP $responseCode")
            }
            val body = connection.inputStream.bufferedReader().use { reader ->
                reader.readText().takeIf { it.length <= MAX_PHOTON_RESPONSE_CHARS }
                    ?: throw IOException("Place suggestion response is too large")
            }
            parseOsmPlaceSuggestions(JSONObject(body))
        } finally {
            connection.disconnect()
        }
    }

internal suspend fun lookupOsmLocationName(
    latitude: Double,
    longitude: Double
): String? = withContext(Dispatchers.IO) {
    if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
        !longitude.isFinite() || longitude !in -180.0..180.0
    ) {
        return@withContext null
    }

    val lat = "%.5f".format(Locale.US, latitude)
    val lon = "%.5f".format(Locale.US, longitude)
    val connection = URL(
        "https://photon.komoot.io/reverse?lat=$lat&lon=$lon&limit=1&lang=en"
    ).openConnection() as HttpURLConnection
    connection.connectTimeout = 8_000
    connection.readTimeout = 8_000
    connection.requestMethod = "GET"
    connection.setRequestProperty("Accept", "application/geo+json")
    connection.setRequestProperty("User-Agent", SMART_HUB_USER_AGENT)

    try {
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            throw IOException("Location name lookup returned HTTP $responseCode")
        }
        val body = connection.inputStream.bufferedReader().use { reader ->
            reader.readText().takeIf { it.length <= MAX_PHOTON_RESPONSE_CHARS }
                ?: throw IOException("Location name response is too large")
        }
        parseOsmLocationName(JSONObject(body))
    } finally {
        connection.disconnect()
    }
}

internal fun parseOsmLocationName(response: JSONObject): String? {
    val feature = response.optJSONArray("features")
        ?.optJSONObject(0)
        ?: return null
    val properties = feature.optJSONObject("properties")
        ?: return null
    val city = sequenceOf("city", "town", "village", "municipality", "county")
        .map { properties.optString(it) }
        .firstOrNull(String::isNotBlank)
        .orEmpty()
    val district = sequenceOf("district", "suburb", "neighbourhood", "locality")
        .map { properties.optString(it) }
        .firstOrNull(String::isNotBlank)
        .orEmpty()
    val name = properties.optString("name")
        .ifBlank { properties.optString("street") }
    val state = properties.optString("state")
    return when {
        district.isNotBlank() && city.isNotBlank() && district != city ->
            "$district, $city"
        city.isNotBlank() -> city
        name.isNotBlank() -> name
        district.isNotBlank() -> district
        state.isNotBlank() -> state
        properties.optString("country").isNotBlank() -> properties.optString("country")
        else -> null
    }
}

internal fun parseOsmPlaceSuggestions(response: JSONObject): List<OsmPlaceSuggestion> {
    val features = response.optJSONArray("features")
        ?: throw JSONException("Photon response is missing the results list")

    return (0 until minOf(features.length(), MAX_PHOTON_RESULTS))
        .mapNotNull { index ->
            val feature = features.optJSONObject(index) ?: return@mapNotNull null
            val geometry = feature.optJSONObject("geometry") ?: return@mapNotNull null
            val coordinates = geometry.optJSONArray("coordinates")
                ?: return@mapNotNull null
            if (coordinates.length() < 2) return@mapNotNull null

            val longitude = coordinates.optDouble(0, Double.NaN)
            val latitude = coordinates.optDouble(1, Double.NaN)
            if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
                !longitude.isFinite() || longitude !in -180.0..180.0
            ) {
                return@mapNotNull null
            }

            val properties = feature.optJSONObject("properties")
                ?: return@mapNotNull null
            val title = properties.optString("name")
                .ifBlank { properties.optString("street") }
                .ifBlank { properties.optString("city") }
            if (title.isBlank()) return@mapNotNull null

            val subtitle = listOf(
                properties.optString("street")
                    .takeIf { it.isNotBlank() && it != title },
                properties.optString("district"),
                properties.optString("city"),
                properties.optString("state"),
                properties.optString("country")
            ).filterNotNull().distinct().joinToString(", ")

            OsmPlaceSuggestion(title, subtitle, latitude, longitude)
        }
}

private const val MAX_PHOTON_RESPONSE_CHARS = 48_000
private const val MAX_PHOTON_RESULTS = 6
