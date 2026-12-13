#include <ArduinoJson.h>
#include <BLE.h>
#include <esp_https_server.h>
#include <esp_random.h>
#include <Preferences.h>
#include <nvs.h>
#include <TFT_eSPI.h>
#include <WiFi.h>
#if __has_include("relay_config.h")
#include "relay_config.h"
#include <WebSocketsClient.h>
#include <time.h>
#define SMARTHUB_RELAY_ENABLED 1
#else
#define SMARTHUB_RELAY_ENABLED 0
#endif
#ifndef ILI9488_DRIVER
#error "SmartHub_TFT_BLE requires the project ILI9488 TFT_eSPI setup"
#endif
#include <freertos/FreeRTOS.h>
#include <freertos/queue.h>
#include <math.h>
#include <mbedtls/md.h>
#include <mbedtls/pem.h>
#include <mbedtls/pk.h>
#include <mbedtls/x509_crt.h>
#include <stdint.h>
#include <stdlib.h>
#include <stdio.h>
#include <string.h>
#include <psa/crypto.h>
#include <vector>

namespace {

const BLEUUID SERVICE_UUID("7f510001-1b15-4f4d-8a4c-a8bbde0b0c01");
const BLEUUID PHONE_TO_ESP_UUID("7f510002-1b15-4f4d-8a4c-a8bbde0b0c01");
const BLEUUID ESP_TO_PHONE_UUID("7f510003-1b15-4f4d-8a4c-a8bbde0b0c01");

constexpr uint8_t PROTOCOL_VERSION = 1;
constexpr uint8_t HEADER_BYTES = 8;
constexpr uint8_t CRC_BYTES = 4;
constexpr size_t MAX_MESSAGE_BYTES = 3000;
constexpr uint32_t REASSEMBLY_TIMEOUT_MS = 10000;
constexpr uint32_t NOTIFICATION_DISPLAY_MS = 7000;
constexpr uint32_t WEATHER_STALE_MS = 60UL * 60UL * 1000UL;
constexpr uint32_t LOCATION_STALE_MS = 5UL * 60UL * 1000UL;
constexpr uint32_t WIFI_CONNECT_TIMEOUT_MS = 20000;
constexpr uint32_t WIFI_API_RETRY_MS = 10000;
constexpr uint32_t WIFI_API_PORT = 443;
constexpr char LOCAL_WIFI_NVS_NAMESPACE[] = "smarthub_wifi";
constexpr char LOCAL_WIFI_NVS_KEY[] = "credentials";
constexpr uint8_t LOCAL_WIFI_CREDENTIALS_VERSION = 1;
constexpr size_t MAX_ROUTE_POINTS = 64;
constexpr size_t MAX_ROUTE_POIS = 4;
constexpr size_t MAX_NOTIFICATION_PAYLOAD_BYTES = 384;
constexpr size_t BLE_NOTIFICATION_CHUNK_BYTES = 12;
constexpr UBaseType_t BLE_NOTIFICATION_QUEUE_DEPTH = 80;
static_assert(
    BLE_NOTIFICATION_QUEUE_DEPTH >=
        2 * ((MAX_NOTIFICATION_PAYLOAD_BYTES + CRC_BYTES +
              BLE_NOTIFICATION_CHUNK_BYTES - 1) / BLE_NOTIFICATION_CHUNK_BYTES),
    "BLE notification queue must fit two maximum-sized messages");
constexpr size_t WIFI_API_TOKEN_BYTES = 16;
constexpr size_t WIFI_API_TOKEN_HEX_BYTES = WIFI_API_TOKEN_BYTES * 2;
constexpr size_t WIFI_CERT_FINGERPRINT_BYTES = 32;
constexpr size_t WIFI_CERT_FINGERPRINT_HEX_BYTES =
    WIFI_CERT_FINGERPRINT_BYTES * 2;
constexpr size_t WIFI_TLS_CERT_PEM_BYTES = 2048;
constexpr size_t WIFI_TLS_KEY_PEM_BYTES = 1024;
constexpr size_t WIFI_TLS_CERT_DER_BYTES = 1536;
#if defined(SMARTHUB_SECURE_IDF_TARGET)
constexpr char LOCAL_TLS_NVS_NAMESPACE[] = "smarthub_tls";
constexpr char LOCAL_TLS_NVS_KEY[] = "identity";
constexpr uint32_t LOCAL_TLS_IDENTITY_MAGIC = 0x5348544C;
constexpr uint16_t LOCAL_TLS_IDENTITY_VERSION = 1;
constexpr uint8_t LOCAL_TLS_IDENTITY_PROVISIONING = 1;
constexpr uint8_t LOCAL_TLS_IDENTITY_READY = 2;
constexpr psa_key_id_t LOCAL_TLS_SIGNING_KEY_ID = 0x00534801;
constexpr psa_key_id_t LOCAL_TLS_TOKEN_KEY_ID = 0x00534802;
constexpr char LOCAL_TLS_TOKEN_CONTEXT[] = "SmartHub local API token v1";
static_assert(LOCAL_TLS_SIGNING_KEY_ID >= PSA_KEY_ID_USER_MIN &&
                  LOCAL_TLS_SIGNING_KEY_ID <= PSA_KEY_ID_USER_MAX &&
                  LOCAL_TLS_TOKEN_KEY_ID >= PSA_KEY_ID_USER_MIN &&
                  LOCAL_TLS_TOKEN_KEY_ID <= PSA_KEY_ID_USER_MAX,
              "SmartHub PSA key IDs must be in the application-owned range");

struct StoredLocalTlsIdentity {
  uint32_t magic;
  uint16_t version;
  uint16_t certificatePemLength;
  uint8_t state;
  uint8_t reserved[3];
  char certificatePem[WIFI_TLS_CERT_PEM_BYTES];
};

enum class LocalTlsIdentityAction : uint8_t {
  Reject,
  Create,
  Resume,
  Restore,
};

constexpr LocalTlsIdentityAction classifyLocalTlsIdentity(
    bool recordExists, bool recordMetadataValid, uint8_t state,
    uint16_t certificatePemLength, bool signingKeyExists,
    bool tokenKeyExists, bool signingKeyValid, bool tokenKeyValid) {
  if (!recordExists) {
    return signingKeyExists || tokenKeyExists
               ? LocalTlsIdentityAction::Reject
               : LocalTlsIdentityAction::Create;
  }
  if (!recordMetadataValid) return LocalTlsIdentityAction::Reject;
  if (state == LOCAL_TLS_IDENTITY_PROVISIONING) {
    return certificatePemLength == 0 && signingKeyValid && tokenKeyValid
               ? LocalTlsIdentityAction::Resume
               : LocalTlsIdentityAction::Reject;
  }
  if (state == LOCAL_TLS_IDENTITY_READY) {
    return certificatePemLength != 0 && signingKeyExists && tokenKeyExists &&
                   signingKeyValid && tokenKeyValid
               ? LocalTlsIdentityAction::Restore
               : LocalTlsIdentityAction::Reject;
  }
  return LocalTlsIdentityAction::Reject;
}

static_assert(
    classifyLocalTlsIdentity(false, false, 0, 0, false, false, true, true) ==
        LocalTlsIdentityAction::Create,
    "An erased identity store must start a new provisioning cycle");
static_assert(
    classifyLocalTlsIdentity(false, false, 0, 0, true, false, true, true) ==
        LocalTlsIdentityAction::Reject,
    "Orphaned persistent keys must not be silently adopted");
static_assert(
    classifyLocalTlsIdentity(false, false, 0, 0, false, true, true, true) ==
        LocalTlsIdentityAction::Reject,
    "An orphaned token key must not be silently adopted");
static_assert(
    classifyLocalTlsIdentity(true, true, LOCAL_TLS_IDENTITY_PROVISIONING, 0,
                              false, false, true, true) ==
        LocalTlsIdentityAction::Resume,
    "Provisioning must resume when interrupted before key creation");
static_assert(
    classifyLocalTlsIdentity(true, true, LOCAL_TLS_IDENTITY_PROVISIONING, 0,
                              true, false, true, true) ==
        LocalTlsIdentityAction::Resume,
    "Provisioning must resume when interrupted after one key");
static_assert(
    classifyLocalTlsIdentity(true, true, LOCAL_TLS_IDENTITY_PROVISIONING, 1,
                              true, true, true, true) ==
        LocalTlsIdentityAction::Reject,
    "Provisioning metadata must not contain a certificate");
static_assert(
    classifyLocalTlsIdentity(true, true, LOCAL_TLS_IDENTITY_PROVISIONING, 0,
                              true, false, false, true) ==
        LocalTlsIdentityAction::Reject,
    "Provisioning must fail closed when an existing key has wrong attributes");
static_assert(
    classifyLocalTlsIdentity(true, false, LOCAL_TLS_IDENTITY_READY, 1, true,
                              true, true, true) ==
        LocalTlsIdentityAction::Reject,
    "Corrupt or unsupported identity metadata must fail closed");
static_assert(
    classifyLocalTlsIdentity(true, true, LOCAL_TLS_IDENTITY_READY, 1, true,
                              true, true, true) ==
        LocalTlsIdentityAction::Restore,
    "A complete ready identity must be restored");
static_assert(
    classifyLocalTlsIdentity(true, true, LOCAL_TLS_IDENTITY_READY, 1, false,
                              true, true, true) ==
        LocalTlsIdentityAction::Reject,
    "A ready identity with a missing signing key must fail closed");
static_assert(
    classifyLocalTlsIdentity(true, true, LOCAL_TLS_IDENTITY_READY, 1, true,
                              false, true, true) ==
        LocalTlsIdentityAction::Reject,
    "A ready identity with a missing token key must fail closed");
static_assert(
    classifyLocalTlsIdentity(true, true, LOCAL_TLS_IDENTITY_READY, 1, true,
                              true, false, true) ==
        LocalTlsIdentityAction::Reject,
    "A ready identity with unexpected key attributes must fail closed");
#endif
constexpr bool TFT_HARDWARE_ENABLED = true;
constexpr bool TOUCH_DIAGNOSTIC_ENABLED = false;
constexpr bool TOUCH_CALIBRATION_ENABLED = false;
constexpr bool TOUCH_INPUT_ENABLED = true;
constexpr int8_t TOUCH_SCK_PIN = 18;
constexpr int8_t TOUCH_MISO_PIN = 17;
constexpr int8_t TOUCH_MOSI_PIN = 16;
constexpr int8_t TOUCH_CS_PIN = 15;
constexpr uint16_t TOUCH_PRESSURE_THRESHOLD = 300;
constexpr uint16_t TOUCH_SWIPE_MIN_DISTANCE = 60;
constexpr uint8_t TOUCH_RELEASE_SAMPLES_REQUIRED = 3;
constexpr uint32_t TOUCH_GESTURE_DEBOUNCE_MS = 300;
constexpr float TOUCH_X_RAW_TO_SCREEN_SLOPE = -0.12866f;
constexpr float TOUCH_X_RAW_TO_SCREEN_OFFSET = 491.43f;
constexpr float TOUCH_Y_RAW_TO_SCREEN_SLOPE = -0.08475f;
constexpr float TOUCH_Y_RAW_TO_SCREEN_OFFSET = 316.78f;

constexpr uint8_t TFT_ROTATION_PORTRAIT = 0;
constexpr uint8_t TFT_ROTATION_LANDSCAPE = 1;
constexpr uint8_t TFT_DEFAULT_ROTATION = TFT_ROTATION_LANDSCAPE;
constexpr char TFT_UI_NVS_NAMESPACE[] = "smarthub_ui";
constexpr char TFT_UI_ROTATION_KEY[] = "rotation";
constexpr int16_t TFT_HEADER_HEIGHT = 42;
constexpr int16_t TFT_FOOTER_HEIGHT = 48;
constexpr int16_t TFT_SCREEN_GUTTER = 12;

constexpr uint16_t COLOR_BACKGROUND = 0x0841;
constexpr uint16_t COLOR_PANEL = 0x18E3;
constexpr uint16_t COLOR_BORDER = 0x4208;
constexpr uint16_t COLOR_TEXT = 0xFFFF;
constexpr uint16_t COLOR_MUTED = 0xBDF7;
constexpr uint16_t COLOR_ACCENT = 0xFD20;
constexpr uint16_t COLOR_ROUTE = 0x07FF;
constexpr uint16_t COLOR_SUCCESS = 0x07E0;
constexpr uint16_t COLOR_ERROR = 0xF9AA;

struct TftRect {
  int16_t x;
  int16_t y;
  int16_t width;
  int16_t height;
};

enum MessageType : uint8_t {
  TYPE_NAVIGATION = 1,
  TYPE_MEDIA = 2,
  TYPE_NOTIFICATION = 3,
  TYPE_PHONE_STATUS = 4,
  TYPE_WEATHER = 5,
  TYPE_WIFI_CONFIG = 6,
  TYPE_PHONE_LOCATION = 7,
  TYPE_PARKING_SENSOR_EVENT = 18,
  TYPE_STATUS = 16,
  TYPE_REQUEST_STATUS = 17,
  TYPE_ACK = 126,
  TYPE_ERROR = 127
};

enum ErrorCode : uint8_t {
  ERROR_BAD_FRAME = 1,
  ERROR_OUT_OF_ORDER = 2,
  ERROR_TOO_LARGE = 3,
  ERROR_UNSUPPORTED_TYPE = 4,
  ERROR_INVALID_PAYLOAD = 5,
  ERROR_UI_QUEUE_FULL = 6,
  ERROR_MESSAGE_QUEUE_FULL = 7,
  ERROR_WIFI_CONFIGURATION_FAILED = 8
};

enum class Page : uint8_t {
  Navigation = 1,
  Status = 2,
  Media = 3
};

enum class LocalWifiState : uint8_t {
  NotConfigured = 0,
  Connecting = 1,
  Connected = 2,
  Failed = 3,
  Reconnecting = 4
};

enum class LocalWifiConfigResult : uint8_t {
  Started,
  InvalidPayload,
  PersistenceFailed,
  SetupFailed
};

struct StoredLocalWifiCredentials {
  uint8_t version;
  char ssid[33];
  char password[64];
};

struct IncomingMessage {
  bool active = false;
  uint8_t type = 0;
  uint16_t messageId = 0;
  uint8_t chunkCount = 0;
  uint8_t nextChunkIndex = 0;
  uint32_t lastFrameAt = 0;
  std::vector<uint8_t> payload;
};

struct CompletedMessage {
  uint8_t type = 0;
  uint16_t messageId = 0;
  uint16_t connectionHandle = 0xFFFF;
  uint32_t connectionGeneration = 0;
  uint16_t payloadLength = 0;
  uint8_t payload[MAX_MESSAGE_BYTES] = {};
};

struct RoutePoint {
  int32_t latitudeE5 = 0;
  int32_t longitudeE5 = 0;
};

struct RoutePoi {
  int32_t latitudeE5 = 0;
  int32_t longitudeE5 = 0;
  uint8_t category = 0;
};

struct TouchCalibrationTarget {
  uint16_t screenX;
  uint16_t screenY;
};

struct TouchCalibrationReading {
  uint16_t rawX;
  uint16_t rawY;
};

struct TouchGestureState {
  int16_t startX = 0;
  int16_t startY = 0;
  int16_t endX = 0;
  int16_t endY = 0;
  uint32_t lastReadAt = 0;
  uint32_t lastGestureAt = 0;
  uint8_t releaseSamples = 0;
  bool active = false;
  bool hasHandledGesture = false;
};

constexpr size_t TOUCH_CALIBRATION_TARGET_COUNT = 5;

struct UiEvent {
  uint8_t type = 0;
  uint32_t connectionGeneration = 0;
  bool localWifiSource = false;
  int32_t remainingDistanceM = 0;
  int32_t durationS = 0;
  int32_t nextDistanceM = 0;
  int32_t phoneBatteryPercent = 0;
  int32_t rainProbabilityPercent = 0;
  double phoneLatitude = 0;
  double phoneLongitude = 0;
  float locationAccuracyMeters = 0;
  uint64_t locationTimestampMillis = 0;
  float temperatureCelsius = 0;
  uint8_t routePointCount = 0;
  RoutePoint routePoints[MAX_ROUTE_POINTS] = {};
  uint8_t routePoiCount = 0;
  RoutePoi routePois[MAX_ROUTE_POIS] = {};
  char instruction[64] = {};
  char street[64] = {};
  char title[64] = {};
  char details[96] = {};
  char source[32] = {};
  char body[128] = {};
  char network[64] = {};
  char condition[48] = {};
  char locationSource[16] = {};
};

struct BleNotification {
  uint16_t connectionHandle = 0xFFFF;
  uint16_t messageId = 0;
  uint8_t type = 0;
  uint8_t chunkIndex = 0;
  uint8_t chunkCount = 0;
  uint8_t payloadLength = 0;
  uint8_t payload[BLE_NOTIFICATION_CHUNK_BYTES] = {};
  uint32_t checksum = 0;
};

struct UiState {
  bool demoData = false;
  bool hasNavigation = false;
  bool hasMedia = false;
  bool hasNotification = false;
  bool hasPhoneStatus = false;
  bool hasPhoneLocation = false;
  bool phoneLocationStale = false;
  bool hasWeather = false;
  bool weatherStale = false;
  uint32_t notificationShownAt = 0;
  uint32_t weatherUpdatedAt = 0;
  uint32_t phoneLocationReceivedAt = 0;
  int32_t phoneBatteryPercent = 0;
  double phoneLatitude = 0;
  double phoneLongitude = 0;
  float locationAccuracyMeters = 0;
  uint64_t locationTimestampMillis = 0;
  int32_t rainProbabilityPercent = 0;
  float temperatureCelsius = 0;
  int32_t remainingDistanceM = 0;
  int32_t durationS = 0;
  int32_t nextDistanceM = 0;
  uint8_t routePointCount = 0;
  RoutePoint routePoints[MAX_ROUTE_POINTS] = {};
  uint8_t routePoiCount = 0;
  RoutePoi routePois[MAX_ROUTE_POIS] = {};
  char routeSource[32] = {};
  char instruction[64] = {};
  char street[64] = {};
  char mediaTitle[64] = {};
  char mediaDetails[96] = {};
  char notificationSource[32] = {};
  char notificationTitle[64] = {};
  char notificationBody[128] = {};
  char network[64] = {};
  char condition[48] = {};
  char locationSource[16] = {};
};

struct PhoneLocationSnapshot {
  bool valid = false;
  double latitude = 0;
  double longitude = 0;
  float accuracyMeters = 0;
  uint64_t timestampMillis = 0;
  char source[16] = {};
};

BLEServer bleServer;
BLECharacteristic txCharacteristic;
BLESecurity security;
IncomingMessage incoming;
TFT_eSPI* tftDisplay = nullptr;
bool touchPinsReady = false;
TouchGestureState touchGesture;
TouchCalibrationReading touchCalibrationReadings[
    TOUCH_CALIBRATION_TARGET_COUNT] = {};
uint8_t touchCalibrationTargetIndex = 0;
uint8_t touchCalibrationReleaseSamples = 0;
bool touchCalibrationWaitingForRelease = false;
bool touchCalibrationComplete = false;
#define tft (*tftDisplay)

TouchCalibrationTarget getTouchCalibrationTarget(size_t index) {
  const uint16_t width = static_cast<uint16_t>(tft.width());
  const uint16_t height = static_cast<uint16_t>(tft.height());
  constexpr uint16_t margin = 35;
  const TouchCalibrationTarget targets[] = {
      {margin, margin},
      {static_cast<uint16_t>(width - margin - 1), margin},
      {static_cast<uint16_t>(width / 2), static_cast<uint16_t>(height / 2)},
      {margin, static_cast<uint16_t>(height - margin - 1)},
      {static_cast<uint16_t>(width - margin - 1),
       static_cast<uint16_t>(height - margin - 1)}};
  return targets[index < TOUCH_CALIBRATION_TARGET_COUNT ? index : 0];
}

QueueHandle_t uiEventQueue = nullptr;
QueueHandle_t bleNotificationQueue = nullptr;
QueueHandle_t completedMessageQueue = nullptr;
volatile bool bleConnected = false;
volatile bool bleAuthenticated = false;
volatile uint16_t authenticatedConnHandle = 0xFFFF;
volatile uint32_t bleConnectionGeneration = 0;
volatile bool bleNotificationQueueOverflow = false;
volatile bool bleMessageQueueOverflow = false;
Page currentPage = Page::Navigation;
uint8_t displayRotation = TFT_DEFAULT_ROTATION;
UiState ui;
LocalWifiState localWifiState = LocalWifiState::NotConfigured;
LocalWifiState announcedLocalWifiState = LocalWifiState::NotConfigured;
uint32_t localWifiConnectStartedAt = 0;
uint32_t localWifiApiLastAttemptAt = 0;
uint32_t localWifiApiStopAttemptAt = 0;
bool localWifiConfigured = false;
bool localWifiApiAttempted = false;
bool localWifiApiStopAttempted = false;
bool announcedLocalWifiApiReady = false;
portMUX_TYPE phoneLocationMux = portMUX_INITIALIZER_UNLOCKED;
PhoneLocationSnapshot phoneLocationSnapshot;
#if SMARTHUB_RELAY_ENABLED
WebSocketsClient relaySocket;
#endif
httpd_handle_t wifiHttpsServer = nullptr;
bool wifiApiReady = false;
char wifiApiTokenHex[WIFI_API_TOKEN_HEX_BYTES + 1] = {};
char wifiCertFingerprintHex[WIFI_CERT_FINGERPRINT_HEX_BYTES + 1] = {};
#if defined(SMARTHUB_SECURE_IDF_TARGET)
StoredLocalTlsIdentity wifiTlsIdentity = {};
esp_key_config_t wifiTlsServerKeyConfig = {};
#else
char wifiServerCertPem[WIFI_TLS_CERT_PEM_BYTES] = {};
char wifiServerKeyPem[WIFI_TLS_KEY_PEM_BYTES] = {};
#endif

#if SMARTHUB_RELAY_ENABLED
void relayEvent(WStype_t type, uint8_t*, size_t) {
  if (type == WStype_CONNECTED) Serial.println("Cloud relay connected.");
  if (type == WStype_DISCONNECTED) Serial.println("Cloud relay disconnected; retrying.");
}

void relayTask(void*) {
  const char* token = SMARTHUB_RELAY_DEVICE_TOKEN;
  const char* host = SMARTHUB_RELAY_HOST;
  const size_t tokenLength = strlen(token);
  if (tokenLength < 32 || tokenLength > 128 || strlen(host) == 0 ||
      strlen(SMARTHUB_RELAY_CA) < 200) {
    Serial.println("Cloud relay configuration invalid; relay disabled.");
    vTaskDelete(nullptr);
    return;
  }
  for (size_t i = 0; i < tokenLength; ++i) {
    const char c = token[i];
    if (!((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') ||
          (c >= '0' && c <= '9') || c == '_' || c == '-')) {
      Serial.println("Cloud relay token invalid; relay disabled.");
      vTaskDelete(nullptr);
      return;
    }
  }
  relaySocket.onEvent(relayEvent);
  bool initialized = false;
  bool timeRequested = false;
  bool wasConnected = false;
  uint32_t lastSent = 0;
  while (true) {
    if (WiFi.status() != WL_CONNECTED) {
      if (initialized) relaySocket.disconnect();
      wasConnected = false;
      vTaskDelay(pdMS_TO_TICKS(1000));
      continue;
    }
    if (!timeRequested) {
      configTime(0, 0, "pool.ntp.org", "time.cloudflare.com");
      timeRequested = true;
      Serial.println("Cloud relay waiting for network time for TLS.");
    }
    if (time(nullptr) < 1704067200) {
      vTaskDelay(pdMS_TO_TICKS(1000));
      continue;
    }
    if (!initialized) {
      relaySocket.beginSslWithCA(host, 443, "/v1/device", SMARTHUB_RELAY_CA, "");
      const String authorization = String("Bearer ") + token;
      relaySocket.setAuthorization(authorization.c_str());
      relaySocket.setReconnectInterval(30000);
      relaySocket.enableHeartbeat(30000, 10000, 2);
      initialized = true;
    }
    relaySocket.loop();
    const bool connected = relaySocket.isConnected();
    if (connected && (!wasConnected || millis() - lastSent >= 60000UL)) {
      PhoneLocationSnapshot location;
      portENTER_CRITICAL(&phoneLocationMux);
      location = phoneLocationSnapshot;
      portEXIT_CRITICAL(&phoneLocationMux);
      StaticJsonDocument<512> document;
      document["type"] = "telemetry";
      document["wifiRssi"] = WiFi.RSSI();
      if (location.valid) {
        JsonObject fix = document.createNestedObject("phoneLocation");
        fix["latitude"] = location.latitude;
        fix["longitude"] = location.longitude;
        fix["accuracy_m"] = location.accuracyMeters;
        fix["time_ms"] = location.timestampMillis;
        fix["source"] = location.source;
      }
      String json;
      serializeJson(document, json);
      if (!relaySocket.sendTXT(json)) Serial.println("Cloud telemetry send failed.");
      lastSent = millis();
    }
    wasConnected = connected;
    vTaskDelay(pdMS_TO_TICKS(50));
  }
}
#endif

uint32_t crc32(const uint8_t* data, size_t length) {
  uint32_t crc = 0xFFFFFFFFUL;
  for (size_t i = 0; i < length; ++i) {
    crc ^= data[i];
    for (uint8_t bit = 0; bit < 8; ++bit) {
      crc = (crc & 1U) ? ((crc >> 1) ^ 0xEDB88320UL) : (crc >> 1);
    }
  }
  return crc ^ 0xFFFFFFFFUL;
}

void resetIncoming() {
  incoming.active = false;
  incoming.type = 0;
  incoming.messageId = 0;
  incoming.chunkCount = 0;
  incoming.nextChunkIndex = 0;
  incoming.lastFrameAt = 0;
  incoming.payload.clear();
}

void notifyFrame(uint8_t type, uint16_t messageId, const uint8_t* payload,
                 size_t payloadLength) {
  if (bleNotificationQueue == nullptr ||
      payloadLength > MAX_NOTIFICATION_PAYLOAD_BYTES ||
      !bleAuthenticated || authenticatedConnHandle == 0xFFFF) {
    return;
  }

  constexpr size_t fragmentCapacity = BLE_NOTIFICATION_CHUNK_BYTES;
  const size_t chunkCount = max(
      static_cast<size_t>(1),
      (payloadLength + CRC_BYTES + fragmentCapacity - 1) / fragmentCapacity);
  if (chunkCount > 0xFF) {
    bleNotificationQueueOverflow = true;
    return;
  }

  const uint32_t checksum = crc32(payload, payloadLength);
  size_t payloadOffset = 0;
  for (size_t index = 0; index < chunkCount; ++index) {
    const bool isLast = index == chunkCount - 1;
    const size_t dataCapacity =
        isLast ? BLE_NOTIFICATION_CHUNK_BYTES - CRC_BYTES
               : BLE_NOTIFICATION_CHUNK_BYTES;
    const size_t fragmentLength =
        min(dataCapacity, payloadLength - payloadOffset);

    BleNotification notification = {};
    notification.connectionHandle = authenticatedConnHandle;
    notification.messageId = messageId;
    notification.type = type;
    notification.chunkIndex = static_cast<uint8_t>(index);
    notification.chunkCount = static_cast<uint8_t>(chunkCount);
    notification.payloadLength = static_cast<uint8_t>(fragmentLength);
    notification.checksum = checksum;
    if (fragmentLength > 0) {
      memcpy(notification.payload, payload + payloadOffset, fragmentLength);
      payloadOffset += fragmentLength;
    }
    if (xQueueSend(bleNotificationQueue, &notification, 0) != pdTRUE) {
      bleNotificationQueueOverflow = true;
      return;
    }
  }
}

void handleBleNotifications() {
  if (bleNotificationQueue == nullptr) return;

  if (bleNotificationQueueOverflow) {
    bleNotificationQueueOverflow = false;
    Serial.println("BLE notification queue full; response dropped");
  }
  if (!bleAuthenticated || authenticatedConnHandle == 0xFFFF ||
      !txCharacteristic) {
    return;
  }

  BleNotification notification;
  if (xQueueReceive(bleNotificationQueue, &notification, 0) != pdTRUE) return;
  if (notification.connectionHandle != authenticatedConnHandle) return;

  uint8_t frame[HEADER_BYTES + BLE_NOTIFICATION_CHUNK_BYTES] = {};
  frame[0] = 'S';
  frame[1] = 'H';
  frame[2] = PROTOCOL_VERSION;
  frame[3] = notification.type;
  frame[4] = static_cast<uint8_t>(notification.messageId & 0xFF);
  frame[5] = static_cast<uint8_t>((notification.messageId >> 8) & 0xFF);
  frame[6] = notification.chunkIndex;
  frame[7] = notification.chunkCount;
  if (notification.payloadLength > 0) {
    memcpy(frame + HEADER_BYTES, notification.payload,
           notification.payloadLength);
  }

  const bool isLast = notification.chunkIndex ==
                      notification.chunkCount - 1;
  const size_t checksumOffset =
      HEADER_BYTES + notification.payloadLength;
  if (isLast) {
    for (uint8_t byte = 0; byte < CRC_BYTES; ++byte) {
      frame[checksumOffset + byte] =
          static_cast<uint8_t>((notification.checksum >> (byte * 8)) & 0xFF);
    }
  }

  const size_t frameLength = checksumOffset + (isLast ? CRC_BYTES : 0);
  txCharacteristic.setValue(frame, frameLength);
  const BTStatus status = txCharacteristic.notify(
      notification.connectionHandle, frame, frameLength);
  if (!status) {
    Serial.printf("BLE notify failed: %s\n", status.toString());
  }
}

void sendAck(uint16_t messageId, uint8_t originalType, uint8_t result) {
  const uint8_t payload[] = {originalType, result};
  notifyFrame(TYPE_ACK, messageId, payload, sizeof(payload));
}

void sendError(uint16_t messageId, uint8_t code) {
  notifyFrame(TYPE_ERROR, messageId, &code, sizeof(code));
}

void sendStatus(uint16_t messageId) {
  DynamicJsonDocument document(512);
  document["w"] = static_cast<unsigned int>(localWifiState);
  if (wifiApiReady && localWifiState == LocalWifiState::Connected &&
      WiFi.status() == WL_CONNECTED) {
    document["ip"] = WiFi.localIP().toString();
    document["fp"] = wifiCertFingerprintHex;
    document["token"] = wifiApiTokenHex;
  }
  PhoneLocationSnapshot location;
  portENTER_CRITICAL(&phoneLocationMux);
  location = phoneLocationSnapshot;
  portEXIT_CRITICAL(&phoneLocationMux);
  if (location.valid) {
    JsonObject phoneLocation = document.createNestedObject("location");
    phoneLocation["latitude"] = location.latitude;
    phoneLocation["longitude"] = location.longitude;
    phoneLocation["accuracy_m"] = location.accuracyMeters;
    phoneLocation["time_ms"] = location.timestampMillis;
    phoneLocation["source"] = location.source;
  }
  char payload[MAX_NOTIFICATION_PAYLOAD_BYTES] = {};
  const size_t payloadLength = serializeJson(document, payload, sizeof(payload));
  if (payloadLength == 0 || payloadLength >= sizeof(payload)) {
    Serial.println("BLE status payload could not be encoded");
    return;
  }
  notifyFrame(TYPE_STATUS, messageId,
              reinterpret_cast<const uint8_t*>(payload), payloadLength);
}

bool isJsonObject(const std::vector<uint8_t>& payload) {
  if (payload.size() < 2) return false;
  size_t first = 0;
  size_t last = payload.size() - 1;
  while (first < payload.size() &&
         (payload[first] == ' ' || payload[first] == '\n' ||
          payload[first] == '\r' || payload[first] == '\t')) {
    ++first;
  }
  while (last > first &&
         (payload[last] == ' ' || payload[last] == '\n' ||
          payload[last] == '\r' || payload[last] == '\t')) {
    --last;
  }
  return first <= last && payload[first] == '{' && payload[last] == '}';
}

bool copyJsonString(JsonVariantConst value, char* destination,
                    size_t destinationSize) {
  if (!value.is<const char*>()) return false;
  const char* text = value.as<const char*>();
  const size_t length = strlen(text);
  if (length >= destinationSize) return false;
  memcpy(destination, text, length + 1);
  return true;
}

bool copyWifiCredential(JsonVariantConst value, char* destination,
                        size_t destinationSize, size_t minimumLength) {
  if (!value.is<const char*>()) return false;
  const char* text = value.as<const char*>();
  const size_t length = strlen(text);
  if (length < minimumLength || length >= destinationSize) return false;
  for (size_t index = 0; index < length; ++index) {
    const uint8_t byte = static_cast<uint8_t>(text[index]);
    if (byte < 0x20 || byte == 0x7F) return false;
  }
  memcpy(destination, text, length + 1);
  return true;
}

bool persistLocalWifiCredentials(const char* ssid, const char* password) {
  StoredLocalWifiCredentials credentials = {};
  const size_t ssidLength = strnlen(ssid, sizeof(credentials.ssid));
  const size_t passwordLength =
      strnlen(password, sizeof(credentials.password));
  if (ssidLength == 0 || ssidLength >= sizeof(credentials.ssid) ||
      passwordLength < 8 ||
      passwordLength >= sizeof(credentials.password)) {
    return false;
  }

  credentials.version = LOCAL_WIFI_CREDENTIALS_VERSION;
  memcpy(credentials.ssid, ssid, ssidLength + 1);
  memcpy(credentials.password, password, passwordLength + 1);

  Preferences preferences;
  if (!preferences.begin(LOCAL_WIFI_NVS_NAMESPACE, false)) {
    memset(&credentials, 0, sizeof(credentials));
    return false;
  }
  const size_t bytesWritten =
      preferences.putBytes(LOCAL_WIFI_NVS_KEY, &credentials, sizeof(credentials));
  preferences.end();
  memset(&credentials, 0, sizeof(credentials));
  return bytesWritten == sizeof(credentials);
}

bool loadLocalWifiCredentials(char* ssid, size_t ssidSize, char* password,
                              size_t passwordSize) {
  StoredLocalWifiCredentials credentials = {};
  Preferences preferences;
  if (!preferences.begin(LOCAL_WIFI_NVS_NAMESPACE, true)) return false;
  const size_t storedSize = preferences.getBytesLength(LOCAL_WIFI_NVS_KEY);
  const size_t bytesRead = storedSize == sizeof(credentials)
      ? preferences.getBytes(LOCAL_WIFI_NVS_KEY, &credentials, sizeof(credentials))
      : 0;
  preferences.end();

  const char* ssidTerminator = static_cast<const char*>(
      memchr(credentials.ssid, '\0', sizeof(credentials.ssid)));
  const char* passwordTerminator = static_cast<const char*>(
      memchr(credentials.password, '\0', sizeof(credentials.password)));
  const size_t ssidLength = ssidTerminator == nullptr
      ? 0
      : static_cast<size_t>(ssidTerminator - credentials.ssid);
  const size_t passwordLength = passwordTerminator == nullptr
      ? 0
      : static_cast<size_t>(passwordTerminator - credentials.password);
  bool valid = bytesRead == sizeof(credentials) &&
      credentials.version == LOCAL_WIFI_CREDENTIALS_VERSION &&
      ssidLength > 0 && ssidLength < ssidSize &&
      passwordLength >= 8 && passwordLength < passwordSize;
  for (size_t index = 0; valid && index < ssidLength; ++index) {
    const uint8_t byte = static_cast<uint8_t>(credentials.ssid[index]);
    valid = byte >= 0x20 && byte != 0x7F;
  }
  for (size_t index = 0; valid && index < passwordLength; ++index) {
    const uint8_t byte = static_cast<uint8_t>(credentials.password[index]);
    valid = byte >= 0x20 && byte != 0x7F;
  }

  if (valid) {
    memcpy(ssid, credentials.ssid, ssidLength + 1);
    memcpy(password, credentials.password, passwordLength + 1);
  } else {
    memset(ssid, 0, ssidSize);
    memset(password, 0, passwordSize);
  }
  memset(&credentials, 0, sizeof(credentials));
  return valid;
}

void encodeHex(const uint8_t* input, size_t inputLength, char* output) {
  static const char HEX_DIGITS[] = "0123456789abcdef";
  for (size_t index = 0; index < inputLength; ++index) {
    output[index * 2] = HEX_DIGITS[input[index] >> 4];
    output[index * 2 + 1] = HEX_DIGITS[input[index] & 0x0F];
  }
  output[inputLength * 2] = '\0';
}

void clearLocalWifiApiSecrets() {
  memset(wifiApiTokenHex, 0, sizeof(wifiApiTokenHex));
  memset(wifiCertFingerprintHex, 0, sizeof(wifiCertFingerprintHex));
}

#if defined(SMARTHUB_SECURE_IDF_TARGET)
bool inspectPersistentLocalKey(psa_key_id_t keyId, psa_key_type_t keyType,
                                size_t keyBits, psa_key_usage_t usage,
                                psa_algorithm_t algorithm, bool& exists) {
  psa_key_attributes_t attributes = PSA_KEY_ATTRIBUTES_INIT;
  const psa_status_t status = psa_get_key_attributes(keyId, &attributes);
  if (status == PSA_ERROR_DOES_NOT_EXIST) {
    exists = false;
    psa_reset_key_attributes(&attributes);
    return true;
  }
  if (status != PSA_SUCCESS) {
    Serial.printf("Persistent TLS key lookup failed (%ld)\n",
                  static_cast<long>(status));
    psa_reset_key_attributes(&attributes);
    return false;
  }

  exists = true;
  const bool matches =
      psa_get_key_lifetime(&attributes) == PSA_KEY_LIFETIME_PERSISTENT &&
      psa_get_key_type(&attributes) == keyType &&
      psa_get_key_bits(&attributes) == keyBits &&
      psa_get_key_usage_flags(&attributes) == usage &&
      psa_get_key_algorithm(&attributes) == algorithm;
  psa_reset_key_attributes(&attributes);
  if (!matches) {
    Serial.printf("Persistent TLS key %08lx has unexpected attributes\n",
                  static_cast<unsigned long>(keyId));
  }
  return matches;
}

bool ensurePersistentLocalKey(psa_key_id_t keyId, psa_key_type_t keyType,
                              size_t keyBits, psa_key_usage_t usage,
                              psa_algorithm_t algorithm, bool allowCreate) {
  bool exists = false;
  if (!inspectPersistentLocalKey(keyId, keyType, keyBits, usage, algorithm,
                                 exists)) {
    return false;
  }
  if (exists) return true;
  if (!allowCreate) {
    Serial.printf("Required persistent TLS key %08lx is missing\n",
                  static_cast<unsigned long>(keyId));
    return false;
  }

  psa_key_attributes_t attributes = PSA_KEY_ATTRIBUTES_INIT;
  psa_set_key_id(&attributes, keyId);
  psa_set_key_lifetime(&attributes, PSA_KEY_LIFETIME_PERSISTENT);
  psa_set_key_type(&attributes, keyType);
  psa_set_key_bits(&attributes, keyBits);
  psa_set_key_usage_flags(&attributes, usage);
  psa_set_key_algorithm(&attributes, algorithm);

  mbedtls_svc_key_id_t generatedKeyId = PSA_KEY_ID_NULL;
  const psa_status_t status = psa_generate_key(&attributes, &generatedKeyId);
  psa_reset_key_attributes(&attributes);
  if (status != PSA_SUCCESS) {
    Serial.printf("Persistent TLS key creation failed (%ld)\n",
                  static_cast<long>(status));
    return false;
  }
  return inspectPersistentLocalKey(keyId, keyType, keyBits, usage, algorithm,
                                   exists) &&
         exists;
}

bool createPersistentLocalTlsCertificate() {
  mbedtls_pk_context privateKey;
  mbedtls_pk_init(&privateKey);
  mbedtls_x509write_cert certificate;
  mbedtls_x509write_crt_init(&certificate);
  uint8_t serial[16] = {};
  uint8_t der[WIFI_TLS_CERT_DER_BYTES] = {};
  bool success =
      mbedtls_pk_wrap_psa(&privateKey, LOCAL_TLS_SIGNING_KEY_ID) == 0;

  esp_fill_random(serial, sizeof(serial));
  serial[0] &= 0x7F;
  bool serialIsZero = true;
  for (uint8_t byte : serial) serialIsZero = serialIsZero && byte == 0;
  if (serialIsZero) serial[sizeof(serial) - 1] = 1;

  if (success) {
    mbedtls_x509write_crt_set_version(&certificate,
                                      MBEDTLS_X509_CRT_VERSION_3);
    mbedtls_x509write_crt_set_md_alg(&certificate, MBEDTLS_MD_SHA256);
    mbedtls_x509write_crt_set_subject_key(&certificate, &privateKey);
    mbedtls_x509write_crt_set_issuer_key(&certificate, &privateKey);
    success =
        mbedtls_x509write_crt_set_serial_raw(&certificate, serial,
                                             sizeof(serial)) == 0 &&
        mbedtls_x509write_crt_set_validity(&certificate, "20200101000000",
                                           "20991231235959") == 0 &&
        mbedtls_x509write_crt_set_subject_name(
            &certificate, "CN=SmartHub Local Status") == 0 &&
        mbedtls_x509write_crt_set_issuer_name(
            &certificate, "CN=SmartHub Local Status") == 0 &&
        mbedtls_x509write_crt_set_key_usage(
            &certificate, MBEDTLS_X509_KU_DIGITAL_SIGNATURE) == 0;
  }

  int derLength = 0;
  if (success) {
    derLength = mbedtls_x509write_crt_der(&certificate, der, sizeof(der));
    success = derLength > 0;
  }
  if (success) {
    const unsigned char* derStart = der + sizeof(der) - derLength;
    size_t pemLength = 0;
    success = mbedtls_pem_write_buffer(
                  "-----BEGIN CERTIFICATE-----\n",
                  "-----END CERTIFICATE-----\n", derStart,
                  static_cast<size_t>(derLength),
                  reinterpret_cast<unsigned char*>(
                      wifiTlsIdentity.certificatePem),
                  sizeof(wifiTlsIdentity.certificatePem), &pemLength) == 0;
    if (success) {
      wifiTlsIdentity.certificatePemLength =
          static_cast<uint16_t>(strlen(wifiTlsIdentity.certificatePem) + 1);
    }
  }

  mbedtls_x509write_crt_free(&certificate);
  mbedtls_pk_free(&privateKey);
  memset(serial, 0, sizeof(serial));
  memset(der, 0, sizeof(der));
  if (!success) {
    memset(wifiTlsIdentity.certificatePem, 0,
           sizeof(wifiTlsIdentity.certificatePem));
    wifiTlsIdentity.certificatePemLength = 0;
    Serial.println("Persistent local TLS certificate creation failed");
  }
  return success;
}

bool validatePersistentLocalTlsCertificate() {
  const size_t pemLength = wifiTlsIdentity.certificatePemLength;
  if (pemLength < 2 || pemLength > sizeof(wifiTlsIdentity.certificatePem) ||
      wifiTlsIdentity.certificatePem[pemLength - 1] != '\0' ||
      strlen(wifiTlsIdentity.certificatePem) != pemLength - 1) {
    Serial.println("Stored local TLS certificate length is invalid");
    return false;
  }

  mbedtls_x509_crt certificate;
  mbedtls_x509_crt_init(&certificate);
  mbedtls_pk_context privateKey;
  mbedtls_pk_init(&privateKey);
  bool success =
      mbedtls_x509_crt_parse(
          &certificate,
          reinterpret_cast<const unsigned char*>(
              wifiTlsIdentity.certificatePem),
          pemLength) == 0 &&
      mbedtls_pk_wrap_psa(&privateKey, LOCAL_TLS_SIGNING_KEY_ID) == 0 &&
      mbedtls_pk_check_pair(&certificate.pk, &privateKey) == 0;

  uint8_t fingerprint[WIFI_CERT_FINGERPRINT_BYTES] = {};
  const mbedtls_md_info_t* sha256 =
      mbedtls_md_info_from_type(MBEDTLS_MD_SHA256);
  if (success) {
    success = sha256 != nullptr &&
              mbedtls_md(sha256, certificate.raw.p, certificate.raw.len,
                         fingerprint) == 0;
  }
  if (success) {
    encodeHex(fingerprint, sizeof(fingerprint), wifiCertFingerprintHex);
  } else {
    Serial.println("Stored local TLS certificate validation failed");
  }

  memset(fingerprint, 0, sizeof(fingerprint));
  mbedtls_pk_free(&privateKey);
  mbedtls_x509_crt_free(&certificate);
  return success;
}

bool createLocalTlsIdentity() {
  const psa_status_t initStatus = psa_crypto_init();
  if (initStatus != PSA_SUCCESS) {
    Serial.printf("Local TLS crypto initialization failed (%ld)\n",
                  static_cast<long>(initStatus));
    return false;
  }

  nvs_handle_t identityNvs;
  esp_err_t nvsStatus =
      nvs_open(LOCAL_TLS_NVS_NAMESPACE, NVS_READWRITE, &identityNvs);
  if (nvsStatus != ESP_OK) {
    Serial.printf("Persistent TLS identity storage could not be opened (%s)\n",
                  esp_err_to_name(nvsStatus));
    return false;
  }
  auto fail = [&identityNvs](const char* message) {
    nvs_close(identityNvs);
    Serial.println(message);
    return false;
  };
  auto saveIdentity = [&identityNvs]() {
    esp_err_t status = nvs_set_blob(identityNvs, LOCAL_TLS_NVS_KEY,
                                    &wifiTlsIdentity,
                                    sizeof(wifiTlsIdentity));
    if (status != ESP_OK) {
      Serial.printf("Could not write TLS identity record (%s)\n",
                    esp_err_to_name(status));
      return false;
    }
    status = nvs_commit(identityNvs);
    if (status != ESP_OK) {
      Serial.printf("Could not commit TLS identity record (%s)\n",
                    esp_err_to_name(status));
      return false;
    }
    return true;
  };

  size_t identityRecordLength = 0;
  nvsStatus =
      nvs_get_blob(identityNvs, LOCAL_TLS_NVS_KEY, nullptr,
                   &identityRecordLength);
  const bool recordExists = nvsStatus == ESP_OK;
  if (!recordExists && nvsStatus != ESP_ERR_NVS_NOT_FOUND) {
    Serial.printf("Could not inspect TLS identity record (%s)\n",
                  esp_err_to_name(nvsStatus));
    return fail("Persistent TLS identity record lookup failed");
  }

  LocalTlsIdentityAction identityAction = LocalTlsIdentityAction::Reject;
  if (!recordExists) {
    bool signingKeyExists = false;
    bool tokenKeyExists = false;
    if (!inspectPersistentLocalKey(
            LOCAL_TLS_SIGNING_KEY_ID,
            PSA_KEY_TYPE_ECC_KEY_PAIR(PSA_ECC_FAMILY_SECP_R1), 256,
            PSA_KEY_USAGE_SIGN_HASH, PSA_ALG_ECDSA(PSA_ALG_SHA_256),
            signingKeyExists) ||
        !inspectPersistentLocalKey(
            LOCAL_TLS_TOKEN_KEY_ID, PSA_KEY_TYPE_HMAC, 256,
            PSA_KEY_USAGE_SIGN_MESSAGE,
            PSA_ALG_HMAC(PSA_ALG_SHA_256), tokenKeyExists)) {
      return fail("Persistent TLS key inspection failed");
    }
    identityAction = classifyLocalTlsIdentity(
        false, false, 0, 0, signingKeyExists, tokenKeyExists, true, true);
    if (identityAction != LocalTlsIdentityAction::Create) {
      return fail("TLS identity metadata is missing while keys remain");
    }

    memset(&wifiTlsIdentity, 0, sizeof(wifiTlsIdentity));
    wifiTlsIdentity.magic = LOCAL_TLS_IDENTITY_MAGIC;
    wifiTlsIdentity.version = LOCAL_TLS_IDENTITY_VERSION;
    wifiTlsIdentity.state = LOCAL_TLS_IDENTITY_PROVISIONING;
    if (!saveIdentity()) {
      return fail("Could not save TLS provisioning state");
    }
  } else {
    if (identityRecordLength != sizeof(wifiTlsIdentity)) {
      return fail("Stored TLS identity record is incomplete");
    }
    nvsStatus = nvs_get_blob(identityNvs, LOCAL_TLS_NVS_KEY,
                             &wifiTlsIdentity, &identityRecordLength);
    if (nvsStatus != ESP_OK) {
      Serial.printf("Could not read TLS identity record (%s)\n",
                    esp_err_to_name(nvsStatus));
      return fail("Stored TLS identity record is incomplete");
    }
    if (identityRecordLength != sizeof(wifiTlsIdentity)) {
      return fail("Stored TLS identity record length changed while reading");
    }
    if (wifiTlsIdentity.magic != LOCAL_TLS_IDENTITY_MAGIC ||
        wifiTlsIdentity.version != LOCAL_TLS_IDENTITY_VERSION ||
        (wifiTlsIdentity.state != LOCAL_TLS_IDENTITY_PROVISIONING &&
         wifiTlsIdentity.state != LOCAL_TLS_IDENTITY_READY)) {
      return fail("Stored TLS identity record has an unsupported format");
    }
    if ((wifiTlsIdentity.state == LOCAL_TLS_IDENTITY_PROVISIONING &&
         wifiTlsIdentity.certificatePemLength != 0) ||
        (wifiTlsIdentity.state == LOCAL_TLS_IDENTITY_READY &&
         wifiTlsIdentity.certificatePemLength == 0)) {
      return fail("Stored TLS identity state is inconsistent");
    }

    bool signingKeyExists = false;
    bool tokenKeyExists = false;
    if (!inspectPersistentLocalKey(
            LOCAL_TLS_SIGNING_KEY_ID,
            PSA_KEY_TYPE_ECC_KEY_PAIR(PSA_ECC_FAMILY_SECP_R1), 256,
            PSA_KEY_USAGE_SIGN_HASH, PSA_ALG_ECDSA(PSA_ALG_SHA_256),
            signingKeyExists) ||
        !inspectPersistentLocalKey(
            LOCAL_TLS_TOKEN_KEY_ID, PSA_KEY_TYPE_HMAC, 256,
            PSA_KEY_USAGE_SIGN_MESSAGE,
            PSA_ALG_HMAC(PSA_ALG_SHA_256), tokenKeyExists)) {
      return fail("Persistent TLS key inspection failed");
    }
    identityAction = classifyLocalTlsIdentity(
        true, true, wifiTlsIdentity.state,
        wifiTlsIdentity.certificatePemLength, signingKeyExists,
        tokenKeyExists, true, true);
    if (identityAction == LocalTlsIdentityAction::Reject) {
      return fail("Stored TLS identity and key state are inconsistent");
    }
  }

  const bool allowKeyCreation =
      identityAction == LocalTlsIdentityAction::Create ||
      identityAction == LocalTlsIdentityAction::Resume;
  const bool provisioningInProgress = allowKeyCreation;
  if (!ensurePersistentLocalKey(
          LOCAL_TLS_SIGNING_KEY_ID,
          PSA_KEY_TYPE_ECC_KEY_PAIR(PSA_ECC_FAMILY_SECP_R1), 256,
          PSA_KEY_USAGE_SIGN_HASH, PSA_ALG_ECDSA(PSA_ALG_SHA_256),
          allowKeyCreation) ||
      !ensurePersistentLocalKey(
          LOCAL_TLS_TOKEN_KEY_ID, PSA_KEY_TYPE_HMAC, 256,
          PSA_KEY_USAGE_SIGN_MESSAGE, PSA_ALG_HMAC(PSA_ALG_SHA_256),
          allowKeyCreation)) {
    return fail("Persistent TLS key setup failed");
  }

  if (wifiTlsIdentity.state == LOCAL_TLS_IDENTITY_PROVISIONING) {
    if (!createPersistentLocalTlsCertificate()) {
      return fail("Persistent TLS certificate setup failed");
    }
    wifiTlsIdentity.state = LOCAL_TLS_IDENTITY_READY;
    if (!saveIdentity()) {
      return fail("Could not persist the local TLS certificate");
    }
  }

  if (!validatePersistentLocalTlsCertificate()) {
    return fail("Persistent local TLS identity validation failed");
  }

  uint8_t token[32] = {};
  size_t tokenLength = 0;
  const psa_status_t tokenStatus = psa_mac_compute(
      LOCAL_TLS_TOKEN_KEY_ID, PSA_ALG_HMAC(PSA_ALG_SHA_256),
      reinterpret_cast<const uint8_t*>(LOCAL_TLS_TOKEN_CONTEXT),
      sizeof(LOCAL_TLS_TOKEN_CONTEXT) - 1, token, sizeof(token), &tokenLength);
  const bool tokenReady =
      tokenStatus == PSA_SUCCESS && tokenLength == sizeof(token);
  if (tokenReady) {
    encodeHex(token, WIFI_API_TOKEN_BYTES, wifiApiTokenHex);
    wifiTlsServerKeyConfig.source = ESP_KEY_SOURCE_PSA;
    wifiTlsServerKeyConfig.psa.key_id = LOCAL_TLS_SIGNING_KEY_ID;
  } else {
    Serial.printf("Local API token derivation failed (%ld)\n",
                  static_cast<long>(tokenStatus));
  }
  memset(token, 0, sizeof(token));
  nvs_close(identityNvs);
  if (!tokenReady) {
    clearLocalWifiApiSecrets();
    return false;
  }
  if (provisioningInProgress) {
    Serial.println(
        "Local TLS identity provisioned; refresh the phone pin over paired BLE.");
  } else {
    Serial.println("Persistent local TLS identity restored.");
  }
  return true;
}
#else
bool createLocalTlsIdentity() {
  psa_status_t psaStatus = psa_crypto_init();
  if (psaStatus != PSA_SUCCESS) {
    Serial.printf("Local TLS crypto initialization failed (%ld)\n",
                  static_cast<long>(psaStatus));
    return false;
  }

  psa_key_attributes_t attributes = PSA_KEY_ATTRIBUTES_INIT;
  psa_set_key_type(&attributes,
                   PSA_KEY_TYPE_ECC_KEY_PAIR(PSA_ECC_FAMILY_SECP_R1));
  psa_set_key_bits(&attributes, 256);
  psa_set_key_usage_flags(&attributes,
                          PSA_KEY_USAGE_EXPORT | PSA_KEY_USAGE_SIGN_HASH);
  psa_set_key_algorithm(&attributes, PSA_ALG_ECDSA(PSA_ALG_SHA_256));
  psa_set_key_lifetime(&attributes, PSA_KEY_LIFETIME_VOLATILE);

  mbedtls_svc_key_id_t keyId = PSA_KEY_ID_NULL;
  psaStatus = psa_generate_key(&attributes, &keyId);
  psa_reset_key_attributes(&attributes);
  if (psaStatus != PSA_SUCCESS) {
    Serial.printf("Local TLS key generation failed (%ld)\n",
                  static_cast<long>(psaStatus));
    return false;
  }

  mbedtls_pk_context privateKey;
  mbedtls_pk_init(&privateKey);
  mbedtls_x509write_cert certificate;
  mbedtls_x509write_crt_init(&certificate);
  uint8_t serial[16] = {};
  uint8_t der[WIFI_TLS_CERT_DER_BYTES] = {};
  uint8_t fingerprint[WIFI_CERT_FINGERPRINT_BYTES] = {};
  uint8_t apiToken[WIFI_API_TOKEN_BYTES] = {};
  bool success = mbedtls_pk_wrap_psa(&privateKey, keyId) == 0;

  esp_fill_random(serial, sizeof(serial));
  serial[0] &= 0x7F;
  bool serialIsZero = true;
  for (uint8_t byte : serial) serialIsZero = serialIsZero && byte == 0;
  if (serialIsZero) serial[sizeof(serial) - 1] = 1;

  if (success) {
    mbedtls_x509write_crt_set_version(&certificate,
                                      MBEDTLS_X509_CRT_VERSION_3);
    mbedtls_x509write_crt_set_md_alg(&certificate, MBEDTLS_MD_SHA256);
    mbedtls_x509write_crt_set_subject_key(&certificate, &privateKey);
    mbedtls_x509write_crt_set_issuer_key(&certificate, &privateKey);
    success =
        mbedtls_x509write_crt_set_serial_raw(&certificate, serial,
                                             sizeof(serial)) == 0 &&
        mbedtls_x509write_crt_set_validity(&certificate, "20200101000000",
                                           "20991231235959") == 0 &&
        mbedtls_x509write_crt_set_subject_name(
            &certificate, "CN=SmartHub Local Status") == 0 &&
        mbedtls_x509write_crt_set_issuer_name(
            &certificate, "CN=SmartHub Local Status") == 0 &&
        mbedtls_x509write_crt_set_key_usage(
            &certificate, MBEDTLS_X509_KU_DIGITAL_SIGNATURE) == 0;
  }

  int derLength = 0;
  if (success) {
    derLength = mbedtls_x509write_crt_der(&certificate, der, sizeof(der));
    success = derLength > 0;
  }
  if (success) {
    const unsigned char* derStart = der + sizeof(der) - derLength;
    const mbedtls_md_info_t* sha256 =
        mbedtls_md_info_from_type(MBEDTLS_MD_SHA256);
    success = sha256 != nullptr &&
              mbedtls_md(sha256, derStart, static_cast<size_t>(derLength),
                         fingerprint) == 0;
  }
  if (success) {
    const unsigned char* derStart = der + sizeof(der) - derLength;
    size_t pemLength = 0;
    success = mbedtls_pem_write_buffer(
                  "-----BEGIN CERTIFICATE-----\n",
                  "-----END CERTIFICATE-----\n",
                  derStart, static_cast<size_t>(derLength),
                  reinterpret_cast<unsigned char*>(wifiServerCertPem),
                  sizeof(wifiServerCertPem), &pemLength) == 0 &&
              mbedtls_pk_write_key_pem(
                  &privateKey,
                  reinterpret_cast<unsigned char*>(wifiServerKeyPem),
                  sizeof(wifiServerKeyPem)) == 0;
  }
  if (success) {
    esp_fill_random(apiToken, sizeof(apiToken));
    encodeHex(fingerprint, sizeof(fingerprint), wifiCertFingerprintHex);
    encodeHex(apiToken, sizeof(apiToken), wifiApiTokenHex);
  }

  mbedtls_x509write_crt_free(&certificate);
  mbedtls_pk_free(&privateKey);
  const psa_status_t destroyStatus = psa_destroy_key(keyId);
  if (destroyStatus != PSA_SUCCESS) {
    Serial.printf("Local TLS key cleanup failed (%ld)\n",
                  static_cast<long>(destroyStatus));
    success = false;
  }
  memset(serial, 0, sizeof(serial));
  memset(der, 0, sizeof(der));
  memset(fingerprint, 0, sizeof(fingerprint));
  memset(apiToken, 0, sizeof(apiToken));
  if (!success) {
    memset(wifiServerCertPem, 0, sizeof(wifiServerCertPem));
    memset(wifiServerKeyPem, 0, sizeof(wifiServerKeyPem));
    clearLocalWifiApiSecrets();
    Serial.println("Local TLS identity creation failed");
  }
  return success;
}
#endif

esp_err_t sendUnauthorized(httpd_req_t* request) {
  httpd_resp_set_status(request, "401 Unauthorized");
  httpd_resp_set_type(request, "application/json");
  httpd_resp_set_hdr(request, "Cache-Control", "no-store");
  return httpd_resp_send(request, "{\"error\":\"unauthorized\"}",
                         HTTPD_RESP_USE_STRLEN);
}

bool isLocalWifiRequestAuthorized(httpd_req_t* request) {
  constexpr char AUTH_PREFIX[] = "Bearer ";
  char authorization[sizeof(AUTH_PREFIX) - 1 + WIFI_API_TOKEN_HEX_BYTES + 1] =
      {};
  const size_t authorizationLength =
      httpd_req_get_hdr_value_len(request, "Authorization");
  if (authorizationLength != sizeof(authorization) - 1 ||
      httpd_req_get_hdr_value_str(request, "Authorization", authorization,
                                  sizeof(authorization)) != ESP_OK) {
    return false;
  }

  uint8_t difference = 0;
  for (size_t index = 0; index < sizeof(AUTH_PREFIX) - 1; ++index) {
    difference |= static_cast<uint8_t>(authorization[index] ^
                                       AUTH_PREFIX[index]);
  }
  for (size_t index = 0; index < WIFI_API_TOKEN_HEX_BYTES; ++index) {
    difference |= static_cast<uint8_t>(
        authorization[sizeof(AUTH_PREFIX) - 1 + index] ^ wifiApiTokenHex[index]);
  }
  return difference == 0;
}

esp_err_t localWifiStatusHandler(httpd_req_t* request) {
  if (WiFi.status() != WL_CONNECTED) {
    httpd_resp_set_status(request, "503 Service Unavailable");
    return httpd_resp_send(request, nullptr, 0);
  }
  if (!isLocalWifiRequestAuthorized(request)) return sendUnauthorized(request);

  DynamicJsonDocument document(384);
  document["v"] = 1;
  document["wifi"] = "connected";
  document["rssi_dbm"] = WiFi.RSSI();
  document["uptime_s"] = static_cast<unsigned long>(millis() / 1000);
  PhoneLocationSnapshot location;
  portENTER_CRITICAL(&phoneLocationMux);
  location = phoneLocationSnapshot;
  portEXIT_CRITICAL(&phoneLocationMux);
  if (location.valid) {
    JsonObject phoneLocation = document.createNestedObject("location");
    phoneLocation["latitude"] = location.latitude;
    phoneLocation["longitude"] = location.longitude;
    phoneLocation["accuracy_m"] = location.accuracyMeters;
    phoneLocation["time_ms"] = location.timestampMillis;
    phoneLocation["source"] = location.source;
  }
  char response[MAX_NOTIFICATION_PAYLOAD_BYTES] = {};
  const size_t responseLength =
      serializeJson(document, response, sizeof(response));
  if (responseLength == 0 || responseLength >= sizeof(response)) {
    httpd_resp_set_status(request, "500 Internal Server Error");
    return httpd_resp_send(request, nullptr, 0);
  }
  httpd_resp_set_type(request, "application/json");
  httpd_resp_set_hdr(request, "Cache-Control", "no-store");
  return httpd_resp_send(request, response, responseLength);
}

bool parseUiEvent(uint8_t type, const std::vector<uint8_t>& payload,
                  UiEvent& event);

esp_err_t localWifiLocationHandler(httpd_req_t* request) {
  if (WiFi.status() != WL_CONNECTED) {
    httpd_resp_set_status(request, "503 Service Unavailable");
    return httpd_resp_send(request, nullptr, 0);
  }
  if (!isLocalWifiRequestAuthorized(request)) return sendUnauthorized(request);
  if (request->content_len == 0 ||
      request->content_len > MAX_MESSAGE_BYTES) {
    httpd_resp_set_status(request, "413 Payload Too Large");
    return httpd_resp_send(request, nullptr, 0);
  }

  std::vector<uint8_t> payload(request->content_len);
  size_t received = 0;
  while (received < payload.size()) {
    const int count = httpd_req_recv(
        request, reinterpret_cast<char*>(payload.data() + received),
        payload.size() - received);
    if (count <= 0) {
      httpd_resp_set_status(request, "400 Bad Request");
      return httpd_resp_send(request, nullptr, 0);
    }
    received += static_cast<size_t>(count);
  }

  UiEvent event = {};
  if (uiEventQueue == nullptr ||
      !parseUiEvent(TYPE_PHONE_LOCATION, payload, event)) {
    httpd_resp_set_status(request, "400 Bad Request");
    return httpd_resp_send(request, nullptr, 0);
  }
  event.localWifiSource = true;
  if (xQueueSend(uiEventQueue, &event, 0) != pdTRUE) {
    httpd_resp_set_status(request, "503 Service Unavailable");
    return httpd_resp_send(request, nullptr, 0);
  }

  httpd_resp_set_status(request, "202 Accepted");
  httpd_resp_set_hdr(request, "Cache-Control", "no-store");
  return httpd_resp_send(request, nullptr, 0);
}

bool startLocalWifiApi() {
  if (wifiApiReady) return true;
  if (!createLocalTlsIdentity()) return false;

  httpd_ssl_config_t config = HTTPD_SSL_CONFIG_DEFAULT();
  config.port_secure = WIFI_API_PORT;
  config.httpd.max_open_sockets = 1;
#if defined(SMARTHUB_SECURE_IDF_TARGET)
  config.servercert = reinterpret_cast<const uint8_t*>(
      wifiTlsIdentity.certificatePem);
  config.servercert_len = wifiTlsIdentity.certificatePemLength;
  config.server_key = &wifiTlsServerKeyConfig;
#else
  config.servercert = reinterpret_cast<const uint8_t*>(wifiServerCertPem);
  config.servercert_len = strlen(wifiServerCertPem) + 1;
  config.prvtkey_pem = reinterpret_cast<const uint8_t*>(wifiServerKeyPem);
  config.prvtkey_len = strlen(wifiServerKeyPem) + 1;
#endif
  esp_err_t result = httpd_ssl_start(&wifiHttpsServer, &config);
#if defined(SMARTHUB_SECURE_IDF_TARGET)
  memset(&wifiTlsIdentity, 0, sizeof(wifiTlsIdentity));
#else
  memset(wifiServerCertPem, 0, sizeof(wifiServerCertPem));
  memset(wifiServerKeyPem, 0, sizeof(wifiServerKeyPem));
#endif
  if (result != ESP_OK) {
    Serial.printf("Local HTTPS server start failed (%d)\n",
                  static_cast<int>(result));
    clearLocalWifiApiSecrets();
    wifiHttpsServer = nullptr;
    return false;
  }

  httpd_uri_t statusUri = {};
  statusUri.uri = "/v1/status";
  statusUri.method = HTTP_GET;
  statusUri.handler = localWifiStatusHandler;
  result = httpd_register_uri_handler(wifiHttpsServer, &statusUri);
  if (result != ESP_OK) {
    Serial.printf("Local HTTPS status route registration failed (%d)\n",
                  static_cast<int>(result));
    httpd_ssl_stop(wifiHttpsServer);
    wifiHttpsServer = nullptr;
    clearLocalWifiApiSecrets();
    return false;
  }

  httpd_uri_t locationUri = {};
  locationUri.uri = "/v1/location";
  locationUri.method = HTTP_POST;
  locationUri.handler = localWifiLocationHandler;
  result = httpd_register_uri_handler(wifiHttpsServer, &locationUri);
  if (result != ESP_OK) {
    Serial.printf("Local HTTPS location route registration failed (%d)\n",
                  static_cast<int>(result));
    httpd_ssl_stop(wifiHttpsServer);
    wifiHttpsServer = nullptr;
    clearLocalWifiApiSecrets();
    return false;
  }

  wifiApiReady = true;
  Serial.println("Local HTTPS status and phone-location endpoints ready");
  return true;
}

bool stopLocalWifiApi() {
  if (wifiHttpsServer != nullptr) {
    const esp_err_t result = httpd_ssl_stop(wifiHttpsServer);
    if (result != ESP_OK) {
      Serial.printf("Local HTTPS server stop failed (%d)\n",
                    static_cast<int>(result));
      return false;
    }
    wifiHttpsServer = nullptr;
  }
  wifiApiReady = false;
  clearLocalWifiApiSecrets();
  return true;
}

bool startLocalWifiConnection(const char* ssid, const char* password) {
  WiFi.persistent(false);
  if (!WiFi.mode(WIFI_STA) || !WiFi.setAutoReconnect(true)) return false;

  WiFi.disconnect(false, false);
  localWifiConnectStartedAt = millis();
  localWifiApiAttempted = false;
  localWifiConfigured = true;
  localWifiState = LocalWifiState::Connecting;
  WiFi.begin(ssid, password);
  return true;
}

void connectToSavedLocalWifi() {
  char ssid[33] = {};
  char password[64] = {};
  if (!loadLocalWifiCredentials(ssid, sizeof(ssid), password,
                                sizeof(password))) {
    Serial.println(
        "No valid saved Wi-Fi settings; configure Wi-Fi from the Android app.");
    return;
  }
  if (!startLocalWifiConnection(ssid, password)) {
    localWifiState = LocalWifiState::Failed;
    Serial.println("Could not start the saved Wi-Fi connection.");
  } else {
    Serial.println("Restored saved Wi-Fi settings; reconnecting.");
  }
  memset(ssid, 0, sizeof(ssid));
  memset(password, 0, sizeof(password));
}

LocalWifiConfigResult configureLocalWifi(
    const std::vector<uint8_t>& payload) {
  DynamicJsonDocument document(256);
  if (deserializeJson(document, payload.data(), payload.size())) {
    return LocalWifiConfigResult::InvalidPayload;
  }

  char ssid[33] = {};
  char password[64] = {};
  if (!copyWifiCredential(document["ssid"], ssid, sizeof(ssid), 1) ||
      !copyWifiCredential(document["password"], password, sizeof(password),
                          8)) {
    memset(ssid, 0, sizeof(ssid));
    memset(password, 0, sizeof(password));
    return LocalWifiConfigResult::InvalidPayload;
  }

  if (!stopLocalWifiApi()) {
    memset(ssid, 0, sizeof(ssid));
    memset(password, 0, sizeof(password));
    return LocalWifiConfigResult::SetupFailed;
  }
  if (!persistLocalWifiCredentials(ssid, password)) {
    memset(ssid, 0, sizeof(ssid));
    memset(password, 0, sizeof(password));
    Serial.println("Could not persist Wi-Fi settings in NVS.");
    return LocalWifiConfigResult::PersistenceFailed;
  }

  const bool connectionStarted = startLocalWifiConnection(ssid, password);
  memset(ssid, 0, sizeof(ssid));
  memset(password, 0, sizeof(password));
  if (!connectionStarted) {
    localWifiConfigured = false;
    localWifiState = LocalWifiState::Failed;
    Serial.println("Could not initialize the ESP32 Wi-Fi station.");
    return LocalWifiConfigResult::SetupFailed;
  }
  return LocalWifiConfigResult::Started;
}

void updateLocalWifiState() {
  if (!localWifiConfigured) return;

  if (WiFi.status() == WL_CONNECTED) {
    localWifiState = LocalWifiState::Connected;
  } else if (localWifiState == LocalWifiState::Connected ||
             localWifiState == LocalWifiState::Reconnecting) {
    localWifiState = LocalWifiState::Reconnecting;
  } else if (millis() - localWifiConnectStartedAt >=
             WIFI_CONNECT_TIMEOUT_MS) {
    localWifiState = LocalWifiState::Failed;
  } else {
    localWifiState = LocalWifiState::Connecting;
  }
}

void updateLocalWifiApi() {
  if (localWifiState != LocalWifiState::Connected ||
      WiFi.status() != WL_CONNECTED) {
    if (wifiHttpsServer != nullptr || wifiApiReady) {
      if (!localWifiApiStopAttempted ||
          millis() - localWifiApiStopAttemptAt >= WIFI_API_RETRY_MS) {
        localWifiApiStopAttempted = true;
        localWifiApiStopAttemptAt = millis();
        stopLocalWifiApi();
      }
    } else {
      localWifiApiStopAttempted = false;
    }
    localWifiApiAttempted = false;
    return;
  }
  localWifiApiStopAttempted = false;
  if (wifiApiReady) return;
  if (localWifiApiAttempted &&
      millis() - localWifiApiLastAttemptAt < WIFI_API_RETRY_MS) {
    return;
  }

  localWifiApiAttempted = true;
  localWifiApiLastAttemptAt = millis();
  startLocalWifiApi();
}

bool readNonnegativeNumber(JsonVariantConst value, int32_t& result) {
  if (!value.is<double>()) return false;
  const double number = value.as<double>();
  if (!isfinite(number) || number < 0 ||
      number > static_cast<double>(INT32_MAX)) {
    return false;
  }
  result = static_cast<int32_t>(number + 0.5);
  return true;
}

bool readCoordinate(JsonVariantConst value, double minimum, double maximum,
                    int32_t& result) {
  if (!value.is<double>()) return false;
  const double coordinate = value.as<double>();
  if (!isfinite(coordinate) || coordinate < minimum || coordinate > maximum) {
    return false;
  }
  result = static_cast<int32_t>(lround(coordinate * 100000.0));
  return true;
}

bool decodePolylineValue(const char*& cursor, const char* end,
                         int32_t& delta) {
  uint64_t value = 0;
  uint8_t shift = 0;
  bool terminated = false;
  while (cursor < end) {
    const uint8_t character = static_cast<uint8_t>(*cursor++);
    if (character < 63 || character > 126 || shift > 30) return false;
    const uint8_t chunk = character - 63;
    value |= static_cast<uint64_t>(chunk & 0x1F) << shift;
    if ((chunk & 0x20) == 0) {
      terminated = true;
      break;
    }
    shift += 5;
  }
  if (!terminated || value > 0xFFFFFFFFULL) return false;

  const int64_t decoded = static_cast<int64_t>(value >> 1);
  const int64_t signedValue = (value & 1U) ? ~decoded : decoded;
  if (signedValue < INT32_MIN || signedValue > INT32_MAX) return false;
  delta = static_cast<int32_t>(signedValue);
  return true;
}

bool advancePolylinePoint(const char*& cursor, const char* end,
                          int64_t& latitude, int64_t& longitude) {
  int32_t latitudeDelta = 0;
  int32_t longitudeDelta = 0;
  if (!decodePolylineValue(cursor, end, latitudeDelta) ||
      !decodePolylineValue(cursor, end, longitudeDelta)) {
    return false;
  }
  latitude += latitudeDelta;
  longitude += longitudeDelta;
  return latitude >= -9000000 && latitude <= 9000000 &&
         longitude >= -18000000 && longitude <= 18000000;
}

bool countPolylinePoints(const char* encoded, size_t& pointCount) {
  const char* cursor = encoded;
  const char* end = encoded + strlen(encoded);
  int64_t latitude = 0;
  int64_t longitude = 0;
  pointCount = 0;
  while (cursor < end) {
    if (!advancePolylinePoint(cursor, end, latitude, longitude)) return false;
    ++pointCount;
  }
  return pointCount >= 2;
}

bool decodePolyline(const char* encoded, RoutePoint* output,
                    size_t outputCapacity, uint8_t& outputCount) {
  size_t totalPoints = 0;
  if (output == nullptr || outputCapacity < 2 ||
      !countPolylinePoints(encoded, totalPoints)) {
    return false;
  }

  const size_t stride =
      (totalPoints - 1 + outputCapacity - 2) / (outputCapacity - 1);
  const char* cursor = encoded;
  const char* end = encoded + strlen(encoded);
  int64_t latitude = 0;
  int64_t longitude = 0;
  size_t pointIndex = 0;
  size_t stored = 0;
  while (cursor < end) {
    if (!advancePolylinePoint(cursor, end, latitude, longitude)) return false;
    if (pointIndex % stride == 0 || pointIndex == totalPoints - 1) {
      if (stored >= outputCapacity) return false;
      output[stored++] = {
          static_cast<int32_t>(latitude),
          static_cast<int32_t>(longitude)
      };
    }
    ++pointIndex;
  }
  outputCount = static_cast<uint8_t>(stored);
  return stored >= 2;
}

bool parseUiEvent(uint8_t type, const std::vector<uint8_t>& payload,
                  UiEvent& event) {
  DynamicJsonDocument document(MAX_MESSAGE_BYTES * 2);
  const DeserializationError error =
      deserializeJson(document, payload.data(), payload.size());
  if (error || !document.is<JsonObject>()) return false;

  event.type = type;
  if (type == TYPE_NAVIGATION) {
    JsonObjectConst next = document["next"].as<JsonObjectConst>();
    JsonArrayConst pois = document["pois"].as<JsonArrayConst>();
    const char* polyline = document["polyline"].as<const char*>();
    if (!document["next"].is<JsonObject>() ||
        !document["pois"].is<JsonArray>() ||
        pois.size() > MAX_ROUTE_POIS ||
        polyline == nullptr ||
        !copyJsonString(document["source"], event.source,
                        sizeof(event.source)) ||
        (strcmp(event.source, "OpenStreetMap/OSRM") != 0 &&
         strcmp(event.source, "Google Maps") != 0) ||
        (strcmp(event.source, "Google Maps") == 0 && !pois.isNull() &&
         pois.size() != 0) ||
        !decodePolyline(polyline, event.routePoints, MAX_ROUTE_POINTS,
                        event.routePointCount) ||
        !copyJsonString(next["instruction"], event.instruction,
                        sizeof(event.instruction)) ||
        !copyJsonString(next["street"], event.street,
                        sizeof(event.street)) ||
        !readNonnegativeNumber(document["distance_m"],
                               event.remainingDistanceM) ||
        !readNonnegativeNumber(document["duration_s"], event.durationS) ||
        !readNonnegativeNumber(next["distance_m"], event.nextDistanceM)) {
      return false;
    }

    uint8_t fuelCount = 0;
    uint8_t convenienceCount = 0;
    for (JsonObjectConst poi : pois) {
      const char* category = poi["category"].as<const char*>();
      RoutePoi& parsedPoi = event.routePois[event.routePoiCount];
      if (category != nullptr && strcmp(category, "fuel") == 0) {
        parsedPoi.category = 1;
        if (++fuelCount > 2) return false;
      } else if (category != nullptr &&
                 strcmp(category, "convenience") == 0) {
        parsedPoi.category = 2;
        if (++convenienceCount > 2) return false;
      } else {
        return false;
      }
      if (!readCoordinate(poi["latitude"], -90.0, 90.0,
                          parsedPoi.latitudeE5) ||
          !readCoordinate(poi["longitude"], -180.0, 180.0,
                          parsedPoi.longitudeE5)) {
        return false;
      }
      ++event.routePoiCount;
    }
    return true;
  }

  if (type == TYPE_MEDIA) {
    return copyJsonString(document["title"], event.title,
                          sizeof(event.title)) &&
           copyJsonString(document["details"], event.details,
                          sizeof(event.details));
  }

  if (type == TYPE_NOTIFICATION) {
    return copyJsonString(document["source"], event.source,
                          sizeof(event.source)) &&
           copyJsonString(document["title"], event.title,
                          sizeof(event.title)) &&
           copyJsonString(document["body"], event.body,
                          sizeof(event.body));
  }

  if (type == TYPE_PHONE_STATUS) {
    return readNonnegativeNumber(document["battery_percent"],
                                 event.phoneBatteryPercent) &&
           event.phoneBatteryPercent <= 100 &&
           copyJsonString(document["network"], event.network,
                          sizeof(event.network));
  }

  if (type == TYPE_WEATHER) {
    JsonVariantConst temperature = document["temperature_c"];
    if (!temperature.is<double>()) return false;
    const double temperatureCelsius = temperature.as<double>();
    if (!isfinite(temperatureCelsius) || temperatureCelsius < -80.0 ||
        temperatureCelsius > 80.0) {
      return false;
    }
    event.temperatureCelsius = static_cast<float>(temperatureCelsius);
    return copyJsonString(document["condition"], event.condition,
                          sizeof(event.condition)) &&
           readNonnegativeNumber(document["rain_probability_percent"],
                                 event.rainProbabilityPercent) &&
           event.rainProbabilityPercent <= 100;
  }

  if (type == TYPE_PHONE_LOCATION) {
    JsonVariantConst latitude = document["lat"];
    JsonVariantConst longitude = document["lon"];
    JsonVariantConst accuracy = document["accuracy_m"];
    JsonVariantConst timestamp = document["time_ms"];
    if (!latitude.is<double>() || !longitude.is<double>() ||
        !accuracy.is<double>() || !timestamp.is<uint64_t>()) {
      return false;
    }
    event.phoneLatitude = latitude.as<double>();
    event.phoneLongitude = longitude.as<double>();
    const double accuracyMeters = accuracy.as<double>();
    if (!isfinite(event.phoneLatitude) || event.phoneLatitude < -90.0 ||
        event.phoneLatitude > 90.0 || !isfinite(event.phoneLongitude) ||
        event.phoneLongitude < -180.0 || event.phoneLongitude > 180.0 ||
        !isfinite(accuracyMeters) || accuracyMeters < 0 ||
        accuracyMeters > 100000.0) {
      return false;
    }
    event.locationAccuracyMeters = static_cast<float>(accuracyMeters);
    event.locationTimestampMillis = timestamp.as<uint64_t>();
    if (event.locationTimestampMillis == 0) return false;
    return copyJsonString(document["source"], event.locationSource,
                          sizeof(event.locationSource)) &&
           (strcmp(event.locationSource, "gps") == 0 ||
            strcmp(event.locationSource, "network") == 0);
  }

  return false;
}

void copyText(char* destination, const char* source, size_t capacity) {
  snprintf(destination, capacity, "%s", source);
}

void applyUiEvent(const UiEvent& event) {
  ui.demoData = false;
  switch (event.type) {
    case TYPE_NAVIGATION:
      ui.hasNavigation = true;
      ui.remainingDistanceM = event.remainingDistanceM;
      ui.durationS = event.durationS;
      ui.nextDistanceM = event.nextDistanceM;
      ui.routePointCount = event.routePointCount;
      memcpy(ui.routePoints, event.routePoints,
             event.routePointCount * sizeof(RoutePoint));
      ui.routePoiCount = event.routePoiCount;
      memcpy(ui.routePois, event.routePois,
             event.routePoiCount * sizeof(RoutePoi));
      copyText(ui.routeSource, event.source, sizeof(ui.routeSource));
      copyText(ui.instruction, event.instruction, sizeof(ui.instruction));
      copyText(ui.street, event.street, sizeof(ui.street));
      break;
    case TYPE_MEDIA:
      ui.hasMedia = true;
      copyText(ui.mediaTitle, event.title, sizeof(ui.mediaTitle));
      copyText(ui.mediaDetails, event.details, sizeof(ui.mediaDetails));
      break;
    case TYPE_NOTIFICATION:
      ui.hasNotification = true;
      ui.notificationShownAt = millis();
      copyText(ui.notificationSource, event.source,
               sizeof(ui.notificationSource));
      copyText(ui.notificationTitle, event.title,
               sizeof(ui.notificationTitle));
      copyText(ui.notificationBody, event.body, sizeof(ui.notificationBody));
      break;
    case TYPE_PHONE_STATUS:
      ui.hasPhoneStatus = true;
      ui.phoneBatteryPercent = event.phoneBatteryPercent;
      copyText(ui.network, event.network, sizeof(ui.network));
      break;
    case TYPE_WEATHER:
      ui.hasWeather = true;
      ui.weatherStale = false;
      ui.weatherUpdatedAt = millis();
      ui.temperatureCelsius = event.temperatureCelsius;
      ui.rainProbabilityPercent = event.rainProbabilityPercent;
      copyText(ui.condition, event.condition, sizeof(ui.condition));
      break;
    case TYPE_PHONE_LOCATION:
      ui.hasPhoneLocation = true;
      ui.phoneLocationStale = false;
      ui.phoneLocationReceivedAt = millis();
      ui.phoneLatitude = event.phoneLatitude;
      ui.phoneLongitude = event.phoneLongitude;
      ui.locationAccuracyMeters = event.locationAccuracyMeters;
      ui.locationTimestampMillis = event.locationTimestampMillis;
      copyText(ui.locationSource, event.locationSource,
               sizeof(ui.locationSource));
      portENTER_CRITICAL(&phoneLocationMux);
      phoneLocationSnapshot.valid = true;
      phoneLocationSnapshot.latitude = event.phoneLatitude;
      phoneLocationSnapshot.longitude = event.phoneLongitude;
      phoneLocationSnapshot.accuracyMeters = event.locationAccuracyMeters;
      phoneLocationSnapshot.timestampMillis = event.locationTimestampMillis;
      copyText(phoneLocationSnapshot.source, event.locationSource,
               sizeof(phoneLocationSnapshot.source));
      portEXIT_CRITICAL(&phoneLocationMux);
      break;
  }
}

bool isPortraitLayout() {
  return tft.height() > tft.width();
}

uint8_t loadDisplayRotation() {
  Preferences preferences;
  if (!preferences.begin(TFT_UI_NVS_NAMESPACE, false)) {
    Serial.println("Could not open TFT UI settings; using landscape.");
    return TFT_DEFAULT_ROTATION;
  }

  const bool hasSavedRotation = preferences.isKey(TFT_UI_ROTATION_KEY);
  const uint8_t rotation =
      preferences.getUChar(TFT_UI_ROTATION_KEY, TFT_DEFAULT_ROTATION);
  preferences.end();

  if (hasSavedRotation && rotation != TFT_ROTATION_PORTRAIT &&
      rotation != TFT_ROTATION_LANDSCAPE) {
    Serial.printf("Invalid saved TFT rotation %u; using landscape.\n",
                  static_cast<unsigned>(rotation));
    return TFT_DEFAULT_ROTATION;
  }
  return rotation;
}

void saveDisplayRotation(uint8_t rotation) {
  Preferences preferences;
  if (!preferences.begin(TFT_UI_NVS_NAMESPACE, false)) {
    Serial.println("Could not open TFT UI settings; rotation was not saved.");
    return;
  }
  const size_t bytesWritten =
      preferences.putUChar(TFT_UI_ROTATION_KEY, rotation);
  preferences.end();
  if (bytesWritten != sizeof(rotation)) {
    Serial.println("Could not save TFT rotation.");
  }
}

void applyDisplayRotation(uint8_t rotation) {
  if (tftDisplay == nullptr) return;
  displayRotation = rotation;
  tft.setRotation(displayRotation);
  touchGesture.active = false;
  touchGesture.releaseSamples = 0;
}

void drawFittedText(const char* text, int16_t x, int16_t y, int16_t maxWidth,
                    uint8_t font, uint16_t color, uint16_t background) {
  if (text == nullptr || maxWidth <= 0) return;

  char fitted[128];
  snprintf(fitted, sizeof(fitted), "%s", text);
  const uint16_t ellipsisWidth = tft.textWidth("...", font);
  size_t length = strlen(fitted);
  while (length > 0 &&
         tft.textWidth(fitted, font) + ellipsisWidth > maxWidth) {
    fitted[--length] = '\0';
  }
  if (length < strlen(text) && ellipsisWidth <= maxWidth) {
    strncat(fitted, "...", sizeof(fitted) - strlen(fitted) - 1);
  }

  tft.setTextDatum(TL_DATUM);
  tft.setTextColor(color, background);
  tft.drawString(fitted, x, y, font);
}

void drawWrappedText(const char* text, int16_t x, int16_t y, int16_t maxWidth,
                     uint8_t font, uint8_t maxLines, int16_t lineHeight,
                     uint16_t color, uint16_t background) {
  if (text == nullptr || maxWidth <= 0 || maxLines == 0) return;

  char remaining[128];
  snprintf(remaining, sizeof(remaining), "%s", text);
  const char* cursor = remaining;
  for (uint8_t lineIndex = 0; lineIndex < maxLines && *cursor; ++lineIndex) {
    while (*cursor == ' ') ++cursor;
    if (*cursor == '\0') break;

    char line[128] = {};
    size_t lineLength = 0;
    while (*cursor) {
      while (*cursor == ' ') ++cursor;
      if (*cursor == '\0') break;
      const char* wordStart = cursor;
      while (*cursor && *cursor != ' ') ++cursor;
      const size_t wordLength = static_cast<size_t>(cursor - wordStart);
      char candidate[128];
      if (lineLength == 0) {
        snprintf(candidate, sizeof(candidate), "%.*s",
                 static_cast<int>(wordLength), wordStart);
      } else {
        snprintf(candidate, sizeof(candidate), "%s %.*s", line,
                 static_cast<int>(wordLength), wordStart);
      }

      if (tft.textWidth(candidate, font) > maxWidth && lineLength > 0) {
        cursor = wordStart;
        break;
      }
      snprintf(line, sizeof(line), "%s", candidate);
      lineLength = strlen(line);
      if (tft.textWidth(line, font) > maxWidth) break;
    }

    if (lineLength == 0) break;
    if (lineIndex + 1 == maxLines && *cursor) {
      const uint16_t ellipsisWidth = tft.textWidth("...", font);
      while (lineLength > 0 &&
             tft.textWidth(line, font) + ellipsisWidth > maxWidth) {
        line[--lineLength] = '\0';
      }
      if (ellipsisWidth <= maxWidth) {
        strncat(line, "...", sizeof(line) - strlen(line) - 1);
      }
    }
    drawFittedText(line, x, y + lineIndex * lineHeight, maxWidth, font,
                   color, background);
  }
}

void drawPanel(const TftRect& rect) {
  tft.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 6, COLOR_PANEL);
  tft.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 6, COLOR_BORDER);
}

