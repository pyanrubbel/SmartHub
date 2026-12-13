package com.pyanrubbel.smarthub

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Locale
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal data class WifiCredentials(
    val ssid: String,
    val password: String
)

internal data class RelayCredentials(val url: String, val token: String)

internal fun decodeRememberedBleAddress(payload: ByteArray): String {
    val address = String(payload, StandardCharsets.UTF_8)
    if (!address.matches(Regex("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}"))) {
        throw IOException("Saved Bluetooth device identity is invalid")
    }
    return address.uppercase(Locale.ROOT)
}

internal data class PhoneLocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestampMillis: Long,
    val source: String
)

internal fun appendPhoneLocationFix(
    history: List<PhoneLocationFix>,
    fix: PhoneLocationFix,
    nowMillis: Long
): List<PhoneLocationFix> {
    require(fix.latitude.isFinite() && fix.latitude in -90.0..90.0)
    require(fix.longitude.isFinite() && fix.longitude in -180.0..180.0)
    require(fix.accuracyMeters.isFinite() && fix.accuracyMeters >= 0f)
    require(fix.timestampMillis in (nowMillis - 5 * 60_000L)..(nowMillis + 60_000L))
    require(fix.source in VALID_LOCATION_SOURCES)

    val cutoff = nowMillis - LOCATION_HISTORY_RETENTION_MS
    val retained = history.filter {
        it.timestampMillis in cutoff..nowMillis &&
            it.latitude.isFinite() && it.latitude in -90.0..90.0 &&
            it.longitude.isFinite() && it.longitude in -180.0..180.0 &&
            it.accuracyMeters.isFinite() && it.accuracyMeters >= 0f
    }
    val previous = retained.lastOrNull()
    val shouldAppend = previous == null ||
        fix.timestampMillis - previous.timestampMillis >= LOCATION_HISTORY_INTERVAL_MS ||
        distanceBetweenMeters(
            previous.latitude,
            previous.longitude,
            fix.latitude,
            fix.longitude
        ) >= LOCATION_HISTORY_MIN_DISTANCE_METERS

    if (!shouldAppend) return retained
    return (retained + fix).takeLast(MAX_LOCATION_HISTORY_ENTRIES)
}

internal fun encodePhoneLocationHistory(history: List<PhoneLocationFix>): ByteArray {
    val array = JSONArray()
    history.takeLast(MAX_LOCATION_HISTORY_ENTRIES).forEach { fix ->
        array.put(
            JSONObject()
                .put("lat", fix.latitude)
                .put("lon", fix.longitude)
                .put("accuracy_m", fix.accuracyMeters.toDouble())
                .put("time_ms", fix.timestampMillis)
                .put("source", fix.source)
        )
    }
    return array.toString().toByteArray(StandardCharsets.UTF_8)
}

internal fun decodePhoneLocationHistory(
    payload: ByteArray,
    nowMillis: Long
): List<PhoneLocationFix> {
    if (payload.size > MAX_LOCATION_HISTORY_BYTES) {
        throw IOException("Encrypted location history exceeds the size limit")
    }
    val array = try {
        JSONArray(String(payload, StandardCharsets.UTF_8))
    } catch (error: JSONException) {
        throw IOException("Encrypted location history format is invalid", error)
    }
    val history = ArrayList<PhoneLocationFix>(minOf(array.length(), MAX_LOCATION_HISTORY_ENTRIES))
    for (index in 0 until minOf(array.length(), MAX_LOCATION_HISTORY_ENTRIES)) {
        val item = array.optJSONObject(index) ?: continue
        val fix = PhoneLocationFix(
            latitude = item.optDouble("lat", Double.NaN),
            longitude = item.optDouble("lon", Double.NaN),
            accuracyMeters = item.optDouble("accuracy_m", Double.NaN).toFloat(),
            timestampMillis = item.optLong("time_ms", -1),
            source = item.optString("source")
        )
        if (fix.timestampMillis in (nowMillis - LOCATION_HISTORY_RETENTION_MS)..nowMillis &&
            fix.latitude.isFinite() && fix.latitude in -90.0..90.0 &&
            fix.longitude.isFinite() && fix.longitude in -180.0..180.0 &&
            fix.accuracyMeters.isFinite() && fix.accuracyMeters >= 0f &&
            fix.source in VALID_LOCATION_SOURCES
        ) {
            history.add(fix)
        }
    }
    return history.takeLast(MAX_LOCATION_HISTORY_ENTRIES)
}

