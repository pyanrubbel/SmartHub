package com.pyanrubbel.smarthub

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.abs
import com.pyanrubbel.smarthub.ui.theme.SmartHubSuccess

internal data class WeatherSummary(
    val condition: String,
    val temperatureCelsius: Double,
    val rainProbabilityPercent: Int
)

internal data class WeatherPresentation(
    val weather: WeatherSummary? = null,
    val status: String = "Weather not loaded",
    val updatedAtMillis: Long? = null
)

internal object WeatherPresentationStore {
    private val _state = MutableStateFlow(WeatherPresentation())
    val state = _state.asStateFlow()

    fun publish(weather: WeatherSummary?, status: String, updatedAtMillis: Long?) {
        _state.value = WeatherPresentation(weather, status, updatedAtMillis)
    }
}

@Composable
internal fun WeatherCard(
    showCard: Boolean = true,
    compactSummary: Boolean = false,
    refreshLocation: PhoneLocationFix? = null,
    isExternalRefreshPending: Boolean = false,
    onRefreshComplete: () -> Unit = {}
) {
    val context = LocalContext.current
    val bleState by SmartHubBleClient.state.collectAsState()
    val phoneLocationState by PhoneLocationTracker.state.collectAsState()
    var weather by remember { mutableStateOf<WeatherSummary?>(null) }
    var weatherFetchedAt by remember { mutableStateOf<Long?>(null) }
    var weatherUpdatedAtMillis by remember { mutableStateOf<Long?>(null) }
    var status by remember { mutableStateOf("Weather not loaded") }
    var isLoading by remember { mutableStateOf(false) }
    var lastAutomaticFetchAt by remember { mutableStateOf(0L) }
    var locationName by remember { mutableStateOf("Location unavailable") }
    var currentTimeMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    val latestLocation = phoneLocationState.latest
    val locationLookupKey = latestLocation?.let {
        "${"%.3f".format(Locale.US, it.latitude)},${"%.3f".format(Locale.US, it.longitude)}"
    }

    LaunchedEffect(weather, status, weatherUpdatedAtMillis) {
        WeatherPresentationStore.publish(weather, status, weatherUpdatedAtMillis)
    }

    LaunchedEffect(locationLookupKey) {
        val fix = latestLocation
        if (fix == null) {
            locationName = "Location unavailable"
            return@LaunchedEffect
        }
        locationName = "Finding location..."
        try {
            locationName = lookupOsmLocationName(fix.latitude, fix.longitude)
                ?: "Place name unavailable"
        } catch (error: IOException) {
            locationName = "Place name unavailable"
            SmartHubDiagnostics.record("Lokasi", "Reverse geocoding failed: ${error.message}")
        } catch (_: JSONException) {
            locationName = "Place name unavailable"
            SmartHubDiagnostics.record("Lokasi", "Invalid reverse geocoding response")
        }
    }

    LaunchedEffect(latestLocation?.timestampMillis) {
        if (latestLocation == null) return@LaunchedEffect
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(60_000)
        }
    }

    LaunchedEffect(
        phoneLocationState.latest?.timestampMillis,
        isExternalRefreshPending
    ) {
        val fix = phoneLocationState.latest ?: return@LaunchedEffect
        if (isExternalRefreshPending) return@LaunchedEffect
        val now = System.currentTimeMillis()
        if (!isFreshPhoneLocation(fix.timestampMillis, now, MAX_AUTOMATIC_WEATHER_LOCATION_AGE_MS)) {
            status = "Saved location is old or invalid; refresh your phone location"
            return@LaunchedEffect
        }
        if (isLoading || now - lastAutomaticFetchAt < AUTOMATIC_WEATHER_REFRESH_MS) {
            return@LaunchedEffect
        }

        isLoading = true
        status = "Updating weather from your phone location..."
        try {
            weather = requestWeather(fix.latitude, fix.longitude)
            weatherFetchedAt = SystemClock.elapsedRealtime()
            weatherUpdatedAtMillis = System.currentTimeMillis()
            lastAutomaticFetchAt = now
            status = "Weather updated"
        } catch (error: IOException) {
            status = "Could not load weather: ${error.message ?: "connection error"}"
            SmartHubDiagnostics.record("Cuaca", "Automatic weather request failed")
        } catch (error: JSONException) {
            status = "Could not read the weather response"
            SmartHubDiagnostics.record("Cuaca", "Invalid automatic weather response")
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(weather, weatherFetchedAt, bleState.isConnected) {
        val currentWeather = weather ?: return@LaunchedEffect
        if (bleState.isConnected) {
            if (!canResendWeather(weatherFetchedAt, SystemClock.elapsedRealtime())) {
                status = "Weather is too old to send to ESP32; refresh weather"
                return@LaunchedEffect
            }
            SmartHubBleClient.sendWeather(
                condition = currentWeather.condition,
                temperatureCelsius = currentWeather.temperatureCelsius,
                rainProbabilityPercent = currentWeather.rainProbabilityPercent
            )
        }
    }

    LaunchedEffect(refreshLocation?.timestampMillis) {
        val fix = refreshLocation ?: return@LaunchedEffect
        isLoading = true
        val startedAt = System.currentTimeMillis()
        lastAutomaticFetchAt = startedAt
        status = "Refreshing weather and location..."
        try {
            weather = requestWeather(fix.latitude, fix.longitude)
            weatherFetchedAt = SystemClock.elapsedRealtime()
            weatherUpdatedAtMillis = System.currentTimeMillis()
            status = ""
            SmartHubDiagnostics.record("Cuaca", "Manual weather refresh succeeded")
        } catch (error: IOException) {
            status = "Could not load weather: ${error.message ?: "connection error"}"
            SmartHubDiagnostics.record("Cuaca", "Manual weather refresh failed")
        } catch (_: JSONException) {
            status = "Could not read the weather response"
            SmartHubDiagnostics.record("Cuaca", "Invalid manual weather response")
        } finally {
            isLoading = false
            onRefreshComplete()
        }
    }

    if (compactSummary) {
        HomeWeatherSummary(
            weather = weather,
            status = status,
            locationName = locationName,
            locationTimestampMillis = latestLocation?.timestampMillis,
            weatherUpdatedAtMillis = weatherUpdatedAtMillis,
            currentTimeMillis = currentTimeMillis
        )
    } else if (showCard) {
        HubCard(modifier = Modifier.fillMaxWidth()) {
            WeatherCardContent(
                weather = weather,
                status = status,
                updatedAtMillis = weatherUpdatedAtMillis,
                currentTimeMillis = currentTimeMillis,
                embedded = false
            )
        }
    } else {
        WeatherCardContent(
            weather = weather,
            status = status,
            updatedAtMillis = weatherUpdatedAtMillis,
            currentTimeMillis = currentTimeMillis,
            embedded = true
        )
    }
}

internal fun canResendWeather(fetchedAt: Long?, now: Long): Boolean =
    fetchedAt != null && fetchedAt >= 0 && fetchedAt <= now &&
        now - fetchedAt < WEATHER_RESEND_MAX_AGE_MS

@Composable
private fun HomeWeatherSummary(
    weather: WeatherSummary?,
    status: String,
    locationName: String,
    locationTimestampMillis: Long?,
    weatherUpdatedAtMillis: Long?,
    currentTimeMillis: Long
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(0.9f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmartHubGlyph(
                    SmartHubIcon.Weather,
                    MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        weather?.let {
                            "${"%.1f".format(Locale.getDefault(), it.temperatureCelsius)} °C"
                        } ?: "-- °C",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1
                    )
                    Text(
                        weather?.condition ?: "Weather unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        weatherUpdatedAtMillis?.let {
                            "Open-Meteo · ${formatRelativeLocationAge(it, currentTimeMillis)}"
                        } ?: "Open-Meteo · Not updated",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.weight(1.1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmartHubGlyph(
                    SmartHubIcon.Location,
                    MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        locationName,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        locationTimestampMillis?.let {
                            formatRelativeLocationAge(it, currentTimeMillis)
                        } ?: "Not updated",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        Text(
            status,
            style = MaterialTheme.typography.bodySmall,
            color = when {
                status.startsWith("Could not", ignoreCase = true) ->
                    MaterialTheme.colorScheme.error
                status.contains("too old", ignoreCase = true) ->
                    MaterialTheme.colorScheme.tertiary
                status.contains("updated", ignoreCase = true) -> SmartHubSuccess
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun formatRelativeLocationAge(timestampMillis: Long, nowMillis: Long): String {
    if (timestampMillis <= 0L) return "Not updated"
    if (timestampMillis > nowMillis) return "Invalid location time"
    val ageMillis = nowMillis - timestampMillis
    return when {
        ageMillis < 60_000L -> "Just now"
        ageMillis < 60 * 60 * 1000L -> "${ageMillis / 60_000L} min ago"
        ageMillis < 24 * 60 * 60 * 1000L -> "${ageMillis / (60 * 60 * 1000L)} hr ago"
        else -> {
            val days = ageMillis / (24 * 60 * 60 * 1000L)
            "$days ${if (days == 1L) "day" else "days"} ago"
        }
    }
}

@Composable
private fun WeatherCardContent(
    weather: WeatherSummary?,
    status: String,
    updatedAtMillis: Long?,
    currentTimeMillis: Long,
    embedded: Boolean
) {
    Column(
        modifier = if (embedded) Modifier else Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "NEARBY WEATHER",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        if (weather == null) {
            Text("No weather reading yet", style = MaterialTheme.typography.bodyLarge)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "${"%.1f".format(Locale.getDefault(), weather.temperatureCelsius)}°",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(weather.condition, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Rain chance ${weather.rainProbabilityPercent}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                updatedAtMillis?.let {
                    "Open-Meteo · Updated ${formatRelativeLocationAge(it, currentTimeMillis)}"
                } ?: "Open-Meteo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (status.isNotBlank()) {
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    status.startsWith("Could not", ignoreCase = true) ||
                        status.contains("too old", ignoreCase = true) ||
                        status.contains("invalid", ignoreCase = true) ->
                        MaterialTheme.colorScheme.error
                    status.contains("updated", ignoreCase = true) -> SmartHubSuccess
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Text(
            "Weather updates automatically when phone location is available (at most every 30 minutes). " +
                "Open-Meteo provides weather; Photon resolves the place name from coordinates.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private const val AUTOMATIC_WEATHER_REFRESH_MS = 30 * 60 * 1000L
internal const val WEATHER_RESEND_MAX_AGE_MS = 60 * 60 * 1000L
private const val MAX_AUTOMATIC_WEATHER_LOCATION_AGE_MS = 60 * 60 * 1000L

private suspend fun requestWeather(
    latitude: Double,
    longitude: Double
): WeatherSummary = withContext(Dispatchers.IO) {
    val lat = "%.2f".format(Locale.US, latitude)
    val lon = "%.2f".format(Locale.US, longitude)
    val url = URL(
        "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code" +
            "&hourly=precipitation_probability&forecast_days=1&timezone=auto"
    )
    val connection = url.openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 10_000
    connection.requestMethod = "GET"
    connection.setRequestProperty("Accept", "application/json")

    try {
        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            throw IOException("Weather server returned HTTP $responseCode")
        }

        val json = connection.inputStream.bufferedReader().use {
            JSONObject(it.readText())
        }
        parseWeather(json)
    } finally {
        connection.disconnect()
    }
}

private fun parseWeatherTime(value: String): LocalDateTime =
    try {
        LocalDateTime.parse(value)
    } catch (error: DateTimeParseException) {
        throw JSONException("Forecast time is invalid: ${error.message}")
    }

internal fun parseWeather(json: JSONObject): WeatherSummary {
    val current = json.getJSONObject("current")
    val hourly = json.getJSONObject("hourly")
    val times = hourly.getJSONArray("time")
    val probabilities = hourly.getJSONArray("precipitation_probability")
    val currentTime = parseWeatherTime(current.getString("time"))
    if (times.length() == 0 || times.length() != probabilities.length()) {
        throw JSONException("Hourly forecast data is incomplete")
    }

    var nearestIndex = 0
    var nearestDifference = Long.MAX_VALUE
    for (index in 0 until times.length()) {
        val forecastTime = parseWeatherTime(times.getString(index))
        val difference = abs(Duration.between(currentTime, forecastTime).toMinutes())
        if (difference < nearestDifference) {
            nearestDifference = difference
            nearestIndex = index
        }
    }

    if (probabilities.isNull(nearestIndex)) {
        throw JSONException("Rain probability is unavailable")
    }
    val probability = (probabilities.get(nearestIndex) as? Number)?.toDouble()
        ?: throw JSONException("Rain probability is not numeric")
    if (!probability.isFinite() || probability !in 0.0..100.0 ||
        probability != probability.toInt().toDouble()
    ) {
        throw JSONException("Rain probability is out of range")
    }
    val temperature = current.getDouble("temperature_2m")
    if (!temperature.isFinite() || temperature !in -80.0..80.0) {
        throw JSONException("Temperature is out of range")
    }

    return WeatherSummary(
        condition = describeWeatherCode(current.getInt("weather_code")),
        temperatureCelsius = temperature,
        rainProbabilityPercent = probability.toInt()
    )
}

private fun describeWeatherCode(code: Int): String = when (code) {
    0 -> "Clear"
    1 -> "Mainly clear"
    2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    in 51..57 -> "Drizzle"
    in 61..67 -> "Rain"
    in 71..77 -> "Snow"
    in 80..82 -> "Rain showers"
    in 95..99 -> "Thunderstorm"
    else -> "Weather conditions available"
}