TftRect orientationButtonRect() {
  return {static_cast<int16_t>(tft.width() - 148),
          static_cast<int16_t>(tft.height() - TFT_FOOTER_HEIGHT + 2),
          136, 44};
}

bool pointInRect(int16_t x, int16_t y, const TftRect& rect) {
  return x >= rect.x && x < rect.x + rect.width && y >= rect.y &&
         y < rect.y + rect.height;
}

void drawOrientationButton() {
  const TftRect rect = orientationButtonRect();
  tft.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 5, COLOR_PANEL);
  tft.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 5, COLOR_ACCENT);
  tft.setTextDatum(TL_DATUM);
  tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
  drawFittedText("ORIENTATION", rect.x + 10, rect.y + 3,
                 rect.width - 20, 1, COLOR_MUTED, COLOR_PANEL);
  drawFittedText(displayRotation == TFT_ROTATION_LANDSCAPE ? "PORTRAIT"
                                                            : "LANDSCAPE",
                 rect.x + 10, rect.y + 17, rect.width - 20, 2,
                 COLOR_ACCENT, COLOR_PANEL);
}

void drawHeader(const char* title) {
  const int16_t width = tft.width();
  tft.fillRect(0, 0, width, TFT_HEADER_HEIGHT, COLOR_PANEL);
  drawFittedText(title, TFT_SCREEN_GUTTER, 12, width / 2, 2, COLOR_TEXT,
                 COLOR_PANEL);

  const char* connectionStatus =
      !bleConnected ? "BLE OFF"
                    : (bleAuthenticated ? "BLE OK" : "BLE PAIR");
  const uint16_t statusColor =
      !bleConnected ? COLOR_ERROR
                    : (bleAuthenticated ? COLOR_SUCCESS : COLOR_ACCENT);
  tft.setTextDatum(TR_DATUM);
  tft.setTextColor(statusColor, COLOR_PANEL);
  tft.drawString(connectionStatus, width - TFT_SCREEN_GUTTER, 12, 2);
  tft.drawFastHLine(TFT_SCREEN_GUTTER, TFT_HEADER_HEIGHT - 1,
                    width - TFT_SCREEN_GUTTER * 2, COLOR_BORDER);
}

