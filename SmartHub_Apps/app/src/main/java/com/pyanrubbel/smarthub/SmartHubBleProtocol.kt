package com.pyanrubbel.smarthub

import java.io.ByteArrayOutputStream
import java.util.UUID

internal enum class SmartHubMessageType(val id: Int) {
    NAVIGATION(1),
    MEDIA(2),
    NOTIFICATION(3),
    PHONE_STATUS(4),
    WEATHER(5),
    WIFI_CONFIG(6),
    PHONE_LOCATION(7),
    PARKING_SENSOR_EVENT(18),
    STATUS(16),
    REQUEST_STATUS(17),
    ACK(126),
    ERROR(127)
}

internal data class SmartHubBleMessage(
    val type: Int,
    val messageId: Int,
    val payload: ByteArray
)

internal object SmartHubBleProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("7f510001-1b15-4f4d-8a4c-a8bbde0b0c01")
    val PHONE_TO_ESP_UUID: UUID = UUID.fromString("7f510002-1b15-4f4d-8a4c-a8bbde0b0c01")
    val ESP_TO_PHONE_UUID: UUID = UUID.fromString("7f510003-1b15-4f4d-8a4c-a8bbde0b0c01")

    const val MAX_MESSAGE_BYTES = 3_000
    const val MAX_ROUTE_POINTS = 64
    private const val HEADER_BYTES = 8
    private const val CRC_BYTES = 4
    private const val MAGIC_0 = 0x53
    private const val MAGIC_1 = 0x48
    private const val VERSION = 1

    fun encode(
        type: SmartHubMessageType,
        messageId: Int,
        payload: ByteArray,
        maxWriteValueBytes: Int
    ): List<ByteArray> {
        require(messageId in 0..0xFFFF) { "Message ID must fit in 16 bits" }
        require(payload.size <= MAX_MESSAGE_BYTES) { "Message exceeds protocol limit" }
        require(maxWriteValueBytes >= HEADER_BYTES + CRC_BYTES) {
            "Negotiated BLE payload is too small"
        }

        val fragmentCapacity = maxWriteValueBytes - HEADER_BYTES
        val chunkCount = maxOf(1, (payload.size + CRC_BYTES + fragmentCapacity - 1) / fragmentCapacity)
        require(chunkCount <= 0xFF) { "Message requires too many BLE fragments" }

        val checksum = crc32(payload)
        val frames = ArrayList<ByteArray>(chunkCount)
        var payloadOffset = 0

        repeat(chunkCount) { index ->
            val isLast = index == chunkCount - 1
            val dataCapacity = if (isLast) fragmentCapacity - CRC_BYTES else fragmentCapacity
            val dataLength = minOf(dataCapacity, payload.size - payloadOffset)
            val frame = ByteArrayOutputStream(maxWriteValueBytes)
            frame.write(MAGIC_0)
            frame.write(MAGIC_1)
            frame.write(VERSION)
            frame.write(type.id)
            frame.write(messageId and 0xFF)
            frame.write((messageId shr 8) and 0xFF)
            frame.write(index)
            frame.write(chunkCount)
            if (dataLength > 0) {
                frame.write(payload, payloadOffset, dataLength)
                payloadOffset += dataLength
            }
            if (isLast) writeUInt32(frame, checksum)

            val encoded = frame.toByteArray()
            check(encoded.size <= maxWriteValueBytes)
            frames.add(encoded)
        }

        check(payloadOffset == payload.size)
        return frames
    }

    fun crc32(bytes: ByteArray): Long {
        var crc = 0xFFFFFFFFL
        bytes.forEach { byte ->
            crc = crc xor (byte.toLong() and 0xFF)
            repeat(8) {
                crc = if ((crc and 1L) != 0L) {
                    (crc shr 1) xor 0xEDB88320L
                } else {
                    crc shr 1
                }
            }
        }
        return crc xor 0xFFFFFFFFL
    }

    private fun writeUInt32(output: ByteArrayOutputStream, value: Long) {
        repeat(CRC_BYTES) { shift ->
            output.write(((value shr (shift * 8)) and 0xFF).toInt())
        }
    }

    internal class Reassembler {
        private var activeType: Int? = null
        private var activeMessageId: Int? = null
        private var activeChunkCount = 0
        private var nextChunkIndex = 0
        private var payload = ByteArrayOutputStream()

        fun accept(frame: ByteArray): SmartHubBleMessage? {
            if (frame.size < HEADER_BYTES) fail("Frame header is truncated")
            if ((frame[0].toInt() and 0xFF) != MAGIC_0 ||
                (frame[1].toInt() and 0xFF) != MAGIC_1
            ) {
                fail("Frame magic is invalid")
            }
            if ((frame[2].toInt() and 0xFF) != VERSION) fail("Protocol version is unsupported")

            val type = frame[3].toInt() and 0xFF
            val messageId = (frame[4].toInt() and 0xFF) or
                ((frame[5].toInt() and 0xFF) shl 8)
            val chunkIndex = frame[6].toInt() and 0xFF
            val chunkCount = frame[7].toInt() and 0xFF
            if (chunkCount == 0 || chunkIndex >= chunkCount) fail("Chunk index is invalid")

            if (chunkIndex == 0) {
                if (activeType != null) fail("A previous message is incomplete")
                activeType = type
                activeMessageId = messageId
                activeChunkCount = chunkCount
                nextChunkIndex = 0
                payload = ByteArrayOutputStream()
            } else if (activeType != type ||
                activeMessageId != messageId ||
                activeChunkCount != chunkCount ||
                nextChunkIndex != chunkIndex
            ) {
                fail("BLE fragments arrived out of order")
            }

            val fragmentStart = HEADER_BYTES
            val isLast = chunkIndex == chunkCount - 1
            val fragmentEnd = if (isLast) frame.size - CRC_BYTES else frame.size
            if (fragmentEnd < fragmentStart) fail("Final fragment checksum is missing")

            val fragmentLength = fragmentEnd - fragmentStart
            if (payload.size() + fragmentLength > MAX_MESSAGE_BYTES) {
                fail("Reassembled message exceeds protocol limit")
            }
            if (fragmentLength > 0) payload.write(frame, fragmentStart, fragmentLength)
            nextChunkIndex += 1

            if (!isLast) return null

            val expectedChecksum = readUInt32(frame, frame.size - CRC_BYTES)
            val messagePayload = payload.toByteArray()
            if (crc32(messagePayload) != expectedChecksum) {
                fail("Message checksum does not match")
            }

            reset()
            return SmartHubBleMessage(type, messageId, messagePayload)
        }

        fun reset() {
            activeType = null
            activeMessageId = null
            activeChunkCount = 0
            nextChunkIndex = 0
            payload = ByteArrayOutputStream()
        }

        private fun fail(reason: String): Nothing {
            reset()
            throw IllegalArgumentException(reason)
        }

        private fun readUInt32(bytes: ByteArray, offset: Int): Long {
            var value = 0L
            repeat(CRC_BYTES) { shift ->
                value = value or
                    ((bytes[offset + shift].toLong() and 0xFF) shl (shift * 8))
            }
            return value
        }
    }
}
