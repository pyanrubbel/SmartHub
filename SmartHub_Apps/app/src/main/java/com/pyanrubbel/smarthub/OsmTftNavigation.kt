package com.pyanrubbel.smarthub

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class OsmPoiCategory(val wireValue: String) {
    FUEL("fuel"),
    CONVENIENCE("convenience")
}

internal data class OsmRoutePoi(
    val category: OsmPoiCategory,
    val latitude: Double,
    val longitude: Double
)

internal enum class OsmPoiStatus { AVAILABLE, SKIPPED_ROUTE_TOO_LONG, UNAVAILABLE }

internal data class OsmRouteSummary(
    val distanceMeters: Double,
    val durationSeconds: Double,
    val firstInstruction: String,
    val firstStreet: String,
    val firstManeuverDistanceMeters: Double,
    val encodedPolyline: String,
    val pois: List<OsmRoutePoi>,
    val poiStatus: OsmPoiStatus = OsmPoiStatus.AVAILABLE
)

internal suspend fun requestOsmTftRoute(
    originLatitude: Double,
    originLongitude: Double,
    destinationAddress: String
): OsmRouteSummary = withContext(Dispatchers.IO) {
    val destination = geocodeOsmDestination(destinationAddress)
    requestOsmTftRouteToCoordinatesBlocking(
        originLatitude,
        originLongitude,
        destination.first,
        destination.second
    )
}

internal suspend fun requestOsmTftRouteToCoordinates(
    originLatitude: Double,
    originLongitude: Double,
    destinationLatitude: Double,
    destinationLongitude: Double
): OsmRouteSummary = withContext(Dispatchers.IO) {
    requestOsmTftRouteToCoordinatesBlocking(
        originLatitude,
        originLongitude,
        destinationLatitude,
        destinationLongitude
    )
}

private fun requestOsmTftRouteToCoordinatesBlocking(
    originLatitude: Double,
    originLongitude: Double,
    destinationLatitude: Double,
    destinationLongitude: Double
): OsmRouteSummary {
    require(originLatitude.isFinite() && originLatitude in -90.0..90.0)
    require(originLongitude.isFinite() && originLongitude in -180.0..180.0)
    require(destinationLatitude.isFinite() && destinationLatitude in -90.0..90.0)
    require(destinationLongitude.isFinite() && destinationLongitude in -180.0..180.0)

    val route = requestOsrmRoute(
        originLatitude,
        originLongitude,
        destinationLatitude,
        destinationLongitude
    )
    return addOsmRoutePois(route, ::requestOverpassPois)
}

internal fun addOsmRoutePois(
    route: OsmRouteSummary,
    lookup: (List<PolylinePoint>) -> List<OsmRoutePoi>
): OsmRouteSummary {
    if (route.distanceMeters > MAX_POI_ROUTE_DISTANCE_METERS) {
        return route.copy(pois = emptyList(), poiStatus = OsmPoiStatus.SKIPPED_ROUTE_TOO_LONG)
    }
    val routePoints = EncodedPolyline.decode(route.encodedPolyline)
    if (routeLengthMeters(routePoints) > MAX_POI_ROUTE_DISTANCE_METERS) {
        return route.copy(pois = emptyList(), poiStatus = OsmPoiStatus.SKIPPED_ROUTE_TOO_LONG)
    }
    return try {
        route.copy(
            pois = selectNearestPois(routePoints, lookup(routePoints)),
            poiStatus = OsmPoiStatus.AVAILABLE
        )
    } catch (error: IOException) {
        SmartHubDiagnostics.record("OSM", "Route POI lookup failed")
        route.copy(pois = emptyList(), poiStatus = OsmPoiStatus.UNAVAILABLE)
    } catch (error: JSONException) {
        SmartHubDiagnostics.record("OSM", "Route POI response was invalid")
        route.copy(pois = emptyList(), poiStatus = OsmPoiStatus.UNAVAILABLE)
    }
}

