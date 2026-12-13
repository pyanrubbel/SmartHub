package com.pyanrubbel.smarthub

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.ArrayDeque
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

private const val MAX_ROUTE_POIS = 4
private const val MAX_POIS_PER_CATEGORY = 2
private const val MAX_NAVIGATION_TEXT_BYTES = 63
private const val MAX_FIRMWARE_NUMBER = 2_147_483_647.0
private const val PHONE_NETWORK_BUFFER_BYTES = 64
private const val WEATHER_CONDITION_BUFFER_BYTES = 48
private const val MEDIA_TITLE_BUFFER_BYTES = 64
private const val MEDIA_DETAILS_BUFFER_BYTES = 96
private const val NOTIFICATION_SOURCE_BUFFER_BYTES = 32
private const val NOTIFICATION_TITLE_BUFFER_BYTES = 64
private const val NOTIFICATION_BODY_BUFFER_BYTES = 128

internal fun fitsFirmwareTextBuffer(text: String, bufferCapacity: Int): Boolean {
    require(bufferCapacity > 0) { "Firmware text buffer must be positive" }
    return text.toByteArray(StandardCharsets.UTF_8).size < bufferCapacity
}

internal fun buildLocalWifiConfigPayload(ssid: String, password: String): ByteArray? {
    val ssidBytes = ssid.toByteArray(StandardCharsets.UTF_8)
    val passwordBytes = password.toByteArray(StandardCharsets.UTF_8)
    if (ssidBytes.size !in 1..32 ||
        passwordBytes.size !in 8..63 ||
        ssid.any { Character.isISOControl(it) } ||
        password.any { Character.isISOControl(it) }
    ) {
        return null
    }

    return JSONObject()
        .put("ssid", ssid)
        .put("password", password)
        .toString()
        .toByteArray(StandardCharsets.UTF_8)
        .takeIf { it.size <= SmartHubBleProtocol.MAX_MESSAGE_BYTES }
}

internal fun buildPhoneLocationPayload(fix: PhoneLocationFix): ByteArray? {
    if (!fix.latitude.isFinite() || fix.latitude !in -90.0..90.0 ||
        !fix.longitude.isFinite() || fix.longitude !in -180.0..180.0 ||
        !fix.accuracyMeters.isFinite() || fix.accuracyMeters < 0f ||
        fix.timestampMillis < 0 ||
        fix.source !in setOf("gps", "network")
    ) {
        return null
    }

    return JSONObject()
        .put("lat", fix.latitude)
        .put("lon", fix.longitude)
        .put("accuracy_m", fix.accuracyMeters.toDouble())
        .put("time_ms", fix.timestampMillis)
        .put("source", fix.source)
        .toString()
        .toByteArray(StandardCharsets.UTF_8)
        .takeIf { it.size <= SmartHubBleProtocol.MAX_MESSAGE_BYTES }
}

internal fun localWifiStatusText(payload: ByteArray): String {
    val response = try {
        JSONObject(String(payload, StandardCharsets.UTF_8))
    } catch (_: JSONException) {
        return "Invalid Wi-Fi status"
    }
    if (!response.has("w")) return "ESP32 firmware does not support local Wi-Fi"
    return when (response.optInt("w", -1)) {
        0 -> "Not configured"
        1 -> "Connecting to local network..."
        2 -> "Connected to local Wi-Fi"
        3 -> "Connection failed; check the SSID and password"
        4 -> "Connection lost; retrying"
        else -> "Invalid Wi-Fi status"
    }
}

internal fun buildOsmNavigationPayload(route: OsmRouteSummary): ByteArray? =
    buildNavigationPayload(route, "OpenStreetMap/OSRM")

internal fun buildGoogleNavigationPayload(route: GoogleRouteSummary): ByteArray? =
    buildNavigationPayload(
        OsmRouteSummary(
            distanceMeters = route.distanceMeters,
            durationSeconds = route.durationSeconds,
            firstInstruction = route.firstInstruction,
            firstStreet = route.firstStreet,
            firstManeuverDistanceMeters = route.firstManeuverDistanceMeters,
            encodedPolyline = route.encodedPolyline,
            pois = emptyList()
        ),
        "Google Maps"
    )

private fun buildNavigationPayload(route: OsmRouteSummary, source: String): ByteArray? {
    if (route.pois.size > MAX_ROUTE_POIS ||
        !route.distanceMeters.isFinite() ||
        route.distanceMeters !in 0.0..MAX_FIRMWARE_NUMBER ||
        !route.durationSeconds.isFinite() ||
        route.durationSeconds !in 0.0..MAX_FIRMWARE_NUMBER ||
        !route.firstManeuverDistanceMeters.isFinite() ||
        route.firstManeuverDistanceMeters !in 0.0..MAX_FIRMWARE_NUMBER ||
        route.firstInstruction.isBlank() ||
        !fitsFirmwareTextBuffer(route.firstInstruction, MAX_NAVIGATION_TEXT_BYTES + 1) ||
        !fitsFirmwareTextBuffer(route.firstStreet, MAX_NAVIGATION_TEXT_BYTES + 1) ||
        OsmPoiCategory.values().any { category ->
            route.pois.count { it.category == category } > MAX_POIS_PER_CATEGORY
        } ||
        route.pois.any {
            !it.latitude.isFinite() || it.latitude !in -90.0..90.0 ||
                !it.longitude.isFinite() || it.longitude !in -180.0..180.0
        }
    ) {
        return null
    }
    val pois = JSONArray()
    route.pois.forEach { poi ->
        pois.put(
            JSONObject()
                .put("category", poi.category.wireValue)
                .put("latitude", poi.latitude)
                .put("longitude", poi.longitude)
        )
    }
    val polyline = try {
        EncodedPolyline.limitPoints(
            route.encodedPolyline,
            SmartHubBleProtocol.MAX_ROUTE_POINTS
        )
    } catch (_: IllegalArgumentException) {
        return null
    }
    val payload = JSONObject()
        .put("source", source)
        .put("distance_m", route.distanceMeters)
        .put("duration_s", route.durationSeconds)
        .put(
            "next",
            JSONObject()
                .put("instruction", route.firstInstruction)
                .put("street", route.firstStreet)
                .put("distance_m", route.firstManeuverDistanceMeters)
        )
        .put("pois", pois)
        .put("polyline", polyline)
        .toString()
        .toByteArray(StandardCharsets.UTF_8)
    return payload.takeIf { it.size <= SmartHubBleProtocol.MAX_MESSAGE_BYTES }
}

