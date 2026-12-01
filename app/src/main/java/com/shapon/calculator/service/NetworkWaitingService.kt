package com.shapon.calculator.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.MainActivity
import com.shapon.calculator.data.NetworkAvailabilityStatus
import com.shapon.calculator.data.NetworkServiceState
import com.shapon.calculator.data.ServiceDurationOption
import com.shapon.calculator.network.NetworkEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class NetworkWaitingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var eventsJob: Job? = null
    private var endTimeMillis: Long = 0L
    private var isUnlimited: Boolean = false
    private var durationOption: ServiceDurationOption = ServiceDurationOption.HOUR_1
    private var customMinutes: Int = 45

    private val app: CalculatorApp
        get() = application as CalculatorApp

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCleanly("Stopped by user")
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val cfg = app.preferences.networkSettings.value
                // Persistent mode: network monitoring stays active until the user presses Stop.
                // Keep the user's selected duration in settings for compatibility, but do not
                // let a timer silently stop this service.
                durationOption = cfg.durationOption
                customMinutes = cfg.customDurationMinutes
                isUnlimited = true
                endTimeMillis = 0L

                startForegroundCompat(buildNotification(0L))
                app.preferences.markNetworkServiceStarted(true, 0L)
                app.networkMonitor.startMonitoring()

                updateUiState(
                    isActive = true,
                    remainingMillis = 0L,
                    wasTerminated = false,
                    message = "Active • Until manually stopped"
                )

                startMonitoringLoop()
                observeNetworkAlerts()
            }
        }
        // Android may recreate a killed foreground service. A null restart intent is
        // handled above as ACTION_START and restores monitoring without user re-entry.
        return START_STICKY
    }

    private fun startMonitoringLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            var tickCounter = 0
            while (isActive) {
                val now = System.currentTimeMillis()
                val remaining = if (isUnlimited) 0L else (endTimeMillis - now).coerceAtLeast(0L)

                if (!isUnlimited && remaining <= 0L) {
                    postAlertNotification(
                        title = "Network Service Timer Expired",
                        body = "Scheduled network availability window ended."
                    )
                    stopCleanly("Timer expired")
                    break
                }

                // Refresh interface snapshot every 5 seconds for hotspot/IP changes
                if (tickCounter % 5 == 0) {
                    app.networkMonitor.refreshSnapshot()
                }
                tickCounter++

                updateUiState(
                    isActive = true,
                    remainingMillis = remaining,
                    wasTerminated = false,
                    message = "Active • Until manually stopped"
                )

                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(NOTIFICATION_ID, buildNotification(remaining))

                delay(1000L)
            }
        }
    }

    private fun observeNetworkAlerts() {
        eventsJob?.cancel()
        eventsJob = serviceScope.launch {
            app.networkMonitor.events.collect { event ->
                if (!app.preferences.networkSettings.value.networkMonitoringEnabled) return@collect
                when (event) {
                    is NetworkEvent.Connected -> {
                        postAlertNotification(
                            "Local Network Connected",
                            "${event.snapshot.networkType.label} ready at ${event.snapshot.localIp}"
                        )
                    }
                    is NetworkEvent.Disconnected -> {
                        postAlertNotification(
                            "Local Network Disconnected",
                            "Waiting for WiFi or Android Hotspot reconnection..."
                        )
                    }
                    is NetworkEvent.Reconnected -> {
                        postAlertNotification(
                            "Local Network Reconnected",
                            "Restored on ${event.snapshot.networkType.label} (${event.snapshot.localIp})"
                        )
                    }
                    is NetworkEvent.IpChanged -> {
                        postAlertNotification(
                            "Local IP Address Updated",
                            "Changed from ${event.oldIp} to ${event.newIp}"
                        )
                    }
                }
            }
        }
    }

    private fun stopCleanly(reason: String) {
        timerJob?.cancel()
        eventsJob?.cancel()
        app.preferences.markNetworkServiceStoppedCleanly()
        updateUiState(
            isActive = false,
            remainingMillis = 0L,
            wasTerminated = false,
            message = reason
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateUiState(
        isActive: Boolean,
        remainingMillis: Long,
        wasTerminated: Boolean,
        message: String
    ) {
        app.updateNetworkServiceState(
            NetworkServiceState(
                isActive = isActive,
                remainingMillis = remainingMillis,
                isUnlimited = isUnlimited,
                durationOption = durationOption,
                customMinutes = customMinutes,
                wasTerminatedBySystem = wasTerminated,
                statusMessage = message
            )
        )
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(remainingMillis: Long): Notification {
        val snap = app.networkMonitor.snapshot.value
        val netText = if (snap.status == NetworkAvailabilityStatus.CONNECTED) {
            "${snap.networkType.label} • ${snap.localIp}"
        } else {
            "Waiting for WiFi or Hotspot..."
        }
        val timeText = if (isUnlimited) {
            "Unlimited"
        } else {
            "Remaining: ${formatDuration(remainingMillis)}"
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NetworkWaitingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CalculatorApp.CHANNEL_NETWORK_SERVICE)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("CALCULATOR Network Service Active")
            .setContentText("$netText | $timeText")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop Service", stopIntent)
            .build()
    }

    private fun postAlertNotification(title: String, body: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = PendingIntent.getActivity(
            this,
            2,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CalculatorApp.CHANNEL_NETWORK_ALERTS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        nm.notify(ALERT_NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        timerJob?.cancel()
        eventsJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 2001
        private const val ALERT_NOTIFICATION_ID = 2002
        const val ACTION_START = "com.shapon.calculator.action.START_NETWORK_SERVICE"
        const val ACTION_STOP = "com.shapon.calculator.action.STOP_NETWORK_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, NetworkWaitingService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, NetworkWaitingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun formatDuration(millis: Long): String {
            val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }
    }
}
