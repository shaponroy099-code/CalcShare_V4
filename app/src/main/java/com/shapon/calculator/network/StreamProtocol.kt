package com.shapon.calculator.network

import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer

object StreamProtocol {
    const val MAGIC: Int = 0x5348504E // "SHPN"
    const val PROTOCOL_VERSION: Int = 1

    const val TYPE_HELLO: Byte = 1
    const val TYPE_PAIR_REQUEST: Byte = 2
    const val TYPE_AUTH_APPROVED: Byte = 3
    const val TYPE_AUTH_REJECTED: Byte = 4
    const val TYPE_VIDEO_CONFIG: Byte = 5
    const val TYPE_VIDEO_FRAME: Byte = 6
    const val TYPE_KEYFRAME_REQ: Byte = 7
    const val TYPE_QUALITY_ACK: Byte = 8
    const val TYPE_PING: Byte = 9
    const val TYPE_PONG: Byte = 10
    const val TYPE_DISCONNECT: Byte = 11
    const val TYPE_SET_BITRATE: Byte = 12
    const val TYPE_AUDIO_FRAME: Byte = 13

    data class Packet(
        val type: Byte,
        val payload: ByteArray
    )

    fun writePacket(out: DataOutputStream, type: Byte, payload: ByteArray = ByteArray(0)) {
        out.writeInt(MAGIC)
        out.writeByte(type.toInt())
        out.writeInt(payload.size)
        if (payload.isNotEmpty()) {
            out.write(payload)
        }
        out.flush()
    }

    fun readPacket(input: DataInputStream): Packet {
        val magic = input.readInt()
        if (magic != MAGIC) {
            throw IllegalStateException("Invalid stream header")
        }
        val type = input.readByte()
        val length = input.readInt()
        if (length < 0 || length > 16 * 1024 * 1024) {
            throw IllegalStateException("Invalid packet length: $length")
        }
        val payload = ByteArray(length)
        if (length > 0) {
            input.readFully(payload)
        }
        return Packet(type, payload)
    }

    fun encodeVideoConfig(width: Int, height: Int, fps: Int, bitrateBps: Int): ByteArray {
        return ByteBuffer.allocate(16)
            .putInt(width)
            .putInt(height)
            .putInt(fps)
            .putInt(bitrateBps)
            .array()
    }

    data class VideoConfig(val width: Int, val height: Int, val fps: Int, val bitrateBps: Int)

    fun decodeVideoConfig(payload: ByteArray): VideoConfig {
        val buf = ByteBuffer.wrap(payload)
        return VideoConfig(
            width = buf.int,
            height = buf.int,
            fps = buf.int,
            bitrateBps = buf.int
        )
    }

    fun encodeVideoFrame(flags: Int, ptsUs: Long, sequence: Long, frameData: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(20 + frameData.size)
        buf.putInt(flags)
        buf.putLong(ptsUs)
        buf.putLong(sequence)
        buf.put(frameData)
        return buf.array()
    }

    data class VideoFrame(val flags: Int, val ptsUs: Long, val sequence: Long, val data: ByteArray)

    fun decodeVideoFrame(payload: ByteArray): VideoFrame {
        val buf = ByteBuffer.wrap(payload)
        val flags = buf.int
        val ptsUs = buf.long
        val seq = buf.long
        val data = ByteArray(payload.size - 20)
        buf.get(data)
        return VideoFrame(flags, ptsUs, seq, data)
    }

    fun encodeLongPair(a: Long, b: Long): ByteArray {
        return ByteBuffer.allocate(16).putLong(a).putLong(b).array()
    }

    fun decodeLongPair(payload: ByteArray): Pair<Long, Long> {
        val buf = ByteBuffer.wrap(payload)
        return buf.long to buf.long
    }
}
