#include <BLE.h>
#include <stdint.h>
#include <string>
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

enum MessageType : uint8_t {
  TYPE_NAVIGATION = 1,
  TYPE_MEDIA = 2,
  TYPE_NOTIFICATION = 3,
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
  ERROR_INVALID_PAYLOAD = 5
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

BLEServer bleServer;
BLECharacteristic txCharacteristic;
IncomingMessage incoming;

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
  if (!txCharacteristic) return;

  std::vector<uint8_t> frame;
  frame.reserve(HEADER_BYTES + payloadLength + CRC_BYTES);
  frame.push_back('S');
  frame.push_back('H');
  frame.push_back(PROTOCOL_VERSION);
  frame.push_back(type);
  frame.push_back(static_cast<uint8_t>(messageId & 0xFF));
  frame.push_back(static_cast<uint8_t>((messageId >> 8) & 0xFF));
  frame.push_back(0);
  frame.push_back(1);
  if (payloadLength > 0) {
    frame.insert(frame.end(), payload, payload + payloadLength);
  }

  const uint32_t checksum = crc32(payload, payloadLength);
  for (uint8_t byte = 0; byte < CRC_BYTES; ++byte) {
    frame.push_back(static_cast<uint8_t>((checksum >> (byte * 8)) & 0xFF));
  }

  txCharacteristic.setValue(frame.data(), frame.size());
  txCharacteristic.notify();
}

void sendAck(uint16_t messageId, uint8_t originalType, uint8_t result) {
  const uint8_t payload[] = {originalType, result};
  notifyFrame(TYPE_ACK, messageId, payload, sizeof(payload));
}

void sendError(uint16_t messageId, uint8_t code) {
  notifyFrame(TYPE_ERROR, messageId, &code, sizeof(code));
}

void sendStatus(uint16_t messageId) {
  static const uint8_t payload[] = {'{', '"', 'v', '"', ':', '1', '}'};
  notifyFrame(TYPE_STATUS, messageId, payload, sizeof(payload));
}

bool isJsonObject(const std::vector<uint8_t>& payload) {
  if (payload.size() < 2) return false;
  size_t first = 0;
  size_t last = payload.size() - 1;
  while (first < payload.size() && (payload[first] == ' ' || payload[first] == '\n' ||
                                    payload[first] == '\r' || payload[first] == '\t')) {
    ++first;
  }
  while (last > first && (payload[last] == ' ' || payload[last] == '\n' ||
                          payload[last] == '\r' || payload[last] == '\t')) {
    --last;
  }
  return first <= last && payload[first] == '{' && payload[last] == '}';
}

void processMessage(uint8_t type, uint16_t messageId,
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

  if (type != TYPE_NAVIGATION && type != TYPE_MEDIA &&
      type != TYPE_NOTIFICATION) {
    sendError(messageId, ERROR_UNSUPPORTED_TYPE);
    return;
  }
  if (!isJsonObject(payload)) {
    sendError(messageId, ERROR_INVALID_PAYLOAD);
    sendAck(messageId, type, 1);
    return;
  }

  Serial.printf("RX type=%u id=%u bytes=%u", type, messageId,
                static_cast<unsigned int>(payload.size()));
  if (type != TYPE_NOTIFICATION) {
    Serial.print(" payload=");
    Serial.write(payload.data(), payload.size());
  }
  Serial.println();
  sendAck(messageId, type, 0);
}

void handleIncomingWrite(BLECharacteristic& characteristic,
                         const BLEConnInfo&) {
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

  const uint8_t completedType = incoming.type;
  const uint16_t completedId = incoming.messageId;
  std::vector<uint8_t> completedPayload;
  completedPayload.swap(incoming.payload);
  resetIncoming();
  processMessage(completedType, completedId, completedPayload);
}

}  // namespace

void setup() {
  Serial.begin(115200);
  if (!BLE.begin("SmartHub-S3")) {
    Serial.println("BLE initialization failed");
    return;
  }
  BLE.setMTU(247);

  bleServer = BLE.createServer();
  bleServer.onConnect([](BLEServer&, const BLEConnInfo&) {
    Serial.println("BLE client connected");
  });
  bleServer.onDisconnect([](BLEServer&, const BLEConnInfo&, uint8_t) {
    Serial.println("BLE client disconnected");
  });
  bleServer.advertiseOnDisconnect(true);

  BLEService service = bleServer.createService(SERVICE_UUID);
  BLECharacteristic rxCharacteristic = service.createCharacteristic(
      PHONE_TO_ESP_UUID,
      BLEProperty::Write,
      BLEPermission::WriteOpen);
  rxCharacteristic.onWrite(handleIncomingWrite);

  txCharacteristic = service.createCharacteristic(
      ESP_TO_PHONE_UUID,
      BLEProperty::Notify,
      BLEPermission::None);

  if (!bleServer.start()) {
    Serial.println("BLE GATT server failed to start");
    return;
  }
  BLE.getAdvertising().addServiceUUID(SERVICE_UUID);
  if (!BLE.startAdvertising()) {
    Serial.println("BLE advertising failed to start");
    return;
  }

  Serial.println("SmartHub BLE Stage 1 ready; no vehicle controls enabled.");
}

void loop() {
  delay(100);
}