internal enum class LocalWifiReachability { UNVERIFIED, REACHABLE, UNREACHABLE }

internal const val LOCAL_WIFI_OBSERVATION_FRESHNESS_MS = 60_000L

internal fun isFreshLocalWifiObservation(observedAt: Long?, now: Long): Boolean =
    observedAt != null && now >= observedAt &&
        now - observedAt < LOCAL_WIFI_OBSERVATION_FRESHNESS_MS

internal data class BleClientState(
    val status: String = "Not connected",
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val isReconnecting: Boolean = false,
    val autoReconnectSaveFailed: Boolean = false,
    val deviceName: String = "",
    val espStatus: String = "No ESP32 status",
    val wifiStatus: String = "Not configured",
    val wifiSessionReady: Boolean = false,
    val localWifiReachability: LocalWifiReachability = LocalWifiReachability.UNVERIFIED,
    val localWifiCheckAt: Long? = null,
    val wifiReportAt: Long? = null,
    val latestParkingSensorObservation: ParkingSensorObservation? = null,
    val transferStatus: String = "No transfer",
    val negotiatedMtu: Int = 23
)

internal data class LocalWifiSummary(val connected: Boolean, val status: String)

internal fun BleClientState.localWifiSummary(
    now: Long,
    hasSavedWifiName: Boolean
): LocalWifiSummary {
    val wifiReportedConnected = isConnected &&
        (wifiStatus.startsWith("Connected") ||
            (wifiSessionReady && wifiStatus.startsWith("Active session")))
    val connected = when (localWifiReachability) {
        LocalWifiReachability.REACHABLE -> isFreshLocalWifiObservation(localWifiCheckAt, now)
        LocalWifiReachability.UNREACHABLE -> false
        LocalWifiReachability.UNVERIFIED ->
            wifiReportedConnected && isFreshLocalWifiObservation(wifiReportAt, now)
    }
    fun age(observedAt: Long?): String {
        if (observedAt == null || now < observedAt) return "time unavailable"
        val seconds = (now - observedAt) / 1_000
        return if (seconds < 60) "${seconds}s ago" else "${seconds / 60}m ago"
    }
    val status = when {
        localWifiReachability == LocalWifiReachability.REACHABLE ->
            "LAN check passed · ${age(localWifiCheckAt)}"
        localWifiReachability == LocalWifiReachability.UNREACHABLE ->
            "LAN check failed · ${age(localWifiCheckAt)}"
        wifiReportedConnected -> "ESP32 reported Wi-Fi · ${age(wifiReportAt)}"
        wifiSessionReady -> "Session saved · not verified"
        hasSavedWifiName -> "Saved · not connected"
        else -> wifiStatus
    }
    return LocalWifiSummary(connected, status)
}

internal fun BleClientState.afterBleDisconnect(
    reason: String,
    hasWifiSession: Boolean
): BleClientState = copy(
    status = reason,
    isConnected = false,
    isConnecting = false,
    isReconnecting = false,
    autoReconnectSaveFailed = false,
    espStatus = "ESP32 status unavailable",
    wifiStatus = if (hasWifiSession) {
        "Local Wi-Fi session saved; not verified"
    } else {
        "ESP32 Wi-Fi status unavailable"
    },
    wifiSessionReady = hasWifiSession,
    localWifiReachability = LocalWifiReachability.UNVERIFIED,
    localWifiCheckAt = null,
    wifiReportAt = null,
    latestParkingSensorObservation = null,
    transferStatus = "Bluetooth disconnected",
    negotiatedMtu = 23
)

internal object SmartHubBleClient {
    private val _state = MutableStateFlow(BleClientState())
    val state = _state.asStateFlow()

    private val messageIds = AtomicInteger(1)
    private val pendingFrames = ArrayDeque<ByteArray>()
    private val inboundReassembler = SmartHubBleProtocol.Reassembler()
    private var localWifiSession: LocalWifiSession? = null
    private var activeGatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var pendingBondContext: Context? = null
    private var pendingBondDevice: BluetoothDevice? = null
    private var pendingBondReceiver: BroadcastReceiver? = null
    private var applicationContext: Context? = null
    private var mtu = 23
    private var writeInProgress = false
    private var secureProbePending = false
    private val reconnectHandler = Handler(Looper.getMainLooper())
    private val reconnectBackoff = BleReconnectBackoff()
    private var reconnectDevice: BluetoothDevice? = null
    private var reconnectTask: Runnable? = null
    private var connectionTimeoutTask: Runnable? = null
    private var rememberedBleAddress: String? = null
    private var sessionConnectionHandled = false