void drawFooter() {
  const int16_t width = tft.width();
  const int16_t y = tft.height() - TFT_FOOTER_HEIGHT;
  tft.fillRect(0, y, width, TFT_FOOTER_HEIGHT, COLOR_PANEL);
  tft.drawFastHLine(TFT_SCREEN_GUTTER, y, width - TFT_SCREEN_GUTTER * 2,
                    COLOR_BORDER);
  drawFittedText(isPortraitLayout() ? "SWIPE UP / DOWN"
                                    : "SWIPE LEFT / RIGHT",
                 TFT_SCREEN_GUTTER, y + 19, width - 164, 1, COLOR_MUTED,
                 COLOR_PANEL);
  drawOrientationButton();
}

void formatDistance(int32_t meters, char* buffer, size_t capacity) {
  if (meters >= 1000) {
    snprintf(buffer, capacity, "%.1f km", meters / 1000.0);
  } else {
    snprintf(buffer, capacity, "%ld m", static_cast<long>(meters));
  }
}

void drawNotificationBanner(const TftRect& rect) {
  tft.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 6, COLOR_ACCENT);
  tft.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 6, COLOR_TEXT);
  char heading[112];
  snprintf(heading, sizeof(heading), "%s: %s", ui.notificationSource,
           ui.notificationTitle);
  drawFittedText(heading, rect.x + 10, rect.y + 5, rect.width - 20, 2,
                 TFT_BLACK, COLOR_ACCENT);
  drawFittedText(ui.notificationBody, rect.x + 10, rect.y + 25,
                 rect.width - 20, 1, TFT_BLACK, COLOR_ACCENT);
}

