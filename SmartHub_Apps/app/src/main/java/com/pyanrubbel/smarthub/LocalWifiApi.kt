package com.pyanrubbel.smarthub

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

internal fun requiresLocalNetworkPermission(sdkInt: Int, targetSdk: Int): Boolean =
    sdkInt >= 37 && targetSdk >= 37

internal fun hasLocalNetworkPermission(context: Context): Boolean =
    !requiresLocalNetworkPermission(Build.VERSION.SDK_INT, context.applicationInfo.targetSdkVersion) ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_LOCAL_NETWORK
        ) == PackageManager.PERMISSION_GRANTED

internal class LocalWifiPinMismatchException :
    CertificateException("ESP32 TLS certificate pin does not match")

internal fun isLocalWifiPinMismatch(error: Throwable): Boolean =
    generateSequence(error) { it.cause }.any { it is LocalWifiPinMismatchException }

internal data class LocalWifiSession(
    val address: String,
    val certificateFingerprint: ByteArray,
    val bearerToken: ByteArray
) {
    fun detachedCopy() = copy(
        certificateFingerprint = certificateFingerprint.clone(),
        bearerToken = bearerToken.clone()
    )

    fun clear() {
        certificateFingerprint.fill(0)
        bearerToken.fill(0)
    }
}

internal fun isPrivateIpv4Address(address: String): Boolean {
    val octets = address.split('.')
    if (octets.size != 4) return false
    val values = octets.map { octet ->
        if (octet.isEmpty() || (octet.length > 1 && octet[0] == '0') ||
            octet.any { it !in '0'..'9' }
        ) {
            return false
        }
        octet.toIntOrNull()?.takeIf { it in 0..255 } ?: return false
    }
    return values[0] == 10 ||
        (values[0] == 172 && values[1] in 16..31) ||
        (values[0] == 192 && values[1] == 168)
}

internal fun parseLocalWifiSession(payload: ByteArray): LocalWifiSession? {
    val response = try {
        JSONObject(String(payload, StandardCharsets.UTF_8))
    } catch (_: JSONException) {
        return null
    }
    if (response.optInt("w", -1) != 2) return null

    val address = response.optString("ip")
    val fingerprint = decodeHex(response.optString("fp"), 32) ?: return null
    val token = decodeHex(response.optString("token"), 16) ?: return null
    if (!isPrivateIpv4Address(address)) {
        fingerprint.fill(0)
        token.fill(0)
        return null
    }
    return LocalWifiSession(address, fingerprint, token)
}

internal fun parseLocalWifiApiStatus(payload: ByteArray): String {
    if (payload.size > 1024) throw IOException("Status response is too large")
    val response = try {
        JSONObject(String(payload, StandardCharsets.UTF_8))
    } catch (error: JSONException) {
        throw IOException("LAN status format is invalid", error)
    }
    val rssi = response.optInt("rssi_dbm", Int.MIN_VALUE)
    val uptimeSeconds = response.optLong("uptime_s", -1)
    if (response.optInt("v", -1) != 1 ||
        response.optString("wifi") != "connected" ||
        rssi !in -120..0 ||
        uptimeSeconds < 0
    ) {
        throw IOException("LAN status data is incomplete")
    }
    return "Secure LAN status · RSSI $rssi dBm · uptime ${uptimeSeconds}s"
}

internal fun fetchLocalWifiStatus(session: LocalWifiSession): String {
    val connection = openLocalWifiConnection(session, "/v1/status")
    try {
        connection.connectTimeout = 4_000
        connection.readTimeout = 4_000
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/json")

        if (connection.responseCode != HttpsURLConnection.HTTP_OK) {
            throw IOException("ESP32 rejected the status request (HTTP ${connection.responseCode})")
        }
        val body = connection.inputStream.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(256)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > 1024) {
                    throw IOException("Status response is too large")
                }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        return parseLocalWifiApiStatus(body)
    } finally {
        connection.disconnect()
    }
}

internal fun postLocalPhoneLocation(
    session: LocalWifiSession,
    fix: PhoneLocationFix
) {
    val connection = openLocalWifiConnection(session, "/v1/location")
    val payload = buildPhoneLocationPayload(fix) ?: run {
        connection.disconnect()
        throw IOException("Phone location coordinates are invalid")
    }
    try {
        connection.connectTimeout = 4_000
        connection.readTimeout = 4_000
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setFixedLengthStreamingMode(payload.size)
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("Accept", "application/json")
        connection.outputStream.use { it.write(payload) }
        if (connection.responseCode != HttpsURLConnection.HTTP_ACCEPTED) {
            throw IOException("ESP32 rejected the location (HTTP ${connection.responseCode})")
        }
    } finally {
        payload.fill(0)
        connection.disconnect()
    }
}

private fun openLocalWifiConnection(
    session: LocalWifiSession,
    path: String
): HttpsURLConnection {
    if (!isPrivateIpv4Address(session.address) ||
        session.certificateFingerprint.size != 32 ||
        session.bearerToken.size != 16
    ) {
        throw IOException("Local device identity is invalid")
    }
    val connection = URL("https://${session.address}$path")
        .openConnection() as HttpsURLConnection
    val trustManager = PinnedCertificateTrustManager(session.certificateFingerprint)
    val sslContext = SSLContext.getInstance("TLS")
    sslContext.init(null, arrayOf(trustManager), SecureRandom())
    connection.sslSocketFactory = sslContext.socketFactory
    connection.hostnameVerifier = HostnameVerifier { _, sslSession ->
        val certificate = sslSession.peerCertificates
            .firstOrNull() as? X509Certificate
        certificate != null && trustManager.matchesPin(certificate)
    }
    connection.instanceFollowRedirects = false
    connection.useCaches = false
    connection.setRequestProperty(
        "Authorization",
        "Bearer ${session.bearerToken.toHex()}"
    )
    connection.setRequestProperty("Cache-Control", "no-store")
    return connection
}

private class PinnedCertificateTrustManager(
    private val expectedFingerprint: ByteArray
) : X509TrustManager {
    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) {
        throw CertificateException("Client certificates are not accepted")
    }

    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
        if (chain.size != 1 || !matchesPin(chain[0])) {
            throw LocalWifiPinMismatchException()
        }
        chain[0].checkValidity()
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

    fun matchesPin(certificate: X509Certificate): Boolean {
        val actualFingerprint = MessageDigest.getInstance("SHA-256")
            .digest(certificate.encoded)
        return MessageDigest.isEqual(expectedFingerprint, actualFingerprint)
    }
}

private fun decodeHex(value: String, expectedBytes: Int): ByteArray? {
    if (value.length != expectedBytes * 2) return null
    val bytes = ByteArray(expectedBytes)
    for (index in bytes.indices) {
        val high = Character.digit(value[index * 2], 16)
        val low = Character.digit(value[index * 2 + 1], 16)
        if (high < 0 || low < 0) {
            bytes.fill(0)
            return null
        }
        bytes[index] = ((high shl 4) or low).toByte()
    }
    return bytes
}

private fun ByteArray.toHex(): String = joinToString("") {
    "%02x".format(it.toInt() and 0xFF)
}
