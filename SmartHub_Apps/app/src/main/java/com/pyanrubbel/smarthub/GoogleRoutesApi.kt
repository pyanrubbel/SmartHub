package com.pyanrubbel.smarthub

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal data class GoogleRouteSummary(
    val distanceMeters: Double,
    val durationSeconds: Double,
    val firstInstruction: String,
    val firstStreet: String,
    val firstManeuverDistanceMeters: Double,
    val encodedPolyline: String
)

internal suspend fun requestGoogleRoute(
    originLatitude: Double,
    originLongitude: Double,
    destinationAddress: String,
    destinationPlaceId: String? = null
): GoogleRouteSummary = withContext(Dispatchers.IO) {
    val apiKey = BuildConfig.MAPS_DEMO_KEY.trim()
    if (apiKey.isEmpty()) {
        throw IOException(
            "Maps Demo Key is not configured. Add MAPS_DEMO_KEY to local.properties."
        )
    }

    val connection = (URL(GOOGLE_ROUTES_ENDPOINT).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 15_000
        requestMethod = "POST"
        doOutput = true
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("X-Goog-Api-Key", apiKey)
        setRequestProperty("X-Goog-FieldMask", GOOGLE_ROUTES_FIELD_MASK)
    }

    try {
        val requestBody = JSONObject()
            .put(
                "origin",
                JSONObject().put(
                    "location",
                    JSONObject().put(
                        "latLng",
                        JSONObject()
                            .put("latitude", originLatitude)
                            .put("longitude", originLongitude)
                    )
                )
            )
            .put(
                "destination",
                if (destinationPlaceId == null) JSONObject().put("address", destinationAddress)
                else JSONObject().put("placeId", destinationPlaceId)
            )
            .put("travelMode", "TWO_WHEELER")
            .put("languageCode", "en")
            .put("units", "METRIC")

        connection.outputStream.bufferedWriter(Charsets.UTF_8).use {
            it.write(requestBody.toString())
        }

        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            throw IOException("Google Maps Routes API returned HTTP $responseCode")
        }

        val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
            JSONObject(it.readText())
        }
        parseGoogleRouteResponse(response)
    } finally {
        connection.disconnect()
    }
}

internal fun parseGoogleRouteResponse(json: JSONObject): GoogleRouteSummary {
    val routes = json.optJSONArray("routes")
        ?: throw JSONException("Google Maps response is missing routes")
    if (routes.length() == 0) throw IOException("Google Maps did not find a route")

    val route = routes.getJSONObject(0)
    val legs = route.optJSONArray("legs")
        ?: throw JSONException("Google Maps response is missing route legs")
    if (legs.length() == 0) throw JSONException("Route has no legs")

    val steps = legs.getJSONObject(0).optJSONArray("steps")
        ?: throw JSONException("Google Maps response is missing route instructions")
    if (steps.length() == 0) throw JSONException("Route has no instructions")

    val routeSteps = (0 until steps.length()).map { steps.getJSONObject(it) }
    val departureStep = routeSteps.firstOrNull {
        maneuverOf(it) == "DEPART"
    }
    val nextStep = routeSteps.firstOrNull {
        maneuverOf(it) != "DEPART" && maneuverOf(it) != "ARRIVE"
    } ?: routeSteps.firstOrNull { maneuverOf(it) != "DEPART" }
        ?: routeSteps.first()
    val navigationInstruction = nextStep.optJSONObject("navigationInstruction")
        ?: throw JSONException("Navigation instructions are incomplete")
    val instruction = navigationInstruction.optString("instructions")
        .ifBlank { "Continue straight" }

    val geometry = route.optJSONObject("polyline")
        ?.optString("encodedPolyline")
        .orEmpty()
    if (geometry.isBlank()) throw JSONException("Google Maps response is missing route geometry")
    try {
        EncodedPolyline.decode(geometry)
    } catch (_: IllegalArgumentException) {
        throw JSONException("Google Maps route geometry is invalid")
    }

    val durationSeconds = route.optString("duration")
        .removeSuffix("s")
        .toDoubleOrNull()
        ?.takeIf { it.isFinite() && it >= 0.0 }
        ?: throw JSONException("Google Maps route duration is invalid")
    val distanceMeters = route.optDouble("distanceMeters", Double.NaN)
        .takeIf { it.isFinite() && it >= 0.0 }
        ?: throw JSONException("Google Maps route distance is invalid")
    val nextDistanceMeters = departureStep
        ?.optDouble("distanceMeters", Double.NaN)
        ?.takeIf { it.isFinite() && it >= 0.0 }
        ?: nextStep.optDouble("distanceMeters", Double.NaN)
            .takeIf { it.isFinite() && it >= 0.0 }
        ?: throw JSONException("Distance to the next instruction is invalid")

    return GoogleRouteSummary(
        distanceMeters = distanceMeters,
        durationSeconds = durationSeconds,
        firstInstruction = instruction,
        firstStreet = "",
        firstManeuverDistanceMeters = nextDistanceMeters,
        encodedPolyline = geometry
    )
}

private fun maneuverOf(step: JSONObject): String =
    step.optJSONObject("navigationInstruction")
        ?.optString("maneuver")
        .orEmpty()

private const val GOOGLE_ROUTES_ENDPOINT =
    "https://routes.googleapis.com/directions/v2:computeRoutes"
private const val GOOGLE_ROUTES_FIELD_MASK =
    "routes.distanceMeters,routes.duration,routes.polyline.encodedPolyline," +
        "routes.legs.steps.distanceMeters,routes.legs.steps.navigationInstruction.instructions," +
        "routes.legs.steps.navigationInstruction.maneuver"