void drawRoutePreview(const TftRect& rect) {
  drawPanel(rect);
  const int16_t plotX = rect.x + 10;
  const int16_t plotY = rect.y + 25;
  const int16_t plotWidth = rect.width - 20;
  const int16_t plotHeight = rect.height - 48;
  constexpr float padding = 7.0f;
  const bool googleRoute = strcmp(ui.routeSource, "Google Maps") == 0;

  drawFittedText("VECTOR ROUTE", rect.x + 10, rect.y + 7, rect.width - 20, 1,
                 COLOR_MUTED, COLOR_PANEL);
  if ((!ui.demoData && !bleAuthenticated) ||
      !ui.hasNavigation || ui.routePointCount < 2) {
    tft.setTextDatum(MC_DATUM);
    tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
    const int16_t messageY =
        plotHeight / 2 > 8 ? plotY + plotHeight / 2 - 8 : plotY;
    tft.drawCentreString(!ui.demoData && !bleAuthenticated
                             ? "BLE offline"
                             : (ui.hasNavigation ? "Route geometry unavailable"
                                                 : "Waiting for route data"),
                         rect.x + rect.width / 2,
                         messageY, 2);
    drawFittedText(googleRoute ? "Google Maps"
                               : "(c) OpenStreetMap contributors",
                   rect.x + 10, rect.y + rect.height - 17, rect.width - 20,
                   1, COLOR_MUTED, COLOR_PANEL);
    return;
  }

  int32_t minLatitude = ui.routePoints[0].latitudeE5;
  int32_t maxLatitude = minLatitude;
  int32_t minLongitude = ui.routePoints[0].longitudeE5;
  int32_t maxLongitude = minLongitude;
  for (uint8_t index = 1; index < ui.routePointCount; ++index) {
    const RoutePoint& point = ui.routePoints[index];
    minLatitude = min(minLatitude, point.latitudeE5);
    maxLatitude = max(maxLatitude, point.latitudeE5);
    minLongitude = min(minLongitude, point.longitudeE5);
    maxLongitude = max(maxLongitude, point.longitudeE5);
  }
  for (uint8_t index = 0; index < ui.routePoiCount; ++index) {
    const RoutePoi& poi = ui.routePois[index];
    minLatitude = min(minLatitude, poi.latitudeE5);
    maxLatitude = max(maxLatitude, poi.latitudeE5);
    minLongitude = min(minLongitude, poi.longitudeE5);
    maxLongitude = max(maxLongitude, poi.longitudeE5);
  }

  const double averageLatitude =
      (static_cast<double>(minLatitude) + maxLatitude) / 200000.0;
  const double longitudeScale =
      cos(averageLatitude * PI / 180.0);
  const double longitudeRange =
      max(0.00001, (maxLongitude - minLongitude) / 100000.0 * longitudeScale);
  const double latitudeRange =
      max(0.00001, (maxLatitude - minLatitude) / 100000.0);
  const double scale = min(
      (plotWidth - 2.0 * padding) / longitudeRange,
      (plotHeight - 2.0 * padding) / latitudeRange);
  const double offsetX =
      (plotWidth - longitudeRange * scale) / 2.0;
  const double offsetY =
      (plotHeight - latitudeRange * scale) / 2.0;
  const auto projectPoint = [&](int32_t latitudeE5, int32_t longitudeE5,
                                int16_t& x, int16_t& y) {
    x = static_cast<int16_t>(
        plotX + offsetX +
        (longitudeE5 - minLongitude) / 100000.0 * longitudeScale * scale);
    y = static_cast<int16_t>(
        plotY + offsetY + (maxLatitude - latitudeE5) / 100000.0 * scale);
  };

  int16_t previousX = 0;
  int16_t previousY = 0;
  for (uint8_t index = 0; index < ui.routePointCount; ++index) {
    const RoutePoint& point = ui.routePoints[index];
    int16_t x = 0;
    int16_t y = 0;
    projectPoint(point.latitudeE5, point.longitudeE5, x, y);
    if (index > 0) tft.drawLine(previousX, previousY, x, y, COLOR_ROUTE);
    previousX = x;
    previousY = y;
  }
  for (uint8_t index = 0; index < ui.routePoiCount; ++index) {
    const RoutePoi& poi = ui.routePois[index];
    int16_t x = 0;
    int16_t y = 0;
    projectPoint(poi.latitudeE5, poi.longitudeE5, x, y);
    if (poi.category == 1) {
      tft.fillCircle(x, y, 3, COLOR_ACCENT);
    } else {
      tft.fillRect(x - 2, y - 2, 5, 5, COLOR_TEXT);
    }
  }
  int16_t startX = 0;
  int16_t startY = 0;
  projectPoint(ui.routePoints[0].latitudeE5,
               ui.routePoints[0].longitudeE5, startX, startY);
  tft.fillCircle(startX, startY, 4, COLOR_SUCCESS);
  tft.fillCircle(previousX, previousY, 4, COLOR_ACCENT);
  drawFittedText(googleRoute ? "Google Maps"
                             : "(c) OpenStreetMap contributors",
                 rect.x + 10, rect.y + rect.height - 17, rect.width - 20, 1,
                 COLOR_MUTED, COLOR_PANEL);
}

