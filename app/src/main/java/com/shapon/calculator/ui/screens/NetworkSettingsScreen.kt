package com.shapon.calculator.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shapon.calculator.CalculatorApp
import com.shapon.calculator.data.ServiceDurationOption
import com.shapon.calculator.data.TargetBitrate
import com.shapon.calculator.data.TargetFps
import com.shapon.calculator.data.VideoResolution
import com.shapon.calculator.service.NetworkWaitingService
import com.shapon.calculator.ui.components.AppTopBar
import com.shapon.calculator.ui.components.DangerActionButton
import com.shapon.calculator.ui.components.KeyValueRow
import com.shapon.calculator.ui.components.PrimaryBlueButton
import com.shapon.calculator.ui.components.SecondaryDarkButton
import com.shapon.calculator.ui.components.SectionCard
import com.shapon.calculator.ui.components.SettingSwitchRow
import com.shapon.calculator.ui.theme.BlackBackground
import com.shapon.calculator.ui.theme.BlueAccent
import com.shapon.calculator.ui.theme.DarkOutline
import com.shapon.calculator.ui.theme.SecondaryText
import com.shapon.calculator.ui.theme.SuccessGreen
import com.shapon.calculator.ui.theme.WhiteText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NetworkSettingsScreen(
    app: CalculatorApp,
    onBack: () -> Unit,
    onStartNetworkService: () -> Unit,
    onStopNetworkService: () -> Unit
) {
    val context = LocalContext.current
    val netCfg by app.preferences.networkSettings.collectAsState()
    val videoCfg by app.preferences.videoSettings.collectAsState()
    val netSvcState by app.networkServiceState.collectAsState()

    var customMinutesText by remember(netCfg.customDurationMinutes) {
        mutableStateOf(netCfg.customDurationMinutes.toString())
    }
    var portText by remember(netCfg.serverPort) {
        mutableStateOf(netCfg.serverPort.toString())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BlackBackground)
    ) {
        AppTopBar(
            title = "Network Settings",
            subtitle = "Service timer, monitoring, stream defaults & battery",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Network Service Status & Start/Stop
            SectionCard {
                Text("Network Waiting Service", color = WhiteText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                KeyValueRow(
                    label = "Status",
                    value = if (netSvcState.isActive) "Active" else "Stopped",
                    valueColor = if (netSvcState.isActive) SuccessGreen else SecondaryText
                )
                KeyValueRow(
                    label = "Remaining Time",
                    value = when {
                        !netSvcState.isActive -> "Not running"
                        netSvcState.isUnlimited -> "Unlimited"
                        else -> NetworkWaitingService.formatDuration(netSvcState.remainingMillis)
                    },
                    valueColor = BlueAccent
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (netSvcState.isActive) {
                    DangerActionButton(
                        text = "Stop Network Service",
                        onClick = onStopNetworkService,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.Stop
                    )
                } else {
                    PrimaryBlueButton(
                        text = "Start Network Service",
                        onClick = onStartNetworkService,
                        modifier = Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.PlayArrow
                    )
                }
            }

            // Service Duration Timer (Requirement B)
            SectionCard {
                Text("Service Duration", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Unlimited keeps the authorized network waiting service active until manually stopped or limited by Android.",
                    color = SecondaryText,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ServiceDurationOption.entries.forEach { option ->
                        SelectableOptionTile(
                            label = option.label,
                            selected = netCfg.durationOption == option,
                            onClick = {
                                app.preferences.updateNetworkSettings { it.copy(durationOption = option) }
                            }
                        )
                    }
                }

                AnimatedVisibility(visible = netCfg.durationOption == ServiceDurationOption.CUSTOM) {
                    Column {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = customMinutesText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() }.take(4)
                                customMinutesText = filtered
                                filtered.toIntOrNull()?.let { mins ->
                                    if (mins >= 1) {
                                        app.preferences.updateNetworkSettings {
                                            it.copy(customDurationMinutes = mins)
                                        }
                                    }
                                }
                            },
                            label = { Text("Custom Duration (minutes)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BlueAccent,
                                unfocusedBorderColor = DarkOutline,
                                focusedTextColor = WhiteText,
                                unfocusedTextColor = WhiteText
                            )
                        )
                    }
                }
            }

            // Auto Reconnect, Network Monitoring & Port
            SectionCard {
                Text("Connection & Monitoring", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))

                SettingSwitchRow(
                    title = "Auto Reconnect (Receiver)",
                    subtitle = "Automatically reconnect receiver when WiFi/Hotspot returns.",
                    checked = netCfg.autoReconnect,
                    onCheckedChange = { v ->
                        app.preferences.updateNetworkSettings { it.copy(autoReconnect = v) }
                    }
                )

                SettingSwitchRow(
                    title = "Network Monitoring Alerts",
                    subtitle = "Post notifications on WiFi/Hotspot connect, disconnect, and IP changes.",
                    checked = netCfg.networkMonitoringEnabled,
                    onCheckedChange = { v ->
                        app.preferences.updateNetworkSettings { it.copy(networkMonitoringEnabled = v) }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = portText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() }.take(5)
                        portText = filtered
                        filtered.toIntOrNull()?.let { port ->
                            if (port in 1024..65535) {
                                app.preferences.updateNetworkSettings { it.copy(serverPort = port) }
                            }
                        }
                    },
                    label = { Text("Local TCP Port (1024–65535)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BlueAccent,
                        unfocusedBorderColor = DarkOutline,
                        focusedTextColor = WhiteText,
                        unfocusedTextColor = WhiteText
                    )
                )
            }

            // FPS, Resolution & Bitrate Selection (PRO Requirement G)
            SectionCard {
                Text("Streaming Quality Defaults", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(10.dp))

                Text("Resolution", color = SecondaryText, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    VideoResolution.entries.forEach { res ->
                        SelectableOptionTile(
                            label = res.label,
                            selected = videoCfg.resolution == res,
                            onClick = { app.preferences.updateVideoSettings { it.copy(resolution = res) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("FPS", color = SecondaryText, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TargetFps.entries.forEach { fps ->
                        SelectableOptionTile(
                            label = fps.label,
                            selected = videoCfg.targetFps == fps,
                            onClick = { app.preferences.updateVideoSettings { it.copy(targetFps = fps) } }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Bitrate", color = SecondaryText, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TargetBitrate.entries.forEach { bit ->
                        SelectableOptionTile(
                            label = bit.label,
                            selected = videoCfg.targetBitrate == bit,
                            onClick = { app.preferences.updateVideoSettings { it.copy(targetBitrate = bit) } }
                        )
                    }
                }
            }

            // Battery Optimization Information
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = BlueAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Battery Optimization Information", color = WhiteText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Android Doze and OEM battery savers (MIUI, OneUI, ColorOS) may stop long-running foreground services when the screen stays off. For uninterrupted 6h–24h or Unlimited network monitoring, set CALCULATOR battery usage to Unrestricted in Android Settings. The app never bypasses system restrictions automatically.",
                    color = SecondaryText,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryDarkButton(
                    text = "Open Android Battery Settings",
                    onClick = {
                        val opened = runCatching {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                context.startActivity(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                )
                            } else {
                                throw UnsupportedOperationException()
                            }
                        }.isSuccess
                        if (!opened) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                    }
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