internal fun parseOsrmRoute(json: JSONObject): OsmRouteSummary {
    if (json.optString("code") != "Ok") {
        throw IOException("OSRM did not find a usable route")
    }
    val routes = json.optJSONArray("routes")
        ?: throw JSONException("OSRM response is missing routes")
    if (routes.length() == 0) throw IOException("OSRM did not find a route")

    val route = routes.getJSONObject(0)
    val legs = route.optJSONArray("legs")
        ?: throw JSONException("OSRM response is missing route legs")
    if (legs.length() == 0) throw JSONException("OSRM route has no legs")
    val steps = legs.getJSONObject(0).optJSONArray("steps")
        ?: throw JSONException("OSRM response is missing instructions")
    if (steps.length() == 0) throw JSONException("OSRM route has no instructions")

    val routeSteps = (0 until steps.length()).map { steps.getJSONObject(it) }
    val departureStep = routeSteps.firstOrNull {
        it.optJSONObject("maneuver")?.optString("type") == "depart"
    }
    val nextStep = routeSteps.firstOrNull {
        val type = it.optJSONObject("maneuver")?.optString("type")
        type != "depart" && type != "arrive"
    } ?: routeSteps.firstOrNull {
        it.optJSONObject("maneuver")?.optString("type") != "depart"
    } ?: routeSteps.first()
    val maneuver = nextStep.optJSONObject("maneuver")
        ?: throw JSONException("OSRM maneuver data is incomplete")
    val instruction = describeOsrmManeuver(
        maneuver.optString("type"),
        maneuver.optString("modifier")
    )
    val geometry = route.optString("geometry")
    if (geometry.isBlank()) throw JSONException("OSRM response is missing route geometry")

    return OsmRouteSummary(
        distanceMeters = route.optDouble("distance", Double.NaN)
            .takeIf { it.isFinite() && it >= 0.0 }
            ?: throw JSONException("OSRM route distance is invalid"),
        durationSeconds = route.optDouble("duration", Double.NaN)
            .takeIf { it.isFinite() && it >= 0.0 }
            ?: throw JSONException("OSRM route duration is invalid"),
        firstInstruction = instruction,
        firstStreet = nextStep.optString("name"),
        firstManeuverDistanceMeters = departureStep
            ?.optDouble("distance", Double.NaN)
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?: nextStep.optDouble("distance", Double.NaN)
                .takeIf { it.isFinite() && it >= 0.0 }
            ?: throw JSONException("Distance to the OSRM instruction is invalid"),
        encodedPolyline = geometry,
        pois = emptyList()
    ).also {
        try {
            EncodedPolyline.decode(geometry)
        } catch (_: IllegalArgumentException) {
            throw JSONException("OSRM route geometry is invalid")
        }
    }
}

internal fun parseOverpassPois(json: JSONObject): List<OsmRoutePoi> {
    val elements = json.optJSONArray("elements")
        ?: throw JSONException("Overpass response is missing elements")
    val results = LinkedHashMap<String, OsmRoutePoi>()
    for (index in 0 until elements.length()) {
        val element = elements.optJSONObject(index) ?: continue
        val tags = element.optJSONObject("tags") ?: continue
        val category = when {
            tags.optString("amenity") == "fuel" -> OsmPoiCategory.FUEL
            tags.optString("shop") == "convenience" -> OsmPoiCategory.CONVENIENCE
            else -> continue
        }
        val coordinates = element.optJSONObject("center") ?: element
        val latitude = coordinates.optDouble("lat", Double.NaN)
        val longitude = coordinates.optDouble("lon", Double.NaN)
        if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
            !longitude.isFinite() || longitude !in -180.0..180.0
        ) {
            continue
        }
        val id = element.optString("type") + "/" + element.optString("id")
        results.putIfAbsent(id, OsmRoutePoi(category, latitude, longitude))
    }
    return results.values.toList()
}

internal fun selectNearestPois(
    routePoints: List<PolylinePoint>,
    candidates: List<OsmRoutePoi>
): List<OsmRoutePoi> {
    require(routePoints.size >= 2) { "At least two route points are required" }
    return OsmPoiCategory.values().flatMap { category ->
        candidates.asSequence()
            .filter { it.category == category }
            .distinctBy { "${it.latitude},${it.longitude}" }
            .map { poi -> poi to distanceToRouteMeters(poi, routePoints) }
            .filter { (_, distanceMeters) ->
                distanceMeters <= OVERPASS_CORRIDOR_RADIUS_METERS
            }
            .sortedBy { (_, distanceMeters) -> distanceMeters }
            .map { (poi, _) -> poi }
            .take(MAX_POIS_PER_CATEGORY)
            .toList()
    }
}

internal fun buildOverpassRouteQuery(points: List<PolylinePoint>): String {
    val sampledPoints = sampleOverpassPoints(points)
    val coordinates = sampledPoints.joinToString(",") { point ->
        String.format(
            Locale.US,
            "%.5f,%.5f",
            point.latitudeE5 / 100_000.0,
            point.longitudeE5 / 100_000.0
        )
    }
    return """
        [out:json][timeout:25];
        (
          node(around:$OVERPASS_QUERY_RADIUS_METERS,$coordinates)["amenity"="fuel"];
          way(around:$OVERPASS_QUERY_RADIUS_METERS,$coordinates)["amenity"="fuel"];
          node(around:$OVERPASS_QUERY_RADIUS_METERS,$coordinates)["shop"="convenience"];
          way(around:$OVERPASS_QUERY_RADIUS_METERS,$coordinates)["shop"="convenience"];
        );
        out center;
    """.trimIndent()
}