    @Synchronized
    fun connect(context: Context, device: BluetoothDevice) {
        sessionConnectionHandled = true
        stopReconnect()
        clearPendingBondReceiver()
        closeGatt()
        localWifiSession?.clear()
        localWifiSession = null
        SmartHubDiagnostics.record("BLE", "Starting secure connection")
        try {
            val appContext = context.applicationContext
            applicationContext = appContext
            SecureAppStore(appContext).clearRememberedBleAddress()
            rememberedBleAddress = null
            _state.value = BleClientState(
                status = "Preparing secure Bluetooth pairing...",
                isConnecting = true,
                deviceName = try {
                    device.name?.takeIf { it.isNotBlank() } ?: "SmartHub ESP32"
                } catch (_: SecurityException) {
                    "SmartHub ESP32"
                }
            )
            when (device.bondState) {
                BluetoothDevice.BOND_BONDED -> startGattConnection(appContext, device)
                else -> beginBonding(appContext, device)
            }
        } catch (_: SecurityException) {
            clearPendingBondReceiver()
            _state.value = BleClientState(
                status = "Bluetooth permission is unavailable for pairing",
                isConnecting = false
            )
        } catch (_: IllegalStateException) {
            _state.value = BleClientState(
                status = "Could not clear the previously saved Bluetooth device",
                isConnecting = false
            )
            SmartHubDiagnostics.record("BLE", "Could not clear saved Bluetooth device")
        }
    }

    @Synchronized
    fun disconnect() {
        sessionConnectionHandled = true
        val clearFailed = try {
            applicationContext?.let { SecureAppStore(it).clearRememberedBleAddress() }
            rememberedBleAddress = null
            false
        } catch (_: IllegalStateException) {
            SmartHubDiagnostics.record("BLE", "Could not clear saved Bluetooth device")
            true
        }
        closeBleConnection()
        if (clearFailed) {
            _state.value = _state.value.copy(
                status = "${_state.value.status}; could not clear saved device for automatic reconnect"
            )
        }
    }

    @Synchronized
    fun release() {
        closeBleConnection()
        sessionConnectionHandled = false
    }

    private fun closeBleConnection() {
        stopReconnect()
        clearPendingBondReceiver()
        val disconnectFailed = try {
            activeGatt?.disconnect()
            false
        } catch (_: SecurityException) {
            true
        }
        val closed = closeGatt()
        _state.value = _state.value.afterBleDisconnect(
            if (disconnectFailed || !closed) {
                "Bluetooth permission unavailable; disconnect could not be confirmed"
            } else {
                "Disconnected"
            },
            localWifiSession != null
        )
        SmartHubDiagnostics.record(
            "BLE",
            if (disconnectFailed || !closed) "Bluetooth disconnect could not be confirmed"
            else "Connection disconnected by app"
        )
    }

    @Synchronized
    fun restoreRememberedBleDevice(context: Context) {
        if (sessionConnectionHandled) return
        sessionConnectionHandled = true
        val appContext = context.applicationContext
        applicationContext = appContext
        val address = try {
            SecureAppStore(appContext).loadRememberedBleAddress()
        } catch (_: IOException) {
            _state.value = _state.value.copy(status = "Could not read the saved Bluetooth device")
            SmartHubDiagnostics.record("BLE", "Could not read saved Bluetooth device")
            return
        } catch (_: IllegalStateException) {
            _state.value = _state.value.copy(status = "Could not read the saved Bluetooth device")
            SmartHubDiagnostics.record("BLE", "Could not read saved Bluetooth device")
            return
        } ?: return
        rememberedBleAddress = address
        if (ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            sessionConnectionHandled = false
            _state.value = _state.value.copy(
                status = "Bluetooth permission required; open BLE settings to reconnect"
            )
            return
        }
        try {
            val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
            if (adapter == null) {
                _state.value = _state.value.copy(status = "Bluetooth is unavailable on this phone")
                return
            }
            reconnectDevice = adapter.getRemoteDevice(address)
            _state.value = _state.value.copy(deviceName = "SmartHub ESP32")
            scheduleReconnect("Restoring saved Bluetooth device.")
        } catch (_: SecurityException) {
            sessionConnectionHandled = false
            _state.value = _state.value.copy(
                status = "Bluetooth permission required; open BLE settings to reconnect"
            )
            SmartHubDiagnostics.record("BLE", "Bluetooth permission unavailable for reconnect")
        } catch (_: IllegalArgumentException) {
            _state.value = _state.value.copy(status = "Saved Bluetooth device identity is invalid")
            SmartHubDiagnostics.record("BLE", "Saved Bluetooth device identity is invalid")
        }
    }

    private fun stopReconnect() {
        clearReconnectTasks()
        reconnectDevice = null
        reconnectBackoff.reset()
    }

    private fun clearReconnectTasks() {
        reconnectTask?.let(reconnectHandler::removeCallbacks)
        connectionTimeoutTask?.let(reconnectHandler::removeCallbacks)
        reconnectTask = null
        connectionTimeoutTask = null
    }

    private fun scheduleReconnect(reason: String) {
        if (reconnectDevice == null || applicationContext == null) return
        reconnectTask?.let(reconnectHandler::removeCallbacks)
        connectionTimeoutTask?.let(reconnectHandler::removeCallbacks)
        connectionTimeoutTask = null
        val delayMillis = reconnectBackoff.nextDelayMillis()
        _state.value = _state.value.afterBleDisconnect(
            reason,
            localWifiSession != null
        ).copy(
            status = "$reason Reconnecting in ${delayMillis / 1000}s...",
            isConnecting = true,
            isReconnecting = true,
            transferStatus = "Waiting for Bluetooth reconnect"
        )
        val task = Runnable {
            synchronized(this@SmartHubBleClient) {
                reconnectTask = null
                attemptReconnect()
            }
        }
        reconnectTask = task
        reconnectHandler.postDelayed(task, delayMillis)
    }

