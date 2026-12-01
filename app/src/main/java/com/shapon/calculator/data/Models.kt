package com.shapon.calculator.data

enum class VideoResolution(
    val label: String,
    val width: Int,
    val height: Int
) {
    R480P("480p", 854, 480),
    R720P("720p", 1280, 720),
    R1080P("1080p", 1920, 1080)
}

enum class TargetFps(val fps: Int) {
    FPS_10(10),
    FPS_15(15),
    FPS_24(24),
    FPS_30(30),
    FPS_45(45),
    FPS_60(60);

    val label: String get() = "$fps FPS"
}

enum class TargetBitrate(
    val label: String,
    val bitsPerSecond: Int
) {
    B_500K("500 Kbps", 500_000),
    B_1M("1 Mbps", 1_000_000),
    B_2M("2 Mbps", 2_000_000),
    B_4M("4 Mbps", 4_000_000),
    B_6M("6 Mbps", 6_000_000),
    B_8M("8 Mbps", 8_000_000),
    B_10M("10 Mbps", 10_000_000),
    B_12M("12 Mbps", 12_000_000),
    B_16M("16 Mbps", 16_000_000),
    B_20M("20 Mbps", 20_000_000)
}

enum class ServiceDurationOption(
    val label: String,
    val durationMillis: Long
) {
    MIN_15("15 minutes", 15 * 60_000L),
    MIN_30("30 minutes", 30 * 60_000L),
    HOUR_1("1 hour", 60 * 60_000L),
    HOUR_3("3 hours", 3 * 60 * 60_000L),
    HOUR_6("6 hours", 6 * 60 * 60_000L),
    HOUR_12("12 hours", 12 * 60 * 60_000L),
    HOUR_24("24 hours", 24 * 60 * 60_000L),
    UNLIMITED("Unlimited", -1L),
    CUSTOM("Custom duration", 0L)
}

enum class NetworkType(val label: String) {
    WIFI("WiFi"),
    HOTSPOT("Hotspot"),
    ETHERNET("Local LAN"),
    NONE("None")
}

enum class NetworkAvailabilityStatus(val label: String) {
    CONNECTED("Connected"),
    WAITING("Waiting for Network"),
    DISCONNECTED("Disconnected")
}

data class InterfaceIp(
    val interfaceName: String,
    val ipAddress: String,
    val isHotspotInterface: Boolean
)

data class NetworkSnapshot(
    val status: NetworkAvailabilityStatus = NetworkAvailabilityStatus.DISCONNECTED,
    val networkType: NetworkType = NetworkType.NONE,
    val localIp: String = "Unavailable",
    val allLocalIps: List<InterfaceIp> = emptyList(),
    val networkLabel: String = "No local network",
    val isHotspotActive: Boolean = false,
    val isWifiConnected: Boolean = false,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
    val statusDetail: String = "Waiting for WiFi or Android Hotspot"
)

data class NetworkServiceState(
    val isActive: Boolean = false,
    val remainingMillis: Long = 0L,
    val isUnlimited: Boolean = false,
    val durationOption: ServiceDurationOption = ServiceDurationOption.HOUR_1,
    val customMinutes: Int = 45,
    val wasTerminatedBySystem: Boolean = false,
    val statusMessage: String = "Stopped"
)

enum class ShareMode {
    NONE,
    SENDER,
    RECEIVER
}

enum class ShareConnectionStatus(val label: String) {
    IDLE("Idle"),
    AWAITING_PERMISSION("Awaiting Android Permission"),
    LISTENING("Waiting for Receiver"),
    PENDING_APPROVAL("Awaiting Sender Approval"),
    CONNECTING("Connecting"),
    ACTIVE("Active"),
    DISCONNECTED("Disconnected"),
    ERROR("Connection Error")
}

data class PendingApprovalRequest(
    val clientId: String,
    val deviceName: String,
    val remoteIp: String,
    val requestedAtMillis: Long
)

data class ConnectedReceiver(
    val clientId: String,
    val deviceName: String,
    val remoteIp: String,
    val connectedAtMillis: Long,
    val bytesSent: Long = 0L
)

data class DiscoveredDevice(
    val serviceName: String,
    val hostIp: String,
    val port: Int
)

data class PairedDeviceRecord(
    val deviceName: String,
    val ipAddress: String,
    val port: Int,
    val lastConnectedMillis: Long
)

data class EncoderCapabilityReport(
    val encoderName: String,
    val isHardwareAccelerated: Boolean,
    val requestedFps: Int,
    val effectiveFps: Int,
    val maxSupportedFpsForResolution: Int,
    val isFallbackApplied: Boolean,
    val noticeMessage: String?
)

data class StreamTelemetry(
    val activeFps: Int = 0,
    val activeWidth: Int = 0,
    val activeHeight: Int = 0,
    val activeBitrateBps: Int = 0,
    val adaptiveNotice: String? = null,
    val framesCount: Long = 0L,
    val latencyMs: Long = 0L
)

data class CalculationHistoryItem(
    val id: String,
    val expression: String,
    val result: String,
    val timestampMillis: Long
)

enum class AngleUnit(val label: String) {
    DEG("DEG"),
    RAD("RAD")
}

data class CalculatorSettings(
    val hapticsEnabled: Boolean = true,
    val angleUnit: AngleUnit = AngleUnit.DEG,
    val decimalPrecision: Int = 10,
    val autoCopyOnEquals: Boolean = false
)

data class VideoQualitySettings(
    val resolution: VideoResolution = VideoResolution.R720P,
    val targetFps: TargetFps = TargetFps.FPS_30,
    val targetBitrate: TargetBitrate = TargetBitrate.B_2M,
    val adaptiveBitrate: Boolean = true
)

data class NetworkSettings(
    val durationOption: ServiceDurationOption = ServiceDurationOption.HOUR_1,
    val customDurationMinutes: Int = 45,
    val autoReconnect: Boolean = true,
    val networkMonitoringEnabled: Boolean = true,
    val serverPort: Int = 8989
)