void drawNavigationInstruction(const TftRect& rect, bool dataVisible) {
  drawPanel(rect);
  if (!ui.hasNavigation || !dataVisible) {
    tft.setTextDatum(MC_DATUM);
    tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
    tft.drawCentreString(!dataVisible ? "BLE offline"
                                      : "Waiting for navigation",
                         rect.x + rect.width / 2,
                         rect.y + rect.height / 2 - 8, 2);
    return;
  }

  char distance[20];
  formatDistance(ui.nextDistanceM, distance, sizeof(distance));
  drawFittedText("NEXT TURN", rect.x + 10, rect.y + 6,
                 rect.width - 80, 1, COLOR_MUTED, COLOR_PANEL);
  tft.setTextDatum(TR_DATUM);
  tft.setTextColor(COLOR_ACCENT, COLOR_PANEL);
  tft.drawString(distance, rect.x + rect.width - 10, rect.y + 4, 2);

  const bool compact = rect.height < 72;
  drawWrappedText(ui.instruction, rect.x + 10, rect.y + 23,
                  rect.width - 20, 2, compact ? 1 : 2, 18,
                  COLOR_ACCENT, COLOR_PANEL);
  if (!compact) {
    drawFittedText(ui.street, rect.x + 10, rect.y + rect.height - 15,
                   rect.width - 20, 1, COLOR_TEXT, COLOR_PANEL);
  }
}