    private fun attemptReconnect() {
        val device = reconnectDevice ?: return
        val context = applicationContext ?: return
        try {
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            if (adapter == null || !adapter.isEnabled) {
                scheduleReconnect("Bluetooth is off or unavailable.")
                return
            }
            if (device.bondState != BluetoothDevice.BOND_BONDED) {
                stopReconnect()
                _state.value = _state.value.copy(
                    status = "Bluetooth pairing was removed; connect and pair again",
                    isConnecting = false,
                    isReconnecting = false
                )
                return
            }
            _state.value = _state.value.copy(status = "Reconnecting to SmartHub...")
            startGattConnection(context, device)
            val gatt = activeGatt
            if (gatt == null) {
                scheduleReconnect("Android could not start the Bluetooth connection.")
                return
            }
            val timeout = Runnable {
                synchronized(this@SmartHubBleClient) {
                    if (activeGatt === gatt && _state.value.isReconnecting) {
                        failGattSetup(gatt, "Bluetooth reconnect timed out.")
                    }
                }
            }
            connectionTimeoutTask = timeout
            reconnectHandler.postDelayed(timeout, RECONNECT_TIMEOUT_MILLIS)
        } catch (_: SecurityException) {
            stopReconnect()
            closeGatt()
            sessionConnectionHandled = false
            _state.value = _state.value.copy(
                status = "Bluetooth permission is required to reconnect",
                isConnected = false,
                isConnecting = false,
                isReconnecting = false
            )
            SmartHubDiagnostics.record("BLE", "Bluetooth permission unavailable for reconnect")
        }
    }

