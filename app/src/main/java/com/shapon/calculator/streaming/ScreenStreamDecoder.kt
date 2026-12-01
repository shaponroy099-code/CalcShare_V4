package com.shapon.calculator.streaming

import android.media.MediaCodec
import android.media.MediaFormat
import android.view.Surface
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class ScreenStreamDecoder(
    private val onDecodedFpsUpdated: (Int) -> Unit,
    private val onResolutionChanged: (width: Int, height: Int) -> Unit,
    private val onError: (String) -> Unit
) {
    private var codec: MediaCodec? = null
    private var surface: Surface? = null
    private var width: Int = 0
    private var height: Int = 0
    private var lastConfigBytes: ByteArray? = null

    private val configured = AtomicBoolean(false)
    private val frameCounter = AtomicInteger(0)
    private var lastFpsWindowMs = System.currentTimeMillis()
    private val bufferInfo = MediaCodec.BufferInfo()
    private val lock = Any()

    fun attachSurface(newSurface: Surface?) {
        synchronized(lock) {
            surface = newSurface
            if (newSurface != null && newSurface.isValid && width > 0 && height > 0) {
                reconfigureInternal(width, height)
            } else if (newSurface == null) {
                releaseCodecOnly()
            }
        }
    }

    fun configure(newWidth: Int, newHeight: Int) {
        synchronized(lock) {
            width = newWidth
            height = newHeight
            onResolutionChanged(newWidth, newHeight)
            if (surface?.isValid == true) {
                reconfigureInternal(newWidth, newHeight)
            }
        }
    }

    private fun reconfigureInternal(w: Int, h: Int) {
        releaseCodecOnly()
        try {
            val decoder = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h)
            lastConfigBytes?.let { csd ->
                format.setByteBuffer("csd-0", ByteBuffer.wrap(csd))
            }
            decoder.configure(format, surface, null, 0)
            decoder.start()
            codec = decoder
            configured.set(true)
        } catch (e: Exception) {
            configured.set(false)
            onError("Decoder configuration failed: ${e.message ?: "Codec error"}")
        }
    }

    fun feedFrame(flags: Int, ptsUs: Long, data: ByteArray) {
        synchronized(lock) {
            if ((flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                lastConfigBytes = data
            }
            val decoder = codec
            if (decoder == null || !configured.get() || surface?.isValid != true) {
                return
            }
            try {
                val inIndex = decoder.dequeueInputBuffer(10_000L)
                if (inIndex >= 0) {
                    val inputBuffer = decoder.getInputBuffer(inIndex)
                    if (inputBuffer != null) {
                        inputBuffer.clear()
                        inputBuffer.put(data)
                        decoder.queueInputBuffer(inIndex, 0, data.size, ptsUs, flags)
                    }
                }
                drainOutput(decoder)
            } catch (e: Exception) {
                // Recover gracefully if surface transitioned
                if (surface?.isValid == true && width > 0 && height > 0) {
                    reconfigureInternal(width, height)
                }
            }
        }
    }

    private fun drainOutput(decoder: MediaCodec) {
        while (true) {
            val outIndex = decoder.dequeueOutputBuffer(bufferInfo, 0L)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val fmt = decoder.outputFormat
                    val w = fmt.getInteger(MediaFormat.KEY_WIDTH)
                    val h = fmt.getInteger(MediaFormat.KEY_HEIGHT)
                    if (w > 0 && h > 0) {
                        onResolutionChanged(w, h)
                    }
                }
                outIndex >= 0 -> {
                    decoder.releaseOutputBuffer(outIndex, true)
                    val count = frameCounter.incrementAndGet()
                    val now = System.currentTimeMillis()
                    val elapsed = now - lastFpsWindowMs
                    if (elapsed >= 1000L) {
                        val fps = ((count * 1000L) / elapsed).toInt()
                        frameCounter.set(0)
                        lastFpsWindowMs = now
                        onDecodedFpsUpdated(fps)
                    }
                }
            }
        }
    }

    fun release() {
        synchronized(lock) {
            surface = null
            lastConfigBytes = null
            releaseCodecOnly()
        }
    }

    private fun releaseCodecOnly() {
        configured.set(false)
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        codec = null
    }
}
