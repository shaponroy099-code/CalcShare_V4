package com.shapon.calculator.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

class AppPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("calculator_pro_prefs", Context.MODE_PRIVATE)

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<CalculationHistoryItem>> = _history.asStateFlow()

    private val _calculatorSettings = MutableStateFlow(loadCalculatorSettings())
    val calculatorSettings: StateFlow<CalculatorSettings> = _calculatorSettings.asStateFlow()

    private val _videoSettings = MutableStateFlow(loadVideoSettings())
    val videoSettings: StateFlow<VideoQualitySettings> = _videoSettings.asStateFlow()

    private val _networkSettings = MutableStateFlow(loadNetworkSettings())
    val networkSettings: StateFlow<NetworkSettings> = _networkSettings.asStateFlow()

    private val _pairedDevices = MutableStateFlow(loadPairedDevices())
    val pairedDevices: StateFlow<List<PairedDeviceRecord>> = _pairedDevices.asStateFlow()

    private val _pinConfigured = MutableStateFlow(hasPinConfigured())
    val pinConfigured: StateFlow<Boolean> = _pinConfigured.asStateFlow()

    fun getDeviceName(): String {
        val custom = prefs.getString(KEY_DEVICE_NAME, null)
        if (!custom.isNullOrBlank()) return custom
        val model = Build.MODEL?.trim().orEmpty()
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        return if (model.startsWith(manufacturer, ignoreCase = true)) {
            model.ifBlank { "Android Device" }
        } else {
            "$manufacturer $model".trim().ifBlank { "Android Device" }
        }
    }

    fun setDeviceName(name: String) {
        prefs.edit().putString(KEY_DEVICE_NAME, name.trim()).apply()
    }

    // --- PIN Management (Salted SHA-256, never stored in plaintext) ---

    fun hasPinConfigured(): Boolean {
        return !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty() &&
            !prefs.getString(KEY_PIN_SALT, null).isNullOrEmpty()
    }

    fun setPin(pin: String) {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, saltB64)
            .putString(KEY_PIN_HASH, hashB64)
            .apply()
        _pinConfigured.value = true
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val expectedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val actualHash = hashPin(pin, salt)
        return MessageDigest.isEqual(
            expectedHash.toByteArray(Charsets.UTF_8),
            actualHash.toByteArray(Charsets.UTF_8)
        )
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        val hashed = digest.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(hashed, Base64.NO_WRAP)
    }

    // --- Calculator History ---

    fun addHistoryItem(expression: String, result: String) {
        val current = _history.value.toMutableList()
        current.add(
            0,
            CalculationHistoryItem(
                id = UUID.randomUUID().toString(),
                expression = expression,
                result = result,
                timestampMillis = System.currentTimeMillis()
            )
        )
        val trimmed = current.take(100)
        saveHistory(trimmed)
        _history.value = trimmed
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
        _history.value = emptyList()
    }

    fun removeHistoryItem(id: String) {
        val updated = _history.value.filterNot { it.id == id }
        saveHistory(updated)
        _history.value = updated
    }

    private fun saveHistory(items: List<CalculationHistoryItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("expression", item.expression)
                    put("result", item.result)
                    put("timestampMillis", item.timestampMillis)
                }
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    private fun loadHistory(): List<CalculationHistoryItem> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        CalculationHistoryItem(
                            id = obj.optString("id", i.toString()),
                            expression = obj.optString("expression", ""),
                            result = obj.optString("result", ""),
                            timestampMillis = obj.optLong("timestampMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- Calculator Settings ---

    fun updateCalculatorSettings(transform: (CalculatorSettings) -> CalculatorSettings) {
        val next = transform(_calculatorSettings.value)
        prefs.edit()
            .putBoolean(KEY_HAPTICS, next.hapticsEnabled)
            .putString(KEY_ANGLE_UNIT, next.angleUnit.name)
            .putInt(KEY_PRECISION, next.decimalPrecision)
            .putBoolean(KEY_AUTO_COPY, next.autoCopyOnEquals)
            .apply()
        _calculatorSettings.value = next
    }

    private fun loadCalculatorSettings(): CalculatorSettings {
        val unitName = prefs.getString(KEY_ANGLE_UNIT, AngleUnit.DEG.name) ?: AngleUnit.DEG.name
        val unit = runCatching { AngleUnit.valueOf(unitName) }.getOrDefault(AngleUnit.DEG)
        return CalculatorSettings(
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            angleUnit = unit,
            decimalPrecision = prefs.getInt(KEY_PRECISION, 10),
            autoCopyOnEquals = prefs.getBoolean(KEY_AUTO_COPY, false)
        )
    }

    // --- Video Quality Settings ---

    fun updateVideoSettings(transform: (VideoQualitySettings) -> VideoQualitySettings) {
        val next = transform(_videoSettings.value)
        prefs.edit()
            .putString(KEY_VIDEO_RES, next.resolution.name)
            .putString(KEY_VIDEO_FPS, next.targetFps.name)
            .putString(KEY_VIDEO_BITRATE, next.targetBitrate.name)
            .putBoolean(KEY_ADAPTIVE_BITRATE, next.adaptiveBitrate)
            .apply()
        _videoSettings.value = next
    }

    private fun loadVideoSettings(): VideoQualitySettings {
        val resName = prefs.getString(KEY_VIDEO_RES, VideoResolution.R720P.name)
        val fpsName = prefs.getString(KEY_VIDEO_FPS, TargetFps.FPS_30.name)
        val bitName = prefs.getString(KEY_VIDEO_BITRATE, TargetBitrate.B_2M.name)
        return VideoQualitySettings(
            resolution = runCatching { VideoResolution.valueOf(resName!!) }.getOrDefault(VideoResolution.R720P),
            targetFps = runCatching { TargetFps.valueOf(fpsName!!) }.getOrDefault(TargetFps.FPS_30),
            targetBitrate = runCatching { TargetBitrate.valueOf(bitName!!) }.getOrDefault(TargetBitrate.B_2M),
            adaptiveBitrate = prefs.getBoolean(KEY_ADAPTIVE_BITRATE, true)
        )
    }

    // --- Network Settings ---

    fun updateNetworkSettings(transform: (NetworkSettings) -> NetworkSettings) {
        val next = transform(_networkSettings.value)
        val safePort = next.serverPort.coerceIn(1024, 65535)
        val safeMinutes = next.customDurationMinutes.coerceIn(1, 1440 * 7)
        val finalSettings = next.copy(serverPort = safePort, customDurationMinutes = safeMinutes)
        prefs.edit()
            .putString(KEY_SERVICE_DURATION, finalSettings.durationOption.name)
            .putInt(KEY_CUSTOM_MINUTES, finalSettings.customDurationMinutes)
            .putBoolean(KEY_AUTO_RECONNECT, finalSettings.autoReconnect)
            .putBoolean(KEY_NETWORK_MONITORING, finalSettings.networkMonitoringEnabled)
            .putInt(KEY_SERVER_PORT, finalSettings.serverPort)
            .apply()
        _networkSettings.value = finalSettings
    }

    private fun loadNetworkSettings(): NetworkSettings {
        val durName = prefs.getString(KEY_SERVICE_DURATION, ServiceDurationOption.HOUR_1.name)
        return NetworkSettings(
            durationOption = runCatching { ServiceDurationOption.valueOf(durName!!) }
                .getOrDefault(ServiceDurationOption.HOUR_1),
            customDurationMinutes = prefs.getInt(KEY_CUSTOM_MINUTES, 45),
            autoReconnect = prefs.getBoolean(KEY_AUTO_RECONNECT, true),
            networkMonitoringEnabled = prefs.getBoolean(KEY_NETWORK_MONITORING, true),
            serverPort = prefs.getInt(KEY_SERVER_PORT, 8989)
        )
    }

    // --- Paired Devices ---

    fun recordPairedDevice(deviceName: String, ipAddress: String, port: Int) {
        val list = _pairedDevices.value.toMutableList()
        list.removeAll { it.ipAddress == ipAddress && it.port == port }
        list.add(
            0,
            PairedDeviceRecord(
                deviceName = deviceName,
                ipAddress = ipAddress,
                port = port,
                lastConnectedMillis = System.currentTimeMillis()
            )
        )
        val trimmed = list.take(15)
        savePairedDevices(trimmed)
        _pairedDevices.value = trimmed
    }

    fun removePairedDevice(ipAddress: String, port: Int) {
        val updated = _pairedDevices.value.filterNot { it.ipAddress == ipAddress && it.port == port }
        savePairedDevices(updated)
        _pairedDevices.value = updated
    }

    private fun savePairedDevices(list: List<PairedDeviceRecord>) {
        val arr = JSONArray()
        list.forEach { dev ->
            arr.put(
                JSONObject().apply {
                    put("deviceName", dev.deviceName)
                    put("ipAddress", dev.ipAddress)
                    put("port", dev.port)
                    put("lastConnectedMillis", dev.lastConnectedMillis)
                }
            )
        }
        prefs.edit().putString(KEY_PAIRED_DEVICES, arr.toString()).apply()
    }

    private fun loadPairedDevices(): List<PairedDeviceRecord> {
        val raw = prefs.getString(KEY_PAIRED_DEVICES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        PairedDeviceRecord(
                            deviceName = obj.optString("deviceName", "Android Device"),
                            ipAddress = obj.optString("ipAddress", ""),
                            port = obj.optInt("port", 8989),
                            lastConnectedMillis = obj.optLong("lastConnectedMillis", 0L)
                        )
                    )
                }
            }.filter { it.ipAddress.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // --- Network Service Lifecycle Persistence ---

    fun markNetworkServiceStarted(isUnlimited: Boolean, endTimeMillis: Long) {
        prefs.edit()
            .putBoolean(KEY_NET_SVC_EXPECTED_RUNNING, true)
            .putBoolean(KEY_NET_SVC_UNLIMITED, isUnlimited)
            .putLong(KEY_NET_SVC_END_TIME, endTimeMillis)
            .apply()
    }

    fun markNetworkServiceStoppedCleanly() {
        prefs.edit()
            .putBoolean(KEY_NET_SVC_EXPECTED_RUNNING, false)
            .putBoolean(KEY_NET_SVC_UNLIMITED, false)
            .putLong(KEY_NET_SVC_END_TIME, 0L)
            .apply()
    }

    fun wasNetworkServiceInterruptedByOs(): Boolean {
        val expected = prefs.getBoolean(KEY_NET_SVC_EXPECTED_RUNNING, false)
        if (!expected) return false
        val unlimited = prefs.getBoolean(KEY_NET_SVC_UNLIMITED, false)
        val endTime = prefs.getLong(KEY_NET_SVC_END_TIME, 0L)
        if (!unlimited && endTime > 0L && System.currentTimeMillis() >= endTime) {
            // Timer would have expired already; clear expected flag
            markNetworkServiceStoppedCleanly()
            return false
        }
        return true
    }

    // --- Receiver Last Entry ---

    fun saveLastReceiverInput(ip: String, port: Int) {
        prefs.edit()
            .putString(KEY_LAST_RECEIVER_IP, ip)
            .putInt(KEY_LAST_RECEIVER_PORT, port)
            .apply()
    }

    fun getLastReceiverIp(): String = prefs.getString(KEY_LAST_RECEIVER_IP, "") ?: ""
    fun getLastReceiverPort(): Int = prefs.getInt(KEY_LAST_RECEIVER_PORT, 8989)

    companion object {
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_HISTORY = "calc_history"
        private const val KEY_HAPTICS = "calc_haptics"
        private const val KEY_ANGLE_UNIT = "calc_angle_unit"
        private const val KEY_PRECISION = "calc_precision"
        private const val KEY_AUTO_COPY = "calc_auto_copy"
        private const val KEY_VIDEO_RES = "video_resolution"
        private const val KEY_VIDEO_FPS = "video_fps"
        private const val KEY_VIDEO_BITRATE = "video_bitrate"
        private const val KEY_ADAPTIVE_BITRATE = "video_adaptive_bitrate"
        private const val KEY_SERVICE_DURATION = "net_service_duration"
        private const val KEY_CUSTOM_MINUTES = "net_custom_minutes"
        private const val KEY_AUTO_RECONNECT = "net_auto_reconnect"
        private const val KEY_NETWORK_MONITORING = "net_monitoring"
        private const val KEY_SERVER_PORT = "net_server_port"
        private const val KEY_PAIRED_DEVICES = "paired_devices"
        private const val KEY_NET_SVC_EXPECTED_RUNNING = "net_svc_expected_running"
        private const val KEY_NET_SVC_UNLIMITED = "net_svc_unlimited"
        private const val KEY_NET_SVC_END_TIME = "net_svc_end_time"
        private const val KEY_LAST_RECEIVER_IP = "last_receiver_ip"
        private const val KEY_LAST_RECEIVER_PORT = "last_receiver_port"
    }
}
