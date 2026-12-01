package com.shapon.calculator.streaming

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Surface
import com.shapon.calculator.data.VideoResolution
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

class ScreenStreamEncoder(
    private val context: Context,
    private val mediaProjection: MediaProjection,
    private val resolution: VideoResolution,
    private val targetFps: Int,
    private val initialBitrateBps: Int,
    private val onEncodedConfig: (width: Int, height: Int, fps: Int, bitrateBps: Int) -> Unit,
    private val onEncodedFrame: (flags: Int, ptsUs: Long, data: ByteArray) -> Unit,
    private val onProjectionStoppedBySystem: () -> Unit,
    private val onError: (String) -> Unit
) {
    private var codec: MediaCodec? = null
    private var inputSurface: Surface? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var encoderThread: Thread? = null
    private val running = AtomicBoolean(false)

    @Volatile
    var latestCodecConfigData: ByteArray? = null
        private set

    @Volatile
    var activeWidth: Int = 720
        private set

    @Volatile
    var activeHeight: Int = 1280
        private set

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stop()
            onProjectionStoppedBySystem()
        }
    }

    fun start() {
        if (running.getAndSet(true)) return

        try {
            val metrics = context.resources.displayMetrics
            val isLandscape = metrics.widthPixels > metrics.heightPixels
            val shortSide = align16(resolution.height)
            val longSide = align16(resolution.width)
            activeWidth = if (isLandscape) longSide else shortSide
            activeHeight = if (isLandscape) shortSide else longSide

            val encoderInfo = EncoderCapabilityChecker.findBestAvcEncoderInfo()
            val mediaCodec = if (encoderInfo != null) {
                MediaCodec.createByCodecName(encoderInfo.name)
            } else {
                MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            }

            val format = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                activeWidth,
                activeHeight
            ).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, initialBitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, targetFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
            }

            mediaCodec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = mediaCodec.createInputSurface()
            mediaCodec.start()

            codec = mediaCodec
            inputSurface = surface

            // Mandatory on Android 14+ before createVirtualDisplay
            mediaProjection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

            virtualDisplay = mediaProjection.createVirtualDisplay(
                "CalculatorScreenShare",
                activeWidth,
                activeHeight,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                null
            )

            onEncodedConfig(activeWidth, activeHeight, targetFps, initialBitrateBps)

            encoderThread = Thread({ drainLoop(mediaCodec) }, "H264-ScreenEncoder").apply {
                start()
            }
        } catch (e: Exception) {
            running.set(false)
            cleanupResources()
            onError("Failed to start hardware screen encoder: ${e.message ?: "Unknown error"}")
        }
    }

    private fun drainLoop(mediaCodec: MediaCodec) {
        val bufferInfo = MediaCodec.BufferInfo()
        try {
            while (running.get()) {
                val outIndex = mediaCodec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                    outIndex >= 0 -> {
                        val outBuffer: ByteBuffer? = mediaCodec.getOutputBuffer(outIndex)
                        if (outBuffer != null && bufferInfo.size > 0) {
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val bytes = ByteArray(bufferInfo.size)
                            outBuffer.get(bytes)

                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                latestCodecConfigData = bytes
                            }
                            onEncodedFrame(bufferInfo.flags, bufferInfo.presentationTimeUs, bytes)
                        }
                        mediaCodec.releaseOutputBuffer(outIndex, false)
                    }
                }
            }
        } catch (e: Exception) {
            if (running.get()) {
                onError("Encoder interrupted: ${e.message ?: "Codec error"}")
            }
        }
    }

    fun updateBitrate(newBitrateBps: Int) {
        val mediaCodec = codec ?: return
        if (!running.get()) return
        runCatching {
            val bundle = Bundle().apply {
                putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, newBitrateBps)
            }
            mediaCodec.setParameters(bundle)
        }
    }

    fun requestKeyFrame() {
        val mediaCodec = codec ?: return
        if (!running.get()) return
        runCatching {
            val bundle = Bundle().apply {
                putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
            }
            mediaCodec.setParameters(bundle)
        }
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        runCatching { mediaProjection.unregisterCallback(projectionCallback) }
        cleanupResources()
    }

    private fun cleanupResources() {
        runCatching { encoderThread?.join(500) }
        encoderThread = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        codec = null
        runCatching { inputSurface?.release() }
        inputSurface = null
        runCatching { mediaProjection.stop() }
    }

    private fun align16(value: Int): Int {
        return ((value + 8) / 16) * 16
    }
}
