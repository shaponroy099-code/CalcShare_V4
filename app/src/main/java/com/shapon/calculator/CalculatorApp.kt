package com.shapon.calculator

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.shapon.calculator.calculator.CalculatorController
import com.shapon.calculator.data.AppPreferences
import com.shapon.calculator.data.NetworkServiceState
import com.shapon.calculator.network.NetworkMonitor
import com.shapon.calculator.network.NsdDiscoveryManager
import com.shapon.calculator.streaming.ScreenShareManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CalculatorApp : Application() {

    lateinit var preferences: AppPreferences
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set
    lateinit var nsdManager: NsdDiscoveryManager
        private set
    lateinit var screenShareManager: ScreenShareManager
        private set
    lateinit var calculatorController: CalculatorController
        private set

    private val _networkServiceState = MutableStateFlow(NetworkServiceState())
    val networkServiceState: StateFlow<NetworkServiceState> = _networkServiceState.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        networkMonitor = NetworkMonitor(this)
        nsdManager = NsdDiscoveryManager(this)
        screenShareManager = ScreenShareManager(
            context = this,
            preferences = preferences,
            networkMonitor = networkMonitor,
            nsdManager = nsdManager
        )
        calculatorController = CalculatorController(preferences)

        createNotificationChannels()
        networkMonitor.startMonitoring()

        val netCfg = preferences.networkSettings.value
        val interrupted = preferences.wasNetworkServiceInterruptedByOs()
        if (interrupted) {
            preferences.markNetworkServiceStoppedCleanly()
        }
        _networkServiceState.value = NetworkServiceState(
            isActive = false,
            remainingMillis = 0L,
            isUnlimited = netCfg.durationOption.name == "UNLIMITED",
            durationOption = netCfg.durationOption,
            customMinutes = netCfg.customDurationMinutes,
            wasTerminatedBySystem = interrupted,
            statusMessage = if (interrupted) {
                "Stopped by Android system battery/memory policy"
            } else {
                "Stopped"
            }
        )
    }

    fun updateNetworkServiceState(state: NetworkServiceState) {
        _networkServiceState.value = state
    }

    fun dismissTerminatedBanner() {
        _networkServiceState.value = _networkServiceState.value.copy(wasTerminatedBySystem = false)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val shareChannel = NotificationChannel(
                CHANNEL_SCREEN_SHARE,
                "Active Screen Sharing",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent indicator while screen sharing is active"
            }

            val networkServiceChannel = NotificationChannel(
                CHANNEL_NETWORK_SERVICE,
                "Network Waiting Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent indicator while monitoring local WiFi/Hotspot"
            }

            val networkAlertsChannel = NotificationChannel(
                CHANNEL_NETWORK_ALERTS,
                "Network Connection Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications when WiFi/Hotspot connects, disconnects, or changes IP"
            }

            nm.createNotificationChannels(listOf(shareChannel, networkServiceChannel, networkAlertsChannel))
        }
    }

    companion object {
        const val CHANNEL_SCREEN_SHARE = "channel_screen_share"
        const val CHANNEL_NETWORK_SERVICE = "channel_network_service"
        const val CHANNEL_NETWORK_ALERTS = "channel_network_alerts"
    }
}
