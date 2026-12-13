package com.pyanrubbel.smarthub

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SmartHubBleProtocolTest {
    @Test
    fun rememberedBleAddressIsValidatedAndNormalized() {
        assertEquals(
            "A1:B2:C3:D4:E5:F6",
            decodeRememberedBleAddress("a1:b2:c3:d4:e5:f6".toByteArray())
        )
        listOf("", "A1:B2:C3:D4:E5", "A1:B2:C3:D4:E5:GG", "A1-B2-C3-D4-E5-F6")
            .forEach { invalid ->
                assertThrows(IOException::class.java) {
                    decodeRememberedBleAddress(invalid.toByteArray())
                }
            }
    }

    @Test
    fun firmwareTextLimitsUseUtf8BytesAndReserveNullTerminator() {
        assertTrue(fitsFirmwareTextBuffer("a".repeat(63), 64))
        assertFalse(fitsFirmwareTextBuffer("a".repeat(64), 64))
        assertTrue(fitsFirmwareTextBuffer("é".repeat(31), 64))
        assertFalse(fitsFirmwareTextBuffer("é".repeat(32), 64))
    }

    @Test
    fun fragmentsAndReassemblesAtDefaultAndNegotiatedMtu() {
        val payload = ByteArray(1_200) { (it % 251).toByte() }

        listOf(20, 244).forEach { writeLimit ->
            val frames = SmartHubBleProtocol.encode(
                SmartHubMessageType.NAVIGATION,
                messageId = 42,
                payload = payload,
                maxWriteValueBytes = writeLimit
            )
            val reassembler = SmartHubBleProtocol.Reassembler()
            var message: SmartHubBleMessage? = null

            frames.forEach { frame ->
                assertTrue(frame.size <= writeLimit)
                message = reassembler.accept(frame) ?: message
            }

            assertEquals(SmartHubMessageType.NAVIGATION.id, message?.type)
            assertEquals(42, message?.messageId)
            assertArrayEquals(payload, message?.payload)
        }
    }

    @Test
    fun reassemblesMaximumPayloadAtDefaultMtu() {
        val payload = ByteArray(SmartHubBleProtocol.MAX_MESSAGE_BYTES) {
            (it % 251).toByte()
        }
        val frames = SmartHubBleProtocol.encode(
            SmartHubMessageType.NAVIGATION,
            messageId = 0xFFFF,
            payload = payload,
            maxWriteValueBytes = 20
        )
        val reassembler = SmartHubBleProtocol.Reassembler()
        var message: SmartHubBleMessage? = null

        frames.forEach { frame ->
            assertTrue(frame.size <= 20)
            message = reassembler.accept(frame) ?: message
        }

        assertTrue(frames.size <= 0xFF)
        assertEquals(SmartHubBleProtocol.MAX_MESSAGE_BYTES, message?.payload?.size)
        assertArrayEquals(payload, message?.payload)
    }

    @Test
    fun rejectsPayloadLargerThanProtocolLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            SmartHubBleProtocol.encode(
                SmartHubMessageType.NAVIGATION,
                messageId = 1,
                payload = ByteArray(SmartHubBleProtocol.MAX_MESSAGE_BYTES + 1),
                maxWriteValueBytes = 20
            )
        }
    }

    @Test
    fun reassemblerAcceptsNewMessageAfterInterruptedTransferIsReset() {
        val interruptedFrames = SmartHubBleProtocol.encode(
            SmartHubMessageType.NAVIGATION,
            messageId = 10,
            payload = ByteArray(80) { it.toByte() },
            maxWriteValueBytes = 20
        )
        val reassembler = SmartHubBleProtocol.Reassembler()
        assertNull(reassembler.accept(interruptedFrames.first()))

        reassembler.reset()
        val nextFrame = SmartHubBleProtocol.encode(
            SmartHubMessageType.REQUEST_STATUS,
            messageId = 11,
            payload = byteArrayOf(),
            maxWriteValueBytes = 20
        ).single()

        val message = reassembler.accept(nextFrame)
        assertEquals(SmartHubMessageType.REQUEST_STATUS.id, message?.type)
        assertEquals(11, message?.messageId)
    }

    @Test
    fun encodesEmptyStatusRequestAsSingleValidFrame() {
        val frame = SmartHubBleProtocol.encode(
            SmartHubMessageType.REQUEST_STATUS,
            messageId = 9,
            payload = byteArrayOf(),
            maxWriteValueBytes = 20
        ).single()

        assertEquals(12, frame.size)
        val message = SmartHubBleProtocol.Reassembler().accept(frame)
        assertEquals(SmartHubMessageType.REQUEST_STATUS.id, message?.type)
        assertEquals(9, message?.messageId)
        assertArrayEquals(byteArrayOf(), message?.payload)
    }

    @Test
    fun preservesPhoneStatusAndWeatherPayloadsAcrossFragments() {
        val messages = listOf(
            SmartHubMessageType.PHONE_STATUS to
                """{"battery_percent":82,"network":"Wi-Fi"}""",
            SmartHubMessageType.WEATHER to
                """{"condition":"Cerah","temperature_c":29.5,"rain_probability_percent":10}""",
            SmartHubMessageType.WIFI_CONFIG to
                """{"ssid":"Test LAN","password":"test-pass-123"}"""
        )

        messages.forEachIndexed { messageId, (type, json) ->
            val payload = json.toByteArray()
            val frames = SmartHubBleProtocol.encode(
                type,
                messageId = messageId,
                payload = payload,
                maxWriteValueBytes = 20
            )
            val reassembler = SmartHubBleProtocol.Reassembler()
            var message: SmartHubBleMessage? = null

            frames.forEach { frame ->
                message = reassembler.accept(frame) ?: message
            }

            assertEquals(type.id, message?.type)
            assertEquals(messageId, message?.messageId)
            assertArrayEquals(payload, message?.payload)
        }
    }

    @Test
    fun rejectsMessageWithInvalidChecksum() {
        val frame = SmartHubBleProtocol.encode(
            SmartHubMessageType.MEDIA,
            messageId = 1,
            payload = "track".toByteArray(),
            maxWriteValueBytes = 20
        ).single()
        frame[frame.lastIndex] = (frame.last().toInt() xor 0x01).toByte()

        assertThrows(IllegalArgumentException::class.java) {
            SmartHubBleProtocol.Reassembler().accept(frame)
        }
    }

    @Test
    fun rejectsFragmentsReceivedOutOfOrder() {
        val frames = SmartHubBleProtocol.encode(
            SmartHubMessageType.NOTIFICATION,
            messageId = 3,
            payload = ByteArray(80) { it.toByte() },
            maxWriteValueBytes = 20
        )

        val reassembler = SmartHubBleProtocol.Reassembler()
        assertNull(reassembler.accept(frames[0]))
        assertThrows(IllegalArgumentException::class.java) {
            reassembler.accept(frames[2])
        }
    }
}
