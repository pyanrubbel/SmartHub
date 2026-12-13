package com.pyanrubbel.smarthub

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal const val PHONE_LOCATION_FRESHNESS_MS = 5 * 60_000L

internal fun isFreshPhoneLocation(
    timestampMillis: Long,
    nowMillis: Long,
    maxAgeMillis: Long = PHONE_LOCATION_FRESHNESS_MS
): Boolean =
    timestampMillis > 0 && timestampMillis <= nowMillis &&
        nowMillis - timestampMillis <= maxAgeMillis

internal data class PhoneLocationState(
    val latest: PhoneLocationFix? = null,
    val history: List<PhoneLocationFix> = emptyList(),
    val status: String = "Location not updated",
    val isRefreshing: Boolean = false
)

internal object PhoneLocationTracker {
    private val _state = MutableStateFlow(PhoneLocationState())
    val state = _state.asStateFlow()

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var registeredManager: LocationManager? = null
    private var registeredListener: LocationListener? = null
    private var applicationContext: Context? = null

    suspend fun restore(context: Context) {
        val appContext = context.applicationContext
        val (latest, history) = withContext(Dispatchers.IO) {
            val store = SecureAppStore(appContext)
            store.loadLatestLocation() to store.loadLocationHistory()
        }
        applicationContext = appContext
        _state.update {
            it.copy(
                latest = latest,
                history = history,
                status = latest?.let { "Last location saved" }
                    ?: "No saved location"
            )
        }
    }

    @Synchronized
    fun startForegroundUpdates(context: Context) {
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(LocationManager::class.java)
        val providers = enabledProviders(appContext, manager)
        if (providers.isEmpty()) return
        if (registeredManager === manager && registeredListener != null) return
        stopForegroundUpdates()

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                receiveLocation(appContext, location)
            }
        }
        try {
            providers.forEach { provider ->
                manager.requestLocationUpdates(
                    provider,
                    LOCATION_UPDATE_INTERVAL_MS,
                    LOCATION_UPDATE_MIN_DISTANCE_METERS,
                    listener,
                    Looper.getMainLooper()
                )
            }
            registeredManager = manager
            registeredListener = listener
            applicationContext = appContext
            _state.update { it.copy(status = "Updating location while the app is active") }
        } catch (error: SecurityException) {
            _state.update { it.copy(status = "Location permission is unavailable") }
        }
    }

    @Synchronized
    fun stopForegroundUpdates() {
        val manager = registeredManager
        val listener = registeredListener
        registeredManager = null
        registeredListener = null
        if (manager != null && listener != null) {
            try {
                manager.removeUpdates(listener)
            } catch (error: SecurityException) {
                _state.update { it.copy(status = "Location permission lost; updates stopped") }
            }
        }
    }

    suspend fun refresh(context: Context): PhoneLocationFix {
        _state.update { it.copy(isRefreshing = true, status = "Requesting phone location...") }
        try {
            val location = requestCurrentLocation(context.applicationContext)
            val fix = location.toPhoneLocationFix()
            persistFix(context.applicationContext, fix)
            return fix
        } catch (error: IOException) {
            _state.update { it.copy(status = error.message ?: "Phone location is unavailable") }
            throw error
        } catch (error: SecurityException) {
            _state.update { it.copy(status = "Location permission is unavailable") }
            throw error
        } finally {
            _state.update { it.copy(isRefreshing = false) }
        }
    }

    private fun receiveLocation(context: Context, location: Location) {
        recordLocationFromNavigation(context, location)
    }

    fun recordLocationFromNavigation(context: Context, location: Location): PhoneLocationFix {
        val fix = location.toPhoneLocationFix()
        ioScope.launch {
            persistFix(context.applicationContext, fix)
        }
        return fix
    }

    private suspend fun persistFix(context: Context, fix: PhoneLocationFix) {
        try {
            val history = withContext(Dispatchers.IO) {
                SecureAppStore(context).appendLocation(fix)
            }
            _state.update {
                it.copy(
                    latest = fix,
                    history = history,
                    status = "Location saved on phone"
                )
            }
            if (!isFreshPhoneLocation(fix.timestampMillis, System.currentTimeMillis())) {
                _state.update {
                    it.copy(status = "Location saved, but too old or invalid to sync")
                }
                return
            }
            val bleQueued = SmartHubBleClient.sendPhoneLocation(fix)
            val wifiScheduled = syncLocationOverLocalWifi(fix, bleQueued)
            if (!bleQueued && !wifiScheduled) {
                _state.update {
                    it.copy(status = "Location saved on phone")
                }
            }
        } catch (error: IOException) {
            _state.update { it.copy(status = "Location received but could not be saved") }
        }
    }

    fun syncLatestToEsp32() {
        val latest = _state.value.latest ?: return
        if (!isFreshPhoneLocation(latest.timestampMillis, System.currentTimeMillis())) {
            _state.update {
                it.copy(status = "Saved phone location is too old or invalid to sync")
            }
            return
        }
        val bleQueued = SmartHubBleClient.sendPhoneLocation(latest)
        if (!bleQueued) {
            syncLocationOverLocalWifi(latest, bleQueued = false)
        }
    }

    private fun syncLocationOverLocalWifi(
        fix: PhoneLocationFix,
        bleQueued: Boolean
    ): Boolean {
        val context = applicationContext ?: return false
        if (!hasLocalNetworkPermission(context)) {
            return false
        }
        val session = SmartHubBleClient.currentLocalWifiSession() ?: return false
        ioScope.launch {
            try {
                postLocalPhoneLocation(session, fix)
                _state.update {
                    it.copy(status = "Location saved; synced to ESP32 over Wi-Fi")
                }
            } catch (error: IOException) {
                SmartHubDiagnostics.record("Lokasi", "Wi-Fi sync to ESP32 failed")
                val reason = error.message ?: "connection error"
                _state.update {
                    it.copy(
                        status = if (bleQueued) {
                            "Wi-Fi failed ($reason); location queued over BLE"
                        } else {
                            "Location saved; Wi-Fi sync failed ($reason)"
                        }
                    )
                }
            } catch (error: SecurityException) {
                _state.update {
                    it.copy(
                        status = if (bleQueued) {
                            "Local network permission required; location queued over BLE"
                        } else {
                            "Location saved; local network permission required"
                        }
                    )
                }
            } finally {
                session.clear()
            }
        }
        return true
    }

    private fun enabledProviders(
        context: Context,
        manager: LocationManager
    ): List<String> {
        val hasFinePermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarsePermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasFinePermission && !hasCoarsePermission) return emptyList()

        return buildList {
            if (hasFinePermission && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
            }
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
            }
        }
    }
}