void drawRouteSummary(const TftRect& rect, bool dataVisible) {
  drawPanel(rect);
  drawFittedText("REMAINING ROUTE", rect.x + 8, rect.y + 5,
                 rect.width - 16, 1,
                 COLOR_MUTED, COLOR_PANEL);
  if (!ui.hasNavigation || !dataVisible) {
    drawFittedText(!dataVisible ? "BLE offline" : "Waiting for data",
                   rect.x + 8, rect.y + 23, rect.width - 16, 2,
                   COLOR_MUTED, COLOR_PANEL);
    return;
  }

  char distance[20];
  char duration[24];
  formatDistance(ui.remainingDistanceM, distance, sizeof(distance));
  snprintf(duration, sizeof(duration), "%ld min",
           static_cast<long>((ui.durationS + 59) / 60));
  drawFittedText(distance, rect.x + 8, rect.y + 20, rect.width - 16, 2,
                 COLOR_TEXT, COLOR_PANEL);
  drawFittedText(duration, rect.x + 8, rect.y + 40, rect.width - 16,
                 1, COLOR_ACCENT, COLOR_PANEL);
}

void drawNavigationPage(bool notificationVisible) {
  drawHeader(ui.demoData ? "NAVIGATION DEMO" : "NAVIGATION");
  const bool dataVisible = ui.demoData || bleAuthenticated;
  const bool portrait = isPortraitLayout();
  if (notificationVisible) {
    drawNotificationBanner(portrait ? TftRect{12, 48, 296, 46}
                                    : TftRect{12, 48, 456, 40});
  }

  const int16_t mapTop =
      notificationVisible ? (portrait ? 102 : 96) : 50;
  const int16_t mapBottom =
      tft.height() - TFT_FOOTER_HEIGHT - 8;
  const TftRect route = {
      12, mapTop, static_cast<int16_t>(tft.width() - 24),
      static_cast<int16_t>(mapBottom - mapTop)};
  const TftRect instruction =
      portrait ? TftRect{20, static_cast<int16_t>(mapTop + 8), 260, 84}
               : TftRect{20, static_cast<int16_t>(mapTop + 8), 276, 76};
  const TftRect summary =
      portrait ? TftRect{20, static_cast<int16_t>(mapBottom - 72), 184, 64}
               : TftRect{static_cast<int16_t>(tft.width() - 168),
                         static_cast<int16_t>(mapBottom - 64), 148, 56};

  drawRoutePreview(route);
  drawNavigationInstruction(instruction, dataVisible);
  drawRouteSummary(summary, dataVisible);
  drawFooter();
}

void drawStatusRow(const TftRect& rect, const char* label,
                   const char* value, const char* detail,
                   uint16_t valueColor, uint16_t detailColor) {
  drawFittedText(label, rect.x + 8, rect.y + 4, rect.width - 16, 1,
                 COLOR_MUTED, COLOR_PANEL);
  drawFittedText(value, rect.x + 8, rect.y + 17, rect.width - 16, 2,
                 valueColor, COLOR_PANEL);
  if (detail != nullptr && detail[0] != '\0') {
    drawFittedText(detail, rect.x + 8, rect.y + 39, rect.width - 16, 1,
                   detailColor, COLOR_PANEL);
  }
}

void drawStatusGroup(const TftRect& rect, const char* title,
                     const char* firstLabel, const char* firstValue,
                     const char* firstDetail, uint16_t firstValueColor,
                     uint16_t firstDetailColor, const char* secondLabel,
                     const char* secondValue, const char* secondDetail,
                     uint16_t secondValueColor, uint16_t secondDetailColor) {
  drawPanel(rect);
  drawFittedText(title, rect.x + 10, rect.y + 6, rect.width - 20, 1,
                 COLOR_TEXT, COLOR_PANEL);
  const int16_t rowTop = rect.y + 24;
  const int16_t rowHeight = (rect.height - 30) / 2;
  const TftRect firstRow = {
      static_cast<int16_t>(rect.x + 4), rowTop,
      static_cast<int16_t>(rect.width - 8), rowHeight};
  const TftRect secondRow = {
      static_cast<int16_t>(rect.x + 4),
      static_cast<int16_t>(rowTop + rowHeight),
      static_cast<int16_t>(rect.width - 8), rowHeight};
  drawStatusRow(firstRow, firstLabel, firstValue, firstDetail,
                firstValueColor, firstDetailColor);
  tft.drawFastHLine(rect.x + 10, rowTop + rowHeight,
                    rect.width - 20, COLOR_BORDER);
  drawStatusRow(secondRow, secondLabel, secondValue, secondDetail,
                secondValueColor, secondDetailColor);
}

void drawStatusPage(bool notificationVisible) {
  drawHeader(ui.demoData ? "STATUS DEMO" : "STATUS");
  const bool dataVisible = ui.demoData || bleAuthenticated;
  if (notificationVisible) {
    drawNotificationBanner(isPortraitLayout() ? TftRect{12, 48, 296, 46}
                                              : TftRect{12, 48, 456, 42});
  } else {
    drawFittedText(ui.demoData ? "EXAMPLE VALUES"
                               : (bleAuthenticated ? "LIVE DATA VIA BLE"
                                                   : "BLE OFFLINE"),
                   12, TFT_HEADER_HEIGHT + 3, tft.width() - 24, 1,
                   ui.demoData || bleAuthenticated ? COLOR_MUTED : COLOR_ERROR,
                   COLOR_BACKGROUND);
  }

  const bool portrait = isPortraitLayout();
  const int16_t contentTop = portrait
      ? (notificationVisible ? 102 : 60)
      : (notificationVisible ? 98 : 60);
  const int16_t contentBottom =
      tft.height() - TFT_FOOTER_HEIGHT - 8;
  TftRect deviceGroup;
  TftRect contextGroup;
  if (portrait) {
    const int16_t gap = 8;
    const int16_t groupHeight =
        (contentBottom - contentTop - gap) / 2;
    deviceGroup = {12, contentTop,
                   static_cast<int16_t>(tft.width() - 24), groupHeight};
    contextGroup = {
        12, static_cast<int16_t>(contentTop + groupHeight + gap),
        static_cast<int16_t>(tft.width() - 24), groupHeight};
  } else {
    const int16_t groupWidth =
        static_cast<int16_t>((tft.width() - 36) / 2);
    const int16_t groupHeight =
        static_cast<int16_t>(contentBottom - contentTop);
    deviceGroup = {12, contentTop, groupWidth, groupHeight};
    contextGroup = {static_cast<int16_t>(24 + groupWidth), contentTop,
                    groupWidth, groupHeight};
  }

  char phoneValue[24];
  snprintf(phoneValue, sizeof(phoneValue), "Battery %ld%%",
           static_cast<long>(ui.phoneBatteryPercent));
  char locationValue[32];
  snprintf(locationValue, sizeof(locationValue), "%.4f, %.4f",
           ui.phoneLatitude, ui.phoneLongitude);
  char locationDetail[48];
  snprintf(locationDetail, sizeof(locationDetail), "Phone GPS | %s",
           ui.phoneLocationStale ? "updated >=5 min ago"
                                 : "updated <5 min ago");
  char weatherDetail[48];
  snprintf(weatherDetail, sizeof(weatherDetail), "%.1f C | %ld%% rain | %s",
           static_cast<double>(ui.temperatureCelsius),
           static_cast<long>(ui.rainProbabilityPercent),
           ui.demoData ? "demo values"
                       : (ui.weatherStale ? ">=60 min old"
                                          : "updated <60 min"));

  const uint16_t phoneColor =
      ui.hasPhoneStatus && dataVisible ? COLOR_TEXT
                                       : (ui.hasPhoneStatus ? COLOR_ACCENT
                                                            : COLOR_MUTED);
  const char* phoneStatus =
      ui.hasPhoneStatus && dataVisible
          ? phoneValue
          : (ui.hasPhoneStatus ? "BLE offline" : "Waiting for data");
  const char* phoneDetail =
      ui.hasPhoneStatus && dataVisible
          ? (ui.demoData ? "Demo values" : "Received over BLE")
          : "Connect phone over BLE";
  const char* networkStatus =
      ui.hasPhoneStatus && dataVisible
          ? ui.network
          : (ui.hasPhoneStatus ? "BLE offline" : "Waiting for data");
  const char* networkDetail =
      ui.hasPhoneStatus && dataVisible
          ? (ui.demoData ? "Demo values" : "Phone network")
          : "Connect phone over BLE";
  const char* locationStatus =
      ui.hasPhoneLocation && dataVisible
          ? locationValue
          : (ui.hasPhoneLocation ? "BLE offline" : "Waiting for location");
  const char* locationStatusDetail =
      ui.hasPhoneLocation && dataVisible
          ? locationDetail
          : "Connect phone over BLE";
  const char* weatherStatus =
      ui.hasWeather && dataVisible
          ? ui.condition
          : (ui.hasWeather ? "BLE offline" : "Weather unavailable");
  const char* weatherStatusDetail =
      ui.hasWeather && dataVisible
          ? weatherDetail
          : "Waiting for phone weather";

  drawStatusGroup(
      deviceGroup, "DEVICE", "PHONE", phoneStatus, phoneDetail,
      phoneColor, COLOR_MUTED, "NETWORK", networkStatus, networkDetail,
      ui.hasPhoneStatus && dataVisible ? COLOR_TEXT : COLOR_MUTED,
      COLOR_MUTED);
  drawStatusGroup(
      contextGroup, "LIVE CONTEXT", "PHONE LOCATION", locationStatus,
      locationStatusDetail,
      ui.hasPhoneLocation && dataVisible
          ? (ui.phoneLocationStale ? COLOR_ACCENT : COLOR_TEXT)
          : COLOR_MUTED,
      ui.phoneLocationStale ? COLOR_ACCENT : COLOR_MUTED,
      "WEATHER", weatherStatus, weatherStatusDetail,
      ui.hasWeather && dataVisible
          ? (ui.weatherStale ? COLOR_ACCENT : COLOR_TEXT)
          : COLOR_MUTED,
      ui.weatherStale ? COLOR_ACCENT : COLOR_MUTED);
  drawFooter();
}

