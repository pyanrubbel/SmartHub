package com.pyanrubbel.smarthub

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

internal data class RelayState(
    val status: String = "Not configured",
    val connected: Boolean = false,
    val deviceOnline: Boolean = false,
    val lastPhoneLocation: PhoneLocationFix? = null,
    val receivedAt: Long? = null
)

internal fun validRelayCredentials(credentials: RelayCredentials): Boolean {
    val url = credentials.url.toHttpUrlOrNull() ?: return false
    return url.scheme == "https" && url.username.isEmpty() && url.password.isEmpty() &&
        url.encodedPath == "/" && url.query == null && url.fragment == null &&
        credentials.token.matches(Regex("[A-Za-z0-9_-]{32,128}"))
}

internal fun parseRelayMessage(text: String, previous: RelayState): RelayState {
    val message = JSONObject(text)
    fun telemetry(value: JSONObject, state: RelayState): RelayState {
        val location = value.optJSONObject("phoneLocation")
        val fix = location?.let {
            val lat = it.optDouble("latitude", Double.NaN)
            val lon = it.optDouble("longitude", Double.NaN)
            val accuracy = it.optDouble("accuracy_m", Double.NaN).toFloat()
            val time = it.optLong("time_ms", -1)
            val source = it.optString("source")
            if (lat.isFinite() && lat in -90.0..90.0 && lon.isFinite() &&
                lon in -180.0..180.0 && accuracy.isFinite() && accuracy >= 0 &&
                time > 0 && source in setOf("gps", "network")
            ) PhoneLocationFix(lat, lon, accuracy, time, source) else null
        }
        return state.copy(
            lastPhoneLocation = fix,
            receivedAt = value.optLong("receivedAt", 0).takeIf { it > 0 }
        )
    }

    return when (message.optString("type")) {
        "hello" -> {
            val state = previous.copy(deviceOnline = message.optBoolean("deviceOnline", false))
            message.optJSONObject("state")?.let { telemetry(it, state) }
                ?: state.copy(lastPhoneLocation = null, receivedAt = null)
        }
        "presence" -> previous.copy(deviceOnline = message.optBoolean("deviceOnline", false))
        "telemetry" -> telemetry(message, previous)
        else -> previous
    }
}

internal object RelayClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder().pingInterval(30, TimeUnit.SECONDS).build()
    private val _state = MutableStateFlow(RelayState())
    val state = _state.asStateFlow()
    private var job: Job? = null

    @Synchronized
    fun start(context: Context) {
        job?.cancel()
        _state.value = RelayState(status = "Connecting to cloud...")
        val appContext = context.applicationContext
        job = scope.launch {
            val credentials = try {
                SecureAppStore(appContext).loadRelayCredentials()
            } catch (error: IOException) {
                _state.value = RelayState(status = "Could not read relay settings")
                return@launch
            }
            if (credentials == null) {
                _state.value = RelayState()
                return@launch
            }
            var retryMs = 5_000L
            while (true) {
                _state.update { it.copy(status = "Connecting to cloud...", connected = false, deviceOnline = false) }
                val wasConnected = connect(credentials)
                retryMs = if (wasConnected) 5_000L else (retryMs * 2).coerceAtMost(60_000L)
                delay(retryMs)
            }
        }
    }

    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
        _state.value = RelayState(status = "Cloud paused")
    }

    private suspend fun connect(credentials: RelayCredentials): Boolean =
        suspendCancellableCoroutine { continuation ->
            val url = credentials.url.toHttpUrlOrNull()!!.newBuilder()
                .encodedPath("/v1/app").build()
            val request = Request.Builder().url(url)
                .header("Authorization", "Bearer ${credentials.token}").build()
            var opened = false
            val socket = client.newWebSocket(request, object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    if (!continuation.isActive) {
                        webSocket.cancel()
                        return
                    }
                    opened = true
                    _state.update { it.copy(status = "Cloud connected", connected = true) }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (!continuation.isActive) return
                    try {
                        _state.update { parseRelayMessage(text, it) }
                    } catch (error: JSONException) {
                        SmartHubDiagnostics.record("Cloud", "Invalid relay message")
                        webSocket.cancel()
                    }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    if (!continuation.isActive) return
                    _state.update {
                        it.copy(
                            status = if (response?.code == 401) "Cloud authentication failed" else "Cloud connection failed; retrying",
                            connected = false,
                            deviceOnline = false
                        )
                    }
                    if (continuation.isActive) continuation.resume(opened)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    if (!continuation.isActive) return
                    _state.update { it.copy(status = "Cloud disconnected; retrying", connected = false, deviceOnline = false) }
                    if (continuation.isActive) continuation.resume(opened)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }
            })
            continuation.invokeOnCancellation { socket.cancel() }
        }
}