internal class SecureAppStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        "smarthub_encrypted_state",
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun saveRememberedBleAddress(address: String) {
        val payload = address.toByteArray(StandardCharsets.UTF_8)
        try {
            decodeRememberedBleAddress(payload)
            writeEncrypted(BLE_DEVICE_KEY, payload)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun loadRememberedBleAddress(): String? {
        val payload = readEncrypted(BLE_DEVICE_KEY) ?: return null
        try {
            return decodeRememberedBleAddress(payload)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun clearRememberedBleAddress() {
        removeEncrypted(BLE_DEVICE_KEY)
    }

    @Synchronized
    fun saveRelayCredentials(credentials: RelayCredentials) {
        require(validRelayCredentials(credentials)) { "Invalid relay URL or token" }
        val payload = JSONObject().put("url", credentials.url).put("token", credentials.token)
            .toString().toByteArray(StandardCharsets.UTF_8)
        try {
            writeEncrypted(RELAY_CREDENTIALS_KEY, payload)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun loadRelayCredentials(): RelayCredentials? {
        val payload = readEncrypted(RELAY_CREDENTIALS_KEY) ?: return null
        try {
            val stored = JSONObject(String(payload, StandardCharsets.UTF_8))
            val credentials = RelayCredentials(stored.optString("url"), stored.optString("token"))
            if (!validRelayCredentials(credentials)) throw IOException("Saved relay settings are invalid")
            return credentials
        } catch (error: JSONException) {
            throw IOException("Could not read relay settings", error)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun clearRelayCredentials() {
        removeEncrypted(RELAY_CREDENTIALS_KEY)
    }

    @Synchronized
    fun saveWifiCredentials(ssid: String, password: String) {
        require(buildLocalWifiConfigPayload(ssid, password) != null) {
            "Wi-Fi SSID or password is invalid"
        }
        val payload = JSONObject()
            .put("ssid", ssid)
            .put("password", password)
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
        try {
            writeEncrypted(WIFI_CREDENTIALS_KEY, payload)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun loadWifiCredentials(): WifiCredentials? {
        val payload = readEncrypted(WIFI_CREDENTIALS_KEY) ?: return null
        try {
            val stored = JSONObject(String(payload, StandardCharsets.UTF_8))
            val credentials = WifiCredentials(
                ssid = stored.optString("ssid"),
                password = stored.optString("password")
            )
            return credentials.takeIf {
                buildLocalWifiConfigPayload(it.ssid, it.password) != null
            }
        } catch (error: JSONException) {
            throw IOException("Could not read the saved Wi-Fi credentials", error)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun saveLocalWifiSession(session: LocalWifiSession) {
        require(isPrivateIpv4Address(session.address))
        require(session.certificateFingerprint.size == 32)
        require(session.bearerToken.size == 16)
        val payload = JSONObject()
            .put("address", session.address)
            .put("fingerprint", Base64.encodeToString(session.certificateFingerprint, Base64.NO_WRAP))
            .put("token", Base64.encodeToString(session.bearerToken, Base64.NO_WRAP))
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
        try {
            writeEncrypted(WIFI_SESSION_KEY, payload)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun loadLocalWifiSession(): LocalWifiSession? {
        val payload = readEncrypted(WIFI_SESSION_KEY) ?: return null
        try {
            val stored = JSONObject(String(payload, StandardCharsets.UTF_8))
            val address = stored.optString("address")
            val fingerprint = Base64.decode(stored.optString("fingerprint"), Base64.NO_WRAP)
            val token = Base64.decode(stored.optString("token"), Base64.NO_WRAP)
            if (!isPrivateIpv4Address(address) ||
                fingerprint.size != 32 ||
                token.size != 16
            ) {
                fingerprint.fill(0)
                token.fill(0)
                throw IOException("Saved local Wi-Fi session is invalid")
            }
            return LocalWifiSession(address, fingerprint, token)
        } catch (error: JSONException) {
            throw IOException("Could not read the saved local Wi-Fi session", error)
        } catch (error: IllegalArgumentException) {
            throw IOException("Saved local Wi-Fi session is invalid", error)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun clearLocalWifiSession() {
        removeEncrypted(WIFI_SESSION_KEY)
    }

    @Synchronized
    fun saveLatestLocation(fix: PhoneLocationFix) {
        require(fix.latitude.isFinite() && fix.latitude in -90.0..90.0)
        require(fix.longitude.isFinite() && fix.longitude in -180.0..180.0)
        require(fix.accuracyMeters.isFinite() && fix.accuracyMeters >= 0f)
        require(fix.source in VALID_LOCATION_SOURCES)
        val payload = encodePhoneLocationFix(fix)
        try {
            writeEncrypted(LATEST_LOCATION_KEY, payload)
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun loadLatestLocation(nowMillis: Long = System.currentTimeMillis()): PhoneLocationFix? {
        val payload = readEncrypted(LATEST_LOCATION_KEY) ?: return null
        try {
            val fix = decodePhoneLocationFix(payload)
            if (fix.timestampMillis !in
                (nowMillis - LOCATION_HISTORY_RETENTION_MS)..nowMillis
            ) {
                removeEncrypted(LATEST_LOCATION_KEY)
                return null
            }
            return fix
        } finally {
            payload.fill(0)
        }
    }

    @Synchronized
    fun appendLocation(fix: PhoneLocationFix, nowMillis: Long = System.currentTimeMillis()): List<PhoneLocationFix> {
        require(fix.latitude.isFinite() && fix.latitude in -90.0..90.0)
        require(fix.longitude.isFinite() && fix.longitude in -180.0..180.0)
        require(fix.accuracyMeters.isFinite() && fix.accuracyMeters >= 0f)
        require(fix.timestampMillis in (nowMillis - 5 * 60_000L)..(nowMillis + 60_000L))
        require(fix.source in VALID_LOCATION_SOURCES)

        val oldPayload = readEncrypted(LOCATION_HISTORY_KEY)
        val history = if (oldPayload == null) {
            emptyList()
        } else {
            try {
                decodePhoneLocationHistory(oldPayload, nowMillis)
            } finally {
                oldPayload.fill(0)
            }
        }
        val updated = appendPhoneLocationFix(history, fix, nowMillis)
        val payload = encodePhoneLocationHistory(updated)
        try {
            writeEncrypted(LOCATION_HISTORY_KEY, payload)
        } finally {
            payload.fill(0)
        }
        saveLatestLocation(fix)
        return updated
    }

    @Synchronized
    fun loadLocationHistory(nowMillis: Long = System.currentTimeMillis()): List<PhoneLocationFix> {
        val payload = readEncrypted(LOCATION_HISTORY_KEY) ?: return emptyList()
        try {
            val history = decodePhoneLocationHistory(payload, nowMillis)
            val cleanedPayload = encodePhoneLocationHistory(history)
            try {
                writeEncrypted(LOCATION_HISTORY_KEY, cleanedPayload)
            } finally {
                cleanedPayload.fill(0)
            }
            return history
        } finally {
            payload.fill(0)
        }
    }

    private fun writeEncrypted(key: String, plaintext: ByteArray) {
        try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val ciphertext = cipher.doFinal(plaintext)
            val editor = preferences.edit()
                .putString("$key.iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString("$key.data", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            check(editor.commit()) { "Could not save encrypted SmartHub data" }
            ciphertext.fill(0)
        } catch (error: GeneralSecurityException) {
            throw IOException("Could not encrypt SmartHub data", error)
        }
    }

    private fun readEncrypted(key: String): ByteArray? {
        val ivValue = preferences.getString("$key.iv", null) ?: return null
        val dataValue = preferences.getString("$key.data", null)
            ?: throw IOException("Encrypted SmartHub data is incomplete")
        try {
            val iv = Base64.decode(ivValue, Base64.NO_WRAP)
            val ciphertext = Base64.decode(dataValue, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            )
            return cipher.doFinal(ciphertext)
        } catch (error: AEADBadTagException) {
            removeEncrypted(key)
            throw IOException("Encrypted SmartHub data failed authentication", error)
        } catch (error: GeneralSecurityException) {
            throw IOException("Could not decrypt SmartHub data", error)
        } catch (error: IllegalArgumentException) {
            throw IOException("Encrypted SmartHub data format is invalid", error)
        }
    }

    private fun removeEncrypted(key: String) {
        check(
            preferences.edit()
                .remove("$key.iv")
                .remove("$key.data")
                .commit()
        ) { "Could not delete encrypted SmartHub data" }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        val current = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (current != null) return current

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val BLE_DEVICE_KEY = "ble_device"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val KEY_ALIAS = "smarthub_local_state_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_LENGTH_BITS = 128
        const val WIFI_CREDENTIALS_KEY = "wifi_credentials"
        const val WIFI_SESSION_KEY = "wifi_session"
        const val LOCATION_HISTORY_KEY = "location_history"
        const val LATEST_LOCATION_KEY = "latest_location"
        const val RELAY_CREDENTIALS_KEY = "relay_credentials"
    }
}

private fun encodePhoneLocationFix(fix: PhoneLocationFix): ByteArray =
    JSONObject()
        .put("lat", fix.latitude)
        .put("lon", fix.longitude)
        .put("accuracy_m", fix.accuracyMeters.toDouble())
        .put("time_ms", fix.timestampMillis)
        .put("source", fix.source)
        .toString()
        .toByteArray(StandardCharsets.UTF_8)

private fun decodePhoneLocationFix(payload: ByteArray): PhoneLocationFix {
    val stored = try {
        JSONObject(String(payload, StandardCharsets.UTF_8))
    } catch (error: JSONException) {
        throw IOException("Could not read the last saved location", error)
    }
    val fix = PhoneLocationFix(
        latitude = stored.optDouble("lat", Double.NaN),
        longitude = stored.optDouble("lon", Double.NaN),
        accuracyMeters = stored.optDouble("accuracy_m", Double.NaN).toFloat(),
        timestampMillis = stored.optLong("time_ms", -1),
        source = stored.optString("source")
    )
    if (!fix.latitude.isFinite() || fix.latitude !in -90.0..90.0 ||
        !fix.longitude.isFinite() || fix.longitude !in -180.0..180.0 ||
        !fix.accuracyMeters.isFinite() || fix.accuracyMeters < 0f ||
        fix.timestampMillis < 0 || fix.source !in VALID_LOCATION_SOURCES
    ) {
        throw IOException("The last saved location is invalid")
    }
    return fix
}

private fun distanceBetweenMeters(
    firstLatitude: Double,
    firstLongitude: Double,
    secondLatitude: Double,
    secondLongitude: Double
): Double {
    val firstLatitudeRadians = Math.toRadians(firstLatitude)
    val secondLatitudeRadians = Math.toRadians(secondLatitude)
    val latitudeDelta = secondLatitudeRadians - firstLatitudeRadians
    val longitudeDelta = Math.toRadians(secondLongitude - firstLongitude)
    val haversine = sin(latitudeDelta / 2) * sin(latitudeDelta / 2) +
        cos(firstLatitudeRadians) * cos(secondLatitudeRadians) *
        sin(longitudeDelta / 2) * sin(longitudeDelta / 2)
    return EARTH_RADIUS_METERS * 2 * asin(sqrt(haversine.coerceIn(0.0, 1.0)))
}

private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val LOCATION_HISTORY_RETENTION_MS = 30L * 24 * 60 * 60 * 1000
private const val LOCATION_HISTORY_INTERVAL_MS = 5 * 60_000L
private const val LOCATION_HISTORY_MIN_DISTANCE_METERS = 100.0
private const val MAX_LOCATION_HISTORY_ENTRIES = 20_000
private const val MAX_LOCATION_HISTORY_BYTES = 5 * 1024 * 1024
private val VALID_LOCATION_SOURCES = setOf("gps", "network")