private fun geocodeOsmDestination(address: String): Pair<Double, Double> {
    enforceNominatimRequestInterval()
    val encodedAddress = URLEncoder.encode(address, Charsets.UTF_8.name())
    val response = getJson(
        "$NOMINATIM_ENDPOINT?format=jsonv2&limit=1&countrycodes=id&q=$encodedAddress"
    ) as? JSONArray ?: throw JSONException("Nominatim did not return a destination list")
    if (response.length() == 0) {
        throw IOException("Destination not found on OpenStreetMap")
    }
    val result = response.getJSONObject(0)
    val latitude = result.optString("lat").toDoubleOrNull()
        ?.takeIf { it.isFinite() && it in -90.0..90.0 }
        ?: throw JSONException("OSM destination latitude is invalid")
    val longitude = result.optString("lon").toDoubleOrNull()
        ?.takeIf { it.isFinite() && it in -180.0..180.0 }
        ?: throw JSONException("OSM destination longitude is invalid")
    return latitude to longitude
}

@Synchronized
private fun enforceNominatimRequestInterval() {
    val now = SystemClock.elapsedRealtime()
    val previousRequestAt = lastNominatimRequestAt
    if (previousRequestAt != null && now - previousRequestAt < 1_000L) {
        throw IOException("Nominatim limits requests to one per second")
    }
    lastNominatimRequestAt = now
}

private fun requestOsrmRoute(
    originLatitude: Double,
    originLongitude: Double,
    destinationLatitude: Double,
    destinationLongitude: Double
): OsmRouteSummary {
    val url = "$OSRM_ENDPOINT/route/v1/driving/" +
        "$originLongitude,$originLatitude;$destinationLongitude,$destinationLatitude" +
        "?overview=full&steps=true&geometries=polyline"
    val response = getJson(url) as? JSONObject
        ?: throw JSONException("OSRM did not return a route object")
    return parseOsrmRoute(response)
}

private fun requestOverpassPois(routePoints: List<PolylinePoint>): List<OsmRoutePoi> {
    val connection = (URL(OVERPASS_ENDPOINT).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 30_000
        requestMethod = "POST"
        doOutput = true
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8")
        setRequestProperty("User-Agent", SMART_HUB_USER_AGENT)
    }
    try {
        val query = URLEncoder.encode(buildOverpassRouteQuery(routePoints), Charsets.UTF_8.name())
        connection.outputStream.bufferedWriter(Charsets.UTF_8).use {
            it.write("data=$query")
        }
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            throw IOException("Overpass membalas HTTP $responseCode")
        }
        val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
            JSONObject(it.readText())
        }
        return parseOverpassPois(response)
    } finally {
        connection.disconnect()
    }
}

private fun getJson(url: String): Any {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        setRequestProperty("Accept", "application/json")
        setRequestProperty("User-Agent", SMART_HUB_USER_AGENT)
    }
    try {
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            throw IOException("Layanan OpenStreetMap membalas HTTP $responseCode")
        }
        val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use {
            it.readText()
        }
        return when (body.trimStart().firstOrNull()) {
            '[' -> JSONArray(body)
            '{' -> JSONObject(body)
            else -> throw JSONException("Respons layanan OpenStreetMap bukan JSON")
        }
    } finally {
        connection.disconnect()
    }
}

private fun sampleOverpassPoints(points: List<PolylinePoint>): List<PolylinePoint> {
    require(points.size >= 2) { "At least two route points are required" }
    val distanceMeters = routeLengthMeters(points)
    if (distanceMeters > MAX_POI_ROUTE_DISTANCE_METERS) {
        throw IllegalArgumentException("The POI corridor query is limited to 50 km")
    }
    val targetCount = minOf(
        MAX_OVERPASS_ROUTE_POINTS,
        maxOf(2, ceil(distanceMeters / OVERPASS_SAMPLE_INTERVAL_METERS).toInt() + 1)
    )
    if (points.size <= targetCount) return points

    val intervalMeters = distanceMeters / (targetCount - 1)
    val sampled = ArrayList<PolylinePoint>(targetCount)
    sampled += points.first()
    var segmentIndex = 1
    var distanceBeforeSegment = 0.0
    var segmentLength = distanceBetween(points[0], points[1])
    for (sampleIndex in 1 until targetCount - 1) {
        val targetDistance = intervalMeters * sampleIndex
        while (segmentIndex < points.lastIndex &&
            distanceBeforeSegment + segmentLength < targetDistance
        ) {
            distanceBeforeSegment += segmentLength
            segmentIndex += 1
            segmentLength = distanceBetween(points[segmentIndex - 1], points[segmentIndex])
        }
        val start = points[segmentIndex - 1]
        val end = points[segmentIndex]
        val fraction = if (segmentLength == 0.0) {
            0.0
        } else {
            ((targetDistance - distanceBeforeSegment) / segmentLength).coerceIn(0.0, 1.0)
        }
        sampled += PolylinePoint(
            latitudeE5 = (start.latitudeE5 +
                (end.latitudeE5 - start.latitudeE5) * fraction).toInt(),
            longitudeE5 = (start.longitudeE5 +
                (end.longitudeE5 - start.longitudeE5) * fraction).toInt()
        )
    }
    sampled += points.last()
    return sampled
}