private suspend fun requestCurrentLocation(context: Context): Location =
    withContext(Dispatchers.Main.immediate) {
        val manager = context.getSystemService(LocationManager::class.java)
        val providers = PhoneLocationTracker.run {
            val fineGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val coarseGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            if (!fineGranted && !coarseGranted) {
                throw SecurityException("Location permission has not been granted")
            }
            buildList {
                if (fineGranted && manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    add(LocationManager.GPS_PROVIDER)
                }
                if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    add(LocationManager.NETWORK_PROVIDER)
                }
            }
        }
        if (providers.isEmpty()) {
            throw IOException("Turn on Location services or phone Wi-Fi")
        }

        suspendCancellableCoroutine { continuation ->
            var providerIndex = 0
            var cancellationSignal: CancellationSignal? = null
            continuation.invokeOnCancellation { cancellationSignal?.cancel() }

            fun requestNextProvider() {
                if (!continuation.isActive) return
                if (providerIndex >= providers.size) {
                    continuation.resumeWithException(
                        IOException("Phone location unavailable; pull to refresh and try again")
                    )
                    return
                }

                val provider = providers[providerIndex++]
                val signal = CancellationSignal()
                cancellationSignal = signal
                try {
                    manager.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                        if (location != null) continuation.resume(location)
                        else requestNextProvider()
                    }
                } catch (error: SecurityException) {
                    continuation.resumeWithException(error)
                }
            }

            requestNextProvider()
        }
    }

private fun Location.toPhoneLocationFix() = PhoneLocationFix(
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracy,
    timestampMillis = time,
    source = if (provider == LocationManager.GPS_PROVIDER) "gps" else "network"
)

private const val LOCATION_UPDATE_INTERVAL_MS = 60_000L
private const val LOCATION_UPDATE_MIN_DISTANCE_METERS = 50f
