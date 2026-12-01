package com.shapon.calculator.streaming

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import com.shapon.calculator.data.EncoderCapabilityReport
import com.shapon.calculator.data.TargetFps
import com.shapon.calculator.data.VideoResolution

object EncoderCapabilityChecker {

    private val candidateFpsDescending = listOf(60, 45, 30, 24, 15, 10)

    fun findBestAvcEncoderInfo(): MediaCodecInfo? {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val encoders = list.codecInfos.filter { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) }
        }
        return encoders.firstOrNull { isHardwareEncoder(it) } ?: encoders.firstOrNull()
    }

    fun isHardwareEncoder(info: MediaCodecInfo): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.isHardwareAccelerated
        } else {
            val name = info.name.lowercase()
            !name.startsWith("omx.google.") && !name.startsWith("c2.android.")
        }
    }

    fun evaluateCapability(
        resolution: VideoResolution,
        requestedFps: TargetFps
    ): EncoderCapabilityReport {
        val encoderInfo = findBestAvcEncoderInfo()
        if (encoderInfo == null) {
            return EncoderCapabilityReport(
                encoderName = "Unavailable",
                isHardwareAccelerated = false,
                requestedFps = requestedFps.fps,
                effectiveFps = 15,
                maxSupportedFpsForResolution = 15,
                isFallbackApplied = requestedFps.fps > 15,
                noticeMessage = "No AVC video encoder found on this device."
            )
        }

        val isHw = isHardwareEncoder(encoderInfo)
        val videoCaps = runCatching {
            encoderInfo.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC).videoCapabilities
        }.getOrNull()

        if (videoCaps == null) {
            val capped = requestedFps.fps.coerceAtMost(30)
            val fallback = capped < requestedFps.fps
            return EncoderCapabilityReport(
                encoderName = encoderInfo.name,
                isHardwareAccelerated = isHw,
                requestedFps = requestedFps.fps,
                effectiveFps = capped,
                maxSupportedFpsForResolution = capped,
                isFallbackApplied = fallback,
                noticeMessage = if (fallback) {
                    "Encoder capability metadata unavailable; using safe $capped FPS instead of ${requestedFps.fps} FPS."
                } else {
                    null
                }
            )
        }

        val supportedRange = runCatching {
            videoCaps.getSupportedFrameRatesFor(resolution.width, resolution.height)
        }.getOrNull()

        val maxHardwareFps = candidateFpsDescending.firstOrNull { fps ->
            val supportedBySizeRate = runCatching {
                videoCaps.areSizeAndRateSupported(resolution.width, resolution.height, fps.toDouble())
            }.getOrDefault(false)
            val inRange = supportedRange?.contains(fps.toDouble()) ?: true
            supportedBySizeRate && inRange
        } ?: 15

        val effectiveFps = if (requestedFps.fps <= maxHardwareFps) {
            requestedFps.fps
        } else {
            maxHardwareFps
        }

        val fallbackApplied = effectiveFps < requestedFps.fps
        val notice = when {
            fallbackApplied ->
                "Device encoder supports up to $maxHardwareFps FPS at ${resolution.label}; automatically using $effectiveFps FPS instead of ${requestedFps.fps} FPS."
            !isHw ->
                "Hardware AVC encoder not available; using software encoder (${encoderInfo.name})."
            else -> null
        }

        return EncoderCapabilityReport(
            encoderName = encoderInfo.name,
            isHardwareAccelerated = isHw,
            requestedFps = requestedFps.fps,
            effectiveFps = effectiveFps,
            maxSupportedFpsForResolution = maxHardwareFps,
            isFallbackApplied = fallbackApplied,
            noticeMessage = notice
        )
    }
}