void drawMediaPage(bool notificationVisible) {
  drawHeader("MEDIA");
  const bool dataVisible = ui.demoData || bleAuthenticated;
  TftRect card;
  if (isPortraitLayout()) {
    if (notificationVisible) {
      drawNotificationBanner({12, 48, 296, 46});
      card = {12, 102, 296, 320};
    } else {
      card = {12, 50, 296, 372};
    }
  } else if (notificationVisible) {
    drawNotificationBanner({12, 48, 456, 42});
    card = {12, 98, 456, 166};
  } else {
    card = {12, 50, 456, 214};
  }

  drawPanel(card);
  drawFittedText(ui.demoData ? "DEMO DATA"
                             : (dataVisible ? "MEDIA FROM PHONE"
                                            : "BLE OFFLINE"),
                 card.x + 12, card.y + 12, card.width - 24, 1, COLOR_MUTED,
                 COLOR_PANEL);
  if (ui.hasMedia && dataVisible) {
    const bool portrait = isPortraitLayout();
    const int16_t titleY = card.y + (portrait ? 92 : 56);
    const int16_t detailsY = card.y + (portrait ? 170 : 104);
    drawWrappedText(ui.mediaTitle, card.x + 12, titleY, card.width - 24, 4,
                    2, 30, COLOR_TEXT, COLOR_PANEL);
    drawWrappedText(ui.mediaDetails, card.x + 12, detailsY,
                    card.width - 24, 2, 2, 20, COLOR_MUTED, COLOR_PANEL);
    tft.drawFastHLine(card.x + 12, card.y + card.height - 38,
                      card.width - 24, COLOR_BORDER);
    drawFittedText(ui.demoData ? "Demonstration information"
                               : "Metadata received over BLE",
                   card.x + 12, card.y + card.height - 27, card.width - 24,
                   1, COLOR_MUTED, COLOR_PANEL);
  } else {
    const char* state = dataVisible ? "Waiting for media over BLE"
                                    : "BLE offline";
    const char* action = dataVisible ? "Start media on phone"
                                     : "Connect phone over BLE";
    tft.setTextDatum(MC_DATUM);
    tft.setTextColor(COLOR_TEXT, COLOR_PANEL);
    tft.drawCentreString(state, card.x + card.width / 2,
                         card.y + card.height / 2 - 12, 2);
    tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
    tft.drawCentreString(action, card.x + card.width / 2,
                         card.y + card.height / 2 + 12, 1);
  }
  drawFooter();
}

void drawCurrentPage() {
  if (tftDisplay == nullptr) return;
  tft.fillScreen(COLOR_BACKGROUND);
  const bool notificationVisible =
      ui.hasNotification && (ui.demoData || bleAuthenticated);
  switch (currentPage) {
    case Page::Navigation:
      drawNavigationPage(notificationVisible);
      break;
    case Page::Status:
      drawStatusPage(notificationVisible);
      break;
    case Page::Media:
      drawMediaPage(notificationVisible);
      break;
  }
}

bool toggleDisplayRotation() {
  if (tftDisplay == nullptr) return false;
  const uint8_t nextRotation =
      displayRotation == TFT_ROTATION_LANDSCAPE
          ? TFT_ROTATION_PORTRAIT
          : TFT_ROTATION_LANDSCAPE;
  saveDisplayRotation(nextRotation);
  applyDisplayRotation(nextRotation);
  Serial.printf("TFT orientation changed to %s.\n",
                nextRotation == TFT_ROTATION_PORTRAIT ? "portrait"
                                                       : "landscape");
  return true;
}

void loadDemoData() {
  static UiEvent event;

  event = {};
  event.type = TYPE_NAVIGATION;
  event.remainingDistanceM = 1840;
  event.durationS = 315;
  event.nextDistanceM = 120;
  event.routePointCount = 5;
  event.routePoints[0] = {-620000, 10680000};
  event.routePoints[1] = {-619600, 10680400};
  event.routePoints[2] = {-619800, 10680900};
  event.routePoints[3] = {-619300, 10681300};
  event.routePoints[4] = {-618900, 10681600};
  copyText(event.source, "OpenStreetMap/OSRM", sizeof(event.source));
  copyText(event.instruction, "Turn left", sizeof(event.instruction));
  copyText(event.street, "Example Road", sizeof(event.street));
  applyUiEvent(event);

  event = {};
  event.type = TYPE_MEDIA;
  copyText(event.title, "Example track", sizeof(event.title));
  copyText(event.details, "Example artist - playing",
           sizeof(event.details));
  applyUiEvent(event);

  event = {};
  event.type = TYPE_NOTIFICATION;
  copyText(event.source, "DEMO", sizeof(event.source));
  copyText(event.title, "Example message", sizeof(event.title));
  copyText(event.body, "SmartHub display preview", sizeof(event.body));
  applyUiEvent(event);

  event = {};
  event.type = TYPE_PHONE_STATUS;
  event.phoneBatteryPercent = 85;
  copyText(event.network, "Wi-Fi - Internet tersedia",
           sizeof(event.network));
  applyUiEvent(event);

  event = {};
  event.type = TYPE_WEATHER;
  event.temperatureCelsius = 29.4f;
  event.rainProbabilityPercent = 10;
  copyText(event.condition, "Partly cloudy", sizeof(event.condition));
  applyUiEvent(event);
  ui.demoData = true;
}

void handleSerialPreview() {
  bool redraw = false;
  while (Serial.available() > 0) {
    const char command = static_cast<char>(Serial.read());
    if (command >= '1' && command <= '3') {
      currentPage = static_cast<Page>(command - '0');
      redraw = true;
    } else if (command == 'd' || command == 'D') {
      loadDemoData();
      redraw = true;
    } else if (command == 'o' || command == 'O') {
      redraw = toggleDisplayRotation() || redraw;
    }
  }
  if (redraw) drawCurrentPage();
}

uint8_t transferTouchByte(uint8_t value) {
  uint8_t received = 0;
  for (uint8_t mask = 0x80; mask != 0; mask >>= 1) {
    digitalWrite(TOUCH_MOSI_PIN, (value & mask) ? HIGH : LOW);
    delayMicroseconds(1);
    digitalWrite(TOUCH_SCK_PIN, HIGH);
    delayMicroseconds(1);
    received = static_cast<uint8_t>(
        (received << 1) | digitalRead(TOUCH_MISO_PIN));
    digitalWrite(TOUCH_SCK_PIN, LOW);
  }
  return received;
}

uint16_t transferTouchWord(uint16_t value) {
  const uint16_t highByte =
      static_cast<uint16_t>(transferTouchByte(value >> 8)) << 8;
  return highByte | transferTouchByte(static_cast<uint8_t>(value));
}

struct TouchDiagnosticSample {
  uint16_t x;
  uint16_t y;
  uint16_t z1;
  uint16_t z2;
  uint16_t pressure;
};

TouchDiagnosticSample readTouchRaw() {
  TouchDiagnosticSample sample = {};
  if (!touchPinsReady) return sample;

  digitalWrite(TOUCH_CS_PIN, LOW);
  transferTouchByte(0xB1);
  sample.z1 = (transferTouchWord(0xC1) >> 3) & 0x0FFF;
  sample.z2 = (transferTouchWord(0x91) >> 3) & 0x0FFF;

  transferTouchWord(0x91);
  const uint16_t x1 = (transferTouchWord(0xD1) >> 3) & 0x0FFF;
  const uint16_t y1 = (transferTouchWord(0x91) >> 3) & 0x0FFF;
  const uint16_t x2 = (transferTouchWord(0xD1) >> 3) & 0x0FFF;
  const uint16_t y2 = (transferTouchWord(0x91) >> 3) & 0x0FFF;
  const uint16_t x3 = (transferTouchWord(0xD0) >> 3) & 0x0FFF;
  const uint16_t y3 = (transferTouchWord(0x00) >> 3) & 0x0FFF;
  digitalWrite(TOUCH_CS_PIN, HIGH);

  sample.x = (x1 + x2 + x3) / 3;
  sample.y = (y1 + y2 + y3) / 3;
  const int32_t pressure =
      static_cast<int32_t>(sample.z1) + 4095 - sample.z2;
  sample.pressure =
      pressure > 0 ? static_cast<uint16_t>(pressure) : 0;
  return sample;
}

void setupTouchController() {
  pinMode(TOUCH_SCK_PIN, OUTPUT);
  pinMode(TOUCH_MOSI_PIN, OUTPUT);
  pinMode(TOUCH_MISO_PIN, INPUT);
  pinMode(TOUCH_CS_PIN, OUTPUT);
  digitalWrite(TOUCH_SCK_PIN, LOW);
  digitalWrite(TOUCH_MOSI_PIN, LOW);
  digitalWrite(TOUCH_CS_PIN, HIGH);
  touchPinsReady = true;
  Serial.println(
      "Touch input ready; swipe to change pages or tap the footer to rotate.");
}

int16_t clampTouchCoordinate(float coordinate, int16_t maximum) {
  const long rounded = lroundf(coordinate);
  if (rounded < 0) return 0;
  if (rounded > maximum) return maximum;
  return static_cast<int16_t>(rounded);
}

void mapTouchCoordinates(uint16_t rawX, uint16_t rawY, int16_t& x,
                         int16_t& y) {
  const int16_t landscapeWidth =
      tft.width() > tft.height() ? tft.width() : tft.height();
  const int16_t landscapeHeight =
      tft.width() > tft.height() ? tft.height() : tft.width();
  const int16_t landscapeX = clampTouchCoordinate(
      TOUCH_X_RAW_TO_SCREEN_OFFSET + TOUCH_X_RAW_TO_SCREEN_SLOPE * rawX,
      landscapeWidth - 1);
  const int16_t landscapeY = clampTouchCoordinate(
      TOUCH_Y_RAW_TO_SCREEN_OFFSET + TOUCH_Y_RAW_TO_SCREEN_SLOPE * rawY,
      landscapeHeight - 1);
  if (displayRotation == TFT_ROTATION_PORTRAIT) {
    x = landscapeHeight - 1 - landscapeY;
    y = landscapeX;
  } else {
    x = landscapeX;
    y = landscapeY;
  }
}

void handleTouchInput(bool& redraw) {
  const uint32_t now = millis();
  if (!touchPinsReady || now - touchGesture.lastReadAt < 25) return;
  touchGesture.lastReadAt = now;

  const TouchDiagnosticSample sample = readTouchRaw();
  if (sample.pressure >= TOUCH_PRESSURE_THRESHOLD) {
    int16_t x = 0;
    int16_t y = 0;
    mapTouchCoordinates(sample.x, sample.y, x, y);
    touchGesture.releaseSamples = 0;
    if (!touchGesture.active) {
      touchGesture.active = true;
      touchGesture.startX = x;
      touchGesture.startY = y;
    }
    touchGesture.endX = x;
    touchGesture.endY = y;
    return;
  }

  if (!touchGesture.active) return;
  ++touchGesture.releaseSamples;
  if (touchGesture.releaseSamples < TOUCH_RELEASE_SAMPLES_REQUIRED) return;

  touchGesture.active = false;
  touchGesture.releaseSamples = 0;
  const int16_t deltaX = touchGesture.endX - touchGesture.startX;
  const int16_t deltaY = touchGesture.endY - touchGesture.startY;
  const int32_t horizontalDistance =
      deltaX < 0 ? -deltaX : deltaX;
  const int32_t verticalDistance = deltaY < 0 ? -deltaY : deltaY;

  if (horizontalDistance < TOUCH_SWIPE_MIN_DISTANCE &&
      verticalDistance < TOUCH_SWIPE_MIN_DISTANCE) {
    if (pointInRect(touchGesture.endX, touchGesture.endY,
                    orientationButtonRect()) &&
        toggleDisplayRotation()) {
      touchGesture.lastGestureAt = now;
      touchGesture.hasHandledGesture = true;
      redraw = true;
    }
    return;
  }

  if (touchGesture.hasHandledGesture &&
      now - touchGesture.lastGestureAt < TOUCH_GESTURE_DEBOUNCE_MS) {
    return;
  }

  const bool portrait = isPortraitLayout();
  const int32_t primaryDelta = portrait ? deltaY : deltaX;
  const int32_t primaryDistance =
      portrait ? verticalDistance : horizontalDistance;
  const int32_t crossDistance =
      portrait ? horizontalDistance : verticalDistance;
  if (primaryDistance < TOUCH_SWIPE_MIN_DISTANCE ||
      primaryDistance * 3 < crossDistance * 4) {
    return;
  }

  Page nextPage = currentPage;
  if (primaryDelta < 0) {
    if (currentPage == Page::Navigation) {
      nextPage = Page::Status;
    } else if (currentPage == Page::Status) {
      nextPage = Page::Media;
    }
  } else {
    if (currentPage == Page::Media) {
      nextPage = Page::Status;
    } else if (currentPage == Page::Status) {
      nextPage = Page::Navigation;
    }
  }

  if (nextPage == currentPage) return;
  currentPage = nextPage;
  touchGesture.lastGestureAt = now;
  touchGesture.hasHandledGesture = true;
  redraw = true;
  Serial.printf("TOUCH_PAGE %u\n", static_cast<unsigned>(currentPage));
}

void handleTouchDiagnostic() {
  static uint32_t lastReadAt = 0;
  static uint32_t lastReportAt = 0;
  const uint32_t now = millis();
  if (!touchPinsReady || now - lastReadAt < 25) return;
  lastReadAt = now;

  const TouchDiagnosticSample sample = readTouchRaw();
  const bool pressed = sample.pressure >= TOUCH_PRESSURE_THRESHOLD;
  if (now - lastReportAt >= 500) {
    lastReportAt = now;
    Serial.printf("XPT2046 raw: x=%u y=%u z1=%u z2=%u pressure=%u pressed=%u\n",
                  sample.x, sample.y, sample.z1, sample.z2, sample.pressure,
                  static_cast<unsigned>(pressed));
  }
}

void drawTouchCalibrationScreen() {
  tft.fillScreen(TFT_BLACK);
  tft.setTextDatum(MC_DATUM);
  tft.setTextColor(TFT_WHITE, TFT_BLACK);
  const int16_t centerX = tft.width() / 2;
  const int16_t centerY = tft.height() / 2;

  if (touchCalibrationComplete) {
    tft.drawCentreString("CALIBRATION COMPLETE", centerX, centerY - 18, 2);
    tft.drawCentreString("Raw touch points saved to Serial", centerX,
                         centerY + 12, 1);
    return;
  }

  char prompt[32];
  snprintf(prompt, sizeof(prompt), "TOUCH TARGET %u/%u",
           static_cast<unsigned>(touchCalibrationTargetIndex + 1),
           static_cast<unsigned>(TOUCH_CALIBRATION_TARGET_COUNT));
  tft.drawCentreString("Touch the crosshair, then release", centerX, 12, 2);
  tft.drawCentreString(prompt, centerX, tft.height() - 18, 2);

  const TouchCalibrationTarget target =
      getTouchCalibrationTarget(touchCalibrationTargetIndex);
  tft.drawCircle(target.screenX, target.screenY, 12, COLOR_ACCENT);
  tft.drawLine(target.screenX - 18, target.screenY,
               target.screenX + 18, target.screenY, COLOR_ACCENT);
  tft.drawLine(target.screenX, target.screenY - 18,
               target.screenX, target.screenY + 18, COLOR_ACCENT);
  tft.fillCircle(target.screenX, target.screenY, 3, TFT_RED);
}

void handleTouchCalibration() {
  static uint32_t lastReadAt = 0;
  const uint32_t now = millis();
  if (!touchPinsReady || touchCalibrationComplete ||
      now - lastReadAt < 25) {
    return;
  }
  lastReadAt = now;

  const TouchDiagnosticSample sample = readTouchRaw();
  if (touchCalibrationWaitingForRelease) {
    if (sample.pressure < TOUCH_PRESSURE_THRESHOLD / 2) {
      ++touchCalibrationReleaseSamples;
      if (touchCalibrationReleaseSamples >= 3) {
        touchCalibrationWaitingForRelease = false;
        touchCalibrationReleaseSamples = 0;
        ++touchCalibrationTargetIndex;
        if (touchCalibrationTargetIndex >= TOUCH_CALIBRATION_TARGET_COUNT) {
          touchCalibrationComplete = true;
          Serial.println("TOUCH_CALIBRATION_DONE");
          for (size_t index = 0;
               index < TOUCH_CALIBRATION_TARGET_COUNT; ++index) {
            const TouchCalibrationTarget target =
                getTouchCalibrationTarget(index);
            const TouchCalibrationReading& reading =
                touchCalibrationReadings[index];
            Serial.printf("CAL_POINT %u screen=%u,%u raw=%u,%u\n",
                          static_cast<unsigned>(index + 1), target.screenX,
                          target.screenY, reading.rawX, reading.rawY);
          }
        }
        drawTouchCalibrationScreen();
      }
    } else {
      touchCalibrationReleaseSamples = 0;
    }
    return;
  }

  if (sample.pressure < TOUCH_PRESSURE_THRESHOLD) return;

  uint32_t xSum = 0;
  uint32_t ySum = 0;
  uint8_t sampleCount = 0;
  for (uint8_t index = 0; index < 5; ++index) {
    if (index > 0) delay(12);
    const TouchDiagnosticSample nextSample = readTouchRaw();
    if (nextSample.pressure < TOUCH_PRESSURE_THRESHOLD) continue;
    xSum += nextSample.x;
    ySum += nextSample.y;
    ++sampleCount;
  }
  if (sampleCount == 0) return;

  TouchCalibrationReading& reading =
      touchCalibrationReadings[touchCalibrationTargetIndex];
  reading.rawX = static_cast<uint16_t>(xSum / sampleCount);
  reading.rawY = static_cast<uint16_t>(ySum / sampleCount);
  const TouchCalibrationTarget target =
      getTouchCalibrationTarget(touchCalibrationTargetIndex);
  Serial.printf("CAL_POINT %u screen=%u,%u raw=%u,%u\n",
                static_cast<unsigned>(touchCalibrationTargetIndex + 1),
                target.screenX, target.screenY, reading.rawX, reading.rawY);
  touchCalibrationWaitingForRelease = true;
}