    private fun beginBonding(context: Context, device: BluetoothDevice) {
        pendingBondContext = context.applicationContext
        pendingBondDevice = device
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
                @Suppress("DEPRECATION")
                val changedDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java
                    )
                } else {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }

                synchronized(this@SmartHubBleClient) {
                    val target = pendingBondDevice ?: return
                    if (changedDevice?.address != target.address) return

                    val bondState = intent.getIntExtra(
                        BluetoothDevice.EXTRA_BOND_STATE,
                        BluetoothDevice.ERROR
                    )
                    val previousState = intent.getIntExtra(
                        BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE,
                        BluetoothDevice.ERROR
                    )
                    when {
                        bondState == BluetoothDevice.BOND_BONDED -> {
                            val appContext = pendingBondContext ?: return
                            clearPendingBondReceiver()
                            _state.value = _state.value.copy(
                                status = "Pairing complete; connecting over Bluetooth...",
                                isConnecting = true
                            )
                            startGattConnection(appContext, target)
                        }
                        bondState == BluetoothDevice.BOND_BONDING -> {
                            _state.value = _state.value.copy(
                                status = "Enter the passkey shown in the ESP32 serial monitor"
                            )
                        }
                        bondState == BluetoothDevice.BOND_NONE &&
                            previousState == BluetoothDevice.BOND_BONDING -> {
                            clearPendingBondReceiver()
                            _state.value = _state.value.copy(
                                status = "Pairing was cancelled or failed",
                                isConnecting = false
                            )
                        }
                    }
                }
            }
        }
        pendingBondReceiver = receiver
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED
        )

        if (device.bondState == BluetoothDevice.BOND_BONDED) {
            clearPendingBondReceiver()
            startGattConnection(context, device)
            return
        }
        if (device.bondState == BluetoothDevice.BOND_BONDING) {
            _state.value = _state.value.copy(
                status = "Pairing in progress; enter the passkey shown in the ESP32 serial monitor"
            )
            return
        }

        if (!device.createBond() && device.bondState != BluetoothDevice.BOND_BONDING) {
            clearPendingBondReceiver()
            _state.value = _state.value.copy(
                status = "Android could not start Bluetooth pairing",
                isConnecting = false
            )
        } else {
            _state.value = _state.value.copy(
                status = "Pairing over Bluetooth; enter the passkey shown in the ESP32 serial monitor"
            )
        }
    }

    private fun startGattConnection(context: Context, device: BluetoothDevice) {
        activeGatt = device.connectGatt(
            context.applicationContext,
            false,
            gattCallback,
            BluetoothDevice.TRANSPORT_LE
        )
        if (activeGatt == null) {
            _state.value = _state.value.copy(
                status = "Android did not start the Bluetooth connection",
                isConnecting = false
            )
        } else {
            _state.value = _state.value.copy(
                status = "Pairing ready; connecting to SmartHub...",
                isConnecting = true
            )
        }
    }

    private fun clearPendingBondReceiver() {
        val context = pendingBondContext
        val receiver = pendingBondReceiver
        pendingBondContext = null
        pendingBondDevice = null
        pendingBondReceiver = null
        if (context != null && receiver != null) {
            context.unregisterReceiver(receiver)
        }
    }

    @Synchronized
    fun sendNavigation(route: OsmRouteSummary): Boolean {
        val payload = buildOsmNavigationPayload(route) ?: return false
        return enqueueMessage(SmartHubMessageType.NAVIGATION, payload)
    }

    @Synchronized
    fun sendGoogleNavigation(route: GoogleRouteSummary): Boolean {
        val payload = buildGoogleNavigationPayload(route)
            ?: return rejectTextPayload("Google route cannot be sent to the TFT")
        return enqueueMessage(SmartHubMessageType.NAVIGATION, payload)
    }

    @Synchronized
    fun configureLocalWifi(ssid: String, password: String): Boolean {
        val payload = buildLocalWifiConfigPayload(ssid, password)
            ?: return rejectTextPayload("Invalid Wi-Fi SSID or password")
        return enqueueMessage(SmartHubMessageType.WIFI_CONFIG, payload)
    }

    @Synchronized
    fun sendPhoneLocation(fix: PhoneLocationFix): Boolean {
        val payload = buildPhoneLocationPayload(fix)
            ?: return rejectTextPayload("Invalid phone location coordinates")
        return enqueueMessage(SmartHubMessageType.PHONE_LOCATION, payload)
    }

    @Synchronized
    fun currentLocalWifiSession(): LocalWifiSession? =
        localWifiSession?.detachedCopy()

    @Synchronized
    fun recordLocalWifiCheck(session: LocalWifiSession, reachable: Boolean) {
        val current = localWifiSession ?: return
        if (current.address != session.address ||
            !current.certificateFingerprint.contentEquals(session.certificateFingerprint) ||
            !current.bearerToken.contentEquals(session.bearerToken)
        ) return
        _state.value = _state.value.copy(
            localWifiReachability = if (reachable) {
                LocalWifiReachability.REACHABLE
            } else {
                LocalWifiReachability.UNREACHABLE
            },
            localWifiCheckAt = SystemClock.elapsedRealtime()
        )
    }

    @Synchronized
    fun restoreLocalWifiSession(context: Context) {
        val appContext = context.applicationContext
        applicationContext = appContext
        try {
            val restored = SecureAppStore(appContext).loadLocalWifiSession()
            localWifiSession?.clear()
            localWifiSession = restored
            _state.value = _state.value.copy(
                wifiSessionReady = restored != null,
                localWifiReachability = LocalWifiReachability.UNVERIFIED,
                localWifiCheckAt = null,
                wifiReportAt = null,
                wifiStatus = if (restored == null) {
                    _state.value.wifiStatus
                } else {
                    "Local Wi-Fi session restored; it will be verified when used"
                }
            )
        } catch (error: IOException) {
            _state.value = _state.value.copy(
                wifiSessionReady = false,
                wifiStatus = "Could not read the saved Wi-Fi session"
            )
            throw error
        }
    }

    @Synchronized
    fun sendPhoneStatus(batteryPercent: Int, networkStatus: String): Boolean {
        if (batteryPercent !in 0..100 || networkStatus.isBlank()) return false
        if (!fitsFirmwareTextBuffer(networkStatus, PHONE_NETWORK_BUFFER_BYTES)) {
            return rejectTextPayload("Network status is too long for the TFT")
        }
        val payload = JSONObject()
            .put("battery_percent", batteryPercent)
            .put("network", networkStatus)
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
        return enqueueMessage(SmartHubMessageType.PHONE_STATUS, payload)
    }

    @Synchronized
    fun sendWeather(
        condition: String,
        temperatureCelsius: Double,
        rainProbabilityPercent: Int
    ): Boolean {
        if (condition.isBlank() || !temperatureCelsius.isFinite() ||
            temperatureCelsius !in -80.0..80.0 ||
            rainProbabilityPercent !in 0..100
        ) {
            return false
        }
        if (!fitsFirmwareTextBuffer(condition, WEATHER_CONDITION_BUFFER_BYTES)) {
            return rejectTextPayload("Weather description is too long for the TFT")
        }
        val payload = JSONObject()
            .put("condition", condition)
            .put("temperature_c", temperatureCelsius)
            .put("rain_probability_percent", rainProbabilityPercent)
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
        return enqueueMessage(SmartHubMessageType.WEATHER, payload)
    }

    @Synchronized
    fun sendMedia(title: String, details: String): Boolean {
        if (!fitsFirmwareTextBuffer(title, MEDIA_TITLE_BUFFER_BYTES) ||
            !fitsFirmwareTextBuffer(details, MEDIA_DETAILS_BUFFER_BYTES)
        ) {
            return rejectTextPayload("Media text is too long for the TFT")
        }
        val payload = JSONObject()
            .put("title", title)
            .put("details", details)
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
        return enqueueMessage(SmartHubMessageType.MEDIA, payload)
    }

    @Synchronized
    fun sendNotification(source: String, title: String, body: String): Boolean {
        if (!fitsFirmwareTextBuffer(source, NOTIFICATION_SOURCE_BUFFER_BYTES) ||
            !fitsFirmwareTextBuffer(title, NOTIFICATION_TITLE_BUFFER_BYTES) ||
            !fitsFirmwareTextBuffer(body, NOTIFICATION_BODY_BUFFER_BYTES)
        ) {
            return rejectTextPayload("Notification text is too long for the TFT")
        }
        val payload = JSONObject()
            .put("source", source)
            .put("title", title)
            .put("body", body)
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
        return enqueueMessage(SmartHubMessageType.NOTIFICATION, payload)
    }

    private fun rejectTextPayload(reason: String): Boolean {
        _state.value = _state.value.copy(transferStatus = reason)
        SmartHubDiagnostics.record("BLE", reason)
        return false
    }

    @Synchronized
    fun sendDemoMessages(): Boolean {
        if (!canSend()) return false
        val examples = listOf(
            SmartHubMessageType.NAVIGATION to JSONObject()
                .put("source", "DEMO")
                .put("distance_m", 1840)
                .put("duration_s", 315)
                .put(
                    "next",
                    JSONObject()
                        .put("instruction", "Belok kiri")
                        .put("street", "Jalan Contoh")
                        .put("distance_m", 120)
                )
                .put("polyline", "_p~iF~ps|U_ulLnnqC_mqNvxq`@")
                .toString(),
            SmartHubMessageType.MEDIA to JSONObject()
                .put("title", "Lagu Contoh")
                .put("details", "Artis Contoh • sedang diputar")
                .toString(),
            SmartHubMessageType.NOTIFICATION to JSONObject()
                .put("source", "DEMO")
                .put("title", "Sample message")
                .put("body", "Uji transfer SmartHub")
                .toString()
        )

        return try {
            examples.forEach { (type, json) ->
                appendFrames(type, json.toByteArray(StandardCharsets.UTF_8))
            }
            _state.value = _state.value.copy(transferStatus = "Sending 3 sample messages...")
            writeNextFrame()
            true
        } catch (error: IllegalArgumentException) {
            _state.value = _state.value.copy(
                transferStatus = "Sample transfer failed: ${error.message}"
            )
            false
        }
    }

    @Synchronized
    private fun enqueueMessage(type: SmartHubMessageType, payload: ByteArray): Boolean {
        if (!canSend()) return false
        return try {
            appendFrames(type, payload)
            _state.value = _state.value.copy(
                transferStatus = "Sending ${type.name.lowercase()}..."
            )
            writeNextFrame()
            true
        } catch (error: IllegalArgumentException) {
            _state.value = _state.value.copy(
                transferStatus = "Could not send message: ${error.message}"
            )
            false
        }
    }

    private fun canSend(): Boolean {
        if (_state.value.isConnected &&
            activeGatt != null &&
            writeCharacteristic != null
        ) {
            return true
        }
        _state.value = _state.value.copy(
            transferStatus = "Connect the ESP32 before sending data"
        )
        return false
    }

    private fun appendFrames(type: SmartHubMessageType, payload: ByteArray) {
        val maxWriteValueBytes = (mtu - 3).coerceAtLeast(20)
        val frames = SmartHubBleProtocol.encode(
            type = type,
            messageId = nextMessageId(),
            payload = payload,
            maxWriteValueBytes = maxWriteValueBytes
        )
        require(pendingFrames.size + frames.size <= MAX_PENDING_FRAMES) {
            "Bluetooth queue is full; wait for the previous transfer to finish"
        }
        frames.forEach(pendingFrames::addLast)
    }

    private fun nextMessageId(): Int = messageIds.getAndUpdate { current ->
        if (current >= 0xFFFF) 1 else current + 1
    }

    @Synchronized
    private fun writeNextFrame() {
        if (writeInProgress || pendingFrames.isEmpty()) return
        val gatt = activeGatt ?: return
        val characteristic = writeCharacteristic ?: return
        val frame = pendingFrames.first()
        writeInProgress = true

        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(
                characteristic,
                frame,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            )
        } else {
            @Suppress("DEPRECATION")
            characteristic.setValue(frame)
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(characteristic).let {
                if (it) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_FAILURE
            }
        }

        if (result != BluetoothGatt.GATT_SUCCESS) {
            writeInProgress = false
            pendingFrames.clear()
            if (secureProbePending) {
                secureProbePending = false
                stopReconnect()
                _state.value = _state.value.copy(
                    status = "Bluetooth authentication failed (status $result); remove the pairing and try again",
                    isConnecting = false,
                    isReconnecting = false,
                    transferStatus = "ESP32 rejected the connection before security verification"
                )
                closeGatt()
                return
            }
            _state.value = _state.value.copy(
                transferStatus = "Android rejected the Bluetooth write (status $result)"
            )
        }
    }

    private fun isCurrentGatt(gatt: BluetoothGatt): Boolean =
        synchronized(this) { activeGatt === gatt }

    @Synchronized
    private fun failGattSetup(gatt: BluetoothGatt, message: String, retry: Boolean = true) {
        if (activeGatt !== gatt) return
        closeGatt()
        SmartHubDiagnostics.record("BLE", message)
        if (retry && reconnectDevice != null) {
            scheduleReconnect(message)
        } else {
            stopReconnect()
            _state.value = _state.value.copy(
                status = message,
                isConnected = false,
                isConnecting = false,
                isReconnecting = false
            )
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(
            gatt: BluetoothGatt,
            status: Int,
            newState: Int
        ) = synchronized(this@SmartHubBleClient) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failGattSetup(gatt, "GATT connection failed (code $status)")
                return
            }
            if (!isCurrentGatt(gatt)) {
                gatt.close()
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    SmartHubDiagnostics.record("BLE", "GATT connected; discovering services")
                    _state.value = _state.value.copy(
                        status = "Bluetooth connected; discovering services...",
                        isConnecting = true
                    )
                    if (!gatt.discoverServices()) {
                        failGattSetup(
                            gatt,
                            "Bluetooth connected, but service discovery failed"
                        )
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGatt()
                    SmartHubDiagnostics.record("BLE", "ESP32 disconnected")
                    if (reconnectDevice != null) {
                        scheduleReconnect("ESP32 disconnected.")
                    } else {
                        _state.value = _state.value.afterBleDisconnect(
                            "ESP32 disconnected",
                            localWifiSession != null
                        )
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) =
            synchronized(this@SmartHubBleClient) {
            if (!isCurrentGatt(gatt)) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failGattSetup(
                    gatt,
                    "Bluetooth connected, but service discovery failed (code $status)"
                )
                return
            }

            val service = gatt.getService(SmartHubBleProtocol.SERVICE_UUID)
            val phoneToEsp = service?.getCharacteristic(SmartHubBleProtocol.PHONE_TO_ESP_UUID)
            val espToPhone = service?.getCharacteristic(SmartHubBleProtocol.ESP_TO_PHONE_UUID)
            if (phoneToEsp == null || espToPhone == null) {
                failGattSetup(gatt, "Device does not provide the SmartHub v1 service", retry = false)
                return
            }

            if (phoneToEsp.properties and BluetoothGattCharacteristic.PROPERTY_WRITE == 0) {
                failGattSetup(gatt, "Invalid Bluetooth write characteristic", retry = false)
                return
            }
            if (espToPhone.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY == 0) {
                failGattSetup(gatt, "Invalid Bluetooth status characteristic", retry = false)
                return
            }

            val descriptor = espToPhone.getDescriptor(
                CLIENT_CHARACTERISTIC_CONFIG_UUID
            )
            if (descriptor == null || !gatt.setCharacteristicNotification(espToPhone, true)) {
                failGattSetup(gatt, "Could not set up ESP32 status notifications")
                return
            }

            writeCharacteristic = phoneToEsp
            inboundReassembler.reset()
            pendingFrames.clear()
            writeInProgress = false
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(
                    descriptor,
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                )
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                if (gatt.writeDescriptor(descriptor)) {
                    BluetoothGatt.GATT_SUCCESS
                } else {
                    BluetoothGatt.GATT_FAILURE
                }
            }
            if (result != BluetoothGatt.GATT_SUCCESS) {
                failGattSetup(
                    gatt,
                    "Android could not enable ESP32 notifications (code $result)"
                )
            } else {
                _state.value = _state.value.copy(status = "Preparing Bluetooth v1...")
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) = synchronized(this@SmartHubBleClient) {
            if (!isCurrentGatt(gatt)) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                failGattSetup(
                    gatt,
                    "Could not enable status notifications (code $status)"
                )
                return
            }
            if (!gatt.requestMtu(DESIRED_MTU)) {
                markReady(DEFAULT_MTU)
            } else {
                _state.value = _state.value.copy(status = "Negotiating Bluetooth packet size...")
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            synchronized(this@SmartHubBleClient) {
                if (activeGatt !== gatt) return
                markReady(if (status == BluetoothGatt.GATT_SUCCESS) mtu else DEFAULT_MTU)
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            synchronized(this@SmartHubBleClient) {
                if (activeGatt !== gatt) return
                writeInProgress = false
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    pendingFrames.clear()
                    secureProbePending = false
                    if (_state.value.isConnecting && !_state.value.isConnected) {
                        val authenticationFailure =
                            status == BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION ||
                                status == BluetoothGatt.GATT_INSUFFICIENT_AUTHORIZATION ||
                                status == BluetoothGatt.GATT_INSUFFICIENT_ENCRYPTION
                        if (_state.value.isReconnecting && !authenticationFailure) {
                            failGattSetup(gatt, "Bluetooth verification failed (code $status).")
                            return
                        }
                        stopReconnect()
                        _state.value = _state.value.copy(
                            status = "Bluetooth authentication failed (status $status); remove the pairing and try again",
                            isConnecting = false,
                            isReconnecting = false,
                            transferStatus = "ESP32 rejected the connection before security verification"
                        )
                        closeGatt()
                        return
                    }
                    _state.value = _state.value.copy(
                        transferStatus = "Bluetooth write failed (code $status)"
                    )
                    return
                }

                if (pendingFrames.isNotEmpty()) pendingFrames.removeFirst()
                val completedSecureProbe = secureProbePending
                if (completedSecureProbe) {
                    secureProbePending = false
                    clearReconnectTasks()
                    reconnectBackoff.reset()
                    reconnectDevice = gatt.device
                    var persistenceFailed = false
                    try {
                        val address = gatt.device.address
                        if (rememberedBleAddress != address) {
                            val context = applicationContext
                                ?: throw IOException("Application context is unavailable")
                            SecureAppStore(context).saveRememberedBleAddress(address)
                            rememberedBleAddress = address
                        }
                    } catch (_: IOException) {
                        persistenceFailed = true
                    } catch (_: IllegalStateException) {
                        persistenceFailed = true
                    } catch (_: SecurityException) {
                        persistenceFailed = true
                    }
                    if (persistenceFailed) {
                        SmartHubDiagnostics.record("BLE", "Could not save device for automatic reconnect")
                    }
                    SmartHubDiagnostics.record("BLE", "Secure probe write succeeded")
                    _state.value = _state.value.copy(
                        status = if (persistenceFailed) {
                            "Securely connected; could not save device for automatic reconnect"
                        } else {
                            "Securely connected to SmartHub Bluetooth v1"
                        },
                        isConnected = true,
                        isConnecting = false,
                        isReconnecting = false,
                        autoReconnectSaveFailed = persistenceFailed,
                        transferStatus = "Initial status request sent"
                    )
                }
                if (pendingFrames.isEmpty()) {
                    if (!completedSecureProbe &&
                        !_state.value.transferStatus.startsWith("ESP32 ")
                    ) {
                        _state.value = _state.value.copy(transferStatus = "Bluetooth packet sent")
                    }
                } else {
                    writeNextFrame()
                }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (!isCurrentGatt(gatt)) return
            if (characteristic.uuid != SmartHubBleProtocol.ESP_TO_PHONE_UUID) return
            try {
                val message = inboundReassembler.accept(value) ?: return
                val body = if (message.type == SmartHubMessageType.STATUS.id) {
                    ""
                } else {
                    String(message.payload, StandardCharsets.UTF_8)
                }
                when (message.type) {
                    SmartHubMessageType.STATUS.id -> handleLocalWifiStatus(message.payload)
                    SmartHubMessageType.PARKING_SENSOR_EVENT.id -> {
                        val event = decodeParkingSensorEvent(message.payload)
                        if (event == null) {
                            _state.value = _state.value.copy(
                                transferStatus = "ESP32 sent an invalid sensor event"
                            )
                            SmartHubDiagnostics.record(
                                "Sensors",
                                "Invalid parking sensor event received"
                            )
                        } else {
                            _state.value = _state.value.copy(
                                latestParkingSensorObservation = ParkingSensorObservation(
                                    event = event,
                                    receivedAtMillis = System.currentTimeMillis()
                                ),
                                transferStatus = "Parking sensor event received"
                            )
                            SmartHubDiagnostics.record(
                                "Sensors",
                                parkingSensorEventDiagnostic(event)
                            )
                        }
                    }
                    SmartHubMessageType.ACK.id -> {
                        val detail = if (message.payload.size >= 2) {
                            "${messageTypeName(message.payload[0].toInt() and 0xFF)} " +
                                if (message.payload[1].toInt() == 0) "accepted" else "rejected"
                        } else {
                            body
                        }
                        _state.value = _state.value.copy(
                            transferStatus = "ESP32 confirmed: $detail"
                        )
                        SmartHubDiagnostics.record("ACK", detail)
                    }
                    SmartHubMessageType.ERROR.id -> {
                        val detail = errorDescription(message.payload)
                        _state.value = _state.value.copy(
                            transferStatus = "ESP32 rejected the data: $detail"
                        )
                        SmartHubDiagnostics.record("ERROR", detail)
                    }
                }
            } catch (error: IllegalArgumentException) {
                _state.value = _state.value.copy(
                    transferStatus = "Invalid packet from ESP32: ${error.message}"
                )
            }
        }
    }

    @Synchronized
    private fun markReady(negotiatedMtu: Int) {
        mtu = negotiatedMtu.coerceAtLeast(DEFAULT_MTU)
        _state.value = _state.value.copy(
            status = "Verifying Bluetooth authentication...",
            isConnected = false,
            isConnecting = true,
            negotiatedMtu = mtu
        )
        SmartHubDiagnostics.record("BLE", "Verifying secure connection")
        try {
            secureProbePending = true
            appendFrames(SmartHubMessageType.REQUEST_STATUS, byteArrayOf())
            _state.value = _state.value.copy(
                transferStatus = "Verifying secure Bluetooth access..."
            )
            writeNextFrame()
        } catch (error: IllegalArgumentException) {
            secureProbePending = false
            stopReconnect()
            closeGatt()
            _state.value = _state.value.copy(
                status = "Bluetooth security verification failed",
                isConnecting = false,
                isReconnecting = false,
                transferStatus = "Status request failed: ${error.message}"
            )
        }
    }

    private fun messageTypeName(type: Int): String = when (type) {
        SmartHubMessageType.NAVIGATION.id -> "Route"
        SmartHubMessageType.MEDIA.id -> "Media info"
        SmartHubMessageType.NOTIFICATION.id -> "Notification"
        SmartHubMessageType.PHONE_STATUS.id -> "Phone status"
        SmartHubMessageType.WEATHER.id -> "Weather"
        SmartHubMessageType.WIFI_CONFIG.id -> "Local Wi-Fi configuration"
        SmartHubMessageType.PHONE_LOCATION.id -> "Phone location"
        SmartHubMessageType.PARKING_SENSOR_EVENT.id -> "Parking sensor event"
        SmartHubMessageType.REQUEST_STATUS.id -> "Status request"
        else -> "Message type $type"
    }

    @Synchronized
    private fun handleLocalWifiStatus(payload: ByteArray) {
        val status = localWifiStatusText(payload)
        val session = parseLocalWifiSession(payload)
        localWifiSession?.clear()
        localWifiSession = session
        var persistenceFailed = false
        val context = applicationContext
        if (context != null) {
            try {
                if (session == null) {
                    SecureAppStore(context).clearLocalWifiSession()
                } else {
                    SecureAppStore(context).saveLocalWifiSession(session)
                }
            } catch (error: IOException) {
                persistenceFailed = true
                SmartHubDiagnostics.record("Wi-Fi", "Could not save local session")
            }
        }
        _state.value = _state.value.copy(
            espStatus = "Wi-Fi: $status",
            wifiStatus = if (persistenceFailed) {
                "Active session could not be saved securely"
            } else {
                status
            },
            wifiSessionReady = session != null,
            localWifiReachability = LocalWifiReachability.UNVERIFIED,
            localWifiCheckAt = null,
            wifiReportAt = SystemClock.elapsedRealtime()
        )
    }

    private fun errorDescription(payload: ByteArray): String = when (
        payload.firstOrNull()?.toInt()?.and(0xFF)
    ) {
        1 -> "invalid packet"
        2 -> "out-of-order fragment"
        3 -> "pesan melebihi batas ukuran"
        4 -> "unsupported message type"
        5 -> "invalid JSON payload"
        6 -> "antrean data layar penuh"
        7 -> "antrean pesan firmware penuh"
        8 -> "Wi-Fi settings could not be saved or started"
        else -> "unknown error code"
    }

    @Synchronized
    private fun closeGatt(): Boolean {
        val gatt = activeGatt
        activeGatt = null
        writeCharacteristic = null
        pendingFrames.clear()
        writeInProgress = false
        secureProbePending = false
        mtu = DEFAULT_MTU
        inboundReassembler.reset()
        return try {
            gatt?.close()
            true
        } catch (_: SecurityException) {
            _state.value = _state.value.copy(status = "Bluetooth permission unavailable to close GATT")
            false
        }
    }

    private const val DEFAULT_MTU = 23
    private const val DESIRED_MTU = 247
    private const val MAX_PENDING_FRAMES = 500
    private const val RECONNECT_TIMEOUT_MILLIS = 20_000L
    private val CLIENT_CHARACTERISTIC_CONFIG_UUID =
        UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}