private fun routeLengthMeters(points: List<PolylinePoint>): Double =
    points.zipWithNext().sumOf { (start, end) -> distanceBetween(start, end) }

private fun distanceBetween(start: PolylinePoint, end: PolylinePoint): Double {
    val startLat = Math.toRadians(start.latitudeE5 / 100_000.0)
    val endLat = Math.toRadians(end.latitudeE5 / 100_000.0)
    val deltaLat = endLat - startLat
    val deltaLon = Math.toRadians((end.longitudeE5 - start.longitudeE5) / 100_000.0)
    val haversine = sin(deltaLat / 2) * sin(deltaLat / 2) +
        cos(startLat) * cos(endLat) * sin(deltaLon / 2) * sin(deltaLon / 2)
    return 2 * EARTH_RADIUS_METERS *
        kotlin.math.asin(sqrt(haversine.coerceIn(0.0, 1.0)))
}

private fun distanceToRouteMeters(
    poi: OsmRoutePoi,
    routePoints: List<PolylinePoint>
): Double {
    val latitudeRadians = Math.toRadians(poi.latitude)
    val poiX = Math.toRadians(poi.longitude) * cos(latitudeRadians) * EARTH_RADIUS_METERS
    val poiY = latitudeRadians * EARTH_RADIUS_METERS
    return routePoints.zipWithNext().minOf { (start, end) ->
        val startLat = Math.toRadians(start.latitudeE5 / 100_000.0)
        val endLat = Math.toRadians(end.latitudeE5 / 100_000.0)
        val startLon = Math.toRadians(start.longitudeE5 / 100_000.0)
        val endLon = Math.toRadians(end.longitudeE5 / 100_000.0)
        val startX = startLon * cos(latitudeRadians) * EARTH_RADIUS_METERS
        val endX = endLon * cos(latitudeRadians) * EARTH_RADIUS_METERS
        val startY = startLat * EARTH_RADIUS_METERS
        val endY = endLat * EARTH_RADIUS_METERS
        val dx = endX - startX
        val dy = endY - startY
        val segmentLengthSquared = dx * dx + dy * dy
        val projection = if (segmentLengthSquared == 0.0) {
            0.0
        } else {
            (((poiX - startX) * dx + (poiY - startY) * dy) /
                segmentLengthSquared).coerceIn(0.0, 1.0)
        }
        val nearestX = startX + projection * dx
        val nearestY = startY + projection * dy
        val deltaX = poiX - nearestX
        val deltaY = poiY - nearestY
        sqrt(deltaX * deltaX + deltaY * deltaY)
    }
}

private fun describeOsrmManeuver(type: String, modifier: String): String = when {
    type == "arrive" -> "Arrive at destination"
    type == "roundabout" || type == "rotary" -> "Enter roundabout"
    type == "merge" -> "Merge onto"
    modifier.contains("left") -> "Turn left"
    modifier.contains("right") -> "Turn right"
    modifier == "straight" -> "Continue straight"
    else -> "Continue"
}

private const val MAX_POIS_PER_CATEGORY = 2
private const val MAX_OVERPASS_ROUTE_POINTS = 500
private const val OVERPASS_SAMPLE_INTERVAL_METERS = 100.0
// Covers the corridor between route samples; candidates are filtered to 100 m locally.
private const val OVERPASS_QUERY_RADIUS_METERS = 112
private const val OVERPASS_CORRIDOR_RADIUS_METERS = 100.0
private const val MAX_POI_ROUTE_DISTANCE_METERS = 50_000.0
private const val EARTH_RADIUS_METERS = 6_371_000.0
internal const val SMART_HUB_USER_AGENT = "SmartHub Android navigation prototype"
private const val NOMINATIM_ENDPOINT = "https://nominatim.openstreetmap.org/search"
private const val OSRM_ENDPOINT = "https://router.project-osrm.org"
private const val OVERPASS_ENDPOINT = "https://overpass-api.de/api/interpreter"

private var lastNominatimRequestAt: Long? = null
