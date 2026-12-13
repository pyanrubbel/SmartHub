package com.pyanrubbel.smarthub

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.pyanrubbel.smarthub.ui.theme.SmartHubSuccess
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONException
import java.io.IOException
import java.util.Locale

@Composable
internal fun NavigationCards(
    isVisible: Boolean = true,
    onCurrentLocation: (PhoneLocationFix) -> Unit
) {
    val context = LocalContext.current
    val locationManager = remember(context) {
        context.getSystemService(LocationManager::class.java)
    }
    val scope = rememberCoroutineScope()
    var destination by remember { mutableStateOf("") }
    var selectedPlace by remember { mutableStateOf<GooglePlaceSuggestion?>(null) }
    var suggestions by remember { mutableStateOf<List<GooglePlaceSuggestion>>(emptyList()) }
    var suggestionStatus by remember { mutableStateOf("") }
    var pendingPlace by remember { mutableStateOf<GooglePlaceSuggestion?>(null) }
    var suggestionsExpanded by remember { mutableStateOf(false) }
    var googleRoute by remember { mutableStateOf<GoogleRouteSummary?>(null) }
    var googleStatus by remember { mutableStateOf("Route not calculated") }
    var isLoading by remember { mutableStateOf(false) }
    var pendingPermissionAction by remember { mutableStateOf(false) }
    val bleState by SmartHubBleClient.state.collectAsState()

    fun calculateRoute(
        location: Location,
        place: GooglePlaceSuggestion? = null
    ) {
        if (!location.hasAccuracy() ||
            location.accuracy > MAX_ROUTE_LOCATION_ACCURACY_METERS
        ) {
            googleStatus = "Location is too imprecise (±${location.accuracy.toInt()} m). " +
                    "Enable precise location and try outdoors."
            SmartHubDiagnostics.record("Navigation", "Location accuracy exceeds the limit")
            isLoading = false
            return
        }

        val address = destination.trim()
        if (address.isBlank()) {
            googleStatus = "Enter a destination first"
            isLoading = false
            return
        }

        val locationFix = PhoneLocationTracker.recordLocationFromNavigation(context, location)
        onCurrentLocation(locationFix)

        scope.launch {
            try {
                googleStatus = "Calculating Google Maps route..."
                SmartHubDiagnostics.record("Maps", "Calculating Google route")
                googleRoute = requestGoogleRoute(
                    location.latitude,
                    location.longitude,
                    address,
                    place?.placeId
                )
                googleStatus = "Route calculated"
                SmartHubDiagnostics.record("Maps", "Route calculated")
            } catch (error: IOException) {
                googleStatus = "Could not get route: ${error.message ?: "connection error"}"
                SmartHubDiagnostics.record("Maps", "Could not get route")
            } catch (error: JSONException) {
                googleStatus = "Could not read route data: ${error.message ?: "invalid format"}"
                SmartHubDiagnostics.record("Maps", "Invalid route response")
            } catch (error: IllegalArgumentException) {
                googleStatus = "Could not process route: ${error.message ?: "invalid data"}"
                SmartHubDiagnostics.record("Maps", "Could not process route")
            } finally {
                isLoading = false
            }
        }
    }

    fun requestLocation(
        useGps: Boolean,
        place: GooglePlaceSuggestion? = null
    ) {
        val candidateProviders = buildList {
            if (useGps) add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.filter { locationProvider ->
            locationProvider in locationManager.allProviders &&
                locationManager.isProviderEnabled(locationProvider)
        }

        fun useRecentLastKnownLocation() {
            val nowNanos = SystemClock.elapsedRealtimeNanos()
            val lastKnown = locationManager.allProviders
                .mapNotNull { locationProvider ->
                    try {
                        locationManager.getLastKnownLocation(locationProvider)
                    } catch (_: SecurityException) {
                        null
                    }
                }
                .filter { location ->
                    location.hasAccuracy() &&
                        location.accuracy <= MAX_ROUTE_LOCATION_ACCURACY_METERS &&
                        nowNanos - location.elapsedRealtimeNanos in 0..MAX_LAST_KNOWN_AGE_NANOS
                }
                .maxByOrNull { it.elapsedRealtimeNanos }

            if (lastKnown != null) {
                calculateRoute(lastKnown, place)
            } else {
                googleStatus = if (candidateProviders.isEmpty()) {
                    "No location provider is active. Turn on Location services and phone GPS."
                } else {
                    "GPS and network location have not obtained an accurate fix. " +
                        "Enable precise location and try outdoors."
                }
                SmartHubDiagnostics.record(
                    "Navigation",
                    if (candidateProviders.isEmpty()) {
                        "Location provider unavailable"
                    } else {
                        "Accurate location not available"
                    }
                )
                isLoading = false
            }
        }

        fun requestFromProvider(index: Int) {
            if (index >= candidateProviders.size) {
                useRecentLastKnownLocation()
                return
            }

            val locationProvider = candidateProviders[index]
            googleStatus = if (locationProvider == LocationManager.GPS_PROVIDER) {
                "Searching for a GPS fix..."
            } else {
                "No GPS fix yet; trying network location..."
            }
            try {
                locationManager.getCurrentLocation(
                    locationProvider,
                    CancellationSignal(),
                    context.mainExecutor
                ) { location ->
                    if (location != null &&
                        location.hasAccuracy() &&
                        location.accuracy <= MAX_ROUTE_LOCATION_ACCURACY_METERS
                    ) {
                        SmartHubDiagnostics.record("Navigation", "Accurate location obtained")
                        calculateRoute(location, place)
                    } else {
                        SmartHubDiagnostics.record(
                            "Navigation",
                            "Provider did not return a sufficiently accurate location"
                        )
                        requestFromProvider(index + 1)
                    }
                }
            } catch (_: SecurityException) {
                requestFromProvider(index + 1)
            }
        }

        if (candidateProviders.isEmpty()) useRecentLastKnownLocation()
        else requestFromProvider(0)
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val pending = pendingPermissionAction
        val place = pendingPlace
        pendingPermissionAction = false
        pendingPlace = null
        val hasFineLocation = results[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val hasCoarseLocation = results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (pending && (hasFineLocation || hasCoarseLocation)) {
            requestLocation(hasFineLocation, place)
        } else if (pending) {
            googleStatus = "Location permission is required to calculate a route"
            isLoading = false
        }
    }

    fun startRoute(place: GooglePlaceSuggestion? = selectedPlace) {
        if (isLoading) return
        if (destination.isBlank() && place == null) {
            googleStatus = "Enter a destination first"
            return
        }
        googleRoute = null
        suggestionsExpanded = false
        isLoading = true
        pendingPermissionAction = true
        pendingPlace = place
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFineLocation || hasCoarseLocation) {
            pendingPermissionAction = false
            pendingPlace = null
            requestLocation(hasFineLocation, place)
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(destination, selectedPlace, isVisible) {
        suggestions = emptyList()
        suggestionsExpanded = false
        val query = destination.trim()
        if (!isVisible || selectedPlace != null || query.length < 3) {
            suggestionStatus = ""
            return@LaunchedEffect
        }
        suggestionStatus = "Waiting to search..."
        delay(1_000)
        if (isLoading) return@LaunchedEffect
        suggestionStatus = "Searching Google Maps..."
        try {
            val results = searchGooglePlaces(query, PhoneLocationTracker.state.value.latest)
            if (!isLoading) {
                suggestions = results
                suggestionsExpanded = results.isNotEmpty()
                suggestionStatus = if (results.isEmpty()) "No places found" else "Select a place"
            }
        } catch (error: IOException) {
            suggestionStatus = "Search failed: ${error.message ?: "connection error"}"
            SmartHubDiagnostics.record("Maps", "Place search failed")
        } catch (error: JSONException) {
            suggestionStatus = "Invalid Google Places response"
            SmartHubDiagnostics.record("Maps", "Invalid place search response")
        }
    }

    HubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "DESTINATION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            Box {
                OutlinedTextField(
                    value = destination,
                    onValueChange = {
                        if (destination != it) {
                            googleRoute = null
                            selectedPlace = null
                            suggestions = emptyList()
                            suggestionsExpanded = false
                            suggestionStatus = ""
                            googleStatus = "Destination changed; recalculate the route"
                            SmartHubDiagnostics.record(
                                "Navigation",
                                "Destination changed; previous route cleared"
                            )
                        }
                        destination = it
                    },
                    label = { Text("Search an address or place") },
                    singleLine = true,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("navigation-destination")
                )
                DropdownMenu(
                    expanded = suggestionsExpanded,
                    onDismissRequest = { suggestionsExpanded = false },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    suggestions.forEach { place ->
                        DropdownMenuItem(
                            enabled = !isLoading,
                            text = {
                                Text(place.description)
                            },
                            onClick = {
                                selectedPlace = place
                                destination = place.description
                                suggestionsExpanded = false
                                suggestions = emptyList()
                                suggestionStatus = "Place selected"
                            }
                        )
                    }
                }
            }
            if (suggestionStatus.isNotBlank()) {
                Text(suggestionStatus, style = MaterialTheme.typography.bodySmall)
            }
            GoogleMapsAttribution()
            Button(
                onClick = { startRoute() },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLoading) "Working..." else "Calculate Google route")
            }
            Text(
                googleStatus,
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    isLoading -> MaterialTheme.colorScheme.secondary
                    googleRoute != null -> SmartHubSuccess
                    googleStatus.contains("failed", ignoreCase = true) ||
                        googleStatus.startsWith("Could not", ignoreCase = true) ->
                        MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            googleRoute?.let { route ->
                HubCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    borderColor = MaterialTheme.colorScheme.outlineVariant
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "GOOGLE MAPS ROUTE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            route.firstInstruction,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 3
                        )
                        Text(
                            "Next instruction in ${formatDistance(route.firstManeuverDistanceMeters)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "DISTANCE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    formatDistance(route.distanceMeters),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "TIME",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    formatDuration(route.durationSeconds),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        val queued = SmartHubBleClient.sendGoogleNavigation(route)
                        SmartHubDiagnostics.record(
                            "Maps",
                            if (queued) "Google route queued over Bluetooth"
                            else "Could not send Google route"
                        )
                    },
                    enabled = bleState.isConnected && !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send route to ESP32")
                }
                Text(bleState.transferStatus, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Requires updated ESP32 firmware. This is a route snapshot, not continuous navigation.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                "Automatic search sends your destination and, when available, an approximate phone location to Google. " +
                    "Route calculation sends your precise phone location. Google Maps API quota applies. " +
                    "Do not rely on this prototype while riding.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun GoogleMapsAttribution() {
    Image(
        painter = painterResource(R.drawable.google_maps_attribution),
        contentDescription = "Google Maps",
        modifier = Modifier.background(Color.White)
            .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 5.dp)
            .height(18.dp)
    )
}

private const val MAX_ROUTE_LOCATION_ACCURACY_METERS = 150f
private const val MAX_LAST_KNOWN_AGE_NANOS = 15_000_000_000L

private fun formatDistance(meters: Double): String =
    if (meters < 1_000) {
        "${meters.toInt()} m"
    } else {
        String.format(Locale.getDefault(), "%.1f km", meters / 1_000)
    }

private fun formatDuration(seconds: Double): String {
    val totalMinutes = (seconds / 60).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "$minutes min"
}