void processMessage(uint8_t type, uint16_t messageId, uint32_t connectionGeneration,
                    const std::vector<uint8_t>& payload) {
  if (type == TYPE_REQUEST_STATUS) {
    if (!payload.empty()) {
      sendError(messageId, ERROR_INVALID_PAYLOAD);
      return;
    }
    sendAck(messageId, type, 0);
    sendStatus(messageId);
    return;
  }

  if (type == TYPE_WIFI_CONFIG) {
    const LocalWifiConfigResult result = configureLocalWifi(payload);
    if (result != LocalWifiConfigResult::Started) {
      sendError(
          messageId,
          result == LocalWifiConfigResult::InvalidPayload
              ? ERROR_INVALID_PAYLOAD
              : ERROR_WIFI_CONFIGURATION_FAILED);
      sendAck(messageId, type, 1);
      return;
    }
    sendAck(messageId, type, 0);
    sendStatus(messageId);
    announcedLocalWifiState = localWifiState;
    announcedLocalWifiApiReady = wifiApiReady;
    return;
  }

  if (type != TYPE_NAVIGATION && type != TYPE_MEDIA &&
      type != TYPE_NOTIFICATION && type != TYPE_PHONE_STATUS &&
      type != TYPE_WEATHER && type != TYPE_PHONE_LOCATION) {
    sendError(messageId, ERROR_UNSUPPORTED_TYPE);
    return;
  }
  if (!isJsonObject(payload)) {
    sendError(messageId, ERROR_INVALID_PAYLOAD);
    sendAck(messageId, type, 1);
    return;
  }

  UiEvent event = {};
  if (!parseUiEvent(type, payload, event)) {
    Serial.printf("RX invalid payload type=%u id=%u\n", type, messageId);
    sendError(messageId, ERROR_INVALID_PAYLOAD);
    sendAck(messageId, type, 1);
    return;
  }
  event.connectionGeneration = connectionGeneration;
  if (uiEventQueue == nullptr ||
      xQueueSend(uiEventQueue, &event, 0) != pdTRUE) {
    sendError(messageId, ERROR_UI_QUEUE_FULL);
    sendAck(messageId, type, 1);
    return;
  }

  Serial.printf("RX type=%u id=%u bytes=%u\n", type, messageId,
                static_cast<unsigned int>(payload.size()));
  sendAck(messageId, type, 0);
}

void handleCompletedMessages() {
  if (completedMessageQueue == nullptr) return;

  if (bleMessageQueueOverflow) {
    bleMessageQueueOverflow = false;
    Serial.println("BLE receive queue full; message rejected");
  }

  CompletedMessage* completed = nullptr;
  while (xQueueReceive(completedMessageQueue, &completed, 0) == pdTRUE) {
    if (completed == nullptr) continue;
    if (!bleAuthenticated ||
        completed->connectionHandle != authenticatedConnHandle ||
        completed->connectionGeneration != bleConnectionGeneration) {
      Serial.println("Dropping BLE message from inactive connection");
      free(completed);
      continue;
    }
    std::vector<uint8_t> payload(
        completed->payload, completed->payload + completed->payloadLength);
    processMessage(completed->type, completed->messageId,
                   completed->connectionGeneration, payload);
    free(completed);
  }
}

void clearCompletedMessages() {
  if (completedMessageQueue == nullptr) return;

  CompletedMessage* completed = nullptr;
  while (xQueueReceive(completedMessageQueue, &completed, 0) == pdTRUE) {
    free(completed);
  }
}

void handleIncomingWrite(BLECharacteristic& characteristic,
                         const BLEConnInfo& conn) {
  size_t frameLength = 0;
  const uint8_t* frame = characteristic.getValue(&frameLength);
  if (frame == nullptr || frameLength < HEADER_BYTES) {
    sendError(0, ERROR_BAD_FRAME);
    resetIncoming();
    return;
  }
  if (frame[0] != 'S' || frame[1] != 'H' ||
      frame[2] != PROTOCOL_VERSION) {
    const uint16_t messageId = static_cast<uint16_t>(frame[4]) |
                               (static_cast<uint16_t>(frame[5]) << 8);
    sendError(messageId, ERROR_BAD_FRAME);
    resetIncoming();
    return;
  }

  const uint8_t type = frame[3];
  const uint16_t messageId = static_cast<uint16_t>(frame[4]) |
                             (static_cast<uint16_t>(frame[5]) << 8);
  const uint8_t chunkIndex = frame[6];
  const uint8_t chunkCount = frame[7];
  if (chunkCount == 0 || chunkIndex >= chunkCount) {
    sendError(messageId, ERROR_BAD_FRAME);
    resetIncoming();
    return;
  }

  if (incoming.active &&
      millis() - incoming.lastFrameAt > REASSEMBLY_TIMEOUT_MS) {
    resetIncoming();
  }

  if (chunkIndex == 0) {
    if (incoming.active) {
      sendError(incoming.messageId, ERROR_OUT_OF_ORDER);
      resetIncoming();
    }
    incoming.active = true;
    incoming.type = type;
    incoming.messageId = messageId;
    incoming.chunkCount = chunkCount;
    incoming.nextChunkIndex = 0;
  } else if (!incoming.active || incoming.type != type ||
             incoming.messageId != messageId ||
             incoming.chunkCount != chunkCount ||
             incoming.nextChunkIndex != chunkIndex) {
    sendError(messageId, ERROR_OUT_OF_ORDER);
    resetIncoming();
    return;
  }

  incoming.lastFrameAt = millis();
  const bool isLast = chunkIndex == chunkCount - 1;
  if (isLast && frameLength < HEADER_BYTES + CRC_BYTES) {
    sendError(messageId, ERROR_BAD_FRAME);
    resetIncoming();
    return;
  }
  const size_t contentEnd = isLast ? frameLength - CRC_BYTES : frameLength;
  const size_t fragmentLength = contentEnd - HEADER_BYTES;
  if (incoming.payload.size() + fragmentLength > MAX_MESSAGE_BYTES) {
    sendError(messageId, ERROR_TOO_LARGE);
    resetIncoming();
    return;
  }
  incoming.payload.insert(incoming.payload.end(), frame + HEADER_BYTES,
                          frame + contentEnd);
  incoming.nextChunkIndex++;

  if (!isLast) return;

  const size_t checksumOffset = frameLength - CRC_BYTES;
  const uint32_t expectedChecksum =
      static_cast<uint32_t>(frame[checksumOffset]) |
      (static_cast<uint32_t>(frame[checksumOffset + 1]) << 8) |
      (static_cast<uint32_t>(frame[checksumOffset + 2]) << 16) |
      (static_cast<uint32_t>(frame[checksumOffset + 3]) << 24);
  const uint32_t actualChecksum =
      crc32(incoming.payload.data(), incoming.payload.size());
  if (actualChecksum != expectedChecksum) {
    sendError(messageId, ERROR_BAD_FRAME);
    resetIncoming();
    return;
  }

  CompletedMessage* completed =
      static_cast<CompletedMessage*>(malloc(sizeof(CompletedMessage)));
  if (completed == nullptr) {
    bleMessageQueueOverflow = true;
    sendError(incoming.messageId, ERROR_MESSAGE_QUEUE_FULL);
    resetIncoming();
    return;
  }
  completed->type = incoming.type;
  completed->messageId = incoming.messageId;
  completed->connectionHandle = conn.getHandle();
  completed->connectionGeneration = bleConnectionGeneration;
  completed->payloadLength =
      static_cast<uint16_t>(incoming.payload.size());
  if (completed->payloadLength > 0) {
    memcpy(completed->payload, incoming.payload.data(),
           completed->payloadLength);
  }
  const uint16_t completedId = completed->messageId;
  resetIncoming();
  if (completedMessageQueue == nullptr ||
      xQueueSend(completedMessageQueue, &completed, 0) != pdTRUE) {
    free(completed);
    bleMessageQueueOverflow = true;
    sendError(completedId, ERROR_MESSAGE_QUEUE_FULL);
  }
}

void setupBle() {
  const BTStatus beginStatus = BLE.begin("SmartHub-S3");
  if (!beginStatus) {
    Serial.printf("BLE initialization failed: %s\n", beginStatus.toString());
    return;
  }
  BLE.setMTU(247);

  security = BLE.getSecurity();
#if defined(SMARTHUB_CLEAR_BLE_BONDS_ON_BOOT)
  const BTStatus bondClearStatus = security.deleteAllBonds();
  Serial.printf("BLE bond-store reset: %s\n",
                bondClearStatus ? "success" : bondClearStatus.toString());
#endif
#if defined(SMARTHUB_TEST_PASSKEY)
  security.setStaticPassKey(123456);
  Serial.println("Temporary diagnostic passkey enabled");
#else
  security.setRandomPassKey();
  security.regenPassKeyOnConnect(true);
#endif
  security.setIOCapability(BLEIOCapability::DisplayOnly);
  security.setAuthenticationMode(true, true, true);
  security.setForceAuthentication(true);
  security.onSecurityRequest([](const BLEConnInfo&) {
    return true;
  });
  security.onPassKeyDisplay([](const BLEConnInfo&, uint32_t passKey) {
    Serial.printf("BLE pairing passkey: %06lu\n",
                  static_cast<unsigned long>(passKey));
  });
  security.onAuthenticationComplete(
      [](const BLEConnInfo& conn, bool success) {
        const bool authenticated =
            success && conn.isEncrypted() && conn.isAuthenticated() &&
            conn.isBonded() && conn.getSecurityKeySize() == 16;
        Serial.printf(
            "BLE auth result: success=%u encrypted=%u mitm=%u bond=%u key=%u\n",
            static_cast<unsigned>(success),
            static_cast<unsigned>(conn.isEncrypted()),
            static_cast<unsigned>(conn.isAuthenticated()),
            static_cast<unsigned>(conn.isBonded()),
            static_cast<unsigned>(conn.getSecurityKeySize()));
        if (authenticated) {
          authenticatedConnHandle = conn.getHandle();
          bleAuthenticated = true;
          Serial.println("BLE pairing authenticated with 16-byte key");
        } else {
          bleAuthenticated = false;
          authenticatedConnHandle = 0xFFFF;
          Serial.println("BLE pairing did not meet security requirements");
        }
      });

  bleServer = BLE.createServer();
  bleServer.onConnect([](BLEServer&, const BLEConnInfo& conn) {
    ++bleConnectionGeneration;
    bleConnected = true;
    Serial.println("BLE client connected");
    // Android createBond() owns pairing; secure GATT permissions trigger encryption later.
  });
  bleServer.onDisconnect([](BLEServer&, const BLEConnInfo& conn, uint8_t) {
    bleConnected = false;
    if (authenticatedConnHandle == conn.getHandle()) {
      bleAuthenticated = false;
      authenticatedConnHandle = 0xFFFF;
    }
    resetIncoming();
    clearCompletedMessages();
    if (bleNotificationQueue != nullptr) {
      xQueueReset(bleNotificationQueue);
    }
    Serial.println("BLE client disconnected");
  });
  bleServer.advertiseOnDisconnect(true);

  BLEService service = bleServer.createService(SERVICE_UUID);
  BLECharacteristic rxCharacteristic = service.createCharacteristic(
      PHONE_TO_ESP_UUID, BLEProperty::Write, BLEPermission::WriteAuthenticated);
  rxCharacteristic.onWrite(handleIncomingWrite);

  txCharacteristic = service.createCharacteristic(
      ESP_TO_PHONE_UUID, BLEProperty::Read | BLEProperty::Notify,
      BLEPermission::ReadAuthenticated);

  if (!bleServer.start()) {
    Serial.println("BLE GATT server failed to start");
    return;
  }
  BLEAdvertising advertising = BLE.getAdvertising();
  advertising.addServiceUUID(SERVICE_UUID);
  advertising.setName("SmartHub-S3");
  advertising.setScanResponse(true);
  const BTStatus advertisingStatus = BLE.startAdvertising();
  if (!advertisingStatus) {
    Serial.printf("BLE advertising failed: %s\n", advertisingStatus.toString());
    return;
  }
  Serial.println("BLE advertising as SmartHub-S3 with SmartHub service UUID");
  Serial.println("Pair using the passkey shown here.");
  Serial.println("Vehicle controls are disabled.");
}

}  // namespace

void setup() {
  Serial.begin(115200);
  Serial.println("SmartHub booting; initializing Wi-Fi, secure BLE, and TFT");
  connectToSavedLocalWifi();
#if SMARTHUB_RELAY_ENABLED
  if (xTaskCreate(relayTask, "cloud-relay", 12288, nullptr, 1, nullptr) != pdPASS) {
    Serial.println("Cloud relay task allocation failed.");
  }
#else
  Serial.println("Cloud relay not configured.");
#endif
  uiEventQueue = xQueueCreate(8, sizeof(UiEvent));
  bleNotificationQueue =
      xQueueCreate(BLE_NOTIFICATION_QUEUE_DEPTH, sizeof(BleNotification));
  completedMessageQueue =
      xQueueCreate(4, sizeof(CompletedMessage*));
  if (uiEventQueue == nullptr) {
    Serial.println("BLE UI event queue allocation failed; BLE is disabled");
  }
  if (bleNotificationQueue == nullptr) {
    Serial.println("BLE notification queue allocation failed; BLE is disabled");
  }
  if (completedMessageQueue == nullptr) {
    Serial.println("BLE receive queue allocation failed; BLE is disabled");
  }
  if (uiEventQueue != nullptr && bleNotificationQueue != nullptr &&
      completedMessageQueue != nullptr) {
    setupBle();
  }

  if (TFT_HARDWARE_ENABLED) {
    static TFT_eSPI display;
    tftDisplay = &display;
    Serial.println("Initializing TFT");
    tft.init();
    displayRotation = loadDisplayRotation();
    tft.setRotation(displayRotation);
    if (TOUCH_CALIBRATION_ENABLED) {
      setupTouchController();
      drawTouchCalibrationScreen();
      Serial.println("Touch calibration mode: tap each cross, then release.");
    } else {
      if (TOUCH_INPUT_ENABLED) setupTouchController();
      drawCurrentPage();
      Serial.println("TFT UI draw commands sent; panel response is not detectable over SPI.");
    }
  } else {
    Serial.println("TFT initialization skipped until panel wiring is verified");
  }
}

void loop() {
  bool redraw = false;
  static bool lastBleAuthenticated = false;
  static uint32_t lastUiGeneration = 0;
  const auto syncUiConnection = [&]() {
    const bool authenticated = bleAuthenticated;
    const uint32_t generation = bleConnectionGeneration;
    if (authenticated && generation != lastUiGeneration) {
      lastUiGeneration = generation;
      ui.demoData = false;
      ui.hasNavigation = false;
      ui.hasMedia = false;
      ui.hasNotification = false;
      ui.hasPhoneStatus = false;
      ui.hasWeather = false;
      ui.weatherStale = false;
      ui.weatherUpdatedAt = 0;
      redraw = true;
    }
    if (lastBleAuthenticated != authenticated) {
      lastBleAuthenticated = authenticated;
      redraw = true;
    }
  };
  syncUiConnection();

  handleCompletedMessages();
  updateLocalWifiState();
  updateLocalWifiApi();
  if (localWifiState != announcedLocalWifiState ||
      wifiApiReady != announcedLocalWifiApiReady) {
    sendStatus(0);
    announcedLocalWifiState = localWifiState;
    announcedLocalWifiApiReady = wifiApiReady;
  }
  UiEvent event;
  while (uiEventQueue != nullptr &&
         xQueueReceive(uiEventQueue, &event, 0) == pdTRUE) {
    syncUiConnection();
    if (!event.localWifiSource &&
        (!bleAuthenticated ||
         event.connectionGeneration != bleConnectionGeneration)) {
      Serial.println("Dropping UI event from inactive BLE connection");
      continue;
    }
    applyUiEvent(event);
    redraw = true;
  }
  syncUiConnection();
  handleBleNotifications();

  if (ui.hasWeather && !ui.demoData && bleAuthenticated &&
      !ui.weatherStale &&
      millis() - ui.weatherUpdatedAt >= WEATHER_STALE_MS) {
    ui.weatherStale = true;
    redraw = true;
  }

  if (ui.hasPhoneLocation && !ui.phoneLocationStale &&
      millis() - ui.phoneLocationReceivedAt >= LOCATION_STALE_MS) {
    ui.phoneLocationStale = true;
    redraw = true;
  }

  static bool lastBleConnected = false;
  if (lastBleConnected != bleConnected) {
    lastBleConnected = bleConnected;
    redraw = true;
  }

  if (ui.hasNotification &&
      millis() - ui.notificationShownAt >= NOTIFICATION_DISPLAY_MS) {
    ui.hasNotification = false;
    redraw = true;
  }

  if (TOUCH_CALIBRATION_ENABLED) {
    handleTouchCalibration();
  } else {
    handleSerialPreview();
    if (TOUCH_INPUT_ENABLED) handleTouchInput(redraw);
    if (TOUCH_DIAGNOSTIC_ENABLED) handleTouchDiagnostic();
    if (redraw) drawCurrentPage();
  }
  delay(10);
}
